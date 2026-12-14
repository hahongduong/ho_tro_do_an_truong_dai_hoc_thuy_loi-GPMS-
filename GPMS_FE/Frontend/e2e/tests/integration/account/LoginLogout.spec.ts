import { test, expect } from '@playwright/test';
import {
  buildAccessTokenCookie,
  extractJwtId,
  getApiBaseUrl,
  loginPostman,
} from '../../../support/api';
import { dbSelect } from '../../../support/db';
import { defineItc, defineItcSec } from '../../../support/integration-test-case';

const LECTURER_URL = 'http://localhost:5173';
const STUDENT_URL = 'http://localhost:5174';

function getRoleEmail(envVar: string): string {
  const email = process.env[envVar]?.trim();
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC001 .. ITC010)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Login Session And Role Routing',
  description: 'Verify that an Admin user with an active session is authenticated via GET /my-info and redirected to the Admin dashboard',
  procedure: '1. Log in as an Admin.\n'
           + '2. Open the Lecturer portal root URL "/".',
  expected: '1. The API GET /my-info returns HTTP 200 with code = 1000 and message "Thông tin người dùng".\n'
          + '2. The response data contains the user name and role ADMIN.\n'
          + '3. The database confirms the account is active and assigned role ADMIN.\n'
          + '4. The browser redirects to "/admin" and the header displays the role title "Quản trị viên".',
  precondition: '1. An active account with role ADMIN exists in the system.\n'
              + '2. The browser holds a valid access_token cookie for the Admin account.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Login Session And Role Routing',
  description: 'Verify that a Head of Major user with an active session is authenticated via GET /my-info, redirected to the Department dashboard, and can switch to the Lecturer portal',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Open the Lecturer portal root URL "/".\n'
           + '3. Click "Chuyển sang Giảng viên" in the header, then click "Chuyển sang Trưởng bộ môn".',
  expected: '1. The API GET /my-info returns HTTP 200 with code = 1000 and message "Thông tin người dùng".\n'
          + '2. The response data contains the user name and role HEAD_OF_MAJOR.\n'
          + '3. The database confirms the account is active and assigned role HEAD_OF_MAJOR.\n'
          + '4. The browser redirects to "/department" showing role title "Trưởng bộ môn", then switches to "/lecturer" and back to "/department".',
  precondition: '1. An active account with role HEAD_OF_MAJOR (and SUPERVISOR) exists in the system.\n'
              + '2. The browser holds a valid access_token cookie for the Head of Major account.',
});

const ITC003 = defineItc({
  id: 'ITC003',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Login Session And Role Routing',
  description: 'Verify that a Supervisor/Lecturer user with an active session is authenticated via GET /my-info and redirected to the Lecturer dashboard',
  procedure: '1. Log in as a Supervisor / Lecturer.\n'
           + '2. Open the Lecturer portal root URL "/".',
  expected: '1. The API GET /my-info returns HTTP 200 with code = 1000 and message "Thông tin người dùng".\n'
          + '2. The response data contains the user name and role SUPERVISOR or LECTURER.\n'
          + '3. The database confirms the account is active and assigned role SUPERVISOR or LECTURER.\n'
          + '4. The browser redirects to "/lecturer" and the header displays the role title "Giảng viên hướng dẫn".',
  precondition: '1. An active account with role SUPERVISOR or LECTURER exists in the system.\n'
              + '2. The browser holds a valid access_token cookie for the Supervisor/Lecturer account.',
});

const ITC004 = defineItc({
  id: 'ITC004',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Login Session And Role Routing',
  description: 'Verify that a Student user with an active session is authenticated via GET /my-info and redirected to the Student dashboard',
  procedure: '1. Log in as a Student.\n'
           + '2. Open the Student portal root URL "/".',
  expected: '1. The API GET /my-info returns HTTP 200 with code = 1000 and message "Thông tin người dùng".\n'
          + '2. The response data contains the user name and role STUDENT.\n'
          + '3. The database confirms the account is active and assigned role STUDENT.\n'
          + '4. The browser redirects to "/student" and the header displays "Đăng ký GVHD".',
  precondition: '1. An active account with role STUDENT exists in the system.\n'
              + '2. The browser holds a valid access_token cookie for the Student account.',
});

