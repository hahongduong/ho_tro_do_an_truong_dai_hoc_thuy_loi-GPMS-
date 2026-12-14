import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import {
  buildAccessTokenCookie,
  extractJwtId,
  getApiBaseUrl,
  loginPostman,
} from '../../../support/api';
import { dbSelect } from '../../../support/db';
import { defineItc, defineItcSec } from '../../../support/integration-test-case';

const LECTURER_URL = 'http://localhost:5173';
const GUIDING_EVALUATION_PATH = '/lecturer/guiding-evaluation';
const NON_EXISTENT_UUID = '00000000-0000-0000-0000-000000000000';

// Ghi chú phạm vi Playwright trên DB local dùng chung (tlu_gpms_system):
// - Chạy đầy đủ các case không ghi dữ liệu vĩnh viễn: C1 đọc danh sách & lọc học kỳ,
//   kiểm tra 404/validate đầu vào (C2-C5), và toàn bộ SecurityTest (TC-SEC-092..097).
// - Các case ghi dữ liệu GĐ4 (ITC003..ITC012: mở phiếu tạo evaluation_sheet, lưu nháp,
//   nộp/nộp lại, tính điểm thesis_score, khóa mốc hội đồng) không thể tạo & dọn qua API
//   trên DB dev dùng chung (không có API xóa evaluation_sheet/thesis_score/SV GĐ4 và tạo
//   phiếu sẽ khóa rubric 3106/3108), nên được kiểm chứng đầy đủ bằng MockMvc.

function getRoleEmail(envVar: string): string {
  const email = process.env[envVar]?.trim();
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

interface SemesterApiItem {
  publicId: string;
  name: string;
  academicYear: string;
  term: string;
  statusCode: 'UPCOMING' | 'ONGOING' | 'COMPLETED';
}

// =============================================================================
// DB READ-ONLY HELPERS (SELECT ONLY via support/db.ts)
// =============================================================================

async function getDbEvaluationSheetCount(): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total FROM evaluation_sheet`,
  );
  return Number(rows[0].total);
}

async function getDbSupervisorTopicCountInSemester(
  supervisorEmail: string,
  semesterName: string,
): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total
       FROM thesis_topic tt
       JOIN semester s ON s.id = tt.semester_id
       JOIN teacher t ON t.id = tt.lecturer_id
       JOIN account a ON a.id = t.account_id
      WHERE a.email = ?
        AND s.name = ?`,
    [supervisorEmail, semesterName],
  );
  return Number(rows[0].total);
}

async function findOtherTopicPublicIdForSupervisor(supervisorEmail: string): Promise<string | null> {
  const rows = await dbSelect<{ publicId: string }>(
    `SELECT BIN_TO_UUID(tt.public_id) AS publicId
       FROM thesis_topic tt
       LEFT JOIN teacher t ON t.id = tt.lecturer_id
       LEFT JOIN account a ON a.id = t.account_id
       LEFT JOIN teacher ct ON ct.id = tt.co_lecturer_id
       LEFT JOIN account ca ON ca.id = ct.account_id
      WHERE (a.email IS NULL OR a.email <> ?)
        AND (ca.email IS NULL OR ca.email <> ?)
      ORDER BY tt.id ASC
      LIMIT 1`,
    [supervisorEmail, supervisorEmail],
  );
  return rows[0]?.publicId ?? null;
}

