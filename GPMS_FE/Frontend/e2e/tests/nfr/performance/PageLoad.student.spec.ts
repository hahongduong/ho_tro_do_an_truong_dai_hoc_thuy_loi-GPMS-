import { test } from '@playwright/test';
import { measurePageLoad } from '../../../support/nfr-perf';
import { isApiCall, signInContext, STUDENT_URL } from '../../../support/nfr-session';

// 5.4 Performance — tốc độ tải trang của app Sinh viên (cổng 5174).

test('TC-PERF-001 Student "Báo cáo" page loads within 2 s', async ({ context, page, request }) => {
  test.setTimeout(180_000);
  await signInContext(context, request, 'E2E_EMAIL_STUDENT');
  await measurePageLoad(page, {
    id: 'TC-PERF-001',
    scenario: 'Student "Báo cáo" page (/student/reports) loads within the target time for a single user (no concurrent load)',
    url: `${STUDENT_URL}/student/reports`,
    milestone: 'GET /report/my-report done + "NỘP BÁO CÁO / NỘP LẠI" button visible',
    isMainApi: (r) => isApiCall(r.url(), '/report/my-report'),
    ready: (p) => p.locator('#btnOpenSubmitReportModal'),
  });
});
