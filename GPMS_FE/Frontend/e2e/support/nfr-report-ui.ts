import { expect, type Page, type Response } from '@playwright/test';
import { isApiCall, STUDENT_URL } from './nfr-session';

/**
 * Thao tác nộp báo cáo Final trên giao diện Sinh viên (/student/reports):
 * nút #btnOpenSubmitReportModal → modal #submitReportModal → chọn file → "Xác nhận nộp".
 */

export async function openReportsPage(page: Page): Promise<Response> {
  const myReport = page.waitForResponse((r) => isApiCall(r.url(), '/report/my-report'));
  await page.goto(`${STUDENT_URL}/student/reports`);
  return myReport;
}

/** Nút nộp có bấm được không (hết hạn / chưa đủ điều kiện thì FE khóa nút). */
export async function canOpenSubmitModal(page: Page): Promise<boolean> {
  const btn = page.locator('#btnOpenSubmitReportModal');
  if (!(await btn.isVisible().catch(() => false))) return false;
  return btn.isEnabled();
}

export interface UiFile {
  name: string;
  mimeType: string;
  buffer: Buffer;
}

/** Mở modal, chọn file, bấm "Xác nhận nộp"; trả response của POST /report/submit. */
export async function submitReportViaUi(page: Page, file: UiFile): Promise<Response> {
  await page.locator('#btnOpenSubmitReportModal').click();
  const modal = page.locator('#submitReportModal');
  await expect(modal).toBeVisible();
  await modal.locator('input[type="file"]').setInputFiles(file);

  const submit = page.waitForResponse(
    (r) => isApiCall(r.url(), '/report/submit') && r.request().method() === 'POST',
    { timeout: 60_000 },
  );
  await modal.getByRole('button', { name: 'Xác nhận nộp' }).click();
  return submit;
}
