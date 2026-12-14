import { test, expect } from '@playwright/test';
import { defineSecCase } from '../../../support/nfr-case';
import { signInContext } from '../../../support/nfr-session';
import { canOpenSubmitModal, openReportsPage, submitReportViaUi } from '../../../support/nfr-report-ui';

// 5.4 Security — file báo cáo Final (app Sinh viên, cổng 5174).
// Phạm vi đã chốt: link Cloudinary public được chấp nhận nếu khó đoán; không test chặn link public.
// TC-SEC-164 nếu Fail thì file giả đã lên Cloudinary và có bản ghi báo cáo → user dọn tay.

const UUID_V4 = /[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}/i;

const SEC_163 = defineSecCase({
  id: 'TC-SEC-163',
  scenario: 'Final report file URL on Cloudinary cannot be guessed from student information',
  roleSession: 'Student (logged in, has submitted a final report)',
  given: 'Student has at least one submitted final report in the current semester',
  when: 'Student opens the "Báo cáo" page (/student/reports); the page loads GET /report/my-report',
  then: 'finalReportFile is an HTTPS Cloudinary URL whose file name starts with a random UUID v4 (122 random bits), not only class/student code/name',
  priority: 'Medium',
});

test(SEC_163.title, { annotation: SEC_163.annotation }, async ({ context, page, request }) => {
  await signInContext(context, request, 'E2E_EMAIL_STUDENT');
  const res = await openReportsPage(page);
  expect(res.status()).toBe(200);
  const body = await res.json();
  expect(body.code).toBe(1000);

  const fileUrl: string | undefined = body.data?.finalReportFile;
  test.skip(!fileUrl, 'Sinh viên E2E_EMAIL_STUDENT chưa nộp báo cáo Final trong học kỳ hiện tại');

  const url = new URL(fileUrl as string);
  expect(url.protocol).toBe('https:');
  expect(url.hostname).toMatch(/(^|\.)cloudinary\.com$/);
  const fileName = decodeURIComponent(url.pathname.split('/').pop() ?? '');
  expect(fileName, 'Tên file trên Cloudinary phải bắt đầu bằng UUID ngẫu nhiên').toMatch(
    new RegExp(`^${UUID_V4.source}`, 'i'),
  );
});

const SEC_164 = defineSecCase({
  id: 'TC-SEC-164',
  scenario: 'Executable file renamed to .pdf is rejected when submitting the final report',
  roleSession: 'Student (logged in, within the final report deadline)',
  given: 'Student can open the submit dialog; prepared file E2E_NFR_Fake.pdf has Windows executable content (starts with "MZ"), harmless padding only',
  when: 'Student chooses E2E_NFR_Fake.pdf in the submit dialog and clicks "Xác nhận nộp" (POST /report/submit)',
  then: 'HTTP 400, code 4000; the dialog shows an error message; the file is not stored (no success toast)',
  priority: 'High',
});

test(SEC_164.title, { annotation: SEC_164.annotation }, async ({ context, page, request }) => {
  test.setTimeout(90_000);
  await signInContext(context, request, 'E2E_EMAIL_STUDENT');
  await openReportsPage(page);
  test.skip(!(await canOpenSubmitModal(page)), 'Nút nộp báo cáo đang khóa (ngoài hạn nộp hoặc chưa đủ điều kiện)');

  // Nội dung giống header PE (MZ...) nhưng không chạy được: chỉ có byte đệm
  const fake = Buffer.concat([Buffer.from('MZ\x90\x00\x03\x00\x00\x00', 'latin1'), Buffer.alloc(4096, 0x00)]);
  const res = await submitReportViaUi(page, { name: 'E2E_NFR_Fake.pdf', mimeType: 'application/pdf', buffer: fake });

  const body = await res.json().catch(() => ({}));
  expect(res.status()).toBe(400);
  expect(body.code).toBe(4000);
  await expect(page.locator('#submitReportModal [role="alert"]')).toBeVisible();
  await expect(page.getByText('Nộp báo cáo Final thành công!')).toHaveCount(0);
});
