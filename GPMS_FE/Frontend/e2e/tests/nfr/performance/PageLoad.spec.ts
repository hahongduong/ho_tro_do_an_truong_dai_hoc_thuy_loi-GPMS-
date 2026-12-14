import { test } from '@playwright/test';
import { measurePageLoad } from '../../../support/nfr-perf';
import { isApiCall, LECTURER_URL, signInContext } from '../../../support/nfr-session';

// 5.4 Performance — tốc độ tải trang của app Giảng viên (cổng 5173).

test('TC-PERF-002 Supervisor "Report check" page loads within 2 s', async ({ context, page, request }) => {
  test.setTimeout(180_000);
  await signInContext(context, request, 'E2E_EMAIL_SUPERVISOR');
  await measurePageLoad(page, {
    id: 'TC-PERF-002',
    scenario: 'Supervisor "Report check" page (/lecturer/report-check) loads within the target time for a single user (no concurrent load)',
    url: `${LECTURER_URL}/lecturer/report-check`,
    milestone: 'GET /report/supervisor-list done + main content visible',
    isMainApi: (r) => isApiCall(r.url(), '/report/supervisor-list'),
    ready: (p) => p.locator('main').first(),
  });
});

test('TC-PERF-003 Head of major "Student management" page loads within 2 s', async ({ context, page, request }) => {
  test.setTimeout(180_000);
  await signInContext(context, request, 'E2E_EMAIL_HEAD_OF_MAJOR');
  await measurePageLoad(page, {
    id: 'TC-PERF-003',
    scenario: 'Head of major "Student management" page (/department/student-management) loads within the target time for a single user (no concurrent load)',
    url: `${LECTURER_URL}/department/student-management`,
    milestone: 'GET /student done + "Tìm kiếm sinh viên" box visible',
    isMainApi: (r) => isApiCall(r.url(), '/student') && r.request().method() === 'GET',
    ready: (p) => p.getByLabel('Tìm kiếm sinh viên'),
  });
});
