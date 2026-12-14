import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import {
  buildAccessTokenCookie,
  getApiBaseUrl,
  loginPostman,
} from '../../../support/api';
import { dbSelect } from '../../../support/db';
import { defineItc, defineItcSec } from '../../../support/integration-test-case';

const LECTURER_URL = 'http://localhost:5173';
const GRADING_CONFIG_PATH = '/department/grading-config';

type EvaluationType = 'ADVISOR' | 'EXAMINER' | 'COUNCIL';

interface SemesterApiItem {
  publicId: string;
  name: string;
  academicYear: string;
  term: string;
  startDate: string;
  endDate: string;
  status: string;
  statusCode: 'UPCOMING' | 'ONGOING' | 'COMPLETED';
}

interface TemplateDetailApi {
  publicId: string;
  name: string;
  type: EvaluationType;
  displayStatus: 'DRAFT' | 'SCHEDULED' | 'ACTIVE' | 'EXPIRED';
  version: number;
  totalWeight: number;
  criteriaCount: number;
  canEdit: boolean;
  canApply: boolean;
  applyBlockedReason: string | null;
  canChangeFromSemester: boolean;
  canChangeToSemester: boolean;
  canCancelApply: boolean;
  canDelete: boolean;
  groups: Array<{
    publicId: string;
    displayOrder: number;
    name: string;
    totalWeight: number;
    maxScore: number;
    criteria: Array<{
      publicId: string;
      displayOrder: number;
      name: string;
      weight: number;
      maxScore: number;
    }>;
  }>;
}

function getRoleEmail(envVar: string): string {
  const email = process.env[envVar]?.trim();
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

function makeUniqueTag(): string {
  return `${Date.now().toString().slice(-6)}_${Math.floor(10 + Math.random() * 90)}`;
}

// =============================================================================
// DB READ-ONLY HELPERS (SELECT ONLY via support/db.ts)
// =============================================================================

async function getDbTemplateCountByType(type: EvaluationType): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total FROM evaluation_template WHERE type = ?`,
    [type],
  );
  return Number(rows[0].total);
}

async function getDbTotalTemplateCount(): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total FROM evaluation_template`,
  );
  return Number(rows[0].total);
}

async function findDbTemplateByName(name: string) {
  return dbSelect<{
    id: number;
    name: string;
    type: EvaluationType;
    fromSemesterId: number | null;
    toSemesterId: number | null;
    version: number;
    createdByEmail: string | null;
    updatedByEmail: string | null;
  }>(
    `SELECT t.id AS id,
            t.name AS name,
            t.type AS type,
            t.from_semester_id AS fromSemesterId,
            t.to_semester_id AS toSemesterId,
            t.version AS version,
            cb.email AS createdByEmail,
            ub.email AS updatedByEmail
       FROM evaluation_template t
       LEFT JOIN account cb ON cb.id = t.created_by
       LEFT JOIN account ub ON ub.id = t.updated_by
      WHERE t.name = ?
      ORDER BY t.id DESC`,
    [name],
  );
}

async function findDbGroupsAndCriteriaByTemplateId(templateId: number) {
  const groups = await dbSelect<{
    id: number;
    displayOrder: number;
    name: string;
  }>(
    `SELECT id, display_order AS displayOrder, name
       FROM evaluation_criteria_group
      WHERE template_id = ?
      ORDER BY display_order ASC`,
    [templateId],
  );

  const criteria = await dbSelect<{
    id: number;
    groupId: number;
    displayOrder: number;
    name: string;
    weight: string;
  }>(
    `SELECT c.id AS id,
            c.criteria_group_id AS groupId,
            c.display_order AS displayOrder,
            c.name AS name,
            c.weight AS weight
       FROM evaluation_criteria c
       JOIN evaluation_criteria_group g ON g.id = c.criteria_group_id
      WHERE g.template_id = ?
      ORDER BY g.display_order ASC, c.display_order ASC`,
    [templateId],
  );

  return { groups, criteria };
}

async function findDbSemesterByName(name: string) {
  const rows = await dbSelect<{
    id: number;
    name: string;
    status: string;
    advisorTemplateId: number | null;
    examinerTemplateId: number | null;
    councilTemplateId: number | null;
  }>(
    `SELECT id,
            name,
            status,
            advisor_template_id AS advisorTemplateId,
            examiner_template_id AS examinerTemplateId,
            council_template_id AS councilTemplateId
       FROM semester
      WHERE name = ?`,
    [name],
  );
  return rows[0] ?? null;
}

// =============================================================================
// API SETUP & CLEANUP HELPERS
// =============================================================================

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

