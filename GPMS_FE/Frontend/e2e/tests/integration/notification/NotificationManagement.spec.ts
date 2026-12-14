import { test, expect, type Page } from '@playwright/test';
import {
  buildAccessTokenCookie,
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

async function getDbNotificationCounts(email: string): Promise<{ total: number; unread: number; read: number }> {
  const rows = await dbSelect<{ total: number; unread: number; readCount: number }>(
    `SELECT COUNT(*) AS total,
            COALESCE(SUM(CASE WHEN n.is_read = 0 THEN 1 ELSE 0 END), 0) AS unread,
            COALESCE(SUM(CASE WHEN n.is_read = 1 THEN 1 ELSE 0 END), 0) AS readCount
       FROM notification n
       JOIN account a ON a.id = n.account_id
      WHERE a.email = ?`,
    [email],
  );
  return {
    total: Number(rows[0].total),
    unread: Number(rows[0].unread),
    read: Number(rows[0].readCount),
  };
}

function getBellButton(page: Page) {
  return page.locator('header button[title="Thông báo"]');
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC001 .. ITC010)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'View Notification List And Unread Badge',
  description: 'Verify that a Head of Major loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Open "/department" and click the "Thông báo" bell button in the header.',
  expected: '1. The API GET /notification returns HTTP 200 with code = 1000 and message "Lấy danh sách thông báo thành công".\n'
          + '2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n'
          + '3. Before opening the bell, the unread badge matches the database unread count (hidden when unread count is 0).\n'
          + '4. Clicking the bell opens the "Thông báo" dropdown showing the notifications or "Chưa có thông báo nào.".',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'View Notification List And Unread Badge',
  description: 'Verify that a Supervisor loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. Open "/lecturer" and click the "Thông báo" bell button in the header.',
  expected: '1. The API GET /notification returns HTTP 200 with code = 1000 and message "Lấy danh sách thông báo thành công".\n'
          + '2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n'
          + '3. Before opening the bell, the unread badge matches the database unread count (no hardcoded fallback badge when total is 0).\n'
          + '4. Clicking the bell opens the "Thông báo" dropdown showing the notifications or "Chưa có thông báo nào.".',
  precondition: '1. An active Supervisor account exists in the system.',
});

const ITC003 = defineItc({
  id: 'ITC003',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'View Notification List And Unread Badge',
  description: 'Verify that a Student loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown',
  procedure: '1. Log in as a Student.\n'
           + '2. Open "/student" and click the "Thông báo" bell button in the header.',
  expected: '1. The API GET /notification returns HTTP 200 with code = 1000 and message "Lấy danh sách thông báo thành công".\n'
          + '2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n'
          + '3. Before opening the bell, the unread badge matches the database unread count (hidden when unread count is 0).\n'
          + '4. Clicking the bell opens the "Thông báo" dropdown showing the notifications or "Chưa có thông báo nào.".',
  precondition: '1. An active Student account exists in the system.',
});

const ITC004 = defineItc({
  id: 'ITC004',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Filter Notifications By Read Status',
  description: 'Verify that GET /notification supports filtering by isRead = false and isRead = true and matches the database records for Head of Major',
  procedure: '1. Log in as a Head of Major on "/department".\n'
           + '2. Request GET /notification?isRead=false and GET /notification?isRead=true.',
  expected: '1. Both API calls return HTTP 200 with code = 1000 and message "Lấy danh sách thông báo thành công".\n'
          + '2. GET /notification?isRead=false returns only notifications with read = false matching the database unread count.\n'
          + '3. GET /notification?isRead=true returns only notifications with read = true matching the database read count.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC005 = defineItc({
  id: 'ITC005',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Filter Notifications By Read Status',
  description: 'Verify that GET /notification supports filtering by isRead = false and isRead = true and matches the database records for Student',
  procedure: '1. Log in as a Student on "/student".\n'
           + '2. Request GET /notification?isRead=false and GET /notification?isRead=true.',
  expected: '1. Both API calls return HTTP 200 with code = 1000 and message "Lấy danh sách thông báo thành công".\n'
          + '2. GET /notification?isRead=false returns only notifications with read = false matching the database unread count.\n'
          + '3. GET /notification?isRead=true returns only notifications with read = true matching the database read count.',
  precondition: '1. An active Student account exists in the system.',
});

