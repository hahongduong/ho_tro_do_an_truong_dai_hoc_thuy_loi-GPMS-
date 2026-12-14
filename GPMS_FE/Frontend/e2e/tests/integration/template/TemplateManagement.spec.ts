import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import {
  buildAccessTokenCookie,
  getApiBaseUrl,
  loginPostman,
} from '../../../support/api';
import { dbSelect } from '../../../support/db';
import { defineItc, defineItcSec } from '../../../support/integration-test-case';

const LECTURER_URL = 'http://localhost:5173';
const STUDENT_URL = 'http://localhost:5174';
const DEPT_TEMPLATES_PATH = '/department/documents-management';
const LECTURER_TEMPLATES_PATH = '/lecturer/templates';
const STUDENT_DOCUMENTS_PATH = '/student/documents';

const MINIMAL_PDF_BUFFER = Buffer.from(
  '%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Count 0/Kids[]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF',
  'utf8',
);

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

async function getDbTemplateTotal(): Promise<number> {
  const rows = await dbSelect<{ total: number }>(`SELECT COUNT(*) AS total FROM file`);
  return Number(rows[0].total);
}

async function getDbSharedTemplateTotal(): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total
       FROM file
      WHERE file_type IN ('OUTLINE', 'FINAL_REPORT', 'DEFENSE_PRESENTATION')`,
  );
  return Number(rows[0].total);
}

async function findDbTemplateByName(fileName: string) {
  return dbSelect<{
    id: number;
    fileName: string;
    fileUrl: string;
    publicValue: string;
    fileSize: number;
    fileType: string;
    uploadedByEmail: string | null;
  }>(
    `SELECT f.id AS id,
            f.file_name AS fileName,
            f.file_url AS fileUrl,
            f.public_value AS publicValue,
            f.file_size AS fileSize,
            f.file_type AS fileType,
            a.email AS uploadedByEmail
       FROM file f
       LEFT JOIN account a ON a.id = f.uploaded_by
      WHERE f.file_name = ?
      ORDER BY f.id DESC`,
    [fileName],
  );
}

async function createTemplateViaApi(
  request: APIRequestContext,
  token: string,
  opts: {
    fileName: string;
    fileType: string;
    uploadFileName?: string;
    mimeType?: string;
    buffer?: Buffer;
  },
): Promise<{ publicId: string; fileName: string; fileType: string; fileUrl: string }> {
  const apiUrl = getApiBaseUrl();
  const res = await request.post(`${apiUrl}/template`, {
    multipart: {
      file: {
        name: opts.uploadFileName ?? 'e2e_template.txt',
        mimeType: opts.mimeType ?? 'text/plain',
        buffer: opts.buffer ?? Buffer.from(`Nội dung tài liệu mẫu ${opts.fileName}`, 'utf8'),
      },
      fileName: opts.fileName,
      fileType: opts.fileType,
    },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  const createJson = await res.json();
  expect(createJson.code).toBe(1000);

  const listRes = await request.get(`${apiUrl}/template`, {
    params: { keyword: opts.fileName, page: '0', size: '10' },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(listRes.status()).toBe(200);
  const listJson = await listRes.json();
  const match = (listJson.data?.content ?? []).find(
    (item: { fileName: string }) => item.fileName === opts.fileName,
  );
  expect(match?.publicId).toBeTruthy();
  return match;
}

async function cleanupTemplatesByNames(
  request: APIRequestContext,
  names: string[],
): Promise<void> {
  if (names.length === 0) return;
  const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
  const { token } = await loginPostman(request, headEmail);
  const apiUrl = getApiBaseUrl();

  for (const name of names) {
    const listRes = await request.get(`${apiUrl}/template`, {
      params: { keyword: name, page: '0', size: '20' },
      headers: { Cookie: `access_token=${token}` },
    });
    if (!listRes.ok()) continue;
    const items = ((await listRes.json()).data?.content ?? []) as Array<{
      publicId: string;
      fileName: string;
    }>;
    for (const item of items.filter((t) => t.fileName === name)) {
      await request.delete(`${apiUrl}/template/${item.publicId}`, {
        headers: { Cookie: `access_token=${token}` },
      });
    }
  }
}

async function openTemplatesPage(page: Page, fullUrl: string, apiPathname: '/template' | '/template/shared') {
  const apiUrl = getApiBaseUrl();
  const listPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      new URL(res.url()).pathname === apiPathname &&
      res.request().method() === 'GET',
  );
  await page.goto(fullUrl);
  return listPromise;
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC001 .. ITC012)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Head of Major View And Filter Templates',
  description: 'Verify that a Head of Major opens the Document Management page, loads all templates via GET /template matching the database total, and sees management controls',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Navigate to "/department/documents-management".',
  expected: '1. The API GET /template returns HTTP 200 with code = 1000.\n'
          + '2. Response totalElements matches SELECT COUNT(*) FROM file in the database.\n'
          + '3. The page displays the search box, type filter dropdown, "Tải lên tài liệu" button, and template table.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Head of Major View And Filter Templates',
  description: 'Verify that a Head of Major searches templates by keyword and filters by fileType accurately matching the database',
  procedure: '1. Seed templates of different types (e.g., OUTLINE and TEMPLATE).\n'
           + '2. On "/department/documents-management", enter keyword in "Tìm theo tên tài liệu" and select a type in "Lọc theo loại tài liệu".',
  expected: '1. Both search and filter trigger GET /template with keyword/fileType params and return HTTP 200.\n'
          + '2. The rendered rows match the matching rows in the database.',
  precondition: '1. An active Head of Major account and sample template records exist.',
});

const ITC003 = defineItc({
  id: 'ITC003',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Upload Template File',
  description: 'Verify that a Head of Major uploads a valid template file with custom fileName and fileType via UI and persists it in the database',
  procedure: '1. On "/department/documents-management", click "Tải lên tài liệu".\n'
           + '2. Select a valid ".pdf" file, enter "Tên tài liệu", choose "Đề cương" (OUTLINE), and click "Tải lên".',
  expected: '1. The API POST /template returns HTTP 200 with code = 1000 and message "Thêm mới tài liệu thành công".\n'
          + '2. The toast "Thêm mới tài liệu thành công" appears, the dialog closes, and the new document appears in the table.\n'
          + '3. The database contains the new row in table "file" with matching file_name, file_type = OUTLINE, file_size > 0, non-empty file_url, and uploaded_by.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC004 = defineItc({
  id: 'ITC004',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Upload Template File',
  description: 'Verify uploading a valid file without a custom fileName falls back to the original filename and stores the selected fileType',
  procedure: '1. Open "Tải lên tài liệu", attach a valid ".txt" file, clear "Tên tài liệu", choose "Tài liệu mẫu" (TEMPLATE), and click "Tải lên".',
  expected: '1. The API POST /template returns HTTP 200 with code = 1000 and message "Thêm mới tài liệu thành công".\n'
          + '2. The database stores file_name equal to the original uploaded filename and file_type = TEMPLATE.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC005 = defineItc({
  id: 'ITC005',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Upload Template File',
  description: 'Verify upload validation rejects empty file, missing fileType, unsupported file extension, and fileName over 255 characters without saving to the database',
  procedure: '1. Submit "Tải lên tài liệu" with empty file/fileType and with an unsupported extension (e.g., ".exe").\n'
           + '2. Send POST /template with an unsupported extension and with fileName exceeding 255 characters.',
  expected: '1. Validation displays Vietnamese error messages (e.g., "Vui lòng chọn tài liệu cần tải lên", "Định dạng tài liệu không được hỗ trợ...") and API returns HTTP 400 with code = 4000.\n'
          + '2. Total records in table "file" do not change.',
  precondition: '1. An active Head of Major account exists in the system.',
});

const ITC006 = defineItc({
  id: 'ITC006',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Update Template File',
  description: 'Verify updating template metadata (fileName and fileType) without replacing the file updates the database and keeps fileUrl unchanged',
  procedure: '1. On "/department/documents-management", click "Sửa <fileName>" on a template.\n'
           + '2. Change "Tên tài liệu" and "Loại tài liệu", leave replacement file empty, and click "Lưu thay đổi".',
  expected: '1. The API PUT /template/{publicId} returns HTTP 200 with code = 1000 and message "Cập nhật tài liệu thành công".\n'
          + '2. A green toast appears, the table updates, and the database updates file_name and file_type while keeping the original file_url and public_value.',
  precondition: '1. An active Head of Major account and an existing template file exist.',
});

const ITC007 = defineItc({
  id: 'ITC007',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Update Template File',
  description: 'Verify replacing the uploaded file via PUT /template/{publicId} updates fileUrl/fileSize in the database, and missing publicId returns HTTP 404 code 3071',
  procedure: '1. Click "Sửa <fileName>", attach a new valid file, and click "Lưu thay đổi".\n'
           + '2. Call PUT /template/{publicId} for a random non-existent UUID.',
  expected: '1. Updating with a new file returns HTTP 200 with code = 1000 and message "Cập nhật tài liệu thành công", updating file_url and file_size in the database.\n'
          + '2. Updating a non-existent publicId returns HTTP 404 with code = 3071 and message "Không tìm thấy tài liệu".',
  precondition: '1. An active Head of Major account and an existing template file exist.',
});

const ITC008 = defineItc({
  id: 'ITC008',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Delete Template File',
  description: 'Verify deleting a template via UI removes the record from the database, and deleting a non-existent ID returns HTTP 404 code 3071',
  procedure: '1. On "/department/documents-management", click "Xóa <fileName>" and confirm "Xác nhận xóa".\n'
           + '2. Call DELETE /template/{publicId} with a non-existent UUID.',
  expected: '1. The API DELETE /template/{publicId} returns HTTP 200 with code = 1000 and message "Xóa tài liệu thành công".\n'
          + '2. The toast appears, the row disappears from the table, and the record is deleted from table "file".\n'
          + '3. Deleting a non-existent UUID returns HTTP 404 with code = 3071 and message "Không tìm thấy tài liệu".',
  precondition: '1. An active Head of Major account and a target template record exist.',
});

const ITC009 = defineItc({
  id: 'ITC009',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Supervisor View Templates',
  description: 'Verify that a Supervisor views all template categories via GET /template on "/lecturer/templates" without edit/delete/upload controls',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. Open "/lecturer/templates".',
  expected: '1. The API GET /template returns HTTP 200 with code = 1000 matching the total count in table "file".\n'
          + '2. Templates of all types (including OUTLINE and TEMPLATE) are visible.\n'
          + '3. The page does not render "Tải lên tài liệu", Edit, or Delete buttons.',
  precondition: '1. An active Supervisor account and sample templates exist in the system.',
});

const ITC010 = defineItc({
  id: 'ITC010',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Supervisor View Templates',
  description: 'Verify that a Supervisor searches by keyword, filters by fileType, and can access template download links on "/lecturer/templates"',
  procedure: '1. On "/lecturer/templates" as a Supervisor, enter a keyword in "Tìm theo tên tài liệu" and filter by "Tài liệu mẫu" (TEMPLATE).\n'
           + '2. Inspect the clickable template download button.',
  expected: '1. Search and filter call GET /template with keyword and fileType parameters and display rows matching the database.\n'
          + '2. Clicking or inspecting the template entry shows a valid downloadable title/link backed by fileUrl.',
  precondition: '1. An active Supervisor account and sample templates exist in the system.',
});

const ITC011 = defineItc({
  id: 'ITC011',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Student View Shared Templates',
  description: 'Verify that a Student loads only shared template types via GET /template/shared on "/student/documents" matching the database without management controls',
  procedure: '1. Log in as a Student.\n'
           + '2. Open "/student/documents" on the Student portal.',
  expected: '1. The API GET /template/shared returns HTTP 200 with code = 1000.\n'
          + '2. Response totalElements matches SELECT COUNT(*) FROM file WHERE file_type IN (\'OUTLINE\', \'FINAL_REPORT\', \'DEFENSE_PRESENTATION\').\n'
          + '3. Shared templates (e.g., OUTLINE) are visible while internal types (e.g., TEMPLATE) are excluded, and no upload/edit/delete buttons are rendered.',
  precondition: '1. An active Student account exists and templates of both shared (OUTLINE) and hidden (TEMPLATE) types exist.',
});

const ITC012 = defineItc({
  id: 'ITC012',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  fn: 'Student View Shared Templates',
  description: 'Verify Student template search and filtering only exposes shared categories (OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION) and returns empty for hidden fileType',
  procedure: '1. On "/student/documents", search by keyword and filter by "Đề cương" (OUTLINE) in "Lọc theo loại tài liệu".\n'
           + '2. Request GET /template/shared?fileType=TEMPLATE as a Student.',
  expected: '1. Searching and filtering call GET /template/shared and return matching shared records consistent with the database.\n'
          + '2. The dropdown contains only "Đề cương", "Báo cáo toàn văn", and "Slide bảo vệ".\n'
          + '3. GET /template/shared?fileType=TEMPLATE returns HTTP 200 with totalElements = 0 and empty content.',
  precondition: '1. An active Student account and templates of shared and hidden types exist.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-081 .. TC-SEC-085)
// =============================================================================

const TC_SEC_081 = defineItcSec({
  id: 'TC-SEC-081',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  scenario: 'An unauthenticated user opens template pages and calls template management APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/department/documents-management", "/lecturer/templates", and "/student/documents", and call GET /template, GET /template/shared, POST /template, PUT /template/{publicId}, and DELETE /template/{publicId}',
  then: 'All API endpoints return HTTP 401 with code = 2000; browsers redirect to "/login" and display no template data',
});

const TC_SEC_082 = defineItcSec({
  id: 'TC-SEC-082',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  scenario: 'A logged-out Head of Major token is reused to access template management endpoints',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token',
  when: 'Call GET /template, POST /template, and DELETE /template/{publicId} with the logged-out access_token cookie',
  then: 'All three endpoints return HTTP 401 with code = 2000 and neither return nor modify template data',
});

const TC_SEC_083 = defineItcSec({
  id: 'TC-SEC-083',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  scenario: 'A forged or tampered access_token cookie is sent to template endpoints',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The client holds a malformed access_token cookie with an invalid JWT signature',
  when: 'Call GET /template, GET /template/shared, POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} with the tampered token',
  then: 'All endpoints return HTTP 401 with code = 2000 and return no template data',
});

const TC_SEC_084 = defineItcSec({
  id: 'TC-SEC-084',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  scenario: 'A Student attempts to call Head of Major write APIs or access "/department/documents-management"',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in as an active Student without role HEAD_OF_MAJOR',
  when: 'Call POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} as Student, and open "/department/documents-management"',
  then: 'All write endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI grants no management actions',
});

const TC_SEC_085 = defineItcSec({
  id: 'TC-SEC-085',
  feature: 'teamplate',
  module: 'TemplateManagement',
  sheet: 'TemplateManagement',
  scenario: 'A Supervisor attempts to call Head of Major write APIs or access "/department/documents-management"',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in as an active Supervisor without role HEAD_OF_MAJOR',
  when: 'Call POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} as Supervisor, and open "/department/documents-management"',
  then: 'All write endpoints return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"), database remains unchanged, and UI shows no Head of Major management actions',
});

// =============================================================================
// TESTS
// =============================================================================

const createdTemplateNames: string[] = [];

test.afterEach(async ({ request }) => {
  const namesToClean = createdTemplateNames.splice(0, createdTemplateNames.length);
  await cleanupTemplatesByNames(request, namesToClean);
});

test.describe('Template Management & Viewing', () => {
  test.describe('Head of Major flows', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page }) => {
      const dbTotal = await getDbTemplateTotal();
      const listRes = await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      expect(listRes.status()).toBe(200);
      const listJson = await listRes.json();
      expect(listJson.code).toBe(1000);
      expect(Number(listJson.data.totalElements)).toBe(dbTotal);

      await expect(page.getByLabel('Tìm theo tên tài liệu')).toBeVisible();
      await expect(page.getByLabel('Lọc theo loại tài liệu')).toBeVisible();
      await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toBeVisible();
      await expect(page.locator('table')).toBeVisible();
    });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const outlineName = `E2E Mẫu đề cương ${tag}`;
      const templateName = `E2E Biểu mẫu hướng dẫn ${tag}`;
      createdTemplateNames.push(outlineName, templateName);

      await createTemplateViaApi(request, token, { fileName: outlineName, fileType: 'OUTLINE' });
      await createTemplateViaApi(request, token, { fileName: templateName, fileType: 'TEMPLATE' });

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');

      const apiUrl = getApiBaseUrl();
      const searchPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/template' &&
          new URL(res.url()).searchParams.get('keyword') === outlineName,
      );
      await page.getByLabel('Tìm theo tên tài liệu').fill(outlineName);
      const searchRes = await searchPromise;
      expect(searchRes.status()).toBe(200);
      const searchJson = await searchRes.json();
      expect(searchJson.data.totalElements).toBe(1);
      await expect(page.getByText(outlineName)).toBeVisible();

      const filterPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/template' &&
          res.url().includes('fileType=OUTLINE'),
      );
      await page.getByLabel('Lọc theo loại tài liệu').selectOption('OUTLINE');
      const filterRes = await filterPromise;
      expect(filterRes.status()).toBe(200);
      expect((await filterRes.json()).data.content[0].fileType).toBe('OUTLINE');
      await expect(page.getByText(templateName)).toHaveCount(0);
    });

    test(ITC003.title, { annotation: ITC003.annotation }, async ({ page }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const tag = makeUniqueTag();
      const customName = `E2E Upload Đề cương ${tag}`;
      createdTemplateNames.push(customName);

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByRole('button', { name: 'Tải lên tài liệu' }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Tải lên tài liệu' })).toBeVisible();

      await dialog.locator('input[type="file"]').setInputFiles({
        name: `outline_${tag}.pdf`,
        mimeType: 'application/pdf',
        buffer: MINIMAL_PDF_BUFFER,
      });
      await dialog.getByLabel(/Tên tài liệu/).fill(customName);
      await dialog.getByLabel(/Loại tài liệu/).selectOption('OUTLINE');

      const postPromise = page.waitForResponse(
        (res) => res.url().endsWith('/template') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Tải lên' }).click();
      const postRes = await postPromise;
      expect(postRes.status()).toBe(200);
      const postJson = await postRes.json();
      expect(postJson.code).toBe(1000);
      expect(postJson.message).toBe('Thêm mới tài liệu thành công');

      await expect(page.getByText('Thêm mới tài liệu thành công')).toBeVisible();
      await expect(dialog).toBeHidden();
      await expect(page.getByText(customName)).toBeVisible();

      const dbRows = await findDbTemplateByName(customName);
      expect(dbRows.length).toBe(1);
      expect(dbRows[0].fileType).toBe('OUTLINE');
      expect(Number(dbRows[0].fileSize)).toBeGreaterThan(0);
      expect(dbRows[0].fileUrl).toBeTruthy();
      expect(dbRows[0].uploadedByEmail).toBe(headEmail);
    });

    test(ITC004.title, { annotation: ITC004.annotation }, async ({ page }) => {
      const tag = makeUniqueTag();
      const originalFileName = `e2e_auto_name_${tag}.txt`;
      createdTemplateNames.push(originalFileName);

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByRole('button', { name: 'Tải lên tài liệu' }).click();
      const dialog = page.getByRole('dialog');

      await dialog.locator('input[type="file"]').setInputFiles({
        name: originalFileName,
        mimeType: 'text/plain',
        buffer: Buffer.from(`Template text ${tag}`, 'utf8'),
      });
      await dialog.getByLabel(/Tên tài liệu/).fill('');
      await dialog.getByLabel(/Loại tài liệu/).selectOption('TEMPLATE');

      const postPromise = page.waitForResponse(
        (res) => res.url().endsWith('/template') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Tải lên' }).click();
      const postRes = await postPromise;
      expect(postRes.status()).toBe(200);
      expect((await postRes.json()).code).toBe(1000);
      await expect(dialog).toBeHidden();

      const dbRows = await findDbTemplateByName(originalFileName);
      expect(dbRows.length).toBe(1);
      expect(dbRows[0].fileType).toBe('TEMPLATE');
    });

    test(ITC005.title, { annotation: ITC005.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const countBefore = await getDbTemplateTotal();

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByRole('button', { name: 'Tải lên tài liệu' }).click();
      const dialog = page.getByRole('dialog');

      await dialog.getByRole('button', { name: 'Tải lên' }).click();
      await expect(dialog.getByText('Vui lòng chọn tài liệu cần tải lên')).toBeVisible();
      await expect(dialog.getByText('Vui lòng chọn loại tài liệu')).toBeVisible();

      await dialog.locator('input[type="file"]').setInputFiles({
        name: 'malware.exe',
        mimeType: 'application/octet-stream',
        buffer: Buffer.from('MZ', 'utf8'),
      });
      await dialog.getByRole('button', { name: 'Tải lên' }).click();
      await expect(
        dialog.getByText('Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)'),
      ).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const badExtRes = await request.post(`${apiUrl}/template`, {
        multipart: {
          file: { name: 'bad.exe', mimeType: 'application/octet-stream', buffer: Buffer.from('x') },
          fileName: 'Bad File',
          fileType: 'TEMPLATE',
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badExtRes.status()).toBe(400);
      expect((await badExtRes.json()).code).toBe(4000);

      const longNameRes = await request.post(`${apiUrl}/template`, {
        multipart: {
          file: { name: 'valid.txt', mimeType: 'text/plain', buffer: Buffer.from('ok') },
          fileName: 'A'.repeat(256),
          fileType: 'TEMPLATE',
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(longNameRes.status()).toBe(400);
      expect((await longNameRes.json()).code).toBe(4000);

      expect(await getDbTemplateTotal()).toBe(countBefore);
    });

    test(ITC006.title, { annotation: ITC006.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const oldName = `E2E Edit Orig ${tag}`;
      const newName = `E2E Edit Updated ${tag}`;
      createdTemplateNames.push(oldName, newName);

      const created = await createTemplateViaApi(request, token, {
        fileName: oldName,
        fileType: 'OUTLINE',
      });
      const dbBefore = await findDbTemplateByName(oldName);

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByLabel('Tìm theo tên tài liệu').fill(oldName);
      await expect(page.getByRole('button', { name: `Sửa ${oldName}` })).toBeVisible();
      await page.getByRole('button', { name: `Sửa ${oldName}` }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Sửa tài liệu' })).toBeVisible();
      await dialog.getByLabel(/Tên tài liệu/).fill(newName);
      await dialog.getByLabel(/Loại tài liệu/).selectOption('FINAL_REPORT');

      const putPromise = page.waitForResponse(
        (res) => res.url().includes(`/template/${created.publicId}`) && res.request().method() === 'PUT',
      );
      await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      const putJson = await putRes.json();
      expect(putJson.code).toBe(1000);
      expect(putJson.message).toBe('Cập nhật tài liệu thành công');

      await expect(page.getByText('Cập nhật tài liệu thành công')).toBeVisible();
      await expect(dialog).toBeHidden();

      const dbAfter = await findDbTemplateByName(newName);
      expect(dbAfter.length).toBe(1);
      expect(dbAfter[0].fileType).toBe('FINAL_REPORT');
      expect(dbAfter[0].fileUrl).toBe(dbBefore[0].fileUrl);
      expect(dbAfter[0].publicValue).toBe(dbBefore[0].publicValue);
    });

    test(ITC007.title, { annotation: ITC007.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const origName = `E2E Replace Orig ${tag}`;
      const newName = `E2E Replace Done ${tag}`;
      createdTemplateNames.push(origName, newName);

      const created = await createTemplateViaApi(request, token, {
        fileName: origName,
        fileType: 'TEMPLATE',
      });
      const dbBefore = await findDbTemplateByName(origName);

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByLabel('Tìm theo tên tài liệu').fill(origName);
      await page.getByRole('button', { name: `Sửa ${origName}` }).click();

      const dialog = page.getByRole('dialog');
      await dialog.getByLabel(/Tên tài liệu/).fill(newName);
      await dialog.locator('input[type="file"]').setInputFiles({
        name: `replacement_${tag}.pdf`,
        mimeType: 'application/pdf',
        buffer: MINIMAL_PDF_BUFFER,
      });

      const putPromise = page.waitForResponse(
        (res) => res.url().includes(`/template/${created.publicId}`) && res.request().method() === 'PUT',
      );
      await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      expect((await putRes.json()).code).toBe(1000);
      await expect(dialog).toBeHidden();

      const dbAfter = await findDbTemplateByName(newName);
      expect(dbAfter.length).toBe(1);
      expect(dbAfter[0].fileUrl).not.toBe(dbBefore[0].fileUrl);

      const apiUrl = getApiBaseUrl();
      const notFoundRes = await request.put(`${apiUrl}/template/00000000-0000-0000-0000-000000000000`, {
        multipart: { fileName: 'NotFound', fileType: 'OUTLINE' },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(notFoundRes.status()).toBe(404);
      const notFoundJson = await notFoundRes.json();
      expect(notFoundJson.code).toBe(3071);
      expect(notFoundJson.message).toBe('Không tìm thấy tài liệu');
    });

    test(ITC008.title, { annotation: ITC008.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const targetName = `E2E Delete Me ${tag}`;
      createdTemplateNames.push(targetName);

      const created = await createTemplateViaApi(request, token, {
        fileName: targetName,
        fileType: 'TEMPLATE',
      });

      await openTemplatesPage(page, `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`, '/template');
      await page.getByLabel('Tìm theo tên tài liệu').fill(targetName);
      await expect(page.getByRole('button', { name: `Xóa ${targetName}` })).toBeVisible();
      await page.getByRole('button', { name: `Xóa ${targetName}` }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Xóa tài liệu' })).toBeVisible();

      const deletePromise = page.waitForResponse(
        (res) => res.url().includes(`/template/${created.publicId}`) && res.request().method() === 'DELETE',
      );
      await dialog.getByRole('button', { name: 'Xác nhận xóa' }).click();
      const deleteRes = await deletePromise;
      expect(deleteRes.status()).toBe(200);
      const deleteJson = await deleteRes.json();
      expect(deleteJson.code).toBe(1000);
      expect(deleteJson.message).toBe('Xóa tài liệu thành công');

      await expect(page.getByText('Xóa tài liệu thành công')).toBeVisible();
      await expect(dialog).toBeHidden();
      expect((await findDbTemplateByName(targetName)).length).toBe(0);

      const apiUrl = getApiBaseUrl();
      const missingRes = await request.delete(`${apiUrl}/template/${created.publicId}`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(missingRes.status()).toBe(404);
      const missingJson = await missingRes.json();
      expect(missingJson.code).toBe(3071);
      expect(missingJson.message).toBe('Không tìm thấy tài liệu');
    });
  });

  test.describe('Supervisor view templates', () => {
    test.use({ storageState: '.auth/supervisor.json' });

    test(ITC009.title, { annotation: ITC009.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const outlineName = `E2E Sup Outline ${tag}`;
      const internalName = `E2E Sup Template ${tag}`;
      createdTemplateNames.push(outlineName, internalName);

      await createTemplateViaApi(request, headToken, { fileName: outlineName, fileType: 'OUTLINE' });
      await createTemplateViaApi(request, headToken, { fileName: internalName, fileType: 'TEMPLATE' });

      const dbTotal = await getDbTemplateTotal();
      const listRes = await openTemplatesPage(page, `${LECTURER_URL}${LECTURER_TEMPLATES_PATH}`, '/template');
      expect(listRes.status()).toBe(200);
      const listJson = await listRes.json();
      expect(listJson.code).toBe(1000);
      expect(Number(listJson.data.totalElements)).toBe(dbTotal);

      await expect(page.getByText(outlineName)).toBeVisible();
      await expect(page.getByText(internalName)).toBeVisible();
      await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toHaveCount(0);
      await expect(page.getByRole('button', { name: `Sửa ${outlineName}` })).toHaveCount(0);
      await expect(page.getByRole('button', { name: `Xóa ${outlineName}` })).toHaveCount(0);
    });

    test(ITC010.title, { annotation: ITC010.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const templateName = `E2E Sup Filter ${tag}`;
      createdTemplateNames.push(templateName);

      await createTemplateViaApi(request, headToken, { fileName: templateName, fileType: 'TEMPLATE' });

      await openTemplatesPage(page, `${LECTURER_URL}${LECTURER_TEMPLATES_PATH}`, '/template');
      const apiUrl = getApiBaseUrl();

      const searchPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/template' &&
          new URL(res.url()).searchParams.get('keyword') === templateName,
      );
      await page.getByLabel('Tìm theo tên tài liệu').fill(templateName);
      expect((await searchPromise).status()).toBe(200);

      const filterPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/template' &&
          res.url().includes('fileType=TEMPLATE'),
      );
      await page.getByLabel('Lọc theo loại tài liệu').selectOption('TEMPLATE');
      expect((await filterPromise).status()).toBe(200);

      const downloadBtn = page.getByRole('button', { name: templateName });
      await expect(downloadBtn).toBeVisible();
      await expect(downloadBtn).toHaveAttribute('title', `Tải về: ${templateName}`);
    });
  });

  test.describe('Student view shared templates', () => {
    test.use({ storageState: '.auth/student.json' });

    test(ITC011.title, { annotation: ITC011.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const tag = makeUniqueTag();
      const sharedName = `E2E Shared Outline ${tag}`;
      const hiddenName = `E2E Hidden Template ${tag}`;
      createdTemplateNames.push(sharedName, hiddenName);

      await createTemplateViaApi(request, headToken, { fileName: sharedName, fileType: 'OUTLINE' });
      await createTemplateViaApi(request, headToken, { fileName: hiddenName, fileType: 'TEMPLATE' });

      const dbSharedTotal = await getDbSharedTemplateTotal();
      const listRes = await openTemplatesPage(page, `${STUDENT_URL}${STUDENT_DOCUMENTS_PATH}`, '/template/shared');
      expect(listRes.status()).toBe(200);
      const listJson = await listRes.json();
      expect(listJson.code).toBe(1000);
      expect(Number(listJson.data.totalElements)).toBe(dbSharedTotal);

      await expect(page.getByText(sharedName)).toBeVisible();
      await expect(page.getByText(hiddenName)).toHaveCount(0);
      await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toHaveCount(0);
      await expect(page.getByRole('button', { name: `Sửa ${sharedName}` })).toHaveCount(0);
      await expect(page.getByRole('button', { name: `Xóa ${sharedName}` })).toHaveCount(0);
    });

    test(ITC012.title, { annotation: ITC012.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const studentEmail = getRoleEmail('E2E_EMAIL_STUDENT');
      const { token: studentToken } = await loginPostman(request, studentEmail);

      const tag = makeUniqueTag();
      const sharedName = `E2E Sv Filter ${tag}`;
      const hiddenName = `E2E Sv Hidden ${tag}`;
      createdTemplateNames.push(sharedName, hiddenName);

      await createTemplateViaApi(request, headToken, { fileName: sharedName, fileType: 'OUTLINE' });
      await createTemplateViaApi(request, headToken, { fileName: hiddenName, fileType: 'TEMPLATE' });

      await openTemplatesPage(page, `${STUDENT_URL}${STUDENT_DOCUMENTS_PATH}`, '/template/shared');

      const typeSelect = page.getByLabel('Lọc theo loại tài liệu');
      const optionTexts = await typeSelect.locator('option').allTextContents();
      expect(optionTexts).toEqual(['Tất cả loại', 'Đề cương', 'Báo cáo toàn văn', 'Slide bảo vệ']);

      const apiUrl = getApiBaseUrl();
      const searchPromise = page.waitForResponse(
        (res) =>
          res.url().startsWith(apiUrl) &&
          new URL(res.url()).pathname === '/template/shared' &&
          new URL(res.url()).searchParams.get('keyword') === sharedName,
      );
      await page.getByLabel('Tìm theo tên tài liệu').fill(sharedName);
      expect((await searchPromise).status()).toBe(200);
      await expect(page.getByText(sharedName)).toBeVisible();

      const hiddenTypeRes = await request.get(`${apiUrl}/template/shared`, {
        params: { fileType: 'TEMPLATE' },
        headers: { Cookie: `access_token=${studentToken}` },
      });
      expect(hiddenTypeRes.status()).toBe(200);
      const hiddenTypeJson = await hiddenTypeRes.json();
      expect(hiddenTypeJson.code).toBe(1000);
      expect(hiddenTypeJson.data.totalElements).toBe(0);
      expect(hiddenTypeJson.data.content).toEqual([]);
    });
  });

  // ===========================================================================
  // SECURITY TESTS (TC-SEC-081 .. TC-SEC-085)
  // ===========================================================================

  test.describe('SecurityTest - Template Management', () => {
    test(TC_SEC_081.title, { annotation: TC_SEC_081.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/template`),
        request.get(`${apiUrl}/template/shared`),
        request.post(`${apiUrl}/template`, {
          multipart: {
            file: { name: 'a.txt', mimeType: 'text/plain', buffer: Buffer.from('a') },
            fileType: 'TEMPLATE',
          },
        }),
        request.put(`${apiUrl}/template/${fakeId}`, {
          multipart: { fileName: 'x', fileType: 'TEMPLATE' },
        }),
        request.delete(`${apiUrl}/template/${fakeId}`),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      for (const targetUrl of [
        `${LECTURER_URL}${DEPT_TEMPLATES_PATH}`,
        `${LECTURER_URL}${LECTURER_TEMPLATES_PATH}`,
        `${STUDENT_URL}${STUDENT_DOCUMENTS_PATH}`,
      ]) {
        await page.goto(targetUrl);
        await page.waitForURL('**/login');
        await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toHaveCount(0);
      }
    });

    test(TC_SEC_082.title, { annotation: TC_SEC_082.annotation }, async ({ request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);

      for (const req of [
        request.get(`${apiUrl}/template`, { headers: { Cookie: `access_token=${token}` } }),
        request.post(`${apiUrl}/template`, {
          multipart: {
            file: { name: 'a.txt', mimeType: 'text/plain', buffer: Buffer.from('a') },
            fileType: 'TEMPLATE',
          },
          headers: { Cookie: `access_token=${token}` },
        }),
        request.delete(`${apiUrl}/template/${fakeId}`, { headers: { Cookie: `access_token=${token}` } }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }
    });

    test(TC_SEC_083.title, { annotation: TC_SEC_083.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const tampered = 'invalid.tampered.jwt.token';
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/template`, { headers: { Cookie: `access_token=${tampered}` } }),
        request.get(`${apiUrl}/template/shared`, { headers: { Cookie: `access_token=${tampered}` } }),
        request.post(`${apiUrl}/template`, {
          multipart: {
            file: { name: 'a.txt', mimeType: 'text/plain', buffer: Buffer.from('a') },
            fileType: 'TEMPLATE',
          },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.put(`${apiUrl}/template/${fakeId}`, {
          multipart: { fileName: 'x', fileType: 'TEMPLATE' },
          headers: { Cookie: `access_token=${tampered}` },
        }),
        request.delete(`${apiUrl}/template/${fakeId}`, { headers: { Cookie: `access_token=${tampered}` } }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }
    });

    test(TC_SEC_084.title, { annotation: TC_SEC_084.annotation }, async ({ browser, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const studentEmail = getRoleEmail('E2E_EMAIL_STUDENT');
      const { token: studentToken } = await loginPostman(request, studentEmail);
      const apiUrl = getApiBaseUrl();

      const tag = makeUniqueTag();
      const sampleName = `E2E SecStu ${tag}`;
      createdTemplateNames.push(sampleName);
      const created = await createTemplateViaApi(request, headToken, {
        fileName: sampleName,
        fileType: 'OUTLINE',
      });
      const countBefore = await getDbTemplateTotal();

      for (const req of [
        request.post(`${apiUrl}/template`, {
          multipart: {
            file: { name: 's.txt', mimeType: 'text/plain', buffer: Buffer.from('s') },
            fileName: 'Hacker Student',
            fileType: 'OUTLINE',
          },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.put(`${apiUrl}/template/${created.publicId}`, {
          multipart: { fileName: 'Hacked', fileType: 'TEMPLATE' },
          headers: { Cookie: `access_token=${studentToken}` },
        }),
        request.delete(`${apiUrl}/template/${created.publicId}`, {
          headers: { Cookie: `access_token=${studentToken}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        expect((await res.json()).code).toBe(2001);
      }

      expect(await getDbTemplateTotal()).toBe(countBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(studentToken, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${DEPT_TEMPLATES_PATH}`);
        await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_085.title, { annotation: TC_SEC_085.annotation }, async ({ browser, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token: headToken } = await loginPostman(request, headEmail);
      const supervisorEmail = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const { token: supervisorToken } = await loginPostman(request, supervisorEmail);
      const apiUrl = getApiBaseUrl();

      const tag = makeUniqueTag();
      const sampleName = `E2E SecSup ${tag}`;
      createdTemplateNames.push(sampleName);
      const created = await createTemplateViaApi(request, headToken, {
        fileName: sampleName,
        fileType: 'TEMPLATE',
      });
      const countBefore = await getDbTemplateTotal();

      for (const req of [
        request.post(`${apiUrl}/template`, {
          multipart: {
            file: { name: 'g.txt', mimeType: 'text/plain', buffer: Buffer.from('g') },
            fileName: 'Hacker Supervisor',
            fileType: 'TEMPLATE',
          },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.put(`${apiUrl}/template/${created.publicId}`, {
          multipart: { fileName: 'Hacked By Sup', fileType: 'OUTLINE' },
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
        request.delete(`${apiUrl}/template/${created.publicId}`, {
          headers: { Cookie: `access_token=${supervisorToken}` },
        }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        expect((await res.json()).code).toBe(2001);
      }

      expect(await getDbTemplateTotal()).toBe(countBefore);

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(supervisorToken, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${DEPT_TEMPLATES_PATH}`);
        await expect(page.getByRole('button', { name: 'Tải lên tài liệu' })).toHaveCount(0);
      } finally {
        await context.close();
      }
    });
  });
});
