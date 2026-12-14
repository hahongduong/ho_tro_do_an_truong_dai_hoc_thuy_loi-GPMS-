// Gom file JSON bằng chứng trong NFR_Test_Report/Performance/evidence/round<N>/
// → ghi Performance_round<N>.tsv → chuyển sang .xlsx bằng ReportXlsx.java.
// Cột A–H: Test Case ID | Scenario | Tool | Target | Actual | Status | Defect IDs | Notes
// Chạy: $env:NFR_ROUND = "1"; node scripts/nfr-perf-report.mjs
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_ROOT = path.resolve(__dirname, '..');

const round = Number.parseInt(process.env.NFR_ROUND ?? '1', 10) || 1;
const tester = (process.env.NFR_TESTER ?? '').trim();
const outDir = process.env.NFR_OUT_DIR?.trim()
  ? path.resolve(process.env.NFR_OUT_DIR.trim())
  : path.resolve(E2E_ROOT, '../../../BE/tlu_gpms_system/doc/test_report/NFR_Test_Report');
const evidenceDir = path.join(outDir, 'Performance', 'evidence', `round${round}`);
const reportXlsx = path.resolve(
  E2E_ROOT,
  '../../../BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/testreport/ReportXlsx.java',
);

// Danh sách case đã chốt với user: thiếu file JSON của round → Not Run
const DECLARED = [
  { id: 'TC-PERF-001', scenario: 'Student "Báo cáo" page (/student/reports) loads within the target time for a single user (no concurrent load)', tool: 'Playwright (Chromium); stop point chosen with Chrome DevTools MCP', target: '< 2 s (median of 5 loads)' },
  { id: 'TC-PERF-002', scenario: 'Supervisor "Report check" page (/lecturer/report-check) loads within the target time for a single user (no concurrent load)', tool: 'Playwright (Chromium); stop point chosen with Chrome DevTools MCP', target: '< 2 s (median of 5 loads)' },
  { id: 'TC-PERF-003', scenario: 'Head of major "Student management" page (/department/student-management) loads within the target time for a single user (no concurrent load)', tool: 'Playwright (Chromium); stop point chosen with Chrome DevTools MCP', target: '< 2 s (median of 5 loads)' },
  { id: 'TC-PERF-004', scenario: 'One student uploads a 5MB PDF final report through the UI within the target time (single user, no concurrent load)', tool: 'Playwright', target: '< 10 s per file' },
  { id: 'TC-PERF-005', scenario: 'Student read APIs (/student/my-info, /notification, /report/my-report) under 50 → 100 → 200 concurrent users', tool: 'k6', target: '50 → 100 → 200 VU, p95 < 2 s, error rate < 1% per stage' },
  { id: 'TC-PERF-006', scenario: 'Admin student account list API GET /student/account under 50 → 100 → 200 concurrent users', tool: 'k6', target: '50 → 100 → 200 VU, p95 < 2 s, error rate < 1% per stage' },
  { id: 'TC-PERF-007', scenario: 'Concurrent 5MB final report uploads POST /report/submit, 1 → 5 → 10 VU, one student account per VU', tool: 'k6', target: '1 → 5 → 10 VU, p95 < 10 s, error rate < 1% per stage' },
];

const HEADER = ['Test Case ID', 'Scenario', 'Tool', 'Target', 'Actual', 'Status', 'Defect IDs', 'Notes'];

function cell(v) {
  return String(v ?? '').replace(/\\/g, '\\\\').replace(/\r?\n/g, '\\n').replace(/\t/g, '\\t');
}

function today() {
  const d = new Date();
  const p = (v) => String(v).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

const records = new Map();
const warnings = new Map();
if (fs.existsSync(evidenceDir)) {
  for (const name of fs.readdirSync(evidenceDir)) {
    // Bỏ file summary đầy đủ của k6, chỉ đọc file kết quả <TC-PERF-###>.json
    if (!/^TC-PERF-\d{3}\.json$/.test(name)) continue;
    const file = path.join(evidenceDir, name);
    try {
      const rec = JSON.parse(fs.readFileSync(file, 'utf8'));
      rec.__file = file;
      records.set(rec.id ?? name.replace(/\.json$/, ''), rec);
    } catch {
      warnings.set(name.replace(/\.json$/, ''), `[WARNING] Corrupted JSON file: ${file}`);
    }
  }
}

const baseNote = `Round ${round} - ${today()}${tester ? ` - ${tester}` : ''}`;
const ids = new Set([...DECLARED.map((d) => d.id), ...records.keys(), ...warnings.keys()]);
const rows = [...ids].sort().map((id) => {
  const decl = DECLARED.find((d) => d.id === id);
  const rec = records.get(id);
  const notes = [
    warnings.get(id) ?? '',
    !decl ? '[WARNING] Case is not in the agreed case list' : '',
    rec ? rec.notes : 'Not Run: no evidence file for this round',
    rec ? `${baseNote}; ${path.relative(path.join(outDir, 'Performance'), rec.__file).replace(/\\/g, '/')}` : baseNote,
  ].filter(Boolean).join('\n');
  return [
    id,
    rec?.scenario ?? decl?.scenario ?? '',
    rec?.tool ?? decl?.tool ?? '',
    rec?.target ?? decl?.target ?? '',
    rec?.actual ?? '',
    rec?.status ?? 'Not Run',
    '',
    notes,
  ];
});

const tsvPath = path.join(outDir, 'Performance', `Performance_round${round}.tsv`);
fs.mkdirSync(path.dirname(tsvPath), { recursive: true });
const lines = ['#sheet: Performance', [HEADER, ...rows].map((r) => r.map(cell).join('\t'))].flat();
fs.writeFileSync(tsvPath, lines.join('\n') + '\n', 'utf8');

const xlsxPath = tsvPath.replace(/\.tsv$/, '.xlsx');
const res = spawnSync('java', [reportXlsx, tsvPath, xlsxPath], { encoding: 'utf8' });
if (res.status !== 0) {
  console.warn(`[nfr-perf-report] Không chuyển được sang xlsx (cần Java 17). TSV: ${tsvPath}\n${res.stderr ?? ''}`);
} else {
  console.log(`[nfr-perf-report] Đã ghi ${rows.length} case: ${xlsxPath}`);
}