async function createTemplateViaApi(
  request: APIRequestContext,
  token: string,
  opts: { type: EvaluationType; name: string },
): Promise<string> {
  const apiUrl = getApiBaseUrl();
  const res = await request.post(`${apiUrl}/evaluation-template`, {
    data: opts,
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  const json = await res.json();
  expect(json.code).toBe(1000);
  expect(json.data).toBeTruthy();
  return json.data as string;
}

async function getTemplateDetailViaApi(
  request: APIRequestContext,
  token: string,
  publicId: string,
): Promise<TemplateDetailApi> {
  const apiUrl = getApiBaseUrl();
  const res = await request.get(`${apiUrl}/evaluation-template/${publicId}`, {
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  const json = await res.json();
  expect(json.code).toBe(1000);
  return json.data as TemplateDetailApi;
}

async function saveValidTreeViaApi(
  request: APIRequestContext,
  token: string,
  publicId: string,
  name: string,
  version: number,
  groups?: Array<{
    publicId: string | null;
    name: string;
    criteria: Array<{ publicId: string | null; name: string; weight: number }>;
  }>,
): Promise<void> {
  const apiUrl = getApiBaseUrl();
  const res = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
    data: {
      name,
      version,
      groups: groups ?? [
        {
          publicId: null,
          name: 'Nội dung chuyên môn',
          criteria: [
            { publicId: null, name: 'Phân tích và thiết kế hệ thống', weight: 60 },
          ],
        },
        {
          publicId: null,
          name: 'Trình bày báo cáo',
          criteria: [
            { publicId: null, name: 'Hình thức và bố cục quyển báo cáo', weight: 40 },
          ],
        },
      ],
    },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  expect((await res.json()).code).toBe(1000);
}

async function applyTemplateViaApi(
  request: APIRequestContext,
  token: string,
  publicId: string,
  fromSemesterId: string,
  toSemesterId: string | null,
): Promise<void> {
  const apiUrl = getApiBaseUrl();
  const res = await request.post(`${apiUrl}/evaluation-template/${publicId}/apply`, {
    data: { fromSemesterId, toSemesterId },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  expect((await res.json()).code).toBe(1000);
}

// Dọn mọi rubric do test tạo: hủy áp dụng trước (nếu đang/sắp áp dụng) rồi xóa cứng
async function cleanupTemplatesByPrefixOrIds(
  request: APIRequestContext,
  trackedIds: string[],
  trackedNames: string[],
): Promise<void> {
  if (trackedIds.length === 0 && trackedNames.length === 0) return;
  const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
  const { token } = await loginPostman(request, headEmail);
  const apiUrl = getApiBaseUrl();

  const idsToDelete = new Set<string>(trackedIds);

  if (trackedNames.length > 0) {
    for (const type of ['ADVISOR', 'EXAMINER', 'COUNCIL'] as EvaluationType[]) {
      const listRes = await request.get(`${apiUrl}/evaluation-template`, {
        params: { type },
        headers: { Cookie: `access_token=${token}` },
      });
      if (!listRes.ok()) continue;
      const items = ((await listRes.json()).data ?? []) as Array<{
        publicId: string;
        name: string;
      }>;
      for (const item of items) {
        if (trackedNames.some((n) => item.name === n || item.name.startsWith(n))) {
          idsToDelete.add(item.publicId);
        }
      }
    }
  }

  for (const publicId of idsToDelete) {
    // Nếu đang ở trạng thái SCHEDULED / ACTIVE thì hủy áp dụng để đưa về DRAFT trước khi xóa
    await request.post(`${apiUrl}/evaluation-template/${publicId}/cancel-apply`, {
      headers: { Cookie: `access_token=${token}` },
    });
    await request.delete(`${apiUrl}/evaluation-template/${publicId}`, {
      headers: { Cookie: `access_token=${token}` },
    });
  }
}

async function openGradingConfigPage(page: Page) {
  const apiUrl = getApiBaseUrl();
  const listPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      new URL(res.url()).pathname === '/evaluation-template' &&
      new URL(res.url()).searchParams.get('type') === 'ADVISOR' &&
      res.request().method() === 'GET',
  );
  const semesterRubricPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      /^\/semester\/[^/]+\/evaluation-template$/.test(new URL(res.url()).pathname) &&
      res.request().method() === 'GET',
  );
  await page.goto(`${LECTURER_URL}${GRADING_CONFIG_PATH}`);
  const [listRes, semesterRubricRes] = await Promise.all([listPromise, semesterRubricPromise]);
  return { listRes, semesterRubricRes };
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC001 .. ITC016)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'View Rubric Repository And Semester Assignment',
  description: 'Verify that a Head of Major opens the Score Configuration page, switches across the 3 rubric role tabs, and loads rubric lists and semester assignments matching the database',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Navigate to "/department/grading-config".\n'
           + '3. Switch to the "Phản biện" tab and then the "Hội đồng" tab.',
  expected: '1. The APIs GET /evaluation-template?type=ADVISOR and GET /semester/{semesterId}/evaluation-template return HTTP 200 with code = 1000.\n'
          + '2. Switching to "Phản biện" calls GET /evaluation-template?type=EXAMINER and switching to "Hội đồng" calls GET /evaluation-template?type=COUNCIL, both returning HTTP 200 with code = 1000.\n'
          + '3. Each list length matches the number of rubrics of that evaluation type in the database, and the page displays the 3 role tabs, semester selectors ("Năm học", "Học kỳ"), and "Tạo mới" button.',
  precondition: '1. An active Head of Major account exists in the system.\n'
              + '2. At least one ongoing semester exists in the system.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Create Draft Rubric',
  description: 'Verify that a Head of Major creates a new Draft rubric via the inline row with surrounding spaces normalized and immediately opens its detail dialog',
  procedure: '1. Log in as a Head of Major and open "/department/grading-config".\n'
           + '2. Click "Tạo mới", enter a rubric name with leading and trailing spaces in "Tên mẫu rubric mới", and click "Lưu".',
  expected: '1. The API POST /evaluation-template returns HTTP 200 with code = 1000, message "Thêm mới thành công", and a new publicId.\n'
          + '2. The UI displays toast "Đã tạo bản nháp <trimmed name>" and automatically loads GET /evaluation-template/{publicId} to open the detail dialog.\n'
          + '3. The database stores the new rubric with trimmed name, type ADVISOR, null from_semester_id and to_semester_id, version = 0, and created_by / updated_by set to the Head of Major.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC003 = defineItc({
  id: 'ITC003',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Create Draft Rubric',
  description: 'Verify that creating a rubric rejects empty or whitespace-only names, names exceeding 255 characters, and null evaluation type without writing to the database',
  procedure: '1. Log in as a Head of Major and open "/department/grading-config".\n'
           + '2. Click "Tạo mới", leave "Tên mẫu rubric mới" blank (and then enter whitespace only), and click "Lưu".\n'
           + '3. Send POST /evaluation-template with blank name, a 256-character name, and null type.',
  expected: '1. The inline form displays "Tên rubric không được để trống" and prevents creating an empty rubric.\n'
          + '2. The API POST /evaluation-template returns HTTP 400 with code = 4000 and exact messages "Tên rubric không được để trống", "Tên rubric tối đa 255 ký tự", and "Vui lòng chọn loại phiếu chấm".\n'
          + '3. No new rubric record is inserted into the database.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC004 = defineItc({
  id: 'ITC004',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Edit Rubric Criteria Tree',
  description: 'Verify that a Head of Major edits a Draft rubric name and criteria tree totaling 100% weight and persists groups, criteria, display order, and bumped version to the database',
  procedure: '1. Log in as a Head of Major and open an empty Draft rubric on "/department/grading-config".\n'
           + '2. Update "Tên mẫu rubric", add 2 criteria groups with criteria weights 60% and 40% (total 100%), and click "Lưu".',
  expected: '1. The API PUT /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and message "Cập nhật thành công".\n'
          + '2. The UI displays toast "Đã lưu các thay đổi của rubric", shows "Tổng trọng số: 100%", computes max scores (6 điểm, 4 điểm, 10 điểm), and enables the "Áp dụng" button.\n'
          + '3. The database stores the updated rubric name with version = 1 and saves 2 criteria groups and 2 criteria with matching display_order and weight.',
  precondition: '1. An active Head of Major account and an empty Draft rubric exist in the system.',
});

const ITC005 = defineItc({
  id: 'ITC005',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Edit Rubric Criteria Tree',
  description: 'Verify that a Draft rubric can be saved incomplete (weight under 100% or after deleting criteria/groups), blocks applying with a clear reason, and removes deleted items from the database',
  procedure: '1. Log in as a Head of Major and open a Draft rubric that has 2 groups totaling 100%.\n'
           + '2. Delete a criterion via "Xóa tiêu chí 2.1" and delete the second group via "Xóa nhóm 2", change the remaining criterion weight to 70%, and click "Lưu".\n'
           + '3. Attempt to apply the incomplete Draft via POST /evaluation-template/{publicId}/apply.',
  expected: '1. The API PUT /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and reloads the detail with totalWeight = 70, canApply = false, and applyBlockedReason "Tổng trọng số hiện là 70%, cần đúng 100%".\n'
          + '2. The "Áp dụng" button is disabled in the detail dialog and the table row shows a warning indicator; deleted group and criterion are removed from the database.\n'
          + '3. Direct POST /evaluation-template/{publicId}/apply returns HTTP 400 with code = 3103 and message "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí".',
  precondition: '1. An active Head of Major account and a Draft rubric with 2 groups exist in the system.',
});

const ITC006 = defineItc({
  id: 'ITC006',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Edit Rubric Criteria Tree',
  description: 'Verify that saving a rubric rejects empty group/criterion names, invalid criterion weights, foreign or duplicate tree item IDs, and non-existent rubric IDs without altering the database',
  procedure: '1. Log in as a Head of Major and open a Draft rubric detail dialog.\n'
           + '2. Add a group with a criterion of weight 0 and click "Lưu", then enter weight 105 (over 100%) and click "Lưu".\n'
           + '3. Send PUT /evaluation-template/{publicId} with invalid weights (0 and 12.345), empty group name, a foreign group publicId, and a non-existent rubric publicId.',
  expected: '1. The UI blocks saving with inline errors "Trọng số tiêu chí phải lớn hơn 0%" and "Trọng số tiêu chí tối đa 100%".\n'
          + '2. The API PUT /evaluation-template/{publicId} returns HTTP 400 code = 4000 for invalid weights ("Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân") and empty group name ("Tên nhóm tiêu chí không được để trống"), HTTP 400 code = 3113 for invalid tree item IDs ("Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng"), and HTTP 404 code = 3101 for a non-existent rubric ("Không tìm thấy rubric chấm điểm").\n'
          + '3. The rubric version and criteria tree in the database remain unchanged.',
  precondition: '1. An active Head of Major account and a Draft rubric exist in the system.',
});

const ITC007 = defineItc({
  id: 'ITC007',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Edit Rubric Criteria Tree',
  description: 'Verify optimistic locking returns HTTP 409 code 3109 when saving a stale rubric version and prompts the user to reload the latest server data',
  procedure: '1. Log in as a Head of Major and open a Draft rubric detail dialog (loaded at version = 0).\n'
           + '2. Concurrently update the same rubric via PUT /evaluation-template/{publicId} so its database version increments to 1.\n'
           + '3. Edit the rubric name in the still-open UI dialog and click "Lưu", then click "Tải lại" in the conflict confirmation dialog.',
  expected: '1. The stale PUT /evaluation-template/{publicId} returns HTTP 409 with code = 3109 and message "Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu".\n'
          + '2. The UI opens the confirmation dialog "Rubric vừa được người khác cập nhật" without overwriting the database.\n'
          + '3. Clicking "Tải lại" refetches GET /evaluation-template/{publicId} and displays the latest saved rubric name from the database.',
  precondition: '1. An active Head of Major account and a Draft rubric exist in the system.',
});

const ITC008 = defineItc({
  id: 'ITC008',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Clone Rubric',
  description: 'Verify that cloning a rubric creates a new Draft copy with "(bản sao)" suffix and identical criteria tree, and cloning a non-existent ID returns HTTP 404 code 3101',
  procedure: '1. Log in as a Head of Major and open "/department/grading-config".\n'
           + '2. Open the "Thao tác khác" menu on a rubric containing groups and criteria, and click "Nhân bản".\n'
           + '3. Call POST /evaluation-template/{publicId}/clone with a non-existent UUID.',
  expected: '1. The API POST /evaluation-template/{publicId}/clone returns HTTP 200 with code = 1000, message "Nhân bản thành công", and the cloned rubric publicId.\n'
          + '2. The UI displays toast "Đã nhân bản <source name> thành bản nháp mới" and opens the cloned rubric detail popup named "<source name> (bản sao)".\n'
          + '3. The database contains the new Draft rubric (null semester range) with copied groups and criteria matching the source order and weights.\n'
          + '4. Cloning a non-existent UUID returns HTTP 404 with code = 3101 and message "Không tìm thấy rubric chấm điểm".',
  precondition: '1. An active Head of Major account and a source rubric with groups and criteria exist in the system.',
});

const ITC009 = defineItc({
  id: 'ITC009',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Delete Draft Rubric',
  description: 'Verify that deleting a Draft rubric removes the rubric and its criteria tree from the database, and deleting a non-existent ID returns HTTP 404 code 3101',
  procedure: '1. Log in as a Head of Major and open "/department/grading-config".\n'
           + '2. Open the "Thao tác khác" menu on a Draft rubric, click "Xóa", and confirm "Xóa" in the "Xóa bản nháp rubric" dialog.\n'
           + '3. Call DELETE /evaluation-template/{publicId} with the deleted UUID.',
  expected: '1. The API DELETE /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and message "Xóa thành công".\n'
          + '2. The UI displays toast "Đã xóa <rubric name>", closes the confirmation dialog, and removes the row from the table.\n'
          + '3. The database removes the rubric along with all its groups and criteria.\n'
          + '4. Calling DELETE on a non-existent UUID returns HTTP 404 with code = 3101 and message "Không tìm thấy rubric chấm điểm".',
  precondition: '1. An active Head of Major account and a Draft rubric with groups and criteria exist in the system.',
});

const ITC010 = defineItc({
  id: 'ITC010',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Apply Draft Rubric',
  description: 'Verify applying a valid Draft rubric from an ongoing semester with open-ended end semester previews affected semesters, activates the rubric, and syncs semester foreign keys',
  procedure: '1. Log in as a Head of Major, open a valid Draft ADVISOR rubric (total weight 100%), and click "Áp dụng".\n'
           + '2. Click "Xác nhận áp dụng" without selecting "Từ kỳ" to verify validation.\n'
           + '3. Select the ongoing semester in "Từ kỳ", keep "Đến kỳ" as "Chưa xác định", review the preview, and click "Xác nhận áp dụng".',
  expected: '1. Submitting without "Từ kỳ" shows inline error "Vui lòng chọn Từ kỳ".\n'
          + '2. Selecting "Từ kỳ" calls GET /evaluation-template/{publicId}/apply-preview returning HTTP 200 with code = 1000 and listing the ongoing and upcoming semesters in assignedSemesters.\n'
          + '3. Confirming calls POST /evaluation-template/{publicId}/apply returning HTTP 200 with code = 1000 and message "Áp dụng thành công"; the UI shows toast "Đã áp dụng <rubric name>" and updates status to "Đang áp dụng".\n'
          + '4. The database sets from_semester_id, leaves to_semester_id null, and assigns advisor_template_id on the ongoing and upcoming semesters; the semester rubric card displays "Đang áp dụng: <rubric name>".',
  precondition: '1. An active Head of Major account, an ongoing semester, an upcoming semester, and a valid Draft ADVISOR rubric exist with no overlapping applied ADVISOR rubric.',
});

const ITC011 = defineItc({
  id: 'ITC011',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Apply Draft Rubric',
  description: 'Verify applying a valid Draft rubric solely to an upcoming semester sets status to SCHEDULED, links only that semester, and prevents deletion',
  procedure: '1. Log in as a Head of Major, switch to the "Phản biện" tab, open a valid Draft EXAMINER rubric, and click "Áp dụng".\n'
           + '2. Select the upcoming semester for both "Từ kỳ" and "Đến kỳ", review the preview, and click "Xác nhận áp dụng".\n'
           + '3. Close the detail dialog, inspect the "Thao tác khác" menu on the applied row, and send DELETE /evaluation-template/{publicId}.',
  expected: '1. The APIs GET /apply-preview and POST /apply return HTTP 200 with code = 1000 and message "Áp dụng thành công".\n'
          + '2. The rubric status becomes "Sắp áp dụng" (SCHEDULED); in the database only the upcoming semester has examiner_template_id linked while the ongoing semester stays null.\n'
          + '3. The "Xóa" item is not shown in the "Thao tác khác" menu, and direct DELETE returns HTTP 409 with code = 3107 and message "Chỉ được xóa hoặc áp dụng rubric Nháp".',
  precondition: '1. An active Head of Major account, an ongoing semester, an upcoming semester, and a valid Draft EXAMINER rubric exist.',
});

const ITC012 = defineItc({
  id: 'ITC012',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Apply Draft Rubric',
  description: 'Verify applying a Draft rubric rejects overlapping semester ranges (R3) with HTTP 409 code 3125 and rejects toSemester before fromSemester (R2) with HTTP 400 code 3124',
  procedure: '1. Seed an applied COUNCIL rubric covering the ongoing and upcoming semesters, plus a second valid Draft COUNCIL rubric.\n'
           + '2. Open the second Draft COUNCIL rubric on "/department/grading-config", click "Áp dụng", and select the ongoing semester in "Từ kỳ".\n'
           + '3. Send direct POST /evaluation-template/{publicId}/apply with the overlapping range, and with toSemester earlier than fromSemester.',
  expected: '1. The preview API GET /apply-preview returns HTTP 409 with code = 3125 and message containing "Khoảng học kỳ bị trùng với rubric", displayed inline in the dialog with "Xác nhận áp dụng" disabled.\n'
          + '2. Direct POST /apply with the overlapping range returns HTTP 409 with code = 3125; direct POST /apply with toSemester earlier than fromSemester returns HTTP 400 with code = 3124 and message "\\"Đến kỳ\\" không được bắt đầu trước \\"Từ kỳ\\"".\n'
          + '3. The second rubric remains a Draft (from_semester_id null) in the database.',
  precondition: '1. An active Head of Major account, an ongoing semester, an upcoming semester, one applied COUNCIL rubric, and one valid Draft COUNCIL rubric exist.',
});

const ITC013 = defineItc({
  id: 'ITC013',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Edit Applied Rubric Without Sheets',
  description: 'Verify an applied rubric without evaluation sheets blocks saving invalid weights (not 100%) and succeeds when saving valid edits totaling 100%',
  procedure: '1. Seed an applied SCHEDULED or ACTIVE rubric with zero evaluation sheets.\n'
           + '2. Open its detail dialog, change a criterion weight so total weight becomes 90% instead of 100%, and click "Lưu".\n'
           + '3. Call PUT /evaluation-template/{publicId} directly with total weight 90%.\n'
           + '4. Update the rubric name and adjust criteria weights to 50% + 50% = 100%, then click "Lưu".',
  expected: '1. The UI blocks saving 90% with inline error "Tổng trọng số (90%) phải bằng 100%", and direct PUT returns HTTP 400 with code = 3103 and message "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí".\n'
          + '2. Saving valid edits totaling 100% calls PUT /evaluation-template/{publicId} returning HTTP 200 with code = 1000 and message "Cập nhật thành công", showing toast "Đã lưu các thay đổi của rubric".\n'
          + '3. The database stores the new rubric name and 50%/50% weights with an incremented version.',
  precondition: '1. An active Head of Major account and an applied rubric with zero evaluation sheets exist.',
});

const ITC014 = defineItc({
  id: 'ITC014',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Change Applied Semester Range',
  description: 'Verify narrowing the applied semester range previews released semesters, clears the released semester link in the database, and rejects invalid status or overlapping ranges',
  procedure: '1. Seed an ACTIVE ADVISOR rubric applied from the ongoing semester with open-ended end semester (covering both ongoing and upcoming semesters).\n'
           + '2. Open the rubric detail dialog, click "Sửa kỳ áp dụng", select the ongoing semester in "Đến kỳ", review the preview, and click "Lưu kỳ áp dụng".\n'
           + '3. Send PATCH /evaluation-template/{draftId}/semester-range on a Draft rubric.',
  expected: '1. Selecting the ongoing semester as "Đến kỳ" calls GET /apply-preview returning HTTP 200 with the upcoming semester in releasedSemesters, and the dialog displays "Các học kỳ sẽ không còn rubric: <upcoming semester>".\n'
          + '2. Confirming calls PATCH /evaluation-template/{publicId}/semester-range returning HTTP 200 with code = 1000 and message "Cập nhật thành công"; the UI displays toast "Đã cập nhật kỳ áp dụng của <rubric name>".\n'
          + '3. The database sets to_semester_id to the ongoing semester, clears advisor_template_id to null on the upcoming semester, and keeps the ongoing semester linked.\n'
          + '4. Calling PATCH /semester-range on a Draft rubric returns HTTP 409 with code = 3127 and message "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng".',
  precondition: '1. An active Head of Major account, an ongoing semester, an upcoming semester, and an open-ended ACTIVE rubric with zero sheets exist.',
});

const ITC015 = defineItc({
  id: 'ITC015',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'Cancel Apply Rubric',
  description: 'Verify cancelling an applied rubric without sheets previews released semesters, reverts the rubric to Draft, clears semester links, and rejects cancelling a Draft rubric',
  procedure: '1. Seed an applied rubric without sheets covering the ongoing semester.\n'
           + '2. Open its detail dialog on "/department/grading-config", click "Hủy áp dụng", verify the preview message in "Hủy áp dụng rubric", and click confirm "Hủy áp dụng".\n'
           + '3. Send POST /evaluation-template/{publicId}/cancel-apply again while the rubric is now Draft.',
  expected: '1. Opening the dialog calls GET /cancel-apply-preview returning HTTP 200 listing affected semesters in releasedSemesters and displays them in the confirmation text.\n'
          + '2. Confirming calls POST /cancel-apply returning HTTP 200 with code = 1000 and message "Hủy áp dụng thành công"; the UI displays toast "Đã hủy áp dụng <rubric name>, rubric trở về bản nháp" and status changes to "Nháp".\n'
          + '3. The database clears from_semester_id and to_semester_id to null and clears the corresponding semester template foreign key to null; the semester card displays "Học kỳ này chưa có rubric ...".\n'
          + '4. Calling POST /cancel-apply on a Draft rubric returns HTTP 409 with code = 3127.',
  precondition: '1. An active Head of Major account and an applied rubric with zero evaluation sheets exist.',
});

const ITC016 = defineItc({
  id: 'ITC016',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  fn: 'View Rubric Applied To Semester',
  description: 'Verify the semester rubric card displays applied rubrics per evaluation type, opens the detail popup when clicked, and handles non-existent semester IDs with HTTP 404 code 4041',
  procedure: '1. Seed an applied ADVISOR rubric for the ongoing semester while keeping EXAMINER unassigned.\n'
           + '2. Open "/department/grading-config", verify the "Rubric áp dụng cho học kỳ" card shows the applied ADVISOR rubric, click its name to open the detail popup, then switch to "Phản biện" to verify the unassigned notice.\n'
           + '3. Call GET /semester/{nonExistentId}/evaluation-template.',
  expected: '1. The API GET /semester/{semesterId}/evaluation-template returns HTTP 200 with code = 1000 containing all 3 evaluation types (ADVISOR with template info, EXAMINER and COUNCIL null).\n'
          + '2. Clicking the rubric name in the card calls GET /evaluation-template/{publicId} and opens the detail dialog; switching to "Phản biện" displays "Học kỳ này chưa có rubric Phản biện. Hãy áp dụng một rubric có khoảng kỳ chứa học kỳ này.".\n'
          + '3. Calling GET /semester/{nonExistentId}/evaluation-template returns HTTP 404 with code = 4041 and message "Không tìm thấy học kỳ yêu cầu".',
  precondition: '1. An active Head of Major account, an ongoing semester, and an applied ADVISOR rubric exist.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-086 .. TC-SEC-091)
// =============================================================================

const TC_SEC_086 = defineItcSec({
  id: 'TC-SEC-086',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'An unauthenticated user opens the Score Configuration page and calls rubric configuration APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/department/grading-config" and call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, GET /apply-preview, GET /cancel-apply-preview, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template',
  then: 'All API endpoints return HTTP 401 with code = 2000 and leak no rubric data; the browser redirects to "/login" and displays no rubric management UI',
});

const TC_SEC_087 = defineItcSec({
  id: 'TC-SEC-087',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'A logged-out Head of Major token is reused to access rubric configuration endpoints',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token',
  when: 'Call GET /evaluation-template, POST /evaluation-template, DELETE /evaluation-template/{id}, POST /evaluation-template/{id}/apply, and GET /semester/{id}/evaluation-template with the logged-out access_token cookie',
  then: 'All endpoints return HTTP 401 with code = 2000 and neither return nor modify rubric data in the database',
});

const TC_SEC_088 = defineItcSec({
  id: 'TC-SEC-088',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'A forged or tampered access_token cookie is sent to rubric configuration endpoints',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The client holds a malformed access_token cookie with an invalid JWT signature',
  when: 'Call GET /evaluation-template, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /apply, and GET /semester/{id}/evaluation-template with the tampered token',
  then: 'All endpoints return HTTP 401 with code = 2000 and return no rubric data',
});

const TC_SEC_089 = defineItcSec({
  id: 'TC-SEC-089',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'A Student attempts to open "/department/grading-config" or call rubric configuration APIs',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in as an active Student without role HEAD_OF_MAJOR',
  when: 'Call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template as Student, and open "/department/grading-config"',
  then: 'All API endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI displays no rubric management screen',
});

const TC_SEC_090 = defineItcSec({
  id: 'TC-SEC-090',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'A Supervisor without HEAD_OF_MAJOR role attempts to open "/department/grading-config" or call rubric configuration APIs',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in as an active Supervisor without role HEAD_OF_MAJOR',
  when: 'Call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template as Supervisor, and open "/department/grading-config"',
  then: 'All API endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI redirects away from "/department/grading-config" without displaying rubric controls',
});

const TC_SEC_091 = defineItcSec({
  id: 'TC-SEC-091',
  feature: 'score_config',
  module: 'ScoreConfigManagement',
  sheet: 'ScoreConfigManagement',
  scenario: 'An Admin without HEAD_OF_MAJOR role opens "/department/grading-config" and calls rubric configuration APIs',
  roleSession: 'Admin (ADMIN), logged in',
  technique: 'EP',
  given: 'Logged in as an active Admin without role HEAD_OF_MAJOR',
  when: 'Open "/department/grading-config" and call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /apply, and GET /semester/{id}/evaluation-template as Admin',
  then: 'All API endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and the UI displays no rubric data (shows "Không tải được danh sách rubric." and "Không tải được rubric của học kỳ.")',
});

// =============================================================================
// TEST SUITE EXECUTION
// =============================================================================

const trackedTemplateIds: string[] = [];
const trackedTemplateNames: string[] = [];

test.afterEach(async ({ request }) => {
  const ids = trackedTemplateIds.splice(0, trackedTemplateIds.length);
  const names = trackedTemplateNames.splice(0, trackedTemplateNames.length);
  await cleanupTemplatesByPrefixOrIds(request, ids, names);
});

test.describe('Score Configuration Management (Head of Major)', () => {
  test.describe('Head of Major functional flows', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page }) => {
      const apiUrl = getApiBaseUrl();
      const dbAdvisorCount = await getDbTemplateCountByType('ADVISOR');
      const dbExaminerCount = await getDbTemplateCountByType('EXAMINER');
      const dbCouncilCount = await getDbTemplateCountByType('COUNCIL');

      const { listRes, semesterRubricRes } = await openGradingConfigPage(page);
      expect(listRes.status()).toBe(200);
      const advisorJson = await listRes.json();
      expect(advisorJson.code).toBe(1000);
      expect((advisorJson.data ?? []).length).toBe(dbAdvisorCount);

      expect(semesterRubricRes.status()).toBe(200);
      const semRubricJson = await semesterRubricRes.json();
      expect(semRubricJson.code).toBe(1000);
      expect((semRubricJson.data ?? []).length).toBe(3);

      await expect(page.getByRole('tab', { name: 'Hướng dẫn' })).toBeVisible();
      await expect(page.getByRole('tab', { name: 'Phản biện' })).toBeVisible();
      await expect(page.getByRole('tab', { name: 'Hội đồng' })).toBeVisible();
      await expect(page.getByRole('button', { name: 'Tạo mới' })).toBeVisible();
      await expect(page.getByLabel('Năm học', { exact: true })).toBeVisible();
      await expect(page.getByLabel('Học kỳ', { exact: true })).toBeVisible();

      // Chuyển sang tab Phản biện -> GET /evaluation-template?type=EXAMINER
      const examinerPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/evaluation-template' &&
          new URL(res.url()).searchParams.get('type') === 'EXAMINER',
      );
      await page.getByRole('tab', { name: 'Phản biện' }).click();
      const examinerRes = await examinerPromise;
      expect(examinerRes.status()).toBe(200);
      const examinerJson = await examinerRes.json();
      expect(examinerJson.code).toBe(1000);
      expect((examinerJson.data ?? []).length).toBe(dbExaminerCount);

      // Chuyển sang tab Hội đồng -> GET /evaluation-template?type=COUNCIL
      const councilPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/evaluation-template' &&
          new URL(res.url()).searchParams.get('type') === 'COUNCIL',
      );
      await page.getByRole('tab', { name: 'Hội đồng' }).click();
      const councilRes = await councilPromise;
      expect(councilRes.status()).toBe(200);
      const councilJson = await councilRes.json();
      expect(councilJson.code).toBe(1000);
      expect((councilJson.data ?? []).length).toBe(dbCouncilCount);
    });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ page }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const tag = makeUniqueTag();
      const trimmedName = `E2E Rubric Nháp ${tag}`;
      const rawInput = `   ${trimmedName}   `;
      trackedTemplateNames.push(trimmedName);

      await openGradingConfigPage(page);
      await page.getByRole('button', { name: 'Tạo mới' }).click();
      const nameInput = page.getByLabel('Tên mẫu rubric mới');
      await expect(nameInput).toBeVisible();
      await nameInput.fill(rawInput);

      const postPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/evaluation-template' &&
          res.request().method() === 'POST',
      );
      const detailPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          /^\/evaluation-template\/[^/]+$/.test(new URL(res.url()).pathname) &&
          res.request().method() === 'GET',
      );

      await page.locator('tbody tr').first().getByRole('button', { name: 'Lưu' }).click();
      const postRes = await postPromise;
      expect(postRes.status()).toBe(200);
      expect(postRes.request().postDataJSON()).toEqual({ type: 'ADVISOR', name: trimmedName });
      const postJson = await postRes.json();
      expect(postJson.code).toBe(1000);
      expect(postJson.message).toBe('Thêm mới thành công');
      expect(postJson.data).toBeTruthy();
      trackedTemplateIds.push(postJson.data as string);

      const detailRes = await detailPromise;
      expect(detailRes.status()).toBe(200);
      expect((await detailRes.json()).code).toBe(1000);

      await expect(page.getByText(`Đã tạo bản nháp ${trimmedName}`)).toBeVisible();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();
      await expect(detailDialog.getByLabel('Tên mẫu rubric')).toHaveValue(trimmedName);

      // Đối chiếu DB: tên đã cắt khoảng trắng, Nháp (from/to null), version = 0, người tạo/sửa là TBM
      const dbRows = await findDbTemplateByName(trimmedName);
      expect(dbRows.length).toBe(1);
      expect(dbRows[0].type).toBe('ADVISOR');
      expect(dbRows[0].fromSemesterId).toBeNull();
      expect(dbRows[0].toSemesterId).toBeNull();
      expect(Number(dbRows[0].version)).toBe(0);
      expect(dbRows[0].createdByEmail).toBe(headEmail);
      expect(dbRows[0].updatedByEmail).toBe(headEmail);
    });

    test(ITC003.title, { annotation: ITC003.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const countBefore = await getDbTotalTemplateCount();

      await openGradingConfigPage(page);
      await page.getByRole('button', { name: 'Tạo mới' }).click();
      const nameInput = page.getByLabel('Tên mẫu rubric mới');
      const saveRowBtn = page.locator('tbody tr').first().getByRole('button', { name: 'Lưu' });

      // Để trống tên -> FE chặn bằng zod
      await saveRowBtn.click();
      await expect(page.getByText('Tên rubric không được để trống')).toBeVisible();

      // Chỉ nhập khoảng trắng -> FE vẫn chặn
      await nameInput.fill('     ');
      await saveRowBtn.click();
      await expect(page.getByText('Tên rubric không được để trống')).toBeVisible();

      // Kiểm tra server-side validation qua POST /evaluation-template
      const blankRes = await request.post(`${apiUrl}/evaluation-template`, {
        data: { type: 'ADVISOR', name: '   ' },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(blankRes.status()).toBe(400);
      const blankJson = await blankRes.json();
      expect(blankJson.code).toBe(4000);
      expect(blankJson.message).toBe('Tên rubric không được để trống');

      const longNameRes = await request.post(`${apiUrl}/evaluation-template`, {
        data: { type: 'ADVISOR', name: 'A'.repeat(256) },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(longNameRes.status()).toBe(400);
      const longNameJson = await longNameRes.json();
      expect(longNameJson.code).toBe(4000);
      expect(longNameJson.message).toBe('Tên rubric tối đa 255 ký tự');

      const nullTypeRes = await request.post(`${apiUrl}/evaluation-template`, {
        data: { type: null, name: 'Rubric thiếu loại' },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(nullTypeRes.status()).toBe(400);
      const nullTypeJson = await nullTypeRes.json();
      expect(nullTypeJson.code).toBe(4000);
      expect(nullTypeJson.message).toBe('Vui lòng chọn loại phiếu chấm');

      expect(await getDbTotalTemplateCount()).toBe(countBefore);
    });

    test(ITC004.title, { annotation: ITC004.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const initName = `E2E Tree Init ${tag}`;
      const updatedName = `E2E Tree Updated ${tag}`;
      trackedTemplateNames.push(initName, updatedName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: initName });
      trackedTemplateIds.push(publicId);

      await openGradingConfigPage(page);
      const row = page.locator('tbody tr', { hasText: initName });
      await expect(row).toBeVisible();
      await row.getByRole('button', { name: 'Mở' }).click();

      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();

      // Đổi tên và thêm 2 nhóm với trọng số 60% + 40% = 100%
      await detailDialog.getByLabel('Tên mẫu rubric').fill(updatedName);
      await detailDialog.getByRole('button', { name: 'Thêm nhóm tiêu chí đánh giá mới' }).click();
      await detailDialog.getByLabel('Tên nhóm tiêu chí 1').fill('Chuyên môn kỹ thuật');
      await detailDialog.getByRole('button', { name: /Thêm dòng tiêu chí con vào nhóm "Chuyên môn kỹ thuật"/ }).click();
      await detailDialog.getByLabel('Tên tiêu chí 1.1').fill('Xây dựng và cài đặt hệ thống');
      await detailDialog.getByLabel('Trọng số tiêu chí 1.1').fill('60');

      await detailDialog.getByRole('button', { name: 'Thêm nhóm tiêu chí đánh giá mới' }).click();
      await detailDialog.getByLabel('Tên nhóm tiêu chí 2').fill('Báo cáo và thái độ');
      await detailDialog.getByRole('button', { name: /Thêm dòng tiêu chí con vào nhóm "Báo cáo và thái độ"/ }).click();
      await detailDialog.getByLabel('Tên tiêu chí 2.1').fill('Chất lượng quyển báo cáo');
      await detailDialog.getByLabel('Trọng số tiêu chí 2.1').fill('40');

      await expect(detailDialog.getByText('Tổng trọng số: 100%')).toBeVisible();
      await expect(detailDialog.getByText('6 điểm').first()).toBeVisible();
      await expect(detailDialog.getByText('4 điểm').first()).toBeVisible();
      await expect(detailDialog.getByText('10 điểm')).toBeVisible();

      const putPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'PUT',
      );
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      const putJson = await putRes.json();
      expect(putJson.code).toBe(1000);
      expect(putJson.message).toBe('Cập nhật thành công');

      await expect(page.getByText('Đã lưu các thay đổi của rubric')).toBeVisible();
      await expect(detailDialog.getByRole('button', { name: 'Áp dụng', exact: true })).toBeEnabled();

      // Đối chiếu DB: version tăng lên 1, đủ 2 nhóm + 2 tiêu chí đúng thứ tự và trọng số
      const dbRows = await findDbTemplateByName(updatedName);
      expect(dbRows.length).toBe(1);
      expect(Number(dbRows[0].version)).toBe(1);

      const { groups, criteria } = await findDbGroupsAndCriteriaByTemplateId(dbRows[0].id);
      expect(groups.map((g) => ({ order: g.displayOrder, name: g.name }))).toEqual([
        { order: 1, name: 'Chuyên môn kỹ thuật' },
        { order: 2, name: 'Báo cáo và thái độ' },
      ]);
      expect(criteria.map((c) => ({ order: c.displayOrder, name: c.name, weight: Number(c.weight) }))).toEqual([
        { order: 1, name: 'Xây dựng và cài đặt hệ thống', weight: 60 },
        { order: 1, name: 'Chất lượng quyển báo cáo', weight: 40 },
      ]);
    });

    test(ITC005.title, { annotation: ITC005.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const rubricName = `E2E Draft Incomplete ${tag}`;
      trackedTemplateNames.push(rubricName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: rubricName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, rubricName, 0);

      await openGradingConfigPage(page);
      const row = page.locator('tbody tr', { hasText: rubricName });
      await row.getByRole('button', { name: 'Mở' }).click();

      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();

      // Xóa tiêu chí 2.1 qua hộp xác nhận
      await detailDialog.getByRole('button', { name: 'Xóa tiêu chí 2.1' }).click();
      const confirmCritDialog = detailDialog.getByRole('dialog').filter({ hasText: 'Xóa tiêu chí con' });
      await expect(confirmCritDialog).toBeVisible();
      await confirmCritDialog.getByRole('button', { name: 'Xóa', exact: true }).click();
      await expect(confirmCritDialog).toBeHidden();

      // Xóa nhóm 2 qua hộp xác nhận
      await detailDialog.getByRole('button', { name: 'Xóa nhóm 2' }).click();
      const confirmGroupDialog = detailDialog.getByRole('dialog').filter({ hasText: 'Xóa nhóm tiêu chí' });
      await expect(confirmGroupDialog).toBeVisible();
      await confirmGroupDialog.getByRole('button', { name: 'Xóa', exact: true }).click();
      await expect(confirmGroupDialog).toBeHidden();

      // Sửa trọng số tiêu chí 1.1 thành 70% (< 100%) và lưu Nháp dở dang
      await detailDialog.getByLabel('Trọng số tiêu chí 1.1').fill('70');
      await expect(detailDialog.getByText('Tổng trọng số: 70%')).toBeVisible();

      const putPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'PUT',
      );
      const reloadDetailPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'GET',
      );
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      expect((await putPromise).status()).toBe(200);
      const reloadJson = await (await reloadDetailPromise).json();
      expect(Number(reloadJson.data.totalWeight)).toBe(70);
      expect(reloadJson.data.canApply).toBe(false);
      expect(reloadJson.data.applyBlockedReason).toBe('Tổng trọng số hiện là 70%, cần đúng 100%');

      const applyBtn = detailDialog.getByRole('button', { name: 'Áp dụng', exact: true });
      await expect(applyBtn).toBeDisabled();
      await expect(applyBtn).toHaveAttribute('title', 'Tổng trọng số hiện là 70%, cần đúng 100%');

      // Đóng popup và kiểm tra biểu tượng cảnh báo vàng ở dòng bảng
      await detailDialog.getByRole('button', { name: 'Đóng' }).last().click();
      await expect(row.getByRole('img', { name: /Tổng trọng số \(70%\)/ })).toBeVisible();

      // Kiểm tra DB đã xóa nhóm 2 và tiêu chí 2.1
      const dbRows = await findDbTemplateByName(rubricName);
      const { groups, criteria } = await findDbGroupsAndCriteriaByTemplateId(dbRows[0].id);
      expect(groups.length).toBe(1);
      expect(criteria.length).toBe(1);
      expect(Number(criteria[0].weight)).toBe(70);

      // Gọi trực tiếp POST /apply trên Nháp chưa đủ 100% -> HTTP 400 code = 3103
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoing = semesters.find((s) => s.statusCode !== 'COMPLETED') ?? semesters[0];
      const applyRes = await request.post(`${apiUrl}/evaluation-template/${publicId}/apply`, {
        data: { fromSemesterId: ongoing.publicId, toSemesterId: null },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(applyRes.status()).toBe(400);
      const applyJson = await applyRes.json();
      expect(applyJson.code).toBe(3103);
      expect(applyJson.message).toBe(
        'Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí',
      );
    });

    test(ITC006.title, { annotation: ITC006.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const rubricName = `E2E Tree Validation ${tag}`;
      trackedTemplateNames.push(rubricName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: rubricName });
      trackedTemplateIds.push(publicId);

      await openGradingConfigPage(page);
      await page.locator('tbody tr', { hasText: rubricName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();

      // Trọng số = 0 -> FE chặn trước khi gọi API
      await detailDialog.getByRole('button', { name: 'Thêm nhóm tiêu chí đánh giá mới' }).click();
      await detailDialog.getByLabel('Tên nhóm tiêu chí 1').fill('Nhóm kiểm tra');
      await detailDialog.getByRole('button', { name: /Thêm dòng tiêu chí con vào nhóm "Nhóm kiểm tra"/ }).click();
      await detailDialog.getByLabel('Tên tiêu chí 1.1').fill('Tiêu chí A');
      await detailDialog.getByLabel('Trọng số tiêu chí 1.1').fill('0');
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      await expect(detailDialog.getByText('Trọng số tiêu chí phải lớn hơn 0%')).toBeVisible();

      // Trọng số > 100 -> FE chặn trước khi gọi API
      await detailDialog.getByLabel('Trọng số tiêu chí 1.1').fill('105');
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      await expect(detailDialog.getByText('Trọng số tiêu chí tối đa 100%')).toBeVisible();

      // Server-side validation: weight = 0
      const zeroWeightRes = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
        data: {
          name: rubricName,
          version: 0,
          groups: [{ publicId: null, name: 'Nhóm 1', criteria: [{ publicId: null, name: 'TC 1', weight: 0 }] }],
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(zeroWeightRes.status()).toBe(400);
      const zeroJson = await zeroWeightRes.json();
      expect(zeroJson.code).toBe(4000);
      expect(zeroJson.message).toBe('Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân');

      // Server-side validation: weight 3 chữ số thập phân (12.345)
      const threeDecimalsRes = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
        data: {
          name: rubricName,
          version: 0,
          groups: [{ publicId: null, name: 'Nhóm 1', criteria: [{ publicId: null, name: 'TC 1', weight: 12.345 }] }],
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(threeDecimalsRes.status()).toBe(400);
      const threeDecimalsJson = await threeDecimalsRes.json();
      expect(threeDecimalsJson.code).toBe(4000);
      expect(threeDecimalsJson.message).toBe(
        'Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân',
      );

      // Server-side validation: tên nhóm trống
      const blankGroupRes = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
        data: {
          name: rubricName,
          version: 0,
          groups: [{ publicId: null, name: '   ', criteria: [] }],
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(blankGroupRes.status()).toBe(400);
      const blankGroupJson = await blankGroupRes.json();
      expect(blankGroupJson.code).toBe(4000);
      expect(blankGroupJson.message).toBe('Tên nhóm tiêu chí không được để trống');

      // Server-side validation: publicId nhóm không thuộc rubric này -> 3113
      const foreignItemRes = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
        data: {
          name: rubricName,
          version: 0,
          groups: [{ publicId: '00000000-0000-0000-0000-000000000099', name: 'Nhóm lạ', criteria: [] }],
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(foreignItemRes.status()).toBe(400);
      const foreignJson = await foreignItemRes.json();
      expect(foreignJson.code).toBe(3113);
      expect(foreignJson.message).toBe('Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng');

      // Server-side validation: rubric không tồn tại -> 404 code 3101
      const notFoundRes = await request.put(`${apiUrl}/evaluation-template/00000000-0000-0000-0000-000000000000`, {
        data: { name: rubricName, version: 0, groups: [] },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(notFoundRes.status()).toBe(404);
      const notFoundJson = await notFoundRes.json();
      expect(notFoundJson.code).toBe(3101);
      expect(notFoundJson.message).toBe('Không tìm thấy rubric chấm điểm');

      // DB vẫn giữ nguyên version = 0 và không có nhóm nào
      const dbRows = await findDbTemplateByName(rubricName);
      expect(Number(dbRows[0].version)).toBe(0);
      const { groups } = await findDbGroupsAndCriteriaByTemplateId(dbRows[0].id);
      expect(groups.length).toBe(0);
    });

    test(ITC007.title, { annotation: ITC007.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const initialName = `E2E Conflict Orig ${tag}`;
      const serverUpdatedName = `E2E Conflict Server ${tag}`;
      const staleClientName = `E2E Conflict Stale ${tag}`;
      trackedTemplateNames.push(initialName, serverUpdatedName, staleClientName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: initialName });
      trackedTemplateIds.push(publicId);

      // Mở dialog chi tiết trên UI (FE giữ version = 0)
      await openGradingConfigPage(page);
      await page.locator('tbody tr', { hasText: initialName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog.getByLabel('Tên mẫu rubric')).toHaveValue(initialName);

      // Người dùng khác sửa rubric qua API -> DB tăng version lên 1
      await saveValidTreeViaApi(request, token, publicId, serverUpdatedName, 0);

      // Người dùng trên UI sửa tên và bấm Lưu (gửi version cũ = 0)
      await detailDialog.getByLabel('Tên mẫu rubric').fill(staleClientName);
      const conflictPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'PUT',
      );
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      const conflictRes = await conflictPromise;
      expect(conflictRes.status()).toBe(409);
      const conflictJson = await conflictRes.json();
      expect(conflictJson.code).toBe(3109);
      expect(conflictJson.message).toBe(
        'Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu',
      );

      // Hộp xác nhận tải lại xuất hiện; bấm "Tải lại" để lấy dữ liệu mới nhất từ server
      const reloadDialog = detailDialog.getByRole('dialog').filter({ hasText: 'Rubric vừa được người khác cập nhật' });
      await expect(reloadDialog).toBeVisible();

      const refetchPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'GET',
      );
      await reloadDialog.getByRole('button', { name: 'Tải lại' }).click();
      expect((await refetchPromise).status()).toBe(200);
      await expect(reloadDialog).toBeHidden();
      await expect(detailDialog.getByLabel('Tên mẫu rubric')).toHaveValue(serverUpdatedName);

      // DB không bị ghi đè bởi dữ liệu cũ
      expect((await findDbTemplateByName(staleClientName)).length).toBe(0);
      const dbServer = await findDbTemplateByName(serverUpdatedName);
      expect(dbServer.length).toBe(1);
      expect(Number(dbServer[0].version)).toBe(1);
    });

    test(ITC008.title, { annotation: ITC008.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const sourceName = `E2E Source Clone ${tag}`;
      const clonedName = `${sourceName} (bản sao)`;
      trackedTemplateNames.push(sourceName, clonedName);

      const sourcePublicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: sourceName });
      trackedTemplateIds.push(sourcePublicId);
      await saveValidTreeViaApi(request, token, sourcePublicId, sourceName, 0);

      await openGradingConfigPage(page);
      const row = page.locator('tbody tr', { hasText: sourceName });
      await row.getByRole('button', { name: 'Thao tác khác' }).click();

      const clonePromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${sourcePublicId}/clone` &&
          res.request().method() === 'POST',
      );
      await page.getByRole('menuitem', { name: 'Nhân bản' }).click();
      const cloneRes = await clonePromise;
      expect(cloneRes.status()).toBe(200);
      const cloneJson = await cloneRes.json();
      expect(cloneJson.code).toBe(1000);
      expect(cloneJson.message).toBe('Nhân bản thành công');
      expect(cloneJson.data).toBeTruthy();
      trackedTemplateIds.push(cloneJson.data as string);

      await expect(page.getByText(`Đã nhân bản ${sourceName} thành bản nháp mới`)).toBeVisible();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog.getByLabel('Tên mẫu rubric')).toHaveValue(clonedName);

      // Đối chiếu DB: bản sao là Nháp, sao chép đủ nhóm và tiêu chí
      const dbClones = await findDbTemplateByName(clonedName);
      expect(dbClones.length).toBe(1);
      expect(dbClones[0].type).toBe('ADVISOR');
      expect(dbClones[0].fromSemesterId).toBeNull();
      expect(dbClones[0].toSemesterId).toBeNull();
      const { groups, criteria } = await findDbGroupsAndCriteriaByTemplateId(dbClones[0].id);
      expect(groups.length).toBe(2);
      expect(criteria.map((c) => Number(c.weight))).toEqual([60, 40]);

      // Nhân bản UUID không tồn tại -> 404 code 3101
      const missingRes = await request.post(`${apiUrl}/evaluation-template/00000000-0000-0000-0000-000000000000/clone`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(missingRes.status()).toBe(404);
      const missingJson = await missingRes.json();
      expect(missingJson.code).toBe(3101);
      expect(missingJson.message).toBe('Không tìm thấy rubric chấm điểm');
    });

    test(ITC009.title, { annotation: ITC009.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const targetName = `E2E Delete Draft ${tag}`;
      trackedTemplateNames.push(targetName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: targetName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, targetName, 0);
      const dbBefore = await findDbTemplateByName(targetName);
      const dbTemplateId = dbBefore[0].id;

      await openGradingConfigPage(page);
      const row = page.locator('tbody tr', { hasText: targetName });
      await row.getByRole('button', { name: 'Thao tác khác' }).click();
      await page.getByRole('menuitem', { name: 'Xóa' }).click();

      const confirmDialog = page.getByRole('dialog').filter({ hasText: 'Xóa bản nháp rubric' });
      await expect(confirmDialog).toBeVisible();

      const deletePromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'DELETE',
      );
      await confirmDialog.getByRole('button', { name: 'Xóa', exact: true }).click();
      const deleteRes = await deletePromise;
      expect(deleteRes.status()).toBe(200);
      const deleteJson = await deleteRes.json();
      expect(deleteJson.code).toBe(1000);
      expect(deleteJson.message).toBe('Xóa thành công');

      await expect(page.getByText(`Đã xóa ${targetName}`)).toBeVisible();
      await expect(confirmDialog).toBeHidden();
      await expect(page.locator('tbody tr', { hasText: targetName })).toHaveCount(0);

      // Đối chiếu DB đã xóa sạch rubric + nhóm + tiêu chí
      expect((await findDbTemplateByName(targetName)).length).toBe(0);
      const { groups, criteria } = await findDbGroupsAndCriteriaByTemplateId(dbTemplateId);
      expect(groups.length).toBe(0);
      expect(criteria.length).toBe(0);

      // Xóa lại UUID đã xóa -> 404 code 3101
      const missingRes = await request.delete(`${apiUrl}/evaluation-template/${publicId}`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(missingRes.status()).toBe(404);
      const missingJson = await missingRes.json();
      expect(missingJson.code).toBe(3101);
      expect(missingJson.message).toBe('Không tìm thấy rubric chấm điểm');
    });

    test(ITC010.title, { annotation: ITC010.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      const upcomingSem = semesters.find((s) => s.statusCode === 'UPCOMING');
      expect(ongoingSem).toBeTruthy();
      expect(upcomingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const rubricName = `E2E Apply Active ${tag}`;
      trackedTemplateNames.push(rubricName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: rubricName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, rubricName, 0);

      await openGradingConfigPage(page);
      await page.locator('tbody tr', { hasText: rubricName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await detailDialog.getByRole('button', { name: 'Áp dụng', exact: true }).click();

      const applyDialog = detailDialog
        .getByRole('dialog')
        .filter({ has: page.getByRole('heading', { name: 'Áp dụng rubric' }) });
      await expect(applyDialog).toBeVisible();

      // Chưa chọn "Từ kỳ" -> hiện lỗi inline
      await applyDialog.getByRole('button', { name: 'Xác nhận áp dụng' }).click();
      await expect(applyDialog.getByText('Vui lòng chọn Từ kỳ')).toBeVisible();

      // Chọn Từ kỳ = học kỳ đang diễn ra, Đến kỳ = Chưa xác định -> gọi A7 apply-preview
      const previewPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/apply-preview` &&
          res.request().method() === 'GET',
      );
      await applyDialog.getByLabel(/Từ kỳ/).selectOption(ongoingSem!.publicId);
      const previewRes = await previewPromise;
      expect(previewRes.status()).toBe(200);
      const previewJson = await previewRes.json();
      expect(previewJson.code).toBe(1000);
      const assignedNames = (previewJson.data.assignedSemesters as Array<{ name: string }>).map((s) => s.name);
      expect(assignedNames).toContain(ongoingSem!.name);
      expect(assignedNames).toContain(upcomingSem!.name);
      await expect(applyDialog.getByText(/Các học kỳ sẽ dùng rubric này:/)).toBeVisible();

      // Bấm Xác nhận áp dụng -> gọi A8 POST /apply
      const applyPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/apply` &&
          res.request().method() === 'POST',
      );
      await applyDialog.getByRole('button', { name: 'Xác nhận áp dụng' }).click();
      const applyRes = await applyPromise;
      expect(applyRes.status()).toBe(200);
      expect(applyRes.request().postDataJSON()).toEqual({
        fromSemesterId: ongoingSem!.publicId,
        toSemesterId: null,
      });
      const applyJson = await applyRes.json();
      expect(applyJson.code).toBe(1000);
      expect(applyJson.message).toBe('Áp dụng thành công');

      await expect(page.getByText(`Đã áp dụng ${rubricName}`)).toBeVisible();
      await expect(applyDialog).toBeHidden();
      await expect(detailDialog.getByText('Đang áp dụng')).toBeVisible();

      // Đóng detail dialog và kiểm tra thẻ học kỳ (B1) hiển thị "Đang áp dụng: <rubricName>"
      await detailDialog.getByRole('button', { name: 'Đóng' }).last().click();
      const card = page.locator('section[aria-label="Rubric áp dụng cho học kỳ"]');
      await expect(card.getByRole('button', { name: rubricName })).toBeVisible();

      // Đối chiếu DB: rubric có from_semester_id, to_semester_id = null; cả 2 học kỳ trỏ advisor_template_id tới rubric
      const dbTpl = (await findDbTemplateByName(rubricName))[0];
      const dbOngoing = await findDbSemesterByName(ongoingSem!.name);
      const dbUpcoming = await findDbSemesterByName(upcomingSem!.name);
      expect(dbTpl.fromSemesterId).toBe(dbOngoing!.id);
      expect(dbTpl.toSemesterId).toBeNull();
      expect(dbOngoing!.advisorTemplateId).toBe(dbTpl.id);
      expect(dbUpcoming!.advisorTemplateId).toBe(dbTpl.id);
    });

    test(ITC011.title, { annotation: ITC011.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      const upcomingSem = semesters.find((s) => s.statusCode === 'UPCOMING');
      expect(ongoingSem).toBeTruthy();
      expect(upcomingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const rubricName = `E2E Apply Scheduled ${tag}`;
      trackedTemplateNames.push(rubricName);

      const publicId = await createTemplateViaApi(request, token, { type: 'EXAMINER', name: rubricName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, rubricName, 0);

      await openGradingConfigPage(page);
      await page.getByRole('tab', { name: 'Phản biện' }).click();
      const row = page.locator('tbody tr', { hasText: rubricName });
      await expect(row).toBeVisible();
      await row.getByRole('button', { name: 'Mở' }).click();

      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await detailDialog.getByRole('button', { name: 'Áp dụng', exact: true }).click();
      const applyDialog = detailDialog
        .getByRole('dialog')
        .filter({ has: page.getByRole('heading', { name: 'Áp dụng rubric' }) });

      await applyDialog.getByLabel(/Từ kỳ/).selectOption(upcomingSem!.publicId);
      const previewPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/apply-preview` &&
          new URL(res.url()).searchParams.get('toSemesterId') === upcomingSem!.publicId,
      );
      await applyDialog.getByLabel(/Đến kỳ/).selectOption(upcomingSem!.publicId);
      expect((await previewPromise).status()).toBe(200);

      const applyPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/apply` &&
          res.request().method() === 'POST',
      );
      await applyDialog.getByRole('button', { name: 'Xác nhận áp dụng' }).click();
      const applyRes = await applyPromise;
      expect(applyRes.status()).toBe(200);
      expect((await applyRes.json()).message).toBe('Áp dụng thành công');
      await expect(applyDialog).toBeHidden();
      await expect(detailDialog.getByText('Sắp áp dụng')).toBeVisible();

      // Đóng detail -> kiểm tra menu "···" KHÔNG còn nút "Xóa"
      await detailDialog.getByRole('button', { name: 'Đóng' }).last().click();
      await expect(row.getByText('Sắp áp dụng')).toBeVisible();
      await row.getByRole('button', { name: 'Thao tác khác' }).click();
      await expect(page.getByRole('menuitem', { name: 'Nhân bản' })).toBeVisible();
      await expect(page.getByRole('menuitem', { name: 'Xóa' })).toHaveCount(0);

      // Đối chiếu DB: chỉ kỳ upcoming được gán examiner_template_id, kỳ ongoing vẫn null
      const dbTpl = (await findDbTemplateByName(rubricName))[0];
      const dbOngoing = await findDbSemesterByName(ongoingSem!.name);
      const dbUpcoming = await findDbSemesterByName(upcomingSem!.name);
      expect(dbTpl.fromSemesterId).toBe(dbUpcoming!.id);
      expect(dbTpl.toSemesterId).toBe(dbUpcoming!.id);
      expect(dbUpcoming!.examinerTemplateId).toBe(dbTpl.id);
      expect(dbOngoing!.examinerTemplateId).toBeNull();

      // Gọi DELETE trực tiếp trên rubric đã áp dụng -> HTTP 409 code 3107
      const delRes = await request.delete(`${apiUrl}/evaluation-template/${publicId}`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(delRes.status()).toBe(409);
      const delJson = await delRes.json();
      expect(delJson.code).toBe(3107);
      expect(delJson.message).toBe('Chỉ được xóa hoặc áp dụng rubric Nháp');
    });

    test(ITC012.title, { annotation: ITC012.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      const upcomingSem = semesters.find((s) => s.statusCode === 'UPCOMING');
      expect(ongoingSem).toBeTruthy();
      expect(upcomingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const existingName = `E2E Council Base ${tag}`;
      const secondName = `E2E Council Overlap ${tag}`;
      trackedTemplateNames.push(existingName, secondName);

      // Tạo và áp dụng rubric Hội đồng thứ nhất cho [ongoing, null]
      const firstId = await createTemplateViaApi(request, token, { type: 'COUNCIL', name: existingName });
      trackedTemplateIds.push(firstId);
      await saveValidTreeViaApi(request, token, firstId, existingName, 0);
      await applyTemplateViaApi(request, token, firstId, ongoingSem!.publicId, null);

      // Tạo rubric Nháp Hội đồng thứ hai đủ 100%
      const secondId = await createTemplateViaApi(request, token, { type: 'COUNCIL', name: secondName });
      trackedTemplateIds.push(secondId);
      await saveValidTreeViaApi(request, token, secondId, secondName, 0);

      await openGradingConfigPage(page);
      await page.getByRole('tab', { name: 'Hội đồng' }).click();
      await page.locator('tbody tr', { hasText: secondName }).getByRole('button', { name: 'Mở' }).click();

      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await detailDialog.getByRole('button', { name: 'Áp dụng', exact: true }).click();
      const applyDialog = detailDialog
        .getByRole('dialog')
        .filter({ has: page.getByRole('heading', { name: 'Áp dụng rubric' }) });

      // Chọn trùng khoảng kỳ -> A7 apply-preview trả 409 code 3125, hiện lỗi inline và khóa nút xác nhận
      const previewPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${secondId}/apply-preview`,
      );
      await applyDialog.getByLabel(/Từ kỳ/).selectOption(ongoingSem!.publicId);
      const previewRes = await previewPromise;
      expect(previewRes.status()).toBe(409);
      const previewJson = await previewRes.json();
      expect(previewJson.code).toBe(3125);
      expect(previewJson.message).toContain(`Khoảng học kỳ bị trùng với rubric "${existingName}"`);

      await expect(applyDialog.getByText(previewJson.message)).toBeVisible();
      await expect(applyDialog.getByRole('button', { name: 'Xác nhận áp dụng' })).toBeDisabled();

      // Gọi trực tiếp POST /apply trùng kỳ (R3) -> 409 code 3125
      const overlapRes = await request.post(`${apiUrl}/evaluation-template/${secondId}/apply`, {
        data: { fromSemesterId: ongoingSem!.publicId, toSemesterId: null },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(overlapRes.status()).toBe(409);
      expect((await overlapRes.json()).code).toBe(3125);

      // Gọi trực tiếp POST /apply có "Đến kỳ" trước "Từ kỳ" (R2) -> 400 code 3124
      const invalidRangeRes = await request.post(`${apiUrl}/evaluation-template/${secondId}/apply`, {
        data: { fromSemesterId: upcomingSem!.publicId, toSemesterId: ongoingSem!.publicId },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(invalidRangeRes.status()).toBe(400);
      const invalidRangeJson = await invalidRangeRes.json();
      expect(invalidRangeJson.code).toBe(3124);
      expect(invalidRangeJson.message).toBe('"Đến kỳ" không được bắt đầu trước "Từ kỳ"');

      // DB: rubric thứ hai vẫn là Nháp
      const dbSecond = (await findDbTemplateByName(secondName))[0];
      expect(dbSecond.fromSemesterId).toBeNull();
    });

    test(ITC013.title, { annotation: ITC013.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const upcomingSem = semesters.find((s) => s.statusCode === 'UPCOMING');
      expect(upcomingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const origName = `E2E Edit Applied ${tag}`;
      const newName = `E2E Edit Applied Saved ${tag}`;
      trackedTemplateNames.push(origName, newName);

      const publicId = await createTemplateViaApi(request, token, { type: 'EXAMINER', name: origName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, origName, 0);
      await applyTemplateViaApi(request, token, publicId, upcomingSem!.publicId, upcomingSem!.publicId);

      const detailBefore = await getTemplateDetailViaApi(request, token, publicId);
      expect(detailBefore.canEdit).toBe(true);

      await openGradingConfigPage(page);
      await page.getByRole('tab', { name: 'Phản biện' }).click();
      await page.locator('tbody tr', { hasText: origName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();

      // Sửa trọng số 1.1 từ 60 -> 50 (tổng 90%) -> FE chặn lưu rubric đã áp dụng
      await detailDialog.getByLabel('Trọng số tiêu chí 1.1').fill('50');
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      await expect(detailDialog.getByText('Tổng trọng số (90%) phải bằng 100%')).toBeVisible();

      // Gọi trực tiếp PUT tổng 90% -> BE trả 400 code 3103
      const badPutRes = await request.put(`${apiUrl}/evaluation-template/${publicId}`, {
        data: {
          name: origName,
          version: detailBefore.version,
          groups: [
            {
              publicId: detailBefore.groups[0].publicId,
              name: detailBefore.groups[0].name,
              criteria: [{ publicId: detailBefore.groups[0].criteria[0].publicId, name: 'TC 1', weight: 50 }],
            },
            {
              publicId: detailBefore.groups[1].publicId,
              name: detailBefore.groups[1].name,
              criteria: [{ publicId: detailBefore.groups[1].criteria[0].publicId, name: 'TC 2', weight: 40 }],
            },
          ],
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badPutRes.status()).toBe(400);
      const badPutJson = await badPutRes.json();
      expect(badPutJson.code).toBe(3103);
      expect(badPutJson.message).toBe(
        'Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí',
      );

      // Chỉnh tiêu chí 2.1 thành 50% (tổng 100%) và đổi tên -> Lưu thành công
      await detailDialog.getByLabel('Tên mẫu rubric').fill(newName);
      await detailDialog.getByLabel('Trọng số tiêu chí 2.1').fill('50');
      await expect(detailDialog.getByText('Tổng trọng số: 100%')).toBeVisible();

      const putPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}` &&
          res.request().method() === 'PUT',
      );
      await detailDialog.getByRole('button', { name: 'Lưu', exact: true }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      expect((await putRes.json()).message).toBe('Cập nhật thành công');
      await expect(page.getByText('Đã lưu các thay đổi của rubric')).toBeVisible();

      // Đối chiếu DB: tên mới, trọng số 50/50, version tăng
      const dbUpdated = (await findDbTemplateByName(newName))[0];
      expect(dbUpdated).toBeTruthy();
      expect(Number(dbUpdated.version)).toBeGreaterThan(detailBefore.version);
      const { criteria } = await findDbGroupsAndCriteriaByTemplateId(dbUpdated.id);
      expect(criteria.map((c) => Number(c.weight))).toEqual([50, 50]);
    });

    test(ITC014.title, { annotation: ITC014.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      const upcomingSem = semesters.find((s) => s.statusCode === 'UPCOMING');
      expect(ongoingSem).toBeTruthy();
      expect(upcomingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const activeName = `E2E ChangeRange Active ${tag}`;
      const draftName = `E2E ChangeRange Draft ${tag}`;
      trackedTemplateNames.push(activeName, draftName);

      const activeId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: activeName });
      const draftId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: draftName });
      trackedTemplateIds.push(activeId, draftId);
      await saveValidTreeViaApi(request, token, activeId, activeName, 0);
      await applyTemplateViaApi(request, token, activeId, ongoingSem!.publicId, null);

      await openGradingConfigPage(page);
      await page.locator('tbody tr', { hasText: activeName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await detailDialog.getByRole('button', { name: 'Sửa kỳ áp dụng' }).click();

      const changeDialog = detailDialog
        .getByRole('dialog')
        .filter({ has: page.getByRole('heading', { name: 'Sửa kỳ áp dụng' }) });
      await expect(changeDialog).toBeVisible();

      // Thu hẹp Đến kỳ = ongoingSem -> preview báo upcomingSem sẽ không còn rubric
      const previewPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${activeId}/apply-preview` &&
          new URL(res.url()).searchParams.get('toSemesterId') === ongoingSem!.publicId,
      );
      await changeDialog.getByLabel(/Đến kỳ/).selectOption(ongoingSem!.publicId);
      const previewRes = await previewPromise;
      expect(previewRes.status()).toBe(200);
      const previewJson = await previewRes.json();
      expect((previewJson.data.releasedSemesters as Array<{ name: string }>).map((s) => s.name)).toContain(
        upcomingSem!.name,
      );
      await expect(changeDialog.getByText(`Các học kỳ sẽ không còn rubric: ${upcomingSem!.name}`)).toBeVisible();

      // Bấm Lưu kỳ áp dụng -> gọi A9 PATCH /semester-range
      const patchPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${activeId}/semester-range` &&
          res.request().method() === 'PATCH',
      );
      await changeDialog.getByRole('button', { name: 'Lưu kỳ áp dụng' }).click();
      const patchRes = await patchPromise;
      expect(patchRes.status()).toBe(200);
      const patchJson = await patchRes.json();
      expect(patchJson.code).toBe(1000);
      expect(patchJson.message).toBe('Cập nhật thành công');

      await expect(page.getByText(`Đã cập nhật kỳ áp dụng của ${activeName}`)).toBeVisible();
      await expect(changeDialog).toBeHidden();

      // Đối chiếu DB: to_semester_id = ongoingSem.id, kỳ upcoming advisor_template_id về null, kỳ ongoing giữ nguyên
      const dbTpl = (await findDbTemplateByName(activeName))[0];
      const dbOngoing = await findDbSemesterByName(ongoingSem!.name);
      const dbUpcoming = await findDbSemesterByName(upcomingSem!.name);
      expect(dbTpl.toSemesterId).toBe(dbOngoing!.id);
      expect(dbOngoing!.advisorTemplateId).toBe(dbTpl.id);
      expect(dbUpcoming!.advisorTemplateId).toBeNull();

      // Gọi PATCH /semester-range trên rubric Nháp -> HTTP 409 code 3127
      const draftPatchRes = await request.patch(`${apiUrl}/evaluation-template/${draftId}/semester-range`, {
        data: { fromSemesterId: ongoingSem!.publicId, toSemesterId: null },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(draftPatchRes.status()).toBe(409);
      const draftPatchJson = await draftPatchRes.json();
      expect(draftPatchJson.code).toBe(3127);
      expect(draftPatchJson.message).toBe(
        'Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng',
      );
    });

    test(ITC015.title, { annotation: ITC015.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      expect(ongoingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const rubricName = `E2E Cancel Apply ${tag}`;
      trackedTemplateNames.push(rubricName);

      const publicId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: rubricName });
      trackedTemplateIds.push(publicId);
      await saveValidTreeViaApi(request, token, publicId, rubricName, 0);
      await applyTemplateViaApi(request, token, publicId, ongoingSem!.publicId, ongoingSem!.publicId);

      await openGradingConfigPage(page);
      await page.locator('tbody tr', { hasText: rubricName }).getByRole('button', { name: 'Mở' }).click();
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });

      // Bấm "Hủy áp dụng" -> gọi A7' cancel-apply-preview
      const cancelPreviewPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/cancel-apply-preview` &&
          res.request().method() === 'GET',
      );
      await detailDialog.getByRole('button', { name: 'Hủy áp dụng', exact: true }).click();
      const cancelPreviewRes = await cancelPreviewPromise;
      expect(cancelPreviewRes.status()).toBe(200);
      const cancelPreviewJson = await cancelPreviewRes.json();
      expect((cancelPreviewJson.data.releasedSemesters as Array<{ name: string }>).map((s) => s.name)).toContain(
        ongoingSem!.name,
      );

      const confirmCancelDialog = detailDialog.getByRole('dialog').filter({ hasText: 'Hủy áp dụng rubric' });
      await expect(confirmCancelDialog).toBeVisible();
      await expect(confirmCancelDialog.getByText(ongoingSem!.name)).toBeVisible();

      // Xác nhận "Hủy áp dụng" -> gọi A10 POST /cancel-apply
      const cancelPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${publicId}/cancel-apply` &&
          res.request().method() === 'POST',
      );
      await confirmCancelDialog.getByRole('button', { name: 'Hủy áp dụng' }).click();
      const cancelRes = await cancelPromise;
      expect(cancelRes.status()).toBe(200);
      const cancelJson = await cancelRes.json();
      expect(cancelJson.code).toBe(1000);
      expect(cancelJson.message).toBe('Hủy áp dụng thành công');

      await expect(page.getByText(`Đã hủy áp dụng ${rubricName}, rubric trở về bản nháp`)).toBeVisible();
      await expect(confirmCancelDialog).toBeHidden();
      await expect(detailDialog.getByText('Nháp')).toBeVisible();

      // Đóng detail -> thẻ học kỳ báo chưa có rubric
      await detailDialog.getByRole('button', { name: 'Đóng' }).last().click();
      const card = page.locator('section[aria-label="Rubric áp dụng cho học kỳ"]');
      await expect(
        card.getByText('Học kỳ này chưa có rubric Hướng dẫn. Hãy áp dụng một rubric có khoảng kỳ chứa học kỳ này.'),
      ).toBeVisible();

      // Đối chiếu DB: rubric về Nháp (from/to null), semester.advisor_template_id = null
      const dbTpl = (await findDbTemplateByName(rubricName))[0];
      const dbOngoing = await findDbSemesterByName(ongoingSem!.name);
      expect(dbTpl.fromSemesterId).toBeNull();
      expect(dbTpl.toSemesterId).toBeNull();
      expect(dbOngoing!.advisorTemplateId).toBeNull();

      // Gọi POST /cancel-apply lại khi đã là Nháp -> HTTP 409 code 3127
      const secondCancelRes = await request.post(`${apiUrl}/evaluation-template/${publicId}/cancel-apply`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(secondCancelRes.status()).toBe(409);
      expect((await secondCancelRes.json()).code).toBe(3127);
    });

    test(ITC016.title, { annotation: ITC016.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const semesters = await fetchSemestersViaApi(request, token);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING');
      expect(ongoingSem).toBeTruthy();

      const tag = makeUniqueTag();
      const advisorName = `E2E SemCard Advisor ${tag}`;
      trackedTemplateNames.push(advisorName);

      const advisorId = await createTemplateViaApi(request, token, { type: 'ADVISOR', name: advisorName });
      trackedTemplateIds.push(advisorId);
      await saveValidTreeViaApi(request, token, advisorId, advisorName, 0);
      await applyTemplateViaApi(request, token, advisorId, ongoingSem!.publicId, ongoingSem!.publicId);

      const { semesterRubricRes } = await openGradingConfigPage(page);
      expect(semesterRubricRes.status()).toBe(200);
      const b1Json = await semesterRubricRes.json();
      expect(b1Json.code).toBe(1000);
      const advisorEntry = (b1Json.data as Array<{ evaluationType: string; templatePublicId: string | null }>).find(
        (x) => x.evaluationType === 'ADVISOR',
      );
      const examinerEntry = (b1Json.data as Array<{ evaluationType: string; templatePublicId: string | null }>).find(
        (x) => x.evaluationType === 'EXAMINER',
      );
      expect(advisorEntry?.templatePublicId).toBe(advisorId);
      expect(examinerEntry?.templatePublicId ?? null).toBeNull();

      // Bấm vào tên rubric trên thẻ học kỳ -> gọi GET /evaluation-template/{publicId} mở dialog chi tiết
      const card = page.locator('section[aria-label="Rubric áp dụng cho học kỳ"]');
      const detailPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === `/evaluation-template/${advisorId}` &&
          res.request().method() === 'GET',
      );
      await card.getByRole('button', { name: advisorName }).click();
      expect((await detailPromise).status()).toBe(200);
      const detailDialog = page.getByRole('dialog').filter({ hasText: 'Tổng trọng số:' });
      await expect(detailDialog).toBeVisible();
      await detailDialog.getByRole('button', { name: 'Đóng' }).last().click();

      // Đổi sang tab Phản biện -> thẻ học kỳ báo chưa có rubric Phản biện
      await page.getByRole('tab', { name: 'Phản biện' }).click();
      await expect(
        card.getByText('Học kỳ này chưa có rubric Phản biện. Hãy áp dụng một rubric có khoảng kỳ chứa học kỳ này.'),
      ).toBeVisible();

      // Gọi B1 với semesterId không tồn tại -> HTTP 404 code 4041
      const missingSemRes = await request.get(
        `${apiUrl}/semester/00000000-0000-0000-0000-000000000000/evaluation-template`,
        { headers: { Cookie: `access_token=${token}` } },
      );
      expect(missingSemRes.status()).toBe(404);
      const missingSemJson = await missingSemRes.json();
      expect(missingSemJson.code).toBe(4041);
      expect(missingSemJson.message).toBe('Không tìm thấy học kỳ yêu cầu');
    });
  });

  // ===========================================================================
  // SECURITY TESTS (TC-SEC-086 .. TC-SEC-091)
  // ===========================================================================

  test.describe('SecurityTest - Score Configuration Management', () => {
    test(TC_SEC_086.title, { annotation: TC_SEC_086.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, { params: { type: 'ADVISOR' } }),
        request.get(`${apiUrl}/evaluation-template/${fakeId}`),
        request.post(`${apiUrl}/evaluation-template`, { data: { type: 'ADVISOR', name: 'Anon' } }),
        request.put(`${apiUrl}/evaluation-template/${fakeId}`, { data: { name: 'Anon', version: 0, groups: [] } }),
        request.delete(`${apiUrl}/evaluation-template/${fakeId}`),
        request.post(`${apiUrl}/evaluation-template/${fakeId}/clone`),
        request.get(`${apiUrl}/evaluation-template/${fakeId}/apply-preview`, { params: { fromSemesterId: fakeId } }),
        request.get(`${apiUrl}/evaluation-template/${fakeId}/cancel-apply-preview`),
        request.post(`${apiUrl}/evaluation-template/${fakeId}/apply`, { data: { fromSemesterId: fakeId, toSemesterId: null } }),
        request.patch(`${apiUrl}/evaluation-template/${fakeId}/semester-range`, { data: { fromSemesterId: fakeId, toSemesterId: null } }),
        request.post(`${apiUrl}/evaluation-template/${fakeId}/cancel-apply`),
        request.get(`${apiUrl}/semester/${fakeId}/evaluation-template`),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      await page.goto(`${LECTURER_URL}${GRADING_CONFIG_PATH}`);
      await page.waitForURL('**/login');
      await expect(page.getByRole('button', { name: 'Tạo mới' })).toHaveCount(0);
    });

    test(TC_SEC_087.title, { annotation: TC_SEC_087.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const fakeId = '00000000-0000-0000-0000-000000000001';
      const countBefore = await getDbTotalTemplateCount();

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, {
          params: { type: 'ADVISOR' },
          headers: { Cookie: `access_token=${token}` },
        }),
        request.post(`${apiUrl}/evaluation-template`, {
          data: { type: 'ADVISOR', name: 'After Logout' },
          headers: { Cookie: `access_token=${token}` },
        }),
        request.delete(`${apiUrl}/evaluation-template/${fakeId}`, {
          headers: { Cookie: `access_token=${token}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${fakeId}/apply`, {
          data: { fromSemesterId: fakeId, toSemesterId: null },
          headers: { Cookie: `access_token=${token}` },
        }),
        request.get(`${apiUrl}/semester/${fakeId}/evaluation-template`, {
          headers: { Cookie: `access_token=${token}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      expect(await getDbTotalTemplateCount()).toBe(countBefore);
    });

    test(TC_SEC_088.title, { annotation: TC_SEC_088.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const tampered = 'invalid.tampered.jwt.token';
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, {
          params: { type: 'ADVISOR' },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.post(`${apiUrl}/evaluation-template`, {
          data: { type: 'ADVISOR', name: 'Forged' },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.put(`${apiUrl}/evaluation-template/${fakeId}`, {
          data: { name: 'Forged', version: 0, groups: [] },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.delete(`${apiUrl}/evaluation-template/${fakeId}`, {
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${fakeId}/apply`, {
          data: { fromSemesterId: fakeId, toSemesterId: null },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.get(`${apiUrl}/semester/${fakeId}/evaluation-template`, {
          headers: { Cookie: `access_token=${tampered}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }
    });

    test(TC_SEC_089.title, { annotation: TC_SEC_089.annotation }, async ({ browser, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const studentEmail = getRoleEmail('E2E_EMAIL_STUDENT');
      const { token: headToken } = await loginPostman(request, headEmail);
      const { token: studentToken } = await loginPostman(request, studentEmail);

      const semesters = await fetchSemestersViaApi(request, headToken);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING') ?? semesters[0];
      const tag = makeUniqueTag();
      const sampleName = `E2E SecStu ${tag}`;
      trackedTemplateNames.push(sampleName);
      const sampleId = await createTemplateViaApi(request, headToken, { type: 'ADVISOR', name: sampleName });
      trackedTemplateIds.push(sampleId);
      const countBefore = await getDbTotalTemplateCount();

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, {
          params: { type: 'ADVISOR' },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.get(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template`, {
          data: { type: 'ADVISOR', name: 'Student Hack' },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.put(`${apiUrl}/evaluation-template/${sampleId}`, {
          data: { name: 'Student Hack', version: 0, groups: [] },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.delete(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/clone`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/apply`, {
          data: { fromSemesterId: ongoingSem.publicId, toSemesterId: null },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.patch(`${apiUrl}/evaluation-template/${sampleId}/semester-range`, {
          data: { fromSemesterId: ongoingSem.publicId, toSemesterId: null },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/cancel-apply`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.get(`${apiUrl}/semester/${ongoingSem.publicId}/evaluation-template`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        const json = await res.json();
        expect(json.code).toBe(2001);
        expect(json.message).toBe('Bạn không có quyền truy cập (access denied)');
      }

      expect(await getDbTotalTemplateCount()).toBe(countBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(studentToken, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${GRADING_CONFIG_PATH}`);
        await expect(page.getByRole('button', { name: 'Tạo mới' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_090.title, { annotation: TC_SEC_090.annotation }, async ({ browser, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const supervisorEmail = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const { token: supervisorToken } = await loginPostman(request, supervisorEmail);

      const semesters = await fetchSemestersViaApi(request, headToken);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING') ?? semesters[0];
      const tag = makeUniqueTag();
      const sampleName = `E2E SecSup ${tag}`;
      trackedTemplateNames.push(sampleName);
      const sampleId = await createTemplateViaApi(request, headToken, { type: 'ADVISOR', name: sampleName });
      trackedTemplateIds.push(sampleId);
      const countBefore = await getDbTotalTemplateCount();

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, {
          params: { type: 'ADVISOR' },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.get(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template`, {
          data: { type: 'ADVISOR', name: 'Sup Hack' },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.put(`${apiUrl}/evaluation-template/${sampleId}`, {
          data: { name: 'Sup Hack', version: 0, groups: [] },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.delete(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/clone`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/apply`, {
          data: { fromSemesterId: ongoingSem.publicId, toSemesterId: null },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.patch(`${apiUrl}/evaluation-template/${sampleId}/semester-range`, {
          data: { fromSemesterId: ongoingSem.publicId, toSemesterId: null },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/cancel-apply`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.get(`${apiUrl}/semester/${ongoingSem.publicId}/evaluation-template`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        const json = await res.json();
        expect(json.code).toBe(2001);
        expect(json.message).toBe('Bạn không có quyền truy cập (access denied)');
      }

      expect(await getDbTotalTemplateCount()).toBe(countBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(supervisorToken, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${GRADING_CONFIG_PATH}`);
        await expect(page.getByRole('button', { name: 'Tạo mới' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_091.title, { annotation: TC_SEC_091.annotation }, async ({ browser, request }) => {
      const apiUrl = getApiBaseUrl();
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const adminEmail = getRoleEmail('E2E_EMAIL_ADMIN');
      const { token: headToken } = await loginPostman(request, headEmail);
      const { token: adminToken } = await loginPostman(request, adminEmail);

      const semesters = await fetchSemestersViaApi(request, headToken);
      const ongoingSem = semesters.find((s) => s.statusCode === 'ONGOING') ?? semesters[0];
      const tag = makeUniqueTag();
      const sampleName = `E2E SecAdmin ${tag}`;
      trackedTemplateNames.push(sampleName);
      const sampleId = await createTemplateViaApi(request, headToken, { type: 'ADVISOR', name: sampleName });
      trackedTemplateIds.push(sampleId);
      const countBefore = await getDbTotalTemplateCount();

      for (const req of [
        request.get(`${apiUrl}/evaluation-template`, {
          params: { type: 'ADVISOR' },
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.get(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template`, {
          data: { type: 'ADVISOR', name: 'Admin Hack' },
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.put(`${apiUrl}/evaluation-template/${sampleId}`, {
          data: { name: 'Admin Hack', version: 0, groups: [] },
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.delete(`${apiUrl}/evaluation-template/${sampleId}`, {
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.post(`${apiUrl}/evaluation-template/${sampleId}/apply`, {
          data: { fromSemesterId: ongoingSem.publicId, toSemesterId: null },
          headers: { Cookie: `access_token=${adminToken}` },
        }),
        request.get(`${apiUrl}/semester/${ongoingSem.publicId}/evaluation-template`, {
          headers: { Cookie: `access_token=${adminToken}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        const json = await res.json();
        expect(json.code).toBe(2001);
        expect(json.message).toBe('Bạn không có quyền truy cập (access denied)');
      }

      expect(await getDbTotalTemplateCount()).toBe(countBefore);

      // Admin mở thẳng /department/grading-config -> FE gọi API nhưng BE trả 403, không hiện dữ liệu rubric
      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(adminToken, apiUrl)]);
        const page = await context.newPage();
        const forbiddenListPromise = page.waitForResponse(
          (res) =>
            res.url().startsWith(apiUrl) &&
            new URL(res.url()).pathname === '/evaluation-template' &&
            res.request().method() === 'GET',
        );
        await page.goto(`${LECTURER_URL}${GRADING_CONFIG_PATH}`);
        expect((await forbiddenListPromise).status()).toBe(403);
        await expect(page.getByText('Không tải được danh sách rubric.')).toBeVisible();
        await expect(page.getByText('Không tải được rubric của học kỳ.')).toBeVisible();
        await expect(page.getByText(sampleName)).toHaveCount(0);
      } finally {
        await context.close();
      }
    });
  });
});