const ITC005 = defineItc({
  id: 'ITC005',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Google OAuth Login Validation',
  description: 'Verify that submitting an invalid Google authorization code via the Lecturer OAuth callback returns an error from POST /login and displays it on the login page',
  procedure: '1. Open "/login" on the Lecturer portal without an active session.\n'
           + '2. Click "Đăng nhập với Google" to initiate the OAuth state.\n'
           + '3. Return to "/authenticate" with the generated state and an invalid authorization code "invalid-google-code".',
  expected: '1. The API POST /login returns HTTP 400 with code = 2009 and message "Đăng nhập Google thất bại, vui lòng thử lại".\n'
          + '2. The browser redirects back to "/login" without setting an access_token cookie.\n'
          + '3. The login page displays the error alert "Đăng nhập Google thất bại, vui lòng thử lại".',
  precondition: '1. The browser has no active login session.\n'
              + '2. The redirect URI "http://localhost:5173/authenticate" is allowed by the backend.',
});

const ITC006 = defineItc({
  id: 'ITC006',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Google OAuth Login Validation',
  description: 'Verify that submitting an invalid Google authorization code via the Student OAuth callback returns an error from POST /login and displays it on the login page',
  procedure: '1. Open "/login" on the Student portal without an active session.\n'
           + '2. Click "Đăng nhập với Google" to initiate the OAuth state.\n'
           + '3. Return to "/authenticate" with the generated state and an invalid authorization code "invalid-google-code".',
  expected: '1. The API POST /login returns HTTP 400 with code = 2009 and message "Đăng nhập Google thất bại, vui lòng thử lại".\n'
          + '2. The browser redirects back to "/login" without setting an access_token cookie.\n'
          + '3. The login page displays the error alert "Đăng nhập Google thất bại, vui lòng thử lại".',
  precondition: '1. The browser has no active login session on the Student portal.\n'
              + '2. The redirect URI "http://localhost:5174/authenticate" is allowed by the backend.',
});

const ITC007 = defineItc({
  id: 'ITC007',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Logout And Token Invalidation',
  description: 'Verify that an Admin can log out from the Admin dashboard, invalidating the token in the database and clearing session cookies',
  procedure: '1. Log in as an Admin.\n'
           + '2. On the "/admin" screen, open the profile dropdown in the header and click "Đăng xuất".',
  expected: '1. The API POST /log-out returns HTTP 200 with code = 1000 and message "Bạn đã đăng xuất tài khoản".\n'
          + '2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n'
          + '3. The database records the invalidated token identifier in the invalidated token table.\n'
          + '4. The browser redirects to "/login" displaying "Đăng nhập với Google", and navigating back to "/admin" returns to "/login".',
  precondition: '1. An active Admin account exists and has a valid access_token session cookie.',
});

const ITC008 = defineItc({
  id: 'ITC008',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Logout And Token Invalidation',
  description: 'Verify that a Head of Major can log out from the Department dashboard, invalidating the token in the database and clearing session cookies',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. On the "/department" screen, open the profile dropdown in the header and click "Đăng xuất".',
  expected: '1. The API POST /log-out returns HTTP 200 with code = 1000 and message "Bạn đã đăng xuất tài khoản".\n'
          + '2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n'
          + '3. The database records the invalidated token identifier in the invalidated token table.\n'
          + '4. The browser redirects to "/login" displaying "Đăng nhập với Google", and navigating back to "/department" returns to "/login".',
  precondition: '1. An active Head of Major account exists and has a valid access_token session cookie.',
});

const ITC009 = defineItc({
  id: 'ITC009',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Logout And Token Invalidation',
  description: 'Verify that a Supervisor can log out from the Lecturer dashboard, invalidating the token in the database and clearing session cookies',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. On the "/lecturer" screen, open the profile dropdown in the header and click "Đăng xuất".',
  expected: '1. The API POST /log-out returns HTTP 200 with code = 1000 and message "Bạn đã đăng xuất tài khoản".\n'
          + '2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n'
          + '3. The database records the invalidated token identifier in the invalidated token table.\n'
          + '4. The browser redirects to "/login" displaying "Đăng nhập với Google", and navigating back to "/lecturer" returns to "/login".',
  precondition: '1. An active Supervisor account exists and has a valid access_token session cookie.',
});

