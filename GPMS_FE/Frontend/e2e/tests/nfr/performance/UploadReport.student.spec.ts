import fs from 'node:fs';
import { test, expect } from '@playwright/test';
import { MACHINE_NOTE, recordPerf } from '../../../support/nfr-case';
import { signInContext } from '../../../support/nfr-session';
import { canOpenSubmitModal, openReportsPage, submitReportViaUi } from '../../../support/nfr-report-ui';
import { ensurePdfFixture, FIXTURE_NAME, FIXTURE_SIZE } from '../../../scripts/make-nfr-fixtures.mjs';

// 5.4 Performance — 1 sinh viên nộp báo cáo Final 5MB qua giao diện.
// Tạo 1 file thật trên Cloudinary + bản ghi thesis_final_report/history → user dọn tay sau khi chạy.

test('TC-PERF-004 One student uploads a 5MB final report through the UI within 10 s', async ({ context, page, request }) => {
  test.setTimeout(120_000);
  await signInContext(context, request, 'E2E_EMAIL_STUDENT');
  await openReportsPage(page);
  test.skip(!(await canOpenSubmitModal(page)), 'Nút nộp báo cáo đang khóa (ngoài hạn nộp hoặc chưa đủ điều kiện)');

  const buffer = fs.readFileSync(ensurePdfFixture());
  const start = Date.now();
  const res = await submitReportViaUi(page, { name: FIXTURE_NAME, mimeType: 'application/pdf', buffer });
  const body = await res.json().catch(() => ({}));
  const toast = page.getByText('Nộp báo cáo Final thành công!');
  const toastShown = await toast.waitFor({ state: 'visible', timeout: 30_000 }).then(() => true, () => false);
  const elapsed = Date.now() - start;
  const ok = res.status() === 200 && body.code === 1000 && toastShown;

  recordPerf({
    id: 'TC-PERF-004',
    scenario: 'One student uploads a 5MB PDF final report through the UI within the target time (single user, no concurrent load)',
    tool: 'Playwright (Chromium)',
    target: '< 10 s per file',
    actual: `${(elapsed / 1000).toFixed(2)} s (HTTP ${res.status()}, code ${body.code ?? '-'})`,
    status: ok && elapsed < 10_000 ? 'Pass' : 'Fail',
    notes: [
      `5MB PDF; timed from clicking "Xác nhận nộp" to the toast "Nộp báo cáo Final thành công!"`,
      toastShown ? '' : 'No success toast within 30 s',
      'Upload via BE to Cloudinary (free plan), network-dependent',
      MACHINE_NOTE,
    ].filter(Boolean).join('\n'),
    samplesMs: [elapsed],
  });

  expect(res.status()).toBe(200);
  expect(body.code).toBe(1000);
  expect(toastShown).toBe(true);
  expect(elapsed).toBeLessThan(10_000);
});
