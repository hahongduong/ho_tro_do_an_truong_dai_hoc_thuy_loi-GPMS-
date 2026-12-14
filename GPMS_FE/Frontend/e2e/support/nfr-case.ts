import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * Hạ tầng dùng chung cho báo cáo 5.4 System Test NFRs (Security + Performance).
 * - defineSecCase: khai báo 1 case TC-SEC, trả về title + annotation (type 'TC-SEC') cho reporter Security.
 * - recordPerf: ghi file JSON bằng chứng của 1 case TC-PERF vào Performance/evidence/round<N>/.
 * Không ghi email, token vào bất kỳ trường nào.
 */

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_ROOT = path.resolve(__dirname, '..');

export type SecPriority = 'Critical' | 'High' | 'Medium' | 'Low';

export interface SecCaseInput {
  id: string;
  scenario: string;
  roleSession: string;
  given: string;
  when: string;
  then: string;
  priority: SecPriority;
}

export interface SecCase extends SecCaseInput {
  title: string;
  annotation: Array<{ type: string; description: string }>;
}

export function defineSecCase(input: SecCaseInput): SecCase {
  if (!/^TC-SEC-\d{3}$/.test(input.id)) {
    throw new Error(`Mã case không đúng định dạng TC-SEC-###: ${input.id}`);
  }
  return {
    ...input,
    title: `${input.id} ${input.scenario}`,
    annotation: [{ type: 'TC-SEC', description: JSON.stringify(input) }],
  };
}

/** Vòng chạy báo cáo (NFR_ROUND, mặc định 1). */
export function getNfrRound(): number {
  const n = Number(process.env.NFR_ROUND ?? '1');
  return Number.isInteger(n) && n > 0 ? n : 1;
}

export function getNfrTester(): string {
  return (process.env.NFR_TESTER ?? '').trim();
}

/** Thư mục gốc NFR_Test_Report (NFR_OUT_DIR, mặc định trỏ về repo BE). */
export function getNfrOutDir(): string {
  const fromEnv = process.env.NFR_OUT_DIR?.trim();
  if (fromEnv) return path.resolve(fromEnv);
  return path.resolve(E2E_ROOT, '../../../BE/tlu_gpms_system/doc/test_report/NFR_Test_Report');
}

export function getPerfEvidenceDir(round = getNfrRound()): string {
  return path.join(getNfrOutDir(), 'Performance', 'evidence', `round${round}`);
}

export function todayIso(): string {
  const d = new Date();
  const pad = (v: number) => String(v).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** Cấu hình máy test ghi vào Notes của mọi case Performance (nguyên tắc 4 của skill 5.4). */
export const MACHINE_NOTE =
  'Localhost; all components on one laptop (i5-10300H, 16GB RAM)';

export interface PerfRecordInput {
  id: string;
  scenario: string;
  tool: string;
  target: string;
  actual: string;
  status: 'Pass' | 'Fail' | 'Not Run';
  notes: string;
  /** Số liệu thô (ms) để đối chiếu, không chứa dữ liệu cá nhân. */
  samplesMs?: number[];
}

export function recordPerf(input: PerfRecordInput): string {
  if (!/^TC-PERF-\d{3}$/.test(input.id)) {
    throw new Error(`Mã case không đúng định dạng TC-PERF-###: ${input.id}`);
  }
  const round = getNfrRound();
  const dir = getPerfEvidenceDir(round);
  fs.mkdirSync(dir, { recursive: true });
  const file = path.join(dir, `${input.id}.json`);
  const payload = {
    ...input,
    round,
    tester: getNfrTester(),
    date: todayIso(),
    recordedAt: new Date().toISOString(),
  };
  fs.writeFileSync(file, JSON.stringify(payload, null, 2), 'utf8');
  return file;
}

/** Trung vị của mảng số (không làm thay đổi mảng gốc). */
export function median(values: number[]): number {
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[mid] : Math.round((sorted[mid - 1] + sorted[mid]) / 2);
}