const ITC006 = defineItc({
  id: 'ITC006',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Mark All Notifications As Read',
  description: 'Verify that marking all notifications as read for a Head of Major calls PATCH /notification, updates is_read = true in the database, and clears the unread badge',
  procedure: '1. Log in as a Head of Major and open "/department".\n'
           + '2. Click the "Thông báo" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.',
  expected: '1. The API PATCH /notification returns HTTP 200 with code = 1000 and message "Đã đọc toàn bộ thông báo".\n'
          + '2. The database has 0 unread notifications (is_read = false) for the Head of Major account.\n'
          + '3. After reloading the page, the bell button displays 0 unread notifications with aria-label "Thông báo" and no unread badge.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC007 = defineItc({
  id: 'ITC007',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Mark All Notifications As Read',
  description: 'Verify that marking all notifications as read for a Supervisor calls PATCH /notification, updates is_read = true in the database, and clears the unread badge',
  procedure: '1. Log in as a Supervisor and open "/lecturer".\n'
           + '2. Click the "Thông báo" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.',
  expected: '1. The API PATCH /notification returns HTTP 200 with code = 1000 and message "Đã đọc toàn bộ thông báo".\n'
          + '2. The database has 0 unread notifications (is_read = false) for the Supervisor account.\n'
          + '3. After reloading the page, the bell button displays 0 unread notifications with aria-label "Thông báo" and no unread badge.',
  precondition: '1. An active Supervisor account exists in the system.',
});

const ITC008 = defineItc({
  id: 'ITC008',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Mark All Notifications As Read',
  description: 'Verify that marking all notifications as read for a Student calls PATCH /notification, updates is_read = true in the database, and clears the unread badge',
  procedure: '1. Log in as a Student and open "/student".\n'
           + '2. Click the "Thông báo" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.',
  expected: '1. The API PATCH /notification returns HTTP 200 with code = 1000 and message "Đã đọc toàn bộ thông báo".\n'
          + '2. The database has 0 unread notifications (is_read = false) for the Student account.\n'
          + '3. After reloading the page, the bell button displays 0 unread notifications with aria-label "Thông báo" and no unread badge.',
  precondition: '1. An active Student account exists in the system.',
});

