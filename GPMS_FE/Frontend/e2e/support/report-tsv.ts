import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/** Ghi file TSV theo định dạng ReportXlsx đọc được rồi chuyển sang .xlsx. */

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_ROOT = path.resolve(__dirname, '..');

export const REPORT_XLSX_JAVA = path.resolve(
  E2E_ROOT,
  '../../../BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/testreport/ReportXlsx.java',
);

/** Thoát ký tự theo quy ước ReportXlsx: \ → \\, xuống dòng → \n, tab → \t. */
export function tsvCell(value: unknown): string {
  return String(value ?? '')
    .replace(/\\/g, '\\\\')
    .replace(/\r?\n/g, '\\n')
    .replace(/\t/g, '\\t');
}

export function writeTsvAndXlsx(tsvPath: string, sheetName: string, rows: string[][]): string {
  fs.mkdirSync(path.dirname(tsvPath), { recursive: true });
  const lines = [`#sheet: ${sheetName}`, ...rows.map((r) => r.map(tsvCell).join('\t'))];
  fs.writeFileSync(tsvPath, lines.join('\n') + '\n', 'utf8');

  const xlsxPath = tsvPath.replace(/\.tsv$/i, '.xlsx');
  const result = spawnSync('java', [REPORT_XLSX_JAVA, tsvPath, xlsxPath], { encoding: 'utf8' });
  if (result.status !== 0) {
    console.warn(
      `[nfr-report] Không chuyển được sang xlsx (cần Java 17 trong PATH). TSV vẫn ở: ${tsvPath}\n${result.stderr ?? ''}`,
    );
  }
  return xlsxPath;
}
