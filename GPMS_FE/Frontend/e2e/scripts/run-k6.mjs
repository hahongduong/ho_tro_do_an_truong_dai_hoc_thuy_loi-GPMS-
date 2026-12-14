// Chạy 1 script k6 của báo cáo 5.4 với biến môi trường lấy từ .env.e2e (giống playwright.config.ts).
// - Nạp .env.e2e vào môi trường của tiến trình k6, KHÔNG in giá trị ra màn hình.
// - Tạo sẵn thư mục NFR_Test_Report/Performance/evidence/round<N>/ cho handleSummary.
// - k6/report-upload.js: tự tạo file PDF 5MB nếu chưa có.
// Dùng:  node scripts/run-k6.mjs k6/student-read.js [--smoke] [tham số k6 khác...]
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import dotenv from 'dotenv';
import { ensurePdfFixture } from './make-nfr-fixtures.mjs';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_ROOT = path.resolve(__dirname, '..');

const args = process.argv.slice(2);
const script = args.find((a) => a.endsWith('.js'));
if (!script) {
  console.error('Cách dùng: node scripts/run-k6.mjs k6/<script>.js [--smoke] [tham số k6...]');
  process.exit(2);
}
const smoke = args.includes('--smoke');
const k6Args = args.filter((a) => a !== script && a !== '--smoke');

dotenv.config({ path: path.join(E2E_ROOT, '.env.e2e'), quiet: true });

const round = Number.parseInt(process.env.NFR_ROUND ?? '1', 10) || 1;
const outDir = process.env.NFR_OUT_DIR?.trim()
  ? path.resolve(process.env.NFR_OUT_DIR.trim())
  : path.resolve(E2E_ROOT, '../../../BE/tlu_gpms_system/doc/test_report/NFR_Test_Report');

if (!smoke) fs.mkdirSync(path.join(outDir, 'Performance', 'evidence', `round${round}`), { recursive: true });
if (path.basename(script) === 'report-upload.js') ensurePdfFixture();

const env = {
  ...process.env,
  NFR_ROUND: String(round),
  // k6 nhận đường dẫn dạng "/" trên Windows
  NFR_OUT_DIR: outDir.replace(/\\/g, '/'),
  ...(smoke ? { NFR_SMOKE: '1' } : {}),
};

const res = spawnSync('k6', ['run', ...k6Args, path.resolve(E2E_ROOT, script)], {
  cwd: E2E_ROOT,
  env,
  stdio: 'inherit',
  shell: process.platform === 'win32',
});
process.exit(res.status ?? 1);