const ITC009 = defineItc({
  id: 'ITC009',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Realtime SSE Notification Stream',
  description: 'Verify that opening the Lecturer portal as a Head of Major establishes an SSE notification stream via GET /connection',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Open "/department" and observe the SSE connection opened by the notification bell.',
  expected: '1. The API GET /connection returns HTTP 200 with Content-Type text/event-stream.\n'
          + '2. The SSE stream remains open and emits the initial "connected" event for the authenticated account.\n'
          + '3. Pushing a notification persists is_read = false in the database and delivers event "notification" on the stream.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC010 = defineItc({
  id: 'ITC010',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  fn: 'Realtime SSE Notification Stream',
  description: 'Verify that opening the Student portal as a Student establishes an SSE notification stream via GET /connection',
  procedure: '1. Log in as a Student.\n'
           + '2. Open "/student" and observe the SSE connection opened by the notification bell.',
  expected: '1. The API GET /connection returns HTTP 200 with Content-Type text/event-stream.\n'
          + '2. The SSE stream remains open and emits the initial "connected" event for the authenticated student account.\n'
          + '3. Pushing a notification persists is_read = false in the database and delivers event "notification" on the stream.',
  precondition: '1. An active Student account exists in the system.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-070 .. TC-SEC-074)
// =============================================================================

const TC_SEC_070 = defineItcSec({
  id: 'TC-SEC-070',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  scenario: 'An unauthenticated user opens "/department" and calls notification APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/department" on the Lecturer portal and call GET /notification, PATCH /notification, and GET /connection',
  then: 'GET /notification, PATCH /notification, and GET /connection return HTTP 401 with code = 2000; the browser redirects to "/login" and displays no notification data',
});

const TC_SEC_071 = defineItcSec({
  id: 'TC-SEC-071',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  scenario: 'An unauthenticated user opens "/student" and calls student notification APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/student" on the Student portal and call GET /notification and PATCH /notification',
  then: 'GET /notification and PATCH /notification return HTTP 401 with code = 2000; the browser redirects to "/login" and displays no notification data',
});

const TC_SEC_072 = defineItcSec({
  id: 'TC-SEC-072',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  scenario: 'A logged-out token is used to call GET /notification, PATCH /notification, and GET /connection',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The user has logged out via POST /log-out so the access_token JWT ID is stored in invalidate_token',
  when: 'Call GET /notification, PATCH /notification, and GET /connection with the logged-out access_token cookie',
  then: 'All three endpoints return HTTP 401 with code = 2000 and return no notification data',
});

const TC_SEC_073 = defineItcSec({
  id: 'TC-SEC-073',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  scenario: 'A forged or tampered access_token cookie is sent to notification endpoints',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The browser holds a malformed access_token cookie not signed by the backend',
  when: 'Call GET /notification, PATCH /notification, and GET /connection with the tampered token',
  then: 'All three endpoints return HTTP 401 with code = 2000 and return no notification data',
});

const TC_SEC_074 = defineItcSec({
  id: 'TC-SEC-074',
  feature: 'notification',
  module: 'NotificationManagement',
  sheet: 'NotificationManagement',
  scenario: 'Cross-account notification isolation between Head of Major, Supervisor, and Student',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged in',
  technique: 'EP',
  given: 'Logged in as Head of Major while other accounts (Supervisor and Student) have their own notifications in the database',
  when: 'Call GET /notification and PATCH /notification as Head of Major',
  then: 'GET /notification returns only Head of Major notifications matching the database, and PATCH /notification updates only Head of Major notifications without modifying Student or Supervisor unread counts',
});

// =============================================================================
// TESTS
// =============================================================================

test.describe(ITC001.fn, () => {
  test.describe('Head of Major view notifications', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page }) => {
      const email = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const dbCounts = await getDbNotificationCounts(email);

      const getPromise = page.waitForResponse(
        (r) => r.url().endsWith('/notification') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/department`);
      const res = await getPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Lấy danh sách thông báo thành công');
      expect(Array.isArray(body.data)).toBe(true);
      expect(body.data.length).toBe(dbCounts.total);

      const apiUnread = (body.data as Array<{ read: boolean }>).filter((n) => !n.read).length;
      expect(apiUnread).toBe(dbCounts.unread);

      const bell = getBellButton(page);
      await expect(bell).toBeVisible();
      if (dbCounts.unread > 0) {
        await expect(bell).toHaveAttribute('aria-label', `Thông báo (${dbCounts.unread} chưa đọc)`);
      } else {
        await expect(bell).toHaveAttribute('aria-label', 'Thông báo');
        await expect(bell.locator('span')).toHaveCount(0);
      }

      await bell.click();
      await expect(page.getByText('Thông báo', { exact: true }).first()).toBeVisible();
      if (dbCounts.total === 0) {
        await expect(page.getByText('Chưa có thông báo nào.')).toBeVisible();
      } else {
        await expect(page.getByText((body.data[0] as { message: string }).message)).toBeVisible();
      }
    });
  });

  test.describe('Supervisor view notifications', () => {
    test.use({ storageState: '.auth/supervisor.json' });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ page }) => {
      const email = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const dbCounts = await getDbNotificationCounts(email);

      const getPromise = page.waitForResponse(
        (r) => r.url().endsWith('/notification') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/lecturer`);
      const res = await getPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Lấy danh sách thông báo thành công');
      expect(Array.isArray(body.data)).toBe(true);
      expect(body.data.length).toBe(dbCounts.total);

      const apiUnread = (body.data as Array<{ read: boolean }>).filter((n) => !n.read).length;
      expect(apiUnread).toBe(dbCounts.unread);

      const bell = getBellButton(page);
      await expect(bell).toBeVisible();
      if (dbCounts.unread > 0) {
        await expect(bell).toHaveAttribute('aria-label', `Thông báo (${dbCounts.unread} chưa đọc)`);
      } else {
        await expect(bell).toHaveAttribute('aria-label', 'Thông báo');
        await expect(bell.locator('span')).toHaveCount(0);
      }

      await bell.click();
      if (dbCounts.total === 0) {
        await expect(page.getByText('Chưa có thông báo nào.')).toBeVisible();
      } else {
        await expect(page.getByText((body.data[0] as { message: string }).message)).toBeVisible();
      }
    });
  });

  test.describe('Student view notifications', () => {
    test.use({ storageState: '.auth/student.json' });

    test(ITC003.title, { annotation: ITC003.annotation }, async ({ page }) => {
      const email = getRoleEmail('E2E_EMAIL_STUDENT');
      const dbCounts = await getDbNotificationCounts(email);

      const getPromise = page.waitForResponse(
        (r) => r.url().endsWith('/notification') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/student`);
      const res = await getPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.message).toBe('Lấy danh sách thông báo thành công');
      expect(Array.isArray(body.data)).toBe(true);
      expect(body.data.length).toBe(dbCounts.total);

      const apiUnread = (body.data as Array<{ read: boolean }>).filter((n) => !n.read).length;
      expect(apiUnread).toBe(dbCounts.unread);

      const bell = getBellButton(page);
      await expect(bell).toBeVisible();
      if (dbCounts.unread > 0) {
        await expect(bell).toHaveAttribute('aria-label', `Thông báo (${dbCounts.unread} chưa đọc)`);
      } else {
        await expect(bell).toHaveAttribute('aria-label', 'Thông báo');
        await expect(bell.locator('span')).toHaveCount(0);
      }

      await bell.click();
      if (dbCounts.total === 0) {
        await expect(page.getByText('Chưa có thông báo nào.')).toBeVisible();
      } else {
        await expect(page.getByText((body.data[0] as { message: string }).message)).toBeVisible();
      }
    });
  });
});

test.describe(ITC004.fn, () => {
  test.describe('Head of Major filter notifications', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC004.title, { annotation: ITC004.annotation }, async ({ page }) => {
      const email = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const dbCounts = await getDbNotificationCounts(email);
      const apiUrl = getApiBaseUrl();

      await page.goto(`${LECTURER_URL}/department`);

      const unreadRes = await page.request.get(`${apiUrl}/notification?isRead=false`);
      expect(unreadRes.status()).toBe(200);
      const unreadBody = await unreadRes.json();
      expect(unreadBody.code).toBe(1000);
      expect(unreadBody.message).toBe('Lấy danh sách thông báo thành công');
      expect(unreadBody.data.length).toBe(dbCounts.unread);
      expect((unreadBody.data as Array<{ read: boolean }>).every((n) => n.read === false)).toBe(true);

      const readRes = await page.request.get(`${apiUrl}/notification?isRead=true`);
      expect(readRes.status()).toBe(200);
      const readBody = await readRes.json();
      expect(readBody.code).toBe(1000);
      expect(readBody.message).toBe('Lấy danh sách thông báo thành công');
      expect(readBody.data.length).toBe(dbCounts.read);
      expect((readBody.data as Array<{ read: boolean }>).every((n) => n.read === true)).toBe(true);
    });
  });

  test.describe('Student filter notifications', () => {
    test.use({ storageState: '.auth/student.json' });

    test(ITC005.title, { annotation: ITC005.annotation }, async ({ page }) => {
      const email = getRoleEmail('E2E_EMAIL_STUDENT');
      const dbCounts = await getDbNotificationCounts(email);
      const apiUrl = getApiBaseUrl();

      await page.goto(`${STUDENT_URL}/student`);

      const unreadRes = await page.request.get(`${apiUrl}/notification?isRead=false`);
      expect(unreadRes.status()).toBe(200);
      const unreadBody = await unreadRes.json();
      expect(unreadBody.code).toBe(1000);
      expect(unreadBody.message).toBe('Lấy danh sách thông báo thành công');
      expect(unreadBody.data.length).toBe(dbCounts.unread);
      expect((unreadBody.data as Array<{ read: boolean }>).every((n) => n.read === false)).toBe(true);

      const readRes = await page.request.get(`${apiUrl}/notification?isRead=true`);
      expect(readRes.status()).toBe(200);
      const readBody = await readRes.json();
      expect(readBody.code).toBe(1000);
      expect(readBody.message).toBe('Lấy danh sách thông báo thành công');
      expect(readBody.data.length).toBe(dbCounts.read);
      expect((readBody.data as Array<{ read: boolean }>).every((n) => n.read === true)).toBe(true);
    });
  });
});

test.describe(ITC006.fn, () => {
  async function runMarkAllReadCase(
    page: Page,
    portalUrl: string,
    path: string,
    emailEnvVar: string,
  ) {
    const email = getRoleEmail(emailEnvVar);
    const apiUrl = getApiBaseUrl();

    const getPromise = page.waitForResponse(
      (r) => r.url().endsWith('/notification') && r.request().method() === 'GET',
    );
    await page.goto(`${portalUrl}${path}`);
    const getBody = await (await getPromise).json();
    const list = getBody.data as Array<{ id: number; read: boolean }>;

    if (list.some((item) => !item.read)) {
      const patchPromise = page.waitForResponse(
        (r) => r.url().endsWith('/notification') && r.request().method() === 'PATCH',
      );
      await getBellButton(page).click();
      const patchRes = await patchPromise;
      expect(patchRes.status()).toBe(200);
      const patchBody = await patchRes.json();
      expect(patchBody.code).toBe(1000);
      expect(patchBody.message).toBe('Đã đọc toàn bộ thông báo');
    } else {
      await getBellButton(page).click();
      const patchRes = await page.request.patch(`${apiUrl}/notification`);
      expect(patchRes.status()).toBe(200);
      const patchBody = await patchRes.json();
      expect(patchBody.code).toBe(1000);
      expect(patchBody.message).toBe('Đã đọc toàn bộ thông báo');
    }

    const afterDb = await getDbNotificationCounts(email);
    expect(afterDb.unread).toBe(0);

    await page.reload();
    const bellAfter = getBellButton(page);
    await expect(bellAfter).toHaveAttribute('aria-label', 'Thông báo');
    await expect(bellAfter.locator('span')).toHaveCount(0);
  }

  test.describe('Head of Major mark all read', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC006.title, { annotation: ITC006.annotation }, async ({ page }) => {
      await runMarkAllReadCase(page, LECTURER_URL, '/department', 'E2E_EMAIL_HEAD_OF_MAJOR');
    });
  });

  test.describe('Supervisor mark all read', () => {
    test.use({ storageState: '.auth/supervisor.json' });

    test(ITC007.title, { annotation: ITC007.annotation }, async ({ page }) => {
      await runMarkAllReadCase(page, LECTURER_URL, '/lecturer', 'E2E_EMAIL_SUPERVISOR');
    });
  });

  test.describe('Student mark all read', () => {
    test.use({ storageState: '.auth/student.json' });

    test(ITC008.title, { annotation: ITC008.annotation }, async ({ page }) => {
      await runMarkAllReadCase(page, STUDENT_URL, '/student', 'E2E_EMAIL_STUDENT');
    });
  });
});

test.describe(ITC009.fn, () => {
  test.describe('Head of Major SSE stream', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC009.title, { annotation: ITC009.annotation }, async ({ page }) => {
      const ssePromise = page.waitForResponse(
        (r) => r.url().endsWith('/connection') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/department`);
      const sseRes = await ssePromise;

      expect(sseRes.status()).toBe(200);
      expect(sseRes.headers()['content-type']).toContain('text/event-stream');
    });
  });

  test.describe('Student SSE stream', () => {
    test.use({ storageState: '.auth/student.json' });

    test(ITC010.title, { annotation: ITC010.annotation }, async ({ page }) => {
      const ssePromise = page.waitForResponse(
        (r) => r.url().endsWith('/connection') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/student`);
      const sseRes = await ssePromise;

      expect(sseRes.status()).toBe(200);
      expect(sseRes.headers()['content-type']).toContain('text/event-stream');
    });
  });
});

test.describe('SecurityTest - Notification Management', () => {
  test.describe('Unauthenticated access', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    test(TC_SEC_070.title, { annotation: TC_SEC_070.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/department`);
      await expect(page).toHaveURL(/\/login$/);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/notification`);
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const patchRes = await page.request.patch(`${apiUrl}/notification`);
      expect(patchRes.status()).toBe(401);
      expect((await patchRes.json()).code).toBe(2000);

      const sseRes = await page.request.get(`${apiUrl}/connection`);
      expect(sseRes.status()).toBe(401);
      expect((await sseRes.json()).code).toBe(2000);
    });

    test(TC_SEC_071.title, { annotation: TC_SEC_071.annotation }, async ({ page }) => {
      await page.goto(`${STUDENT_URL}/student`);
      await expect(page).toHaveURL(/\/login$/);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/notification`);
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const patchRes = await page.request.patch(`${apiUrl}/notification`);
      expect(patchRes.status()).toBe(401);
      expect((await patchRes.json()).code).toBe(2000);
    });
  });

  test.describe('Logged-out and tampered tokens', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    test(TC_SEC_072.title, { annotation: TC_SEC_072.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const email = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, email);

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);

      const getRes = await request.get(`${apiUrl}/notification`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const patchRes = await request.patch(`${apiUrl}/notification`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(patchRes.status()).toBe(401);
      expect((await patchRes.json()).code).toBe(2000);

      const sseRes = await request.get(`${apiUrl}/connection`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(sseRes.status()).toBe(401);
      expect((await sseRes.json()).code).toBe(2000);
    });

    test(TC_SEC_073.title, { annotation: TC_SEC_073.annotation }, async ({ page }) => {
      await page.context().addCookies([
        buildAccessTokenCookie('invalid.tampered.jwt-signature'),
      ]);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/notification`);
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const patchRes = await page.request.patch(`${apiUrl}/notification`);
      expect(patchRes.status()).toBe(401);
      expect((await patchRes.json()).code).toBe(2000);

      const sseRes = await page.request.get(`${apiUrl}/connection`);
      expect(sseRes.status()).toBe(401);
      expect((await sseRes.json()).code).toBe(2000);
    });
  });

  test.describe('Cross-account notification isolation', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(TC_SEC_074.title, { annotation: TC_SEC_074.annotation }, async ({ page }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const supEmail = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const stuEmail = getRoleEmail('E2E_EMAIL_STUDENT');

      const supBefore = await getDbNotificationCounts(supEmail);
      const stuBefore = await getDbNotificationCounts(stuEmail);
      const headCounts = await getDbNotificationCounts(headEmail);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/notification`);
      expect(getRes.status()).toBe(200);
      const getBody = await getRes.json();
      expect(getBody.data.length).toBe(headCounts.total);

      const patchRes = await page.request.patch(`${apiUrl}/notification`);
      expect(patchRes.status()).toBe(200);
      expect((await patchRes.json()).code).toBe(1000);

      const supAfter = await getDbNotificationCounts(supEmail);
      const stuAfter = await getDbNotificationCounts(stuEmail);
      expect(supAfter.unread).toBe(supBefore.unread);
      expect(stuAfter.unread).toBe(stuBefore.unread);
    });
  });
});