const ITC010 = defineItc({
  id: 'ITC010',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  fn: 'Logout And Token Invalidation',
  description: 'Verify that a Student can log out from the Student dashboard, invalidating the token in the database and clearing session cookies',
  procedure: '1. Log in as a Student.\n'
           + '2. On the "/student" screen, open the profile dropdown in the header and click "Đăng xuất".',
  expected: '1. The API POST /log-out returns HTTP 200 with code = 1000 and message "Bạn đã đăng xuất tài khoản".\n'
          + '2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n'
          + '3. The database records the invalidated token identifier in the invalidated token table.\n'
          + '4. The browser redirects to "/login" displaying "Đăng nhập với Google", and navigating back to "/student" returns to "/login".',
  precondition: '1. An active Student account exists and has a valid access_token session cookie.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-054 .. TC-SEC-063)
// =============================================================================

const TC_SEC_054 = defineItcSec({
  id: 'TC-SEC-054',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'An unauthenticated user opens "/admin" directly on the Lecturer portal',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/admin" directly on the Lecturer portal',
  then: 'GET /my-info returns HTTP 401 with code = 2000; the browser redirects to "/login" and displays no admin dashboard data',
});

const TC_SEC_055 = defineItcSec({
  id: 'TC-SEC-055',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'An unauthenticated user opens "/student" directly on the Student portal',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/student" directly on the Student portal',
  then: 'GET /my-info returns HTTP 401 with code = 2000; the browser redirects to "/login" and displays no student dashboard data',
});

const TC_SEC_056 = defineItcSec({
  id: 'TC-SEC-056',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A Student opens the Lecturer portal "/" and attempts to access an Admin-only API',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in with a Student account (without ADMIN, HEAD_OF_MAJOR, SUPERVISOR, or LECTURER roles)',
  when: 'Open "/" on the Lecturer portal and request GET /faculty',
  then: 'The UI blocks portal access with message "Tài khoản của bạn không có quyền truy cập cổng cán bộ."; GET /faculty returns HTTP 403 with code = 2001',
});

const TC_SEC_057 = defineItcSec({
  id: 'TC-SEC-057',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A Supervisor opens the Student portal "/" and attempts to access a Student-only API',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Supervisor account (without STUDENT role)',
  when: 'Open "/" on the Student portal and request GET /student/my-info',
  then: 'The UI blocks portal access with message "Tài khoản của bạn không có quyền truy cập cổng sinh viên."; GET /student/my-info returns HTTP 403 with code = 2001',
});

const TC_SEC_058 = defineItcSec({
  id: 'TC-SEC-058',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A Supervisor opens "/admin" directly and attempts to access an Admin-only API',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Supervisor account (without ADMIN role)',
  when: 'Open "/admin" directly on the Lecturer portal and request GET /faculty',
  then: 'The browser redirects away from "/admin" to "/lecturer" without displaying admin data; GET /faculty returns HTTP 403 with code = 2001',
});

const TC_SEC_059 = defineItcSec({
  id: 'TC-SEC-059',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A Supervisor opens "/department" directly and attempts to access a Department-only API',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Supervisor account (without HEAD_OF_MAJOR role or VIEW_STUDENT authority)',
  when: 'Open "/department" directly on the Lecturer portal and request GET /student',
  then: 'The browser redirects away from "/department" to "/lecturer" without displaying department data; GET /student returns HTTP 403 with code = 2001',
});

const TC_SEC_060 = defineItcSec({
  id: 'TC-SEC-060',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A Head of Major opens "/admin" directly and attempts to access an Admin-only API',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Head of Major account (without ADMIN role)',
  when: 'Open "/admin" directly on the Lecturer portal and request GET /faculty',
  then: 'The browser redirects away from "/admin" to "/department" without displaying admin data; GET /faculty returns HTTP 403 with code = 2001',
});

const TC_SEC_061 = defineItcSec({
  id: 'TC-SEC-061',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'An Admin opens "/lecturer" directly and attempts to access a Lecturer-only API',
  roleSession: 'Admin (ADMIN), logged in',
  technique: 'EP',
  given: 'Logged in with an Admin account (without SUPERVISOR or LECTURER role)',
  when: 'Open "/lecturer" directly on the Lecturer portal and request GET /teacher/my-info',
  then: 'The browser redirects away from "/lecturer" to "/admin" without displaying lecturer data; GET /teacher/my-info returns HTTP 403 with code = 2001',
});

const TC_SEC_062 = defineItcSec({
  id: 'TC-SEC-062',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A logged-out access_token cookie is reused to open "/admin" and call GET /my-info',
  roleSession: 'Admin (ADMIN), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The Admin logged out via POST /log-out so the access_token JWT ID is stored in invalidate_token, while the browser still sends the old cookie',
  when: 'Re-attach the logged-out access_token cookie, open "/admin", and call POST /refresh-token',
  then: 'GET /my-info and POST /refresh-token return HTTP 401 with code = 2000; the browser redirects to "/login" and displays no protected data',
});

const TC_SEC_063 = defineItcSec({
  id: 'TC-SEC-063',
  feature: 'account',
  module: 'LoginLogout',
  sheet: 'LoginLogout',
  scenario: 'A forged or tampered access_token cookie is sent to open "/admin"',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The browser holds a malformed or tampered access_token cookie not signed by the backend',
  when: 'Open "/admin" directly on the Lecturer portal',
  then: 'GET /my-info returns HTTP 401 with code = 2000; the browser redirects to "/login" and displays no protected data',
});

// =============================================================================
// TESTS
// =============================================================================

test.describe(ITC001.fn, () => {
  test.describe('Admin login routing', () => {
    test.use({ storageState: '.auth/admin.json', baseURL: LECTURER_URL });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto('/');
      const myInfoRes = await myInfoPromise;

      expect(myInfoRes.status()).toBe(200);
      const body = await myInfoRes.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Thông tin người dùng');
      expect(body.data.roles).toContain('ADMIN');

      await expect(page).toHaveURL(/\/admin$/);
      await expect(page.getByText('Quản trị viên').first()).toBeVisible();

      const email = getRoleEmail('E2E_EMAIL_ADMIN');
      const rows = await dbSelect<{ total: number }>(
        `SELECT COUNT(*) AS total
           FROM account a
           JOIN user_role ur ON ur.user_id = a.id
          WHERE a.email = ? AND a.status = 1 AND ur.role_name = ?`,
        [email, 'ADMIN'],
      );
      expect(rows[0].total).toBe(1);
    });
  });

  test.describe('Head of Major login routing and portal switch', () => {
    test.use({ storageState: '.auth/head_of_major.json', baseURL: LECTURER_URL });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto('/');
      const myInfoRes = await myInfoPromise;

      expect(myInfoRes.status()).toBe(200);
      const body = await myInfoRes.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Thông tin người dùng');
      expect(body.data.roles).toContain('HEAD_OF_MAJOR');

      await expect(page).toHaveURL(/\/department$/);
      await expect(page.getByText('Trưởng bộ môn').first()).toBeVisible();

      const email = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const rows = await dbSelect<{ total: number }>(
        `SELECT COUNT(*) AS total
           FROM account a
           JOIN user_role ur ON ur.user_id = a.id
          WHERE a.email = ? AND a.status = 1 AND ur.role_name = ?`,
        [email, 'HEAD_OF_MAJOR'],
      );
      expect(rows[0].total).toBe(1);

      await page.getByRole('button', { name: 'Chuyển sang Giảng viên' }).click();
      await expect(page).toHaveURL(/\/lecturer$/);

      await page.getByRole('button', { name: 'Chuyển sang Trưởng bộ môn' }).click();
      await expect(page).toHaveURL(/\/department$/);
    });
  });

  test.describe('Supervisor login routing', () => {
    test.use({ storageState: '.auth/supervisor.json', baseURL: LECTURER_URL });

    test(ITC003.title, { annotation: ITC003.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto('/');
      const myInfoRes = await myInfoPromise;

      expect(myInfoRes.status()).toBe(200);
      const body = await myInfoRes.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Thông tin người dùng');
      expect(
        body.data.roles.some((r: string) => r === 'SUPERVISOR' || r === 'LECTURER'),
      ).toBe(true);

      await expect(page).toHaveURL(/\/lecturer$/);
      await expect(page.getByText('Giảng viên hướng dẫn').first()).toBeVisible();

      const email = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const rows = await dbSelect<{ total: number }>(
        `SELECT COUNT(DISTINCT a.id) AS total
           FROM account a
           JOIN user_role ur ON ur.user_id = a.id
          WHERE a.email = ? AND a.status = 1 AND ur.role_name IN ('SUPERVISOR', 'LECTURER')`,
        [email],
      );
      expect(rows[0].total).toBe(1);
    });
  });

  test.describe('Student login routing', () => {
    test.use({ storageState: '.auth/student.json', baseURL: STUDENT_URL });

    test(ITC004.title, { annotation: ITC004.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto('/');
      const myInfoRes = await myInfoPromise;

      expect(myInfoRes.status()).toBe(200);
      const body = await myInfoRes.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Thông tin người dùng');
      expect(body.data.roles).toContain('STUDENT');

      await expect(page).toHaveURL(/\/student$/);
      await expect(page.getByText('Đăng ký GVHD').first()).toBeVisible();

      const email = getRoleEmail('E2E_EMAIL_STUDENT');
      const rows = await dbSelect<{ total: number }>(
        `SELECT COUNT(*) AS total
           FROM account a
           JOIN user_role ur ON ur.user_id = a.id
          WHERE a.email = ? AND a.status = 1 AND ur.role_name = ?`,
        [email, 'STUDENT'],
      );
      expect(rows[0].total).toBe(1);
    });
  });
});

