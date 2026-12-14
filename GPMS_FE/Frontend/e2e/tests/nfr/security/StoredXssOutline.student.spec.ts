import { test, expect } from '@playwright/test';
import { defineSecCase } from '../../../support/nfr-case';
import {
  apiUrl, bearer, freshToken, isApiCall, readRoleEmail, signInContext, STUDENT_URL, watchDialogs,
} from '../../../support/nfr-session';

// 5.4 Security — Stored XSS qua nhận xét đề cương: GV nhận xét ghi, Sinh viên xem.
// Payload vô hại (chỉ gán window.__xss). Chạy xong: đề cương của SV ở trạng thái REQUEST_CHANGES
// với nhận xét chứa payload → chạy PHẦN 2 của DB_UPDATE/E2E_NFR_seed.sql để đặt lại PENDING.

const MARKER = 'E2E-XSS-165';
// Sinh viên có đề cương chờ nhận xét (đề tài STAGE_1/STAGE_2). Mặc định dùng SV đề cương riêng do
// DB_UPDATE/E2E_NFR_seed.sql tạo, để SV chính (E2E_EMAIL_STUDENT) vẫn ở STAGE_3 cho các case nộp báo cáo.
const STUDENT_ENV = readRoleEmail('E2E_EMAIL_STUDENT_OUTLINE') ? 'E2E_EMAIL_STUDENT_OUTLINE' : 'E2E_EMAIL_STUDENT';
const PAYLOAD = `${MARKER} <img src=x onerror="window.__xss=165"><script>window.__xss=165</script>`;

const SEC_165 = defineSecCase({
  id: 'TC-SEC-165',
  scenario: 'Stored XSS in the outline review comment is rendered as plain text for the student',
  roleSession: 'Commenting lecturer (writes the comment) → Student (views the outline)',
  given: 'Student (E2E_EMAIL_STUDENT_OUTLINE, topic at STAGE_2) has a PENDING outline assigned to the commenting lecturer (E2E_EMAIL_COMMENTING_LECTURER)',
  when: 'The commenting lecturer reviews the outline with decision REQUEST_CHANGES and feedback containing <img onerror> and <script>; the student opens "Đề cương" (/student/outline)',
  then: 'The feedback is displayed as literal text; no script runs (no dialog, window.__xss is undefined); no <img src="x"> element is injected into the page',
  priority: 'High',
});

test(SEC_165.title, { annotation: SEC_165.annotation }, async ({ context, page, request }) => {
  test.skip(!readRoleEmail('E2E_EMAIL_COMMENTING_LECTURER'), 'Chưa cấu hình E2E_EMAIL_COMMENTING_LECTURER trong .env.e2e');

  // Chuẩn bị dữ liệu: lấy đề cương của SV rồi GV nhận xét ghi payload
  const studentToken = await freshToken(request, STUDENT_ENV);
  const outlineRes = await request.get(apiUrl('/outline/my-outline'), { headers: bearer(studentToken) });
  const outline = (await outlineRes.json().catch(() => ({}))).data;
  test.skip(!outline?.publicId, `Sinh viên ${STUDENT_ENV} chưa có đề cương trong học kỳ hiện tại`);

  const reviewerToken = await freshToken(request, 'E2E_EMAIL_COMMENTING_LECTURER');
  const reviewRes = await request.put(apiUrl(`/outline/${outline.publicId}/review`), {
    headers: bearer(reviewerToken),
    data: { decision: 'REQUEST_CHANGES', feedback: PAYLOAD },
  });
  const reviewBody = await reviewRes.json().catch(() => ({}));
  test.skip(
    reviewBody.code !== 1000,
    `Không ghi được nhận xét (HTTP ${reviewRes.status()}, code ${reviewBody.code}): đề cương chưa ở trạng thái chờ nhận xét hoặc không phân công cho GV này`,
  );

  // Sinh viên xem đề cương trên giao diện
  const dialogs = watchDialogs(page);
  await signInContext(context, request, STUDENT_ENV);
  const myOutline = page.waitForResponse((r) => isApiCall(r.url(), '/outline/my-outline'));
  await page.goto(`${STUDENT_URL}/student/outline`);
  expect((await myOutline).status()).toBe(200);

  await expect(page.getByText(MARKER).first()).toBeVisible();
  await expect(page.getByText('<img src=x', { exact: false }).first()).toBeVisible();
  expect(dialogs.fired).toEqual([]);
  expect(await page.evaluate(() => (window as unknown as { __xss?: unknown }).__xss)).toBeUndefined();
  await expect(page.locator('img[src="x"]')).toHaveCount(0);
});
