// Sinh file PDF hợp lệ có kích thước xác định cho case upload 5.4 (TC-PERF-004, TC-PERF-007).
// PDF 1 trang trống + 1 object stream đệm (không tham chiếu) để đạt kích thước, xref đúng offset.
// Tên file theo quy ước <Lớp>_<MãSV>_<HọTên>.pdf (đúng 3 phần) để qua kiểm tra tên file FE + BE.
// Chạy: node scripts/make-nfr-fixtures.mjs   → k6/fixtures/E2E_NFR_Report5MB.pdf
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

export const FIXTURE_NAME = 'E2E_NFR_Report5MB.pdf';
export const FIXTURE_SIZE = 5 * 1024 * 1024;
export const FIXTURE_PATH = path.resolve(__dirname, '..', 'k6', 'fixtures', FIXTURE_NAME);

/** Tạo buffer PDF có tổng kích thước đúng `totalBytes`. */
export function buildPdf(totalBytes = FIXTURE_SIZE) {
  const head = Buffer.from('%PDF-1.4\n%\xE2\xE3\xCF\xD3\n', 'latin1');
  const objs = [
    '1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n',
    '2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n',
    '3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>\nendobj\n',
  ].map((s) => Buffer.from(s, 'latin1'));

  const buildTail = (offsets) => {
    const xrefStart = offsets.end;
    const rows = offsets.list.map((o) => `${String(o).padStart(10, '0')} 00000 n \n`).join('');
    return Buffer.from(
      `xref\n0 ${offsets.list.length + 1}\n0000000000 65535 f \n${rows}`
        + `trailer\n<< /Size ${offsets.list.length + 1} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF\n`,
      'latin1',
    );
  };

  // Tính phần đệm: tổng = head + objs + obj4(header + data + footer) + tail
  const obj4Head = (len) => Buffer.from(`4 0 obj\n<< /Length ${len} >>\nstream\n`, 'latin1');
  const obj4Foot = Buffer.from('\nendstream\nendobj\n', 'latin1');
  const fixed = head.length + objs.reduce((n, b) => n + b.length, 0) + obj4Foot.length;

  let dataLen = totalBytes - fixed - obj4Head(0).length - 200;
  for (let i = 0; i < 5; i++) {
    const offsets = [];
    let pos = head.length;
    for (const b of objs) { offsets.push(pos); pos += b.length; }
    offsets.push(pos);
    const h4 = obj4Head(dataLen);
    const end = pos + h4.length + dataLen + obj4Foot.length;
    const tail = buildTail({ list: offsets, end });
    const diff = totalBytes - (end + tail.length);
    if (diff === 0) {
      return Buffer.concat([head, ...objs, h4, crypto.randomBytes(dataLen), obj4Foot, tail]);
    }
    dataLen += diff;
  }
  throw new Error('Không tính được kích thước PDF đúng yêu cầu');
}

/** Ghi file fixture nếu chưa có hoặc sai kích thước; trả đường dẫn. */
export function ensurePdfFixture() {
  if (fs.existsSync(FIXTURE_PATH) && fs.statSync(FIXTURE_PATH).size === FIXTURE_SIZE) {
    return FIXTURE_PATH;
  }
  fs.mkdirSync(path.dirname(FIXTURE_PATH), { recursive: true });
  fs.writeFileSync(FIXTURE_PATH, buildPdf(FIXTURE_SIZE));
  return FIXTURE_PATH;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const file = ensurePdfFixture();
  console.log(`[make-nfr-fixtures] ${file} (${fs.statSync(file).size} bytes)`);
}