test.describe(ITC005.fn, () => {
  test.use({ storageState: { cookies: [], origins: [] } });

  test(ITC005.title, { annotation: ITC005.annotation }, async ({ page }) => {
    let capturedState: string | null = null;
    await page.route('https://accounts.google.com/**', async (route) => {
      const url = new URL(route.request().url());
      capturedState = url.searchParams.get('state');
      await route.fulfill({ status: 200, contentType: 'text/html', body: '<html></html>' });
    });

    await page.goto(`${LECTURER_URL}/login`);
    await expect(page.getByRole('heading', { name: 'HỆ THỐNG QUẢN LÝ ĐỒ ÁN' })).toBeVisible();
    await page.getByRole('button', { name: /Đăng nhập với Google/ }).click();
    await expect.poll(() => capturedState).not.toBeNull();

    const loginPromise = page.waitForResponse(
      (r) => r.url().endsWith('/login') && r.request().method() === 'POST',
    );
    await page.goto(
      `${LECTURER_URL}/authenticate?code=invalid-google-code&state=${encodeURIComponent(capturedState!)}`,
    );
    const loginRes = await loginPromise;

    expect(loginRes.status()).toBe(400);
    const reqBody = loginRes.request().postDataJSON();
    expect(reqBody.code).toBe('invalid-google-code');
    expect(reqBody.redirectUri).toBe(`${LECTURER_URL}/authenticate`);

    const resBody = await loginRes.json();
    expect(resBody.code).toBe(2009);
    expect(resBody.message).toBe('Đăng nhập Google thất bại, vui lòng thử lại');

    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('alert')).toHaveText('Đăng nhập Google thất bại, vui lòng thử lại');
  });

  test(ITC006.title, { annotation: ITC006.annotation }, async ({ page }) => {
    let capturedState: string | null = null;
    await page.route('https://accounts.google.com/**', async (route) => {
      const url = new URL(route.request().url());
      capturedState = url.searchParams.get('state');
      await route.fulfill({ status: 200, contentType: 'text/html', body: '<html></html>' });
    });

    await page.goto(`${STUDENT_URL}/login`);
    await expect(page.getByRole('heading', { name: 'HỆ THỐNG QUẢN LÝ ĐỒ ÁN' })).toBeVisible();
    await page.getByRole('button', { name: /Đăng nhập với Google/ }).click();
    await expect.poll(() => capturedState).not.toBeNull();

    const loginPromise = page.waitForResponse(
      (r) => r.url().endsWith('/login') && r.request().method() === 'POST',
    );
    await page.goto(
      `${STUDENT_URL}/authenticate?code=invalid-google-code&state=${encodeURIComponent(capturedState!)}`,
    );
    const loginRes = await loginPromise;

    expect(loginRes.status()).toBe(400);
    const reqBody = loginRes.request().postDataJSON();
    expect(reqBody.code).toBe('invalid-google-code');
    expect(reqBody.redirectUri).toBe(`${STUDENT_URL}/authenticate`);

    const resBody = await loginRes.json();
    expect(resBody.code).toBe(2009);
    expect(resBody.message).toBe('Đăng nhập Google thất bại, vui lòng thử lại');

    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('alert')).toHaveText('Đăng nhập Google thất bại, vui lòng thử lại');
  });
});

