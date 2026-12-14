import path from 'node:path';
import type { Reporter, TestCase, TestResult } from '@playwright/test/reporter';
import { getNfrOutDir, getNfrRound, getNfrTester, todayIso, type SecCaseInput } from '../support/nfr-case';
import { writeTsvAndXlsx } from '../support/report-tsv';

/**
 * Reporter báo cáo 5.4 sheet Security: chỉ lấy test có annotation type 'TC-SEC'
 * (5.2 dùng 'ITC-SEC' nên không lẫn), ghi Security_round<N>.tsv rồi chuyển sang .xlsx.
 * Cột A–J: Test Case ID | Scenario Name | Role / Session | Given | When | Then (Expected) | Priority | Status | Defect ID | Notes
 */

const HEADER = [
  'Test Case ID', 'Scenario Name', 'Role / Session', 'Given', 'When', 'Then (Expected)',
  'Priority', 'Status', 'Defect ID', 'Notes',
];

interface Row {
  input: SecCaseInput | null;
  title: string;
  status: string;
  error: string;
  attachments: string[];
  skipReason: string;
  warning: string;
}

function mapStatus(status: TestResult['status']): string {
  if (status === 'passed') return 'Pass';
  if (status === 'failed' || status === 'timedOut') return 'Fail';
  return 'Not Run';
}

function firstLine(text: string | undefined): string {
  // Bỏ mã màu ANSI, chỉ lấy dòng đầu có nội dung
  const clean = (text ?? '').replace(/\u001b\[[0-9;]*m/g, '');
  return clean.split(/\r?\n/).map((l) => l.trim()).find((l) => l.length > 0) ?? '';
}

export default class NfrSecurityReporter implements Reporter {
  private rows = new Map<string, Row>();

  onTestEnd(test: TestCase, result: TestResult): void {
    const ann = test.annotations.find((a) => a.type === 'TC-SEC');
    if (!ann) return;

    let input: SecCaseInput | null = null;
    let warning = '';
    try {
      input = JSON.parse(ann.description ?? '') as SecCaseInput;
    } catch {
      warning = '[CẢNH BÁO] Annotation TC-SEC không đọc được (JSON hỏng)';
    }
    const key = input?.id ?? test.title;
    if (this.rows.has(key) && input) {
      warning = `[CẢNH BÁO] Trùng mã ${input.id}, dòng này ghi đè lần chạy trước`;
    }
    const skipAnn = test.annotations.find((a) => a.type === 'skip');
    this.rows.set(key, {
      input,
      title: test.title,
      status: mapStatus(result.status),
      error: firstLine(result.error?.message),
      attachments: result.attachments
        .filter((a) => a.path && (a.name === 'screenshot' || a.name === 'trace'))
        .map((a) => a.path as string),
      skipReason: skipAnn?.description ?? '',
      warning,
    });
  }

  onEnd(): void {
    if (this.rows.size === 0) return;
    const round = getNfrRound();
    const tester = getNfrTester();
    const baseNote = `Round ${round} - ${todayIso()}${tester ? ` - ${tester}` : ''}`;

    const sorted = [...this.rows.values()].sort((a, b) =>
      (a.input?.id ?? a.title).localeCompare(b.input?.id ?? b.title),
    );
    const body = sorted.map((r) => {
      const notes = [
        r.warning,
        r.status === 'Fail' && r.error ? `Lỗi: ${r.error}` : '',
        r.status === 'Not Run' && r.skipReason ? `Not Run: ${r.skipReason}` : '',
        ...r.attachments.map((p) => `Bằng chứng: ${p}`),
        baseNote,
      ].filter(Boolean).join('\n');
      return [
        r.input?.id ?? r.title, r.input?.scenario ?? r.title, r.input?.roleSession ?? '',
        r.input?.given ?? '', r.input?.when ?? '', r.input?.then ?? '', r.input?.priority ?? '',
        r.status, '', notes,
      ];
    });

    const tsv = path.join(getNfrOutDir(), 'Security', `Security_round${round}.tsv`);
    const xlsx = writeTsvAndXlsx(tsv, 'Security', [HEADER, ...body]);
    console.log(`[nfr-security-reporter] Đã ghi ${body.length} case: ${xlsx}`);
  }
}
