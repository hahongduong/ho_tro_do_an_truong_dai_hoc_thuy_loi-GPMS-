import { test, expect } from '@playwright/test';
import { defineSecCase } from '../../../support/nfr-case';
import {
  apiUrl, bearer, freshToken, isApiCall, LECTURER_URL, signInContext, watchDialogs,
} from '../../../support/nfr-session';

// 5.4 Security — Stored XSS qua yêu cầu đổi tên đề tài: Sinh viên ghi, GVHD xem (app Giảng viên, cổng 5173).
// Payload vô hại. Chạy xong còn 1 yêu cầu đổi tên chứa payload → user từ chối/xóa thủ công.

const MARKER = 'E2E-XSS-166';
const PAYLOAD = `${MARKER} <img src=x onerror="window.__xss=166"><svg onload="window.__xss=166"></svg>`;

const SEC_166 = defineSecCase({
  id: 'TC-SEC-166',
  scenario: 'Stored XSS in a topic title change request is rendered as plain text for the supervisor',
  roleSession: 'Student (writes the request) → Supervisor (views the request list)',
  given: 'Student (E2E_EMAIL_STUDENT_OUTLINE, topic at STAGE_2_TOPIC_CONFIRMED) has a topic supervised by E2E_EMAIL_SUPERVISOR and may request a title change',
  when: 'Student sends POST /topic/change-title with newName containing <img onerror> and <svg onload>; the supervisor opens "Đề xuất đề tài" (/lecturer/topic-proposals)',
  then: 'The new title is displayed as literal text; no script runs (no dialog, window.__xss is undefined); no <img src="x"> element is injected into the page',
  priority: 'High',
});

test(SEC_166.title, { annotation: SEC_166.annotation }, async ({ context, page, request }) => {
  const studentToken = await freshToken(request, 'E2E_EMAIL_STUDENT_OUTLINE');
  const changeRes = await request.post(apiUrl('/topic/change-title'), {
    headers: bearer(studentToken),
    data: { newName: PAYLOAD },
  });
  const changeBody = await changeRes.json().catch(() => ({}));
  test.skip(
    changeBody.code !== 1000,
    `Sinh viên không gửi được yêu cầu đổi tên (HTTP ${changeRes.status()}, code ${changeBody.code}): ngoài hạn hoặc đang có yêu cầu chờ duyệt`,
  );

  const dialogs = watchDialogs(page);
  await signInContext(context, request, 'E2E_EMAIL_SUPERVISOR');
  const listRes = page.waitForResponse((r) => isApiCall(r.url(), '/topic/title-request'));
  await page.goto(`${LECTURER_URL}/lecturer/topic-proposals`);
  const list = await listRes;
  expect(list.status()).toBe(200);
  const listBody = JSON.stringify(await list.json());
  test.skip(!listBody.includes(MARKER), 'Yêu cầu đổi tên không nằm trong danh sách của E2E_EMAIL_SUPERVISOR (SV không do GV này hướng dẫn)');

  await expect(page.getByText(MARKER).first()).toBeVisible();
  expect(dialogs.fired).toEqual([]);
  expect(await page.evaluate(() => (window as unknown as { __xss?: unknown }).__xss)).toBeUndefined();
  await expect(page.locator('img[src="x"]')).toHaveCount(0);
});