test.describe(ITC007.fn, () => {
  test.use({ storageState: { cookies: [], origins: [] } });

  async function runLogoutCase(
    page: import('@playwright/test').Page,
    request: import('@playwright/test').APIRequestContext,
    options: {
      portalUrl: string;
      protectedPath: string;
      expectedPathRegex: RegExp;
      emailEnvVar: string;
    },
  ) {
    const email = getRoleEmail(options.emailEnvVar);
    const { token } = await loginPostman(request, email);
    const jti = extractJwtId(token);
    await page.context().addCookies([buildAccessTokenCookie(token)]);

    await page.goto(`${options.portalUrl}/`);
    await expect(page).toHaveURL(options.expectedPathRegex);

    const profileTrigger = page.locator('header button[aria-haspopup="true"]');
    await profileTrigger.click();

    const logoutPromise = page.waitForResponse(
      (r) => r.url().endsWith('/log-out') && r.request().method() === 'POST',
    );
    await page.getByRole('button', { name: 'Đăng xuất' }).click();
    const logoutRes = await logoutPromise;

    expect(logoutRes.status()).toBe(200);
    const logoutBody = await logoutRes.json();
    expect(logoutBody.code).toBe(1000);
    expect(logoutBody.message).toBe('Bạn đã đăng xuất tài khoản');

    const setCookies = (await logoutRes.headersArray())
      .filter((h) => h.name.toLowerCase() === 'set-cookie')
      .map((h) => h.value);
    expect(setCookies.some((c) => c.includes('access_token=') && c.includes('Max-Age=0'))).toBe(true);
    expect(setCookies.some((c) => c.includes('refresh_token=') && c.includes('Max-Age=0'))).toBe(true);

    const dbRows = await dbSelect<{ total: number }>(
      'SELECT COUNT(*) AS total FROM invalidate_token WHERE id = ?',
      [jti],
    );
    expect(dbRows[0].total).toBe(1);

    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('button', { name: /Đăng nhập với Google/ })).toBeVisible();

    const myInfoAfterLogout = page.waitForResponse(
      (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
    );
    await page.goto(`${options.portalUrl}${options.protectedPath}`);
    const afterRes = await myInfoAfterLogout;
    expect(afterRes.status()).toBe(401);
    expect((await afterRes.json()).code).toBe(2000);
    await expect(page).toHaveURL(/\/login$/);
  }

  test(ITC007.title, { annotation: ITC007.annotation }, async ({ page, request }) => {
    await runLogoutCase(page, request, {
      portalUrl: LECTURER_URL,
      protectedPath: '/admin',
      expectedPathRegex: /\/admin$/,
      emailEnvVar: 'E2E_EMAIL_ADMIN',
    });
  });

  test(ITC008.title, { annotation: ITC008.annotation }, async ({ page, request }) => {
    await runLogoutCase(page, request, {
      portalUrl: LECTURER_URL,
      protectedPath: '/department',
      expectedPathRegex: /\/department$/,
      emailEnvVar: 'E2E_EMAIL_HEAD_OF_MAJOR',
    });
  });

  test(ITC009.title, { annotation: ITC009.annotation }, async ({ page, request }) => {
    await runLogoutCase(page, request, {
      portalUrl: LECTURER_URL,
      protectedPath: '/lecturer',
      expectedPathRegex: /\/lecturer$/,
      emailEnvVar: 'E2E_EMAIL_SUPERVISOR',
    });
  });

  test(ITC010.title, { annotation: ITC010.annotation }, async ({ page, request }) => {
    await runLogoutCase(page, request, {
      portalUrl: STUDENT_URL,
      protectedPath: '/student',
      expectedPathRegex: /\/student$/,
      emailEnvVar: 'E2E_EMAIL_STUDENT',
    });
  });
});