async function isJwtInvalidatedInDb(jti: string): Promise<boolean> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total FROM invalidate_token WHERE id = ?`,
    [jti],
  );
  return Number(rows[0].total) > 0;
}

async function fetchSemestersViaApi(
  request: APIRequestContext,
  token: string,
): Promise<SemesterApiItem[]> {
  const apiUrl = getApiBaseUrl();
  const res = await request.get(`${apiUrl}/semester`, {
    params: { page: '0', size: '100', sortBy: 'startDate', sortDir: 'ASC' },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  const json = await res.json();
  expect(json.code).toBe(1000);
  return (json.data?.content ?? []) as SemesterApiItem[];
}

async function openGuidingEvaluationPage(page: Page) {
  const apiUrl = getApiBaseUrl();
  const gradeTopicsPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      new URL(res.url()).pathname === '/advisor-grade/topic' &&
      res.request().method() === 'GET',
  );
  const reportListPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      new URL(res.url()).pathname === '/report/supervisor-list' &&
      res.request().method() === 'GET',
  );
  await page.goto(`${LECTURER_URL}${GUIDING_EVALUATION_PATH}`);
  const [gradeTopicsRes, reportListRes] = await Promise.all([gradeTopicsPromise, reportListPromise]);
  return { gradeTopicsRes, reportListRes };
}

// =============================================================================
// FUNCTIONAL TEST CASES (SAFE READ-ONLY & VALIDATION SUBSET: ITC001 .. ITC002)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  fn: 'View Advisor Grading Topic List',
  description: 'Verify that a Supervisor opens the Guiding Evaluation page, loads advisor grading topics for the selected semester matching the database, switches semesters, and handles non-existent semester IDs with HTTP 404 code 4041',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. Navigate to "/lecturer/guiding-evaluation".\n'
           + '3. Switch to another semester via the "Chọn học kỳ" dropdown.\n'
           + '4. Call GET /advisor-grade/topic with a non-existent semesterId.',
  expected: '1. The APIs GET /advisor-grade/topic and GET /report/supervisor-list return HTTP 200 with code = 1000.\n'
          + '2. The returned item count and summary counts match the supervisor\'s thesis topics in the database for the current semester, and the UI displays "Chọn năm học", "Chọn học kỳ", search box, status tabs, and table.\n'
          + '3. Switching "Chọn học kỳ" calls GET /advisor-grade/topic with the selected semesterId and returns HTTP 200 with code = 1000.\n'
          + '4. Calling GET /advisor-grade/topic with a non-existent semesterId returns HTTP 404 with code = 4041 and message "Không tìm thấy học kỳ yêu cầu".',
  precondition: '1. An active Supervisor account with a linked teacher profile exists.\n'
              + '2. At least one ongoing semester and one additional semester exist in the system.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  fn: 'Validate Missing Resources And Score Input Format',
  description: 'Verify that non-existent topic or sheet IDs return HTTP 404 (codes 3049 and 3115) and invalid score payloads return HTTP 400 code 4000 without modifying the database',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. Call POST /advisor-grade/topic/{nonExistentId}/sheet, and GET, PUT, and POST /submit on /advisor-grade/sheet/{nonExistentId}.\n'
           + '3. Call PUT /advisor-grade/sheet/{sheetId} and POST /advisor-grade/sheet/{sheetId}/submit with null details, null criteriaId, negative score (-0.5), score over 10 (10.5), and score with 2 decimals (8.55).',
  expected: '1. Opening a sheet for a non-existent topic returns HTTP 404 with code = 3049 and message "Không tìm thấy đề tài đồ án".\n'
          + '2. Accessing a non-existent sheet via GET, PUT, or POST /submit returns HTTP 404 with code = 3115 and message "Không tìm thấy phiếu chấm".\n'
          + '3. Invalid request payloads return HTTP 400 with code = 4000 and exact messages "Danh sách điểm tiêu chí không được để trống", "Mã tiêu chí không được để trống", and "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân".\n'
          + '4. No records are created or modified in evaluation_sheet in the database.',
  precondition: '1. An active Supervisor account with a linked teacher profile exists in the system.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-092 .. TC-SEC-097)
// =============================================================================

const TC_SEC_092 = defineItcSec({
  id: 'TC-SEC-092',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'An unauthenticated user opens "/lecturer/guiding-evaluation" and calls advisor grading APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/lecturer/guiding-evaluation" and call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit',
  then: 'All 5 API endpoints return HTTP 401 with code = 2000 and leak no grading data; the browser redirects to "/login" and displays no grading table',
});

const TC_SEC_093 = defineItcSec({
  id: 'TC-SEC-093',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'A logged-out Supervisor token is reused to access advisor grading endpoints',
  roleSession: 'Supervisor (SUPERVISOR), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The Supervisor has logged out via POST /log-out so the access_token jti is stored in invalidate_token',
  when: 'Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit with the logged-out access_token cookie',
  then: 'All 5 endpoints return HTTP 401 with code = 2000 and neither return nor modify grading data in the database',
});

const TC_SEC_094 = defineItcSec({
  id: 'TC-SEC-094',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'A forged or tampered access_token cookie is sent to advisor grading endpoints',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The client holds a malformed access_token cookie with an invalid JWT signature',
  when: 'Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit with the tampered token',
  then: 'All 5 endpoints return HTTP 401 with code = 2000 and return no grading data',
});

const TC_SEC_095 = defineItcSec({
  id: 'TC-SEC-095',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'A Student attempts to open "/lecturer/guiding-evaluation" or call advisor grading APIs',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in as an active Student without role SUPERVISOR',
  when: 'Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit as Student, and open "/lecturer/guiding-evaluation"',
  then: 'All 5 API endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI displays no grading screen',
});

const TC_SEC_096 = defineItcSec({
  id: 'TC-SEC-096',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'An Admin without SUPERVISOR role attempts to open "/lecturer/guiding-evaluation" or call advisor grading APIs',
  roleSession: 'Admin (ADMIN), logged in',
  technique: 'EP',
  given: 'Logged in as an active Admin without role SUPERVISOR',
  when: 'Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit as Admin, and open "/lecturer/guiding-evaluation"',
  then: 'All 5 API endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI displays no grading screen',
});

const TC_SEC_097 = defineItcSec({
  id: 'TC-SEC-097',
  feature: 'grade_capstone',
  module: 'SupervisorGradeManagement',
  sheet: 'SupervisorGradeManagement',
  scenario: 'A Supervisor attempts to open or access an advisor grading sheet for a topic not assigned to them',
  roleSession: 'Supervisor (SUPERVISOR), logged in (non-owner)',
  technique: 'EP',
  given: 'Logged in as an active Supervisor who is not assigned as the main supervisor of the target thesis topic',
  when: 'Call POST /advisor-grade/topic/{otherTopicPublicId}/sheet (and GET/PUT/POST /submit on another supervisor\'s sheet) as the unauthorized Supervisor',
  then: 'The API returns HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), leaks no sheet data, and creates or modifies no records in evaluation_sheet or evaluation_detail',
});

// =============================================================================
// TEST SUITE EXECUTION
// =============================================================================

test.describe('Supervisor Advisor Grading (Safe Read-Only & Security E2E)', () => {
  test.describe('Supervisor read-only and validation flows', () => {
    // Trong DB local hiện tại, tài khoản E2E_EMAIL_HEAD_OF_MAJOR giữ đồng thời ['HEAD_OF_MAJOR', 'SUPERVISOR']
    // (còn E2E_EMAIL_SUPERVISOR chỉ có ['LECTURER'], chưa có role SUPERVISOR)
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const supEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, supEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING') ?? semesters[0];
      const otherSem = semesters.find((s) => s.publicId !== ongoingSem.publicId);
      expect(ongoingSem).toBeTruthy();

      const dbTopicCount = await getDbSupervisorTopicCountInSemester(supEmail, ongoingSem.name);

      const { gradeTopicsRes, reportListRes } = await openGuidingEvaluationPage(page);
      expect(gradeTopicsRes.status()).toBe(200);
      expect(reportListRes.status()).toBe(200);

      const gradeJson = await gradeTopicsRes.json();
      expect(gradeJson.code).toBe(1000);
      expect(gradeJson.data.semesterId).toBe(ongoingSem.publicId);
      expect((gradeJson.data.items ?? []).length).toBe(dbTopicCount);
      const summary = gradeJson.data.summary;
      expect(Number(summary.notStarted) + Number(summary.draft) + Number(summary.submitted)).toBe(dbTopicCount);

      // Kiểm tra giao diện hiển thị đầy đủ thanh lọc, tab và bảng điểm hướng dẫn
      await expect(page.getByLabel('Chọn năm học')).toBeVisible();
      await expect(page.getByLabel('Chọn học kỳ')).toBeVisible();
      await expect(page.getByPlaceholder('Tìm sinh viên, mã SV hoặc đề tài...')).toBeVisible();
      await expect(page.getByRole('button', { name: /^Tất cả/ })).toBeVisible();
      await expect(page.getByRole('button', { name: /^Chưa nộp phiếu/ })).toBeVisible();
      await expect(page.getByRole('button', { name: /^Đã nộp phiếu/ })).toBeVisible();
      await expect(page.getByRole('columnheader', { name: 'ĐIỂM HƯỚNG DẪN' })).toBeVisible();

      if (dbTopicCount === 0) {
        await expect(
          page.getByText('Chưa có sinh viên hướng dẫn ở giai đoạn báo cáo trong học kỳ này'),
        ).toBeVisible();
      }

      // Chuyển sang học kỳ khác nếu có -> gọi GET /advisor-grade/topic?semesterId=<otherSem>
      if (otherSem) {
        const switchPromise = page.waitForResponse(
          (res) =>
            res.url().startsWith(apiUrl) &&
            new URL(res.url()).pathname === '/advisor-grade/topic' &&
            new URL(res.url()).searchParams.get('semesterId') === otherSem.publicId,
        );
        await page.getByLabel('Chọn học kỳ').selectOption(otherSem.publicId);
        const switchRes = await switchPromise;
        expect(switchRes.status()).toBe(200);
        const switchJson = await switchRes.json();
        expect(switchJson.code).toBe(1000);
        expect(switchJson.data.semesterId).toBe(otherSem.publicId);
      }

      // Học kỳ không tồn tại -> HTTP 404 code 4041
      const missingSemRes = await request.get(`${apiUrl}/advisor-grade/topic`, {
        params: { semesterId: NON_EXISTENT_UUID },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(missingSemRes.status()).toBe(404);
      const missingSemJson = await missingSemRes.json();
      expect(missingSemJson.code).toBe(4041);
      expect(missingSemJson.message).toBe('Không tìm thấy học kỳ yêu cầu');
    });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const supEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, supEmail);
      const sheetCountBefore = await getDbEvaluationSheetCount();
      const headers = { Cookie: `access_token=${token}` };

      // 404 đề tài không tồn tại (C2)
      const openMissingRes = await request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`, {
        headers,
      });
      expect(openMissingRes.status()).toBe(404);
      const openMissingJson = await openMissingRes.json();
      expect(openMissingJson.code).toBe(3049);
      expect(openMissingJson.message).toBe('Không tìm thấy đề tài đồ án');

      // 404 phiếu chấm không tồn tại (C3, C4, C5)
      const validBody = {
        generalComment: 'Nhận xét kiểm thử',
        details: [{ criteriaId: NON_EXISTENT_UUID, score: 8.5 }],
      };
      for (const req of [
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { headers }),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: validBody, headers }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: validBody, headers }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(404);
        const json = await res.json();
        expect(json.code).toBe(3115);
        expect(json.message).toBe('Không tìm thấy phiếu chấm');
      }

      // 400 Bean Validation: details null
      const nullDetailsRes = await request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, {
        data: { generalComment: 'ok', details: null },
        headers,
      });
      expect(nullDetailsRes.status()).toBe(400);
      const nullDetailsJson = await nullDetailsRes.json();
      expect(nullDetailsJson.code).toBe(4000);
      expect(nullDetailsJson.message).toBe('Danh sách điểm tiêu chí không được để trống');

      // 400 Bean Validation: criteriaId null
      const nullCriteriaRes = await request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, {
        data: { generalComment: 'ok', details: [{ criteriaId: null, score: 8.0 }] },
        headers,
      });
      expect(nullCriteriaRes.status()).toBe(400);
      const nullCriteriaJson = await nullCriteriaRes.json();
      expect(nullCriteriaJson.code).toBe(4000);
      expect(nullCriteriaJson.message).toBe('Mã tiêu chí không được để trống');

      // 400 Bean Validation: điểm âm (-0.5), vượt 10 (10.5), 2 chữ số thập phân (8.55)
      for (const invalidScore of [-0.5, 10.5, 8.55]) {
        const badDraftRes = await request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, {
          data: { generalComment: 'ok', details: [{ criteriaId: NON_EXISTENT_UUID, score: invalidScore }] },
          headers,
        });
        expect(badDraftRes.status()).toBe(400);
        const badDraftJson = await badDraftRes.json();
        expect(badDraftJson.code).toBe(4000);
        expect(badDraftJson.message).toBe('Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân');

        const badSubmitRes = await request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, {
          data: { generalComment: 'ok', details: [{ criteriaId: NON_EXISTENT_UUID, score: invalidScore }] },
          headers,
        });
        expect(badSubmitRes.status()).toBe(400);
        const badSubmitJson = await badSubmitRes.json();
        expect(badSubmitJson.code).toBe(4000);
        expect(badSubmitJson.message).toBe('Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân');
      }

      expect(await getDbEvaluationSheetCount()).toBe(sheetCountBefore);
    });
  });

  // ===========================================================================
  // SECURITY TESTS (TC-SEC-092 .. TC-SEC-097)
  // ===========================================================================

  test.describe('SecurityTest - Supervisor Advisor Grading', () => {
    const sampleBody = {
      generalComment: 'Nhận xét',
      details: [{ criteriaId: NON_EXISTENT_UUID, score: 8.0 }],
    };

    test(TC_SEC_092.title, { annotation: TC_SEC_092.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();

      for (const req of [
        request.get(`${apiUrl}/advisor-grade/topic`),
        request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`),
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: sampleBody }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: sampleBody }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      await page.goto(`${LECTURER_URL}${GUIDING_EVALUATION_PATH}`);
      await page.waitForURL('**/login');
      await expect(page.getByRole('columnheader', { name: 'ĐIỂM HƯỚNG DẪN' })).toHaveCount(0);
    });

    test(TC_SEC_093.title, { annotation: TC_SEC_093.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const supEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, supEmail);
      const jti = extractJwtId(token);
      const sheetCountBefore = await getDbEvaluationSheetCount();

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);
      expect(await isJwtInvalidatedInDb(jti)).toBe(true);

      const headers = { Cookie: `access_token=${token}` };
      for (const req of [
        request.get(`${apiUrl}/advisor-grade/topic`, { headers }),
        request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`, { headers }),
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { headers }),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: sampleBody, headers }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: sampleBody, headers }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      expect(await getDbEvaluationSheetCount()).toBe(sheetCountBefore);
    });

    test(TC_SEC_094.title, { annotation: TC_SEC_094.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const headers = { Cookie: 'access_token=invalid.tampered.jwt.token' };

      for (const req of [
        request.get(`${apiUrl}/advisor-grade/topic`, { headers }),
        request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`, { headers }),
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { headers }),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: sampleBody, headers }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: sampleBody, headers }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }
    });

    test(TC_SEC_095.title, { annotation: TC_SEC_095.annotation }, async ({ browser, request }) => {
      const apiUrl = getApiBaseUrl();
      const studentEmail = getRoleEmail('E2E_EMAIL_STUDENT');
      const { token } = await loginPostman(request, studentEmail);
      const sheetCountBefore = await getDbEvaluationSheetCount();
      const headers = { Cookie: `access_token=${token}` };

      for (const req of [
        request.get(`${apiUrl}/advisor-grade/topic`, { headers }),
        request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`, { headers }),
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { headers }),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: sampleBody, headers }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: sampleBody, headers }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        const json = await res.json();
        expect(json.code).toBe(2001);
        expect(json.message).toBe('Bạn không có quyền truy cập (access denied)');
      }

      expect(await getDbEvaluationSheetCount()).toBe(sheetCountBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(token, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${GUIDING_EVALUATION_PATH}`);
        await expect(page.getByRole('columnheader', { name: 'ĐIỂM HƯỚNG DẪN' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_096.title, { annotation: TC_SEC_096.annotation }, async ({ browser, request }) => {
      const apiUrl = getApiBaseUrl();
      const adminEmail = getRoleEmail('E2E_EMAIL_ADMIN');
      const { token } = await loginPostman(request, adminEmail);
      const sheetCountBefore = await getDbEvaluationSheetCount();
      const headers = { Cookie: `access_token=${token}` };

      for (const req of [
        request.get(`${apiUrl}/advisor-grade/topic`, { headers }),
        request.post(`${apiUrl}/advisor-grade/topic/${NON_EXISTENT_UUID}/sheet`, { headers }),
        request.get(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { headers }),
        request.put(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}`, { data: sampleBody, headers }),
        request.post(`${apiUrl}/advisor-grade/sheet/${NON_EXISTENT_UUID}/submit`, { data: sampleBody, headers }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        const json = await res.json();
        expect(json.code).toBe(2001);
        expect(json.message).toBe('Bạn không có quyền truy cập (access denied)');
      }

      expect(await getDbEvaluationSheetCount()).toBe(sheetCountBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(token, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${GUIDING_EVALUATION_PATH}`);
        await expect(page.getByRole('columnheader', { name: 'ĐIỂM HƯỚNG DẪN' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_097.title, { annotation: TC_SEC_097.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const supEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, supEmail);
      const otherTopicPublicId = await findOtherTopicPublicIdForSupervisor(supEmail);
      expect(otherTopicPublicId).toBeTruthy();

      const sheetCountBefore = await getDbEvaluationSheetCount();

      const openRes = await request.post(`${apiUrl}/advisor-grade/topic/${otherTopicPublicId}/sheet`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(openRes.status()).toBe(403);
      const openJson = await openRes.json();
      expect(openJson.code).toBe(2001);
      expect(openJson.message).toBe('Bạn không có quyền truy cập (access denied)');
      expect(openJson.data).toBeUndefined();

      expect(await getDbEvaluationSheetCount()).toBe(sheetCountBefore);
    });
  });
});
