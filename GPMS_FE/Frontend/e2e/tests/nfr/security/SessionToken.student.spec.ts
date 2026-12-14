import { test, expect } from '@playwright/test';
import { defineSecCase } from '../../../support/nfr-case';
import { apiUrl, isApiCall, signInContext, STUDENT_URL, freshToken } from '../../../support/nfr-session';

// 5.4 Security — cookie phiên và nơi lưu JWT (app Sinh viên, cổng 5174).
// /login-postman chỉ dùng để lấy token test, không phải đối tượng kiểm thử.
// Cookie access_token do server đặt qua POST /refresh-token (cùng hàm tạo cookie với /login).

const JWT_PATTERN = /eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/;

function findAccessTokenSetCookie(headers: Array<{ name: string; value: string }>): string | undefined {
  return headers
    .filter((h) => h.name.toLowerCase() === 'set-cookie')
    .flatMap((h) => h.value.split('\n'))
    .find((v) => v.trim().startsWith('access_token='));
}

const SEC_160 = defineSecCase({
  id: 'TC-SEC-160',
  scenario: 'Session cookie access_token is HttpOnly and cannot be read by JavaScript',
  roleSession: 'Student (logged in)',
  given: 'Student has a valid session; the server sets the access_token cookie via POST /refresh-token',
  when: 'The Student app (/student/reports) runs document.cookie in the browser',
  then: 'Set-Cookie of access_token has the HttpOnly flag; document.cookie does not contain access_token; the cookie stored by the browser is httpOnly',
  priority: 'High',
});

test(SEC_160.title, { annotation: SEC_160.annotation }, async ({ browser, request }) => {
  const token = await freshToken(request, 'E2E_EMAIL_STUDENT');
  const context = await browser.newContext();
  try {
    const res = await context.request.post(apiUrl('/refresh-token'), { data: { token } });
    expect(res.status()).toBe(200);
    expect((await res.json()).code).toBe(1000);

    const setCookie = findAccessTokenSetCookie(res.headersArray());
    expect(setCookie, 'Server phải trả Set-Cookie access_token').toBeDefined();
    expect(setCookie).toMatch(/;\s*HttpOnly/i);

    const page = await context.newPage();
    const myReport = page.waitForResponse((r) => isApiCall(r.url(), '/report/my-report'));
    await page.goto(`${STUDENT_URL}/student/reports`);
    await myReport;

    const documentCookie = await page.evaluate(() => document.cookie);
    expect(documentCookie).not.toContain('access_token');

    const stored = (await context.cookies(apiUrl('/'))).find((c) => c.name === 'access_token');
    expect(stored?.httpOnly).toBe(true);
  } finally {
    await context.close();
  }
});

const SEC_161 = defineSecCase({
  id: 'TC-SEC-161',
  scenario: 'Session cookie access_token is sent with SameSite=Lax and Path=/',
  roleSession: 'Student (logged in)',
  given: 'Student has a valid session',
  when: 'The server issues a new access_token cookie (POST /refresh-token)',
  then: 'Set-Cookie of access_token contains SameSite=Lax and Path=/; the cookie stored by the browser has sameSite "Lax"',
  priority: 'Medium',
});

test(SEC_161.title, { annotation: SEC_161.annotation }, async ({ browser, request }) => {
  const token = await freshToken(request, 'E2E_EMAIL_STUDENT');
  const context = await browser.newContext();
  try {
    const res = await context.request.post(apiUrl('/refresh-token'), { data: { token } });
    expect(res.status()).toBe(200);

    const setCookie = findAccessTokenSetCookie(res.headersArray());
    expect(setCookie, 'Server phải trả Set-Cookie access_token').toBeDefined();
    expect(setCookie).toMatch(/;\s*SameSite=Lax/i);
    expect(setCookie).toMatch(/;\s*Path=\/(;|$)/i);

    const stored = (await context.cookies(apiUrl('/'))).find((c) => c.name === 'access_token');
    expect(stored?.sameSite).toBe('Lax');
    expect(stored?.path).toBe('/');
  } finally {
    await context.close();
  }
});

const SEC_162 = defineSecCase({
  id: 'TC-SEC-162',
  scenario: 'JWT is not stored in localStorage or sessionStorage of the Student app',
  roleSession: 'Student (logged in)',
  given: 'Student is logged in and opens the "Báo cáo" page (/student/reports)',
  when: 'Read every key/value of localStorage and sessionStorage after the page has loaded its data',
  then: 'No value contains a JWT (eyJ...header.payload.signature)',
  priority: 'High',
});

test(SEC_162.title, { annotation: SEC_162.annotation }, async ({ context, page, request }) => {
  await signInContext(context, request, 'E2E_EMAIL_STUDENT');
  const myReport = page.waitForResponse((r) => isApiCall(r.url(), '/report/my-report'));
  await page.goto(`${STUDENT_URL}/student/reports`);
  expect((await myReport).status()).toBe(200);

  const storage = await page.evaluate(() => {
    const dump = (s: Storage) => Array.from({ length: s.length }, (_, i) => {
      const key = s.key(i) ?? '';
      return { key, value: s.getItem(key) ?? '' };
    });
    return { local: dump(window.localStorage), session: dump(window.sessionStorage) };
  });

  // Chỉ báo tên key chứa JWT, không in giá trị token
  const leaked = [...storage.local, ...storage.session]
    .filter((e) => JWT_PATTERN.test(e.value))
    .map((e) => e.key);
  expect(leaked, 'Các key chứa JWT').toEqual([]);
});