test.describe('SecurityTest - Login and Logout', () => {
  test.describe('Unauthenticated access', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    test(TC_SEC_054.title, { annotation: TC_SEC_054.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/admin`);
      const res = await myInfoPromise;

      expect(res.status()).toBe(401);
      expect((await res.json()).code).toBe(2000);
      await expect(page).toHaveURL(/\/login$/);
      await expect(page.getByText('Quản trị viên')).toHaveCount(0);
    });

    test(TC_SEC_055.title, { annotation: TC_SEC_055.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/student`);
      const res = await myInfoPromise;

      expect(res.status()).toBe(401);
      expect((await res.json()).code).toBe(2000);
      await expect(page).toHaveURL(/\/login$/);
      await expect(page.getByText('Đăng ký GVHD')).toHaveCount(0);
    });
  });

  test.describe('Student cross-portal access', () => {
    test.use({ storageState: '.auth/student.json' });

    test(TC_SEC_056.title, { annotation: TC_SEC_056.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/`);
      const myInfoRes = await myInfoPromise;
      expect(myInfoRes.status()).toBe(200);

      await expect(
        page.getByText('Tài khoản của bạn không có quyền truy cập cổng cán bộ.'),
      ).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const facultyRes = await page.request.get(`${apiUrl}/faculty`);
      expect(facultyRes.status()).toBe(403);
      expect((await facultyRes.json()).code).toBe(2001);
    });
  });

  test.describe('Supervisor cross-portal and cross-role access', () => {
    test.use({ storageState: '.auth/supervisor.json' });

    test(TC_SEC_057.title, { annotation: TC_SEC_057.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/`);
      const myInfoRes = await myInfoPromise;
      expect(myInfoRes.status()).toBe(200);

      await expect(
        page.getByText('Tài khoản của bạn không có quyền truy cập cổng sinh viên.'),
      ).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const studentInfoRes = await page.request.get(`${apiUrl}/student/my-info`);
      expect(studentInfoRes.status()).toBe(403);
      expect((await studentInfoRes.json()).code).toBe(2001);
    });

    test(TC_SEC_058.title, { annotation: TC_SEC_058.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/admin`);
      await expect(page).toHaveURL(/\/lecturer$/);
      await expect(page.getByText('Quản trị viên')).toHaveCount(0);

      const apiUrl = getApiBaseUrl();
      const facultyRes = await page.request.get(`${apiUrl}/faculty`);
      expect(facultyRes.status()).toBe(403);
      expect((await facultyRes.json()).code).toBe(2001);
    });

    test(TC_SEC_059.title, { annotation: TC_SEC_059.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/department`);
      await expect(page).toHaveURL(/\/lecturer$/);
      await expect(page.getByText('Trưởng bộ môn')).toHaveCount(0);

      const apiUrl = getApiBaseUrl();
      const studentListRes = await page.request.get(`${apiUrl}/student`);
      expect(studentListRes.status()).toBe(403);
      expect((await studentListRes.json()).code).toBe(2001);
    });
  });

  test.describe('Head of Major cross-role access', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(TC_SEC_060.title, { annotation: TC_SEC_060.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/admin`);
      await expect(page).toHaveURL(/\/department$/);
      await expect(page.getByText('Quản trị viên')).toHaveCount(0);

      const apiUrl = getApiBaseUrl();
      const facultyRes = await page.request.get(`${apiUrl}/faculty`);
      expect(facultyRes.status()).toBe(403);
      expect((await facultyRes.json()).code).toBe(2001);
    });
  });

  test.describe('Admin cross-role access', () => {
    test.use({ storageState: '.auth/admin.json' });

    test(TC_SEC_061.title, { annotation: TC_SEC_061.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/lecturer`);
      await expect(page).toHaveURL(/\/admin$/);
      await expect(page.getByText('Bảng điều khiển Giảng viên')).toHaveCount(0);

      const apiUrl = getApiBaseUrl();
      const teacherMyInfoRes = await page.request.get(`${apiUrl}/teacher/my-info`);
      expect(teacherMyInfoRes.status()).toBe(403);
      expect((await teacherMyInfoRes.json()).code).toBe(2001);
    });
  });

  test.describe('Logged-out and tampered token rejection', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    test(TC_SEC_062.title, { annotation: TC_SEC_062.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const email = getRoleEmail('E2E_EMAIL_ADMIN');
      const { token } = await loginPostman(request, email);

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);

      await page.context().addCookies([buildAccessTokenCookie(token, apiUrl)]);
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/admin`);
      const myInfoRes = await myInfoPromise;
      expect(myInfoRes.status()).toBe(401);
      expect((await myInfoRes.json()).code).toBe(2000);
      await expect(page).toHaveURL(/\/login$/);

      const refreshRes = await request.post(`${apiUrl}/refresh-token`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(refreshRes.status()).toBe(401);
      expect((await refreshRes.json()).code).toBe(2000);
    });

    test(TC_SEC_063.title, { annotation: TC_SEC_063.annotation }, async ({ page }) => {
      await page.context().addCookies([
        buildAccessTokenCookie('invalid.tampered.jwt-signature'),
      ]);

      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/admin`);
      const myInfoRes = await myInfoPromise;

      expect(myInfoRes.status()).toBe(401);
      expect((await myInfoRes.json()).code).toBe(2000);
      await expect(page).toHaveURL(/\/login$/);
      await expect(page.getByText('Quản trị viên')).toHaveCount(0);
    });
  });
});
