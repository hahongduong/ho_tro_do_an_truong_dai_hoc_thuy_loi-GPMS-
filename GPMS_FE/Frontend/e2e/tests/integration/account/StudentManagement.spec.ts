import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import zlib from 'node:zlib';
import {
  buildAccessTokenCookie,
  getApiBaseUrl,
  loginPostman,
} from '../../../support/api';
import { dbSelect } from '../../../support/db';
import { defineItc, defineItcSec } from '../../../support/integration-test-case';

const LECTURER_URL = 'http://localhost:5173';
const STUDENT_MANAGEMENT_PATH = '/department/student-management';

function getRoleEmail(envVar: string): string {
  const email = process.env[envVar]?.trim();
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

function makeUniqueSuffix(): string {
  const now = Date.now().toString();
  const rand = Math.floor(10 + Math.random() * 90).toString();
  return `${now.slice(-6)}${rand}`; // 8 digits
}

function buildTestStudent(suffix: string, majorName: string, label = 'Test') {
  return {
    studentCode: `99${suffix}`,
    firstName: 'Nguyễn Văn',
    lastName: label,
    email: `itc.sv.${suffix}.${label.toLowerCase()}@gmail.com`,
    phone: `09${suffix}`,
    batch: 'K65',
    className: '65KTPM1',
    major: majorName,
  };
}

// =============================================================================
// Minimal OOXML (.xlsx) Builder (zero external dependencies)
// =============================================================================

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function escapeXml(value: string): string {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&apos;');
}

function colLetter(index: number): string {
  return String.fromCharCode(65 + index);
}

function buildZip(entries: Array<{ name: string; content: string }>): Buffer {
  const localParts: Buffer[] = [];
  const centralParts: Buffer[] = [];
  let offset = 0;

  for (const entry of entries) {
    const nameBuf = Buffer.from(entry.name, 'utf8');
    const rawBuf = Buffer.from(entry.content, 'utf8');
    const compressedBuf = zlib.deflateRawSync(rawBuf);
    const crc = crc32(rawBuf);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0x0800, 6);
    localHeader.writeUInt16LE(8, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(crc, 14);
    localHeader.writeUInt32LE(compressedBuf.length, 18);
    localHeader.writeUInt32LE(rawBuf.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localParts.push(localHeader, nameBuf, compressedBuf);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(20, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0x0800, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(crc, 16);
    centralHeader.writeUInt32LE(compressedBuf.length, 20);
    centralHeader.writeUInt32LE(rawBuf.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralParts.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compressedBuf.length;
  }

  const centralSize = centralParts.reduce((sum, part) => sum + part.length, 0);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(entries.length, 8);
  eocd.writeUInt16LE(entries.length, 10);
  eocd.writeUInt32LE(centralSize, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  return Buffer.concat([...localParts, ...centralParts, eocd]);
}

function buildStudentImportXlsx(rows: string[][]): Buffer {
  const rowsXml = rows
    .map((cells, rIdx) => {
      const rowNum = rIdx + 1;
      const cellsXml = cells
        .map(
          (val, cIdx) =>
            `<c r="${colLetter(cIdx)}${rowNum}" t="inlineStr"><is><t>${escapeXml(val)}</t></is></c>`,
        )
        .join('');
      return `<row r="${rowNum}">${cellsXml}</row>`;
    })
    .join('');

  return buildZip([
    {
      name: '[Content_Types].xml',
      content:
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">' +
        '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>' +
        '<Default Extension="xml" ContentType="application/xml"/>' +
        '<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>' +
        '<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>' +
        '</Types>',
    },
    {
      name: '_rels/.rels',
      content:
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">' +
        '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>' +
        '</Relationships>',
    },
    {
      name: 'xl/workbook.xml',
      content:
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" ' +
        'xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">' +
        '<sheets><sheet name="Sinh viên" sheetId="1" r:id="rId1"/></sheets>' +
        '</workbook>',
    },
    {
      name: 'xl/_rels/workbook.xml.rels',
      content:
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">' +
        '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>' +
        '</Relationships>',
    },
    {
      name: 'xl/worksheets/sheet1.xml',
      content:
        '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>' +
        '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">' +
        `<sheetData>${rowsXml}</sheetData>` +
        '</worksheet>',
    },
  ]);
}

// =============================================================================
// DB & API Helpers
// =============================================================================

async function getManagedAndOtherMajor(headEmail: string): Promise<{
  managedMajorId: number;
  managedMajorName: string;
  otherMajorId: number;
  otherMajorName: string;
}> {
  const managedRows = await dbSelect<{ id: number; name: string }>(
    `SELECT m.id, m.name
       FROM major m
       JOIN account a ON a.id = m.head_account_id
      WHERE a.email = ?
      LIMIT 1`,
    [headEmail],
  );
  expect(managedRows.length).toBeGreaterThan(0);

  const otherRows = await dbSelect<{ id: number; name: string }>(
    `SELECT m.id, m.name
       FROM major m
      WHERE m.id != ?
        AND m.status = 'ACTIVE'
      ORDER BY m.id
      LIMIT 1`,
    [managedRows[0].id],
  );
  expect(otherRows.length).toBeGreaterThan(0);

  return {
    managedMajorId: Number(managedRows[0].id),
    managedMajorName: managedRows[0].name,
    otherMajorId: Number(otherRows[0].id),
    otherMajorName: otherRows[0].name,
  };
}

async function getCurrentSemesterDbAndApi(
  request: APIRequestContext,
  token: string,
): Promise<{ dbId: number; publicId: string; name: string }> {
  const apiUrl = getApiBaseUrl();
  const res = await request.get(`${apiUrl}/semester/current`, {
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.status()).toBe(200);
  const json = await res.json();
  expect(json.code).toBe(1000);
  const semName = json.data.name as string;
  const rows = await dbSelect<{ id: number; name: string }>(
    `SELECT id, name FROM semester WHERE name = ? LIMIT 1`,
    [semName],
  );
  expect(rows.length).toBe(1);
  return {
    dbId: Number(rows[0].id),
    publicId: json.data.publicId as string,
    name: semName,
  };
}

async function getDbStudentCountInSemester(semesterDbId: number): Promise<number> {
  const rows = await dbSelect<{ total: number }>(
    `SELECT COUNT(*) AS total FROM thesis_topic WHERE semester_id = ?`,
    [semesterDbId],
  );
  return Number(rows[0].total);
}

async function findDbStudentRow(studentCode: string) {
  return dbSelect<{
    studentId: number;
    studentCode: string;
    batch: string;
    className: string;
    majorId: number;
    majorName: string;
    accountId: number;
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    accountStatus: number;
    topicId: number | null;
    currentStage: string | null;
    topicStatus: string | null;
  }>(
    `SELECT s.id AS studentId,
            s.student_code AS studentCode,
            s.batch AS batch,
            s.class_name AS className,
            m.id AS majorId,
            m.name AS majorName,
            a.id AS accountId,
            a.email AS email,
            a.first_name AS firstName,
            a.last_name AS lastName,
            a.phone AS phone,
            CAST(a.status AS UNSIGNED) AS accountStatus,
            t.id AS topicId,
            t.current_stage AS currentStage,
            t.status AS topicStatus
       FROM student s
       JOIN account a ON a.id = s.account_id
       JOIN major m ON m.id = s.major_id
       LEFT JOIN thesis_topic t ON t.student_id = s.id
      WHERE s.student_code = ?`,
    [studentCode],
  );
}

async function cleanupStudentByCode(
  request: APIRequestContext,
  token: string,
  semesterPublicId: string,
  studentCode: string,
): Promise<void> {
  const apiUrl = getApiBaseUrl();
  const listRes = await request.get(`${apiUrl}/student`, {
    params: { semesterId: semesterPublicId, keyword: studentCode, page: '0', size: '5' },
    headers: { Cookie: `access_token=${token}` },
  });
  if (!listRes.ok()) return;
  const listJson = await listRes.json();
  const items = (listJson.data?.content ?? []) as Array<{ publicId: string; studentCode: string }>;
  const match = items.find((item) => item.studentCode === studentCode);
  if (!match) return;

  await request.delete(`${apiUrl}/student/${match.publicId}`, {
    params: { semesterId: semesterPublicId },
    headers: { Cookie: `access_token=${token}` },
  });
}

async function createStudentViaApi(
  request: APIRequestContext,
  token: string,
  student: ReturnType<typeof buildTestStudent>,
): Promise<string> {
  const apiUrl = getApiBaseUrl();
  const createRes = await request.post(`${apiUrl}/student`, {
    data: student,
    headers: { Cookie: `access_token=${token}` },
  });
  expect(createRes.status()).toBe(200);
  const createJson = await createRes.json();
  expect(createJson.code).toBe(1000);

  const listRes = await request.get(`${apiUrl}/student`, {
    params: { keyword: student.studentCode, page: '0', size: '5' },
    headers: { Cookie: `access_token=${token}` },
  });
  expect(listRes.status()).toBe(200);
  const listJson = await listRes.json();
  const match = (listJson.data?.content ?? []).find(
    (s: { studentCode: string }) => s.studentCode === student.studentCode,
  );
  expect(match?.publicId).toBeTruthy();
  return match.publicId as string;
}

async function openStudentManagementPage(page: Page) {
  const apiUrl = getApiBaseUrl();
  const studentsListPromise = page.waitForResponse(
    (res) =>
      res.url().startsWith(apiUrl) &&
      new URL(res.url()).pathname === '/student' &&
      res.url().includes('semesterId=') &&
      res.request().method() === 'GET',
  );
  await page.goto(`${LECTURER_URL}${STUDENT_MANAGEMENT_PATH}`);
  const listRes = await studentsListPromise;
  return listRes;
}

const createdAdminStudentCodes: string[] = [];

async function ensureOutOfScopeStudentInSemester(
  request: APIRequestContext,
  managedMajorId: number,
  otherMajorName: string,
  semesterDbId: number,
): Promise<{
  studentCode: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  batch: string;
  className: string;
  majorName: string;
}> {
  const existing = await dbSelect<{
    studentCode: string;
    firstName: string;
    lastName: string;
    email: string;
    phone: string;
    batch: string;
    className: string;
    majorName: string;
  }>(
    `SELECT s.student_code AS studentCode,
            a.first_name AS firstName,
            a.last_name AS lastName,
            a.email AS email,
            a.phone AS phone,
            s.batch AS batch,
            s.class_name AS className,
            m.name AS majorName
       FROM student s
       JOIN account a ON a.id = s.account_id
       JOIN major m ON m.id = s.major_id
       JOIN thesis_topic t ON t.student_id = s.id
      WHERE s.major_id != ?
        AND t.semester_id = ?
      LIMIT 1`,
    [managedMajorId, semesterDbId],
  );
  if (existing.length > 0) {
    return existing[0];
  }

  const adminEmail = getRoleEmail('E2E_EMAIL_ADMIN');
  const { token: adminToken } = await loginPostman(request, adminEmail);
  const created = buildTestStudent(makeUniqueSuffix(), otherMajorName, 'OtherMajor');
  createdAdminStudentCodes.push(created.studentCode);
  await createStudentViaApi(request, adminToken, created);
  return {
    studentCode: created.studentCode,
    firstName: created.firstName,
    lastName: created.lastName,
    email: created.email,
    phone: created.phone,
    batch: created.batch,
    className: created.className,
    majorName: otherMajorName,
  };
}

async function fillStudentForm(
  dialog: ReturnType<Page['getByRole']>,
  values: Partial<ReturnType<typeof buildTestStudent>>,
  includeMajor = true,
) {
  if (values.studentCode !== undefined) {
    await dialog.getByLabel(/Mã sinh viên/).fill(values.studentCode);
  }
  if (values.email !== undefined) {
    await dialog.getByLabel(/Email/).fill(values.email);
  }
  if (values.firstName !== undefined) {
    await dialog.getByLabel(/Họ và tên đệm/).fill(values.firstName);
  }
  if (values.lastName !== undefined) {
    await dialog.getByLabel(/^Tên/).fill(values.lastName);
  }
  if (values.phone !== undefined) {
    await dialog.getByLabel(/Số điện thoại/).fill(values.phone);
  }
  if (values.batch !== undefined) {
    await dialog.getByLabel(/Khóa/).fill(values.batch);
  }
  if (values.className !== undefined) {
    await dialog.getByLabel(/Lớp/).fill(values.className);
  }
  if (includeMajor && values.major !== undefined) {
    await dialog.getByLabel(/Ngành/).selectOption({ label: values.major });
  }
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC001 .. ITC016)
// =============================================================================

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'View And Filter Student List',
  description: 'Verify that a Head of Major opens the Student Management page, loads students of all majors in the current semester via GET /student, and matches the database count',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Navigate to "/department/student-management".',
  expected: '1. The APIs GET /semester, GET /semester/current, GET /major, GET /student/batch, and GET /student return HTTP 200 with code = 1000.\n'
          + '2. The totalElements count returned by GET /student matches the thesis_topic record count for the current semester in the database (including students from other majors).\n'
          + '3. The UI displays the student table, semester selectors, and action buttons "Export file", "Import File", and "Thêm sinh viên".',
  precondition: '1. An active Head of Major account exists and is assigned to manage a major.\n'
              + '2. An ONGOING current semester exists in the system.',
});

const ITC002 = defineItc({
  id: 'ITC002',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'View And Filter Student List',
  description: 'Verify searching by keyword, filtering by batch, major, and status, sorting by name, and rejecting invalid status/sort parameters on GET /student',
  procedure: '1. Open "/department/student-management" as a Head of Major.\n'
           + '2. Search by a student code in "Tìm kiếm sinh viên", filter by "Lọc theo khóa", "Lọc theo bộ môn", and "Lọc theo trạng thái", and sort by "Họ và tên".\n'
           + '3. Call GET /student with an invalid status or invalid sort field.',
  expected: '1. Filtering and sorting call GET /student with matching query params and return HTTP 200 with records matching the database.\n'
          + '2. Invalid status returns HTTP 400 with code = 3026 ("Trạng thái lọc không hợp lệ") and invalid sort returns HTTP 400 with code = 1008 ("Trường sắp xếp không hợp lệ").',
  precondition: '1. An active Head of Major account exists and at least one student is enrolled in the current semester.',
});

const ITC003 = defineItc({
  id: 'ITC003',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'View Student Detail',
  description: 'Verify clicking a student row opens the Student Detail popup via GET /student/{publicId} and displays accurate information matching the database',
  procedure: '1. Open "/department/student-management" as a Head of Major.\n'
           + '2. Click on a student row in the table.',
  expected: '1. The API GET /student/{publicId} returns HTTP 200 with code = 1000.\n'
          + '2. The modal "Thông tin sinh viên" displays the student code, full name, email, phone, major, class, batch, and login status matching the database.',
  precondition: '1. An active Head of Major account exists and at least one student exists in the current semester.',
});

const ITC004 = defineItc({
  id: 'ITC004',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Create Student Manually',
  description: 'Verify creating a new student manually in the managed major persists Account, Student, and ThesisTopic in the current semester and displays them in the table',
  procedure: '1. Open "/department/student-management" as a Head of Major and click "Thêm sinh viên".\n'
           + '2. Fill all 8 valid fields with a major managed by the Head of Major and click "Thêm sinh viên".',
  expected: '1. The API POST /student returns HTTP 200 with code = 1000 and message "Thêm sinh viên thành công".\n'
          + '2. A green toast "Thêm sinh viên thành công" is displayed and the dialog closes.\n'
          + '3. The database contains the new active Account (status = true), Student, and ThesisTopic (STAGE_1_REGISTERING_ADVISOR, IN_PROGRESS) in the current semester.',
  precondition: '1. An active Head of Major account and an ONGOING current semester exist in the system.',
});

const ITC005 = defineItc({
  id: 'ITC005',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Create Student Manually',
  description: 'Verify manual creation rejects empty fields and invalid formats (studentCode, email domain @gmail.com, phone, batch, className) without writing to the database',
  procedure: '1. Open "Thêm sinh viên" dialog and submit with empty fields.\n'
           + '2. Enter invalid formats (e.g., 5-digit studentCode, "@tlu.edu.vn" email, invalid phone, invalid batch) and submit.\n'
           + '3. Call POST /student directly with invalid inputs to verify server-side validation.',
  expected: '1. Form validation displays Vietnamese error messages for each invalid/empty field and prevents invalid creation.\n'
          + '2. Direct POST /student with invalid data returns HTTP 400 with code = 4000.\n'
          + '3. No Account or Student record is inserted into the database.',
  precondition: '1. An active Head of Major account and an ONGOING current semester exist in the system.',
});

const ITC006 = defineItc({
  id: 'ITC006',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Create Student Manually',
  description: 'Verify manual creation rejects duplicate studentCode, email, or phone against existing accounts with HTTP 409 code 3014',
  procedure: '1. Open "Thêm sinh viên" dialog and enter a studentCode, email, or phone that already belongs to another account.\n'
           + '2. Submit the form.',
  expected: '1. The API POST /student returns HTTP 409 with code = 3014 and message ending in "trùng với tài khoản đã tồn tại trong hệ thống".\n'
          + '2. The dialog remains open and displays the server error alert without inserting duplicate rows into the database.',
  precondition: '1. An active Head of Major account and an existing student/account exist in the system.',
});

const ITC007 = defineItc({
  id: 'ITC007',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Create Student Manually',
  description: 'Verify manual re-entry of an existing student in the current semester warns 1101 when unchanged and updates className/phone when modified',
  procedure: '1. Submit "Thêm sinh viên" with identical information of an existing student in the current semester.\n'
           + '2. Open "Thêm sinh viên" again with the same 6 immutable fields but modified "Lớp" and "Số điện thoại", and submit.',
  expected: '1. Identical input returns HTTP 200 with code = 1101 and message "Sinh viên đã có trong học kỳ, thông tin không thay đổi" (yellow warning toast).\n'
          + '2. Modified className and phone return HTTP 200 with code = 1000 and message "Đã cập nhật: Lớp, Số điện thoại", updating the database accordingly.',
  precondition: '1. A student already exists in the current semester within the Head of Major managed major.',
});

const ITC008 = defineItc({
  id: 'ITC008',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Create Student Manually',
  description: 'Verify manual creation selecting an out-of-scope major is rejected with HTTP 403 code 3018 and writes nothing to the database',
  procedure: '1. Open "Thêm sinh viên" dialog as a Head of Major.\n'
           + '2. Fill valid student details and select a major not managed by this Head of Major, then submit.',
  expected: '1. The API POST /student returns HTTP 403 with code = 3018 and message "Bạn không có quyền thao tác trên ngành này".\n'
          + '2. The dialog displays the error message and creates no record in the database.',
  precondition: '1. An active Head of Major account and at least one other active major outside their scope exist.',
});

const ITC009 = defineItc({
  id: 'ITC009',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Update Student Information',
  description: 'Verify submitting the Edit Student dialog without changing any fields returns HTTP 200 code 1103 and shows a warning without modifying the database',
  procedure: '1. Open "/department/student-management" and click the "Sửa thông tin" icon on a managed student.\n'
           + '2. Keep all fields unchanged and click "Lưu thay đổi".',
  expected: '1. The API PUT /student/{publicId} returns HTTP 200 with code = 1103 and message "Thông tin sinh viên không thay đổi".\n'
          + '2. The dialog closes and the database record remains unchanged.',
  precondition: '1. A student belonging to the Head of Major managed major exists in the current semester.',
});

const ITC010 = defineItc({
  id: 'ITC010',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Update Student Information',
  description: 'Verify updating student profile fields (firstName, lastName, phone, className) saves changes to the database and keeps major and account status unchanged',
  procedure: '1. Click the "Sửa thông tin" icon on a managed student row.\n'
           + '2. Modify "Họ và tên đệm", "Tên", "Số điện thoại", and "Lớp", then click "Lưu thay đổi".',
  expected: '1. The API PUT /student/{publicId} returns HTTP 200 with code = 1000 and message listing updated fields (e.g., "Đã cập nhật: ...").\n'
          + '2. A green success toast appears and the table shows the updated information.\n'
          + '3. The database confirms updated Account and Student fields while major_id and account.status remain unchanged.',
  precondition: '1. A student belonging to the Head of Major managed major exists in the current semester.',
});

const ITC011 = defineItc({
  id: 'ITC011',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Update Student Information',
  description: 'Verify attempting to update a student from an out-of-scope major returns HTTP 403 code 3032 and does not modify the database',
  procedure: '1. Filter or locate a student belonging to a major not managed by the Head of Major.\n'
           + '2. Open "Sửa thông tin" (or send PUT /student/{publicId}) with modified className and submit.',
  expected: '1. The API PUT /student/{publicId} returns HTTP 403 with code = 3032 and message "Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách".\n'
          + '2. The database record for that student remains unmodified.',
  precondition: '1. A student belonging to an out-of-scope major exists in the database.',
});

const ITC012 = defineItc({
  id: 'ITC012',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Import Students From Excel',
  description: 'Verify uploading a non-.xlsx file or corrupted .xlsx file is rejected with validation error 4000 and writes no data',
  procedure: '1. Open "Import danh sách sinh viên" via the "Import File" button.\n'
           + '2. Select an invalid non-.xlsx file in the UI, and verify corrupted .xlsx upload via POST /student/import.',
  expected: '1. Invalid file format is rejected with message "File import phải có định dạng .xlsx" (HTTP 400, code = 4000 on API).\n'
          + '2. No student or account rows are inserted into the database.',
  precondition: '1. An active Head of Major account and an ONGOING current semester exist in the system.',
});

const ITC013 = defineItc({
  id: 'ITC013',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Import Students From Excel',
  description: 'Verify Excel partial import persists valid rows in the managed major, flags unchanged rows as WARNING (1101) and invalid/out-of-scope rows as ERROR',
  procedure: '1. Prepare an 8-column ".xlsx" file containing 1 valid new student, 1 unchanged existing student in the current semester, and 1 out-of-scope/invalid row.\n'
           + '2. Open "Import File", upload the ".xlsx" file, and click "Xác nhận Import".',
  expected: '1. The API POST /student/import returns HTTP 200 with code = 1000 and message "Xử lý file import hoàn tất".\n'
          + '2. Response reports totalRows = 3, successCount = 1, warningCount = 1, errorCount = 1.\n'
          + '3. The "Kết quả import sinh viên" dialog displays tabs "Lỗi", "Cảnh báo", and "Thành công" with accurate counts.\n'
          + '4. Only the valid new student is persisted in the database.',
  precondition: '1. An active Head of Major account, an existing student in the current semester, and an ONGOING semester exist.',
});

const ITC014 = defineItc({
  id: 'ITC014',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Export Students To Excel',
  description: 'Verify exporting the student list downloads a valid Excel (.xlsx) file via GET /student/export matching the selected semester and filters',
  procedure: '1. Open "/department/student-management" and click "Export file".\n'
           + '2. Confirm export in the "Export danh sách sinh viên" dialog by clicking "Export".',
  expected: '1. The API GET /student/export returns HTTP 200 with Content-Type application/vnd.openxmlformats-officedocument.spreadsheetml.sheet and Content-Disposition containing "danh_sach_sinh_vien.xlsx".\n'
          + '2. The downloaded .xlsx file has non-empty binary content and the export dialog closes.',
  precondition: '1. An active Head of Major account exists and a semester is selected.',
});

const ITC015 = defineItc({
  id: 'ITC015',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Delete Student From Semester',
  description: 'Verify deleting an untouched newly added student via UI removes their ThesisTopic, Student, and Account from the database',
  procedure: '1. Search for a newly created untouched student on "/department/student-management".\n'
           + '2. Click the "Xóa khỏi học kỳ" trash icon, then click "Xác nhận xóa".',
  expected: '1. The API DELETE /student/{publicId}?semesterId=... returns HTTP 200 with code = 1000 and message "Xóa sinh viên thành công".\n'
          + '2. A green success toast appears and the row disappears from the table.\n'
          + '3. The database confirms the ThesisTopic, Student, and Account records have been removed.',
  precondition: '1. An untouched student in the Head of Major managed major exists only in the current semester.',
});

const ITC016 = defineItc({
  id: 'ITC016',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  fn: 'Delete Student From Semester',
  description: 'Verify deleting an out-of-scope student returns HTTP 403 code 3032, non-existent ID returns HTTP 404 code 3008, and a student with advisor/topic registration returns HTTP 409 code 3028',
  procedure: '1. Send DELETE /student/{publicId}?semesterId=... for an out-of-scope student and a random non-existent UUID.\n'
           + '2. Send DELETE /student/{publicId}?semesterId=... for a student who has already registered an advisor or topic.',
  expected: '1. Out-of-scope student returns HTTP 403 with code = 3032; non-existent UUID returns HTTP 404 with code = 3008 ("Sinh viên không tồn tại").\n'
          + '2. Student with advisor/topic registration returns HTTP 409 with code = 3028 ("Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa").\n'
          + '3. All referenced database records remain intact.',
  precondition: '1. An out-of-scope student and (in DB/test setup) a student with advisor/topic registration exist.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-075 .. TC-SEC-080)
// =============================================================================

const TC_SEC_075 = defineItcSec({
  id: 'TC-SEC-075',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'An unauthenticated user opens "/department/student-management" and calls student management APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/department/student-management" and call GET /student, POST /student, PUT /student/{publicId}, DELETE /student/{publicId}, POST /student/import, and GET /student/export',
  then: 'All API endpoints return HTTP 401 with code = 2000; the browser redirects to "/login" and leaks no student data',
});

const TC_SEC_076 = defineItcSec({
  id: 'TC-SEC-076',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'A logged-out Head of Major token is reused to access student management endpoints',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged-out token',
  technique: 'STATE_TRANSITION',
  given: 'The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token',
  when: 'Call GET /student and POST /student with the logged-out access_token cookie',
  then: 'Both endpoints return HTTP 401 with code = 2000 and no student data is returned or modified',
});

const TC_SEC_077 = defineItcSec({
  id: 'TC-SEC-077',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'A forged or tampered access_token cookie is sent to student management endpoints',
  roleSession: 'Tampered token (Invalid JWT signature)',
  technique: 'ERROR_GUESSING',
  given: 'The client holds a malformed access_token cookie with an invalid JWT signature',
  when: 'Call GET /student, POST /student, PUT /student/{publicId}, and DELETE /student/{publicId} with the tampered token',
  then: 'All endpoints return HTTP 401 with code = 2000 and return no student data',
});

const TC_SEC_078 = defineItcSec({
  id: 'TC-SEC-078',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'A Student role attempts to open "/department/student-management" and call Head of Major student management APIs',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in as an active Student without VIEW_STUDENT, EXPORT_STUDENT, or IMPORT_STUDENT authorities',
  when: 'Open "/department/student-management" in the browser and call GET /student, GET /student/{publicId}, POST /student, PUT /student/{publicId}, DELETE /student/{publicId}, POST /student/import, and GET /student/export',
  then: 'All API calls return HTTP 403 with code = 2001 ("Bạn không có quyền truy cập (access denied)"); the browser denies access and renders no student management data',
});

const TC_SEC_079 = defineItcSec({
  id: 'TC-SEC-079',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'A Supervisor without Head of Major role calls student write endpoints',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in as an active Supervisor without IMPORT_STUDENT authority',
  when: 'Call POST /student, POST /student/import, PUT /student/{publicId}, and DELETE /student/{publicId}',
  then: 'All write endpoints return HTTP 403 with code = 2001 and write no data to the database',
});

const TC_SEC_080 = defineItcSec({
  id: 'TC-SEC-080',
  feature: 'account',
  module: 'StudentManagement',
  sheet: 'StudentManagement',
  scenario: 'Major scope isolation: Head of Major attempts to create, update, or delete a student in another major',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged in',
  technique: 'EP',
  given: 'Logged in as a Head of Major managing Major A while Major B and a student in Major B exist in the database',
  when: 'Call POST /student with Major B, and call PUT /student/{publicId} and DELETE /student/{publicId}?semesterId=... targeting a student in Major B',
  then: 'POST /student returns HTTP 403 with code = 3018 ("Bạn không có quyền thao tác trên ngành này"); PUT and DELETE return HTTP 403 with code = 3032 ("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"); database records in Major B remain unchanged',
});

// =============================================================================
// TESTS
// =============================================================================

const createdStudentCodes: string[] = [];

test.afterEach(async ({ request }) => {
  if (createdStudentCodes.length > 0) {
    const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
    const { token } = await loginPostman(request, headEmail);
    const sem = await getCurrentSemesterDbAndApi(request, token);
    while (createdStudentCodes.length > 0) {
      const code = createdStudentCodes.pop()!;
      await cleanupStudentByCode(request, token, sem.publicId, code);
    }
  }
  if (createdAdminStudentCodes.length > 0) {
    const adminEmail = getRoleEmail('E2E_EMAIL_ADMIN');
    const { token: adminToken } = await loginPostman(request, adminEmail);
    const sem = await getCurrentSemesterDbAndApi(request, adminToken);
    while (createdAdminStudentCodes.length > 0) {
      const code = createdAdminStudentCodes.pop()!;
      await cleanupStudentByCode(request, adminToken, sem.publicId, code);
    }
  }
});

test.describe('Student Management - Head of Major', () => {
  test.describe('Authenticated Head of Major flows', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC001.title, { annotation: ITC001.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);
      const dbTotal = await getDbStudentCountInSemester(sem.dbId);

      const listRes = await openStudentManagementPage(page);
      expect(listRes.status()).toBe(200);
      const listJson = await listRes.json();
      expect(listJson.code).toBe(1000);
      const totalElements = listJson.data.page?.totalElements ?? listJson.data.totalElements;
      expect(Number(totalElements)).toBe(dbTotal);

      await expect(page.getByRole('button', { name: 'Export file' })).toBeVisible();
      await expect(page.getByRole('button', { name: 'Import File' })).toBeVisible();
      await expect(page.getByRole('button', { name: 'Thêm sinh viên' })).toBeVisible();
      await expect(page.getByLabel('Tìm kiếm sinh viên')).toBeVisible();
      await expect(page.locator('table')).toBeVisible();
    });

    test(ITC002.title, { annotation: ITC002.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Filter');
      createdStudentCodes.push(student.studentCode);
      await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);

      const searchPromise = page.waitForResponse(
        (res) =>
          res.url().includes('/student') &&
          res.url().includes(`keyword=${student.studentCode}`) &&
          res.request().method() === 'GET',
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(student.studentCode);
      const searchRes = await searchPromise;
      expect(searchRes.status()).toBe(200);
      const searchJson = await searchRes.json();
      expect(searchJson.data.content.some((s: { studentCode: string }) => s.studentCode === student.studentCode)).toBe(true);

      const filterBatchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes('batch=K65') && res.request().method() === 'GET',
      );
      await page.getByLabel('Lọc theo khóa').selectOption('K65');
      expect((await filterBatchPromise).status()).toBe(200);

      const filterStatusPromise = page.waitForResponse(
        (res) =>
          res.url().includes('/student') &&
          res.url().includes('status=STAGE_1_REGISTERING_ADVISOR') &&
          res.request().method() === 'GET',
      );
      await page.getByLabel('Lọc theo trạng thái').selectOption('STAGE_1_REGISTERING_ADVISOR');
      expect((await filterStatusPromise).status()).toBe(200);

      const sortPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes('sort=name') && res.request().method() === 'GET',
      );
      await page.getByRole('button', { name: /Họ và tên/i }).click();
      expect((await sortPromise).status()).toBe(200);

      await expect(page.getByText(student.studentCode)).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const badStatusRes = await request.get(`${apiUrl}/student`, {
        params: { semesterId: sem.publicId, status: 'INVALID_STATUS' },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badStatusRes.status()).toBe(400);
      expect((await badStatusRes.json()).code).toBe(3026);

      const badSortRes = await request.get(`${apiUrl}/student`, {
        params: { semesterId: sem.publicId, sort: 'password,asc' },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badSortRes.status()).toBe(400);
      expect((await badSortRes.json()).code).toBe(1008);
    });

    test(ITC003.title, { annotation: ITC003.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Detail');
      createdStudentCodes.push(student.studentCode);
      const publicId = await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);
      const searchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes(student.studentCode),
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(student.studentCode);
      await searchPromise;

      const detailPromise = page.waitForResponse(
        (res) => res.url().includes(`/student/${publicId}`) && res.request().method() === 'GET',
      );
      await page.getByRole('row', { name: new RegExp(`Xem chi tiết sinh viên .*${student.lastName}`) }).click();
      const detailRes = await detailPromise;
      expect(detailRes.status()).toBe(200);
      const detailJson = await detailRes.json();
      expect(detailJson.code).toBe(1000);
      expect(detailJson.data.email).toBe(student.email);

      const dialog = page.getByRole('dialog');
      await expect(dialog.getByText('Thông tin sinh viên')).toBeVisible();
      await expect(dialog.getByText(student.studentCode)).toBeVisible();
      await expect(dialog.getByText(student.email)).toBeVisible();
      await expect(dialog.getByText(student.phone)).toBeVisible();
      await expect(dialog.getByText('Được đăng nhập')).toBeVisible();

      const dbRows = await findDbStudentRow(student.studentCode);
      expect(dbRows.length).toBe(1);
      expect(dbRows[0].email).toBe(student.email);
      expect(Number(dbRows[0].accountStatus)).toBe(1);
    });

    test(ITC004.title, { annotation: ITC004.annotation }, async ({ page }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { managedMajorId, managedMajorName } = await getManagedAndOtherMajor(headEmail);
      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Create');
      createdStudentCodes.push(student.studentCode);

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Thêm sinh viên' })).toBeVisible();

      await fillStudentForm(dialog, student, true);

      const createPromise = page.waitForResponse(
        (res) => res.url().endsWith('/student') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const createRes = await createPromise;
      expect(createRes.status()).toBe(200);
      const createJson = await createRes.json();
      expect(createJson.code).toBe(1000);
      expect(createJson.message).toBe('Thêm sinh viên thành công');

      await expect(page.getByText('Thêm sinh viên thành công')).toBeVisible();
      await expect(dialog).toBeHidden();

      const dbRows = await findDbStudentRow(student.studentCode);
      expect(dbRows.length).toBe(1);
      expect(dbRows[0].email).toBe(student.email);
      expect(dbRows[0].phone).toBe(student.phone);
      expect(dbRows[0].className).toBe(student.className);
      expect(Number(dbRows[0].majorId)).toBe(managedMajorId);
      expect(Number(dbRows[0].accountStatus)).toBe(1);
      expect(dbRows[0].currentStage).toBe('STAGE_1_REGISTERING_ADVISOR');
      expect(dbRows[0].topicStatus).toBe('IN_PROGRESS');
    });

    test(ITC005.title, { annotation: ITC005.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);
      const invalidCode = `99${makeUniqueSuffix()}`;

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dialog = page.getByRole('dialog');

      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      await expect(dialog.getByText('Mã sinh viên không được để trống')).toBeVisible();
      await expect(dialog.getByText('Email không được để trống')).toBeVisible();
      await expect(dialog.getByText('Ngành học không được để trống')).toBeVisible();

      await fillStudentForm(
        dialog,
        {
          studentCode: '12345',
          email: 'sinhvien@tlu.edu.vn',
          firstName: 'Nguyễn 123',
          lastName: 'An1',
          phone: '12345',
          batch: 'K6',
          className: '65@KTPM',
          major: managedMajorName,
        },
        true,
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      await expect(dialog.getByText('Mã sinh viên phải gồm đúng 10 chữ số')).toBeVisible();
      await expect(dialog.getByText('Email sinh viên phải có đuôi @gmail.com')).toBeVisible();
      await expect(dialog.getByText('Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0')).toBeVisible();
      await expect(dialog.getByText('Khóa học không đúng định dạng (VD: K64)')).toBeVisible();
      await expect(dialog.getByText('Tên lớp không được chứa ký tự đặc biệt')).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const badRes = await request.post(`${apiUrl}/student`, {
        data: {
          studentCode: invalidCode,
          firstName: 'Nguyễn 123',
          lastName: 'An',
          email: 'notgmail@tlu.edu.vn',
          phone: '09123',
          batch: 'K65',
          className: '65KTPM1',
          major: managedMajorName,
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badRes.status()).toBe(400);
      expect((await badRes.json()).code).toBe(4000);

      const dbRows = await findDbStudentRow(invalidCode);
      expect(dbRows.length).toBe(0);
    });

    test(ITC006.title, { annotation: ITC006.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);

      const existing = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Orig');
      createdStudentCodes.push(existing.studentCode);
      await createStudentViaApi(request, token, existing);

      const dupSuffix = makeUniqueSuffix();
      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dialog = page.getByRole('dialog');

      await fillStudentForm(
        dialog,
        {
          studentCode: existing.studentCode,
          email: `dup.${dupSuffix}@gmail.com`,
          firstName: 'Trần Văn',
          lastName: 'Bình',
          phone: existing.phone,
          batch: 'K65',
          className: '65KTPM2',
          major: managedMajorName,
        },
        true,
      );

      const dupPromise = page.waitForResponse(
        (res) => res.url().endsWith('/student') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dupRes = await dupPromise;
      expect(dupRes.status()).toBe(409);
      const dupJson = await dupRes.json();
      expect(dupJson.code).toBe(3014);
      expect(dupJson.message).toContain('Mã sinh viên');
      expect(dupJson.message).toContain('Số điện thoại');

      await expect(dialog.getByRole('alert')).toContainText('trùng với tài khoản đã tồn tại trong hệ thống');
      const dbRows = await findDbStudentRow(existing.studentCode);
      expect(dbRows.length).toBe(1);
    });

    test(ITC007.title, { annotation: ITC007.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Reenter');
      createdStudentCodes.push(student.studentCode);
      await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dialog = page.getByRole('dialog');
      await fillStudentForm(dialog, student, true);

      const warnPromise = page.waitForResponse(
        (res) => res.url().endsWith('/student') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const warnRes = await warnPromise;
      expect(warnRes.status()).toBe(200);
      const warnJson = await warnRes.json();
      expect(warnJson.code).toBe(1101);
      expect(warnJson.message).toBe('Sinh viên đã có trong học kỳ, thông tin không thay đổi');
      await expect(page.getByText('Sinh viên đã có trong học kỳ, thông tin không thay đổi')).toBeVisible();

      const newPhone = `09${makeUniqueSuffix()}`;
      const newClass = '65KTPM2';
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      await fillStudentForm(
        dialog,
        { ...student, phone: newPhone, className: newClass },
        true,
      );

      const updatePromise = page.waitForResponse(
        (res) => res.url().endsWith('/student') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const updateRes = await updatePromise;
      expect(updateRes.status()).toBe(200);
      const updateJson = await updateRes.json();
      expect(updateJson.code).toBe(1000);
      expect(updateJson.message).toBe('Đã cập nhật: Lớp, Số điện thoại');

      const dbRows = await findDbStudentRow(student.studentCode);
      expect(dbRows[0].className).toBe(newClass);
      expect(dbRows[0].phone).toBe(newPhone);
    });

    test(ITC008.title, { annotation: ITC008.annotation }, async ({ page }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { otherMajorName } = await getManagedAndOtherMajor(headEmail);
      const student = buildTestStudent(makeUniqueSuffix(), otherMajorName, 'OutScope');

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const dialog = page.getByRole('dialog');
      await fillStudentForm(dialog, student, true);

      const postPromise = page.waitForResponse(
        (res) => res.url().endsWith('/student') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Thêm sinh viên' }).click();
      const postRes = await postPromise;
      expect(postRes.status()).toBe(403);
      const postJson = await postRes.json();
      expect(postJson.code).toBe(3018);
      expect(postJson.message).toBe('Bạn không có quyền thao tác trên ngành này');

      await expect(dialog.getByRole('alert')).toContainText('Bạn không có quyền thao tác trên ngành này');
      const dbRows = await findDbStudentRow(student.studentCode);
      expect(dbRows.length).toBe(0);
    });

    test(ITC009.title, { annotation: ITC009.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'NoEdit');
      createdStudentCodes.push(student.studentCode);
      const publicId = await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);
      const searchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes(student.studentCode),
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(student.studentCode);
      await searchPromise;

      const fullName = `${student.firstName} ${student.lastName}`;
      await page.getByRole('button', { name: `Sửa ${fullName}` }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Sửa thông tin sinh viên' })).toBeVisible();
      await expect(dialog.getByLabel(/Mã sinh viên/)).toHaveValue(student.studentCode);

      const putPromise = page.waitForResponse(
        (res) => res.url().includes(`/student/${publicId}`) && res.request().method() === 'PUT',
      );
      await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      const putJson = await putRes.json();
      expect(putJson.code).toBe(1103);
      expect(putJson.message).toBe('Thông tin sinh viên không thay đổi');
      await expect(dialog).toBeHidden();
    });

    test(ITC010.title, { annotation: ITC010.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorId, managedMajorName } = await getManagedAndOtherMajor(headEmail);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'EditMe');
      createdStudentCodes.push(student.studentCode);
      const publicId = await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);
      const searchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes(student.studentCode),
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(student.studentCode);
      await searchPromise;

      const fullName = `${student.firstName} ${student.lastName}`;
      await page.getByRole('button', { name: `Sửa ${fullName}` }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByLabel(/Mã sinh viên/)).toHaveValue(student.studentCode);

      const newFirst = 'Trần Hoàng';
      const newLast = 'Nam';
      const newPhone = `09${makeUniqueSuffix()}`;
      const newClass = '65KTPM3';
      await fillStudentForm(
        dialog,
        { firstName: newFirst, lastName: newLast, phone: newPhone, className: newClass },
        false,
      );

      const putPromise = page.waitForResponse(
        (res) => res.url().includes(`/student/${publicId}`) && res.request().method() === 'PUT',
      );
      await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(200);
      const putJson = await putRes.json();
      expect(putJson.code).toBe(1000);
      expect(putJson.message).toContain('Đã cập nhật:');

      await expect(dialog).toBeHidden();
      await expect(page.getByText(`${newFirst} ${newLast}`)).toBeVisible();

      const dbRows = await findDbStudentRow(student.studentCode);
      expect(dbRows[0].firstName).toBe(newFirst);
      expect(dbRows[0].lastName).toBe(newLast);
      expect(dbRows[0].phone).toBe(newPhone);
      expect(dbRows[0].className).toBe(newClass);
      expect(Number(dbRows[0].majorId)).toBe(managedMajorId);
      expect(Number(dbRows[0].accountStatus)).toBe(1);
    });

    test(ITC011.title, { annotation: ITC011.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorId, otherMajorName } = await getManagedAndOtherMajor(headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);

      const target = await ensureOutOfScopeStudentInSemester(request, managedMajorId, otherMajorName, sem.dbId);

      await openStudentManagementPage(page);
      const searchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes(`keyword=${target.studentCode}`),
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(target.studentCode);
      await searchPromise;

      const fullName = `${target.firstName} ${target.lastName}`;
      await page.getByRole('button', { name: `Sửa ${fullName}` }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByText(target.majorName)).toBeVisible();
      await dialog.getByLabel(/Lớp/).fill('65OUTSCOPE');

      const putPromise = page.waitForResponse(
        (res) => res.url().includes('/student/') && res.request().method() === 'PUT',
      );
      await dialog.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;
      expect(putRes.status()).toBe(403);
      const putJson = await putRes.json();
      expect(putJson.code).toBe(3032);
      expect(putJson.message).toBe('Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách');

      await expect(dialog.getByRole('alert')).toContainText('Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách');

      const dbAfter = await findDbStudentRow(target.studentCode);
      expect(dbAfter[0].className).toBe(target.className);
    });

    test(ITC012.title, { annotation: ITC012.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);
      const beforeCount = await getDbStudentCountInSemester(sem.dbId);

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Import File' }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Import danh sách sinh viên' })).toBeVisible();

      await dialog.locator('input[type="file"]').setInputFiles({
        name: 'invalid.txt',
        mimeType: 'text/plain',
        buffer: Buffer.from('not an excel file', 'utf8'),
      });
      await dialog.getByRole('button', { name: 'Xác nhận Import' }).click({ force: true });
      await expect(dialog.getByText('File import phải có định dạng .xlsx')).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const badImportRes = await request.post(`${apiUrl}/student/import`, {
        multipart: {
          file: {
            name: 'fake.xlsx',
            mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
            buffer: Buffer.from('not a real zip ooXML', 'utf8'),
          },
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(badImportRes.status()).toBe(400);
      const badImportJson = await badImportRes.json();
      expect(badImportJson.code).toBe(4000);
      expect(badImportJson.message).toBe('File import phải có định dạng .xlsx');

      expect(await getDbStudentCountInSemester(sem.dbId)).toBe(beforeCount);
    });

    test(ITC013.title, { annotation: ITC013.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName, otherMajorName } = await getManagedAndOtherMajor(headEmail);

      const existing = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Warn');
      createdStudentCodes.push(existing.studentCode);
      await createStudentViaApi(request, token, existing);

      const validImport = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Imported');
      createdStudentCodes.push(validImport.studentCode);

      const outScopeImport = buildTestStudent(makeUniqueSuffix(), otherMajorName, 'FailScope');

      const xlsxBuffer = buildStudentImportXlsx([
        ['Mã sinh viên', 'Họ', 'Tên', 'Email', 'Số điện thoại', 'Khóa', 'Lớp', 'Ngành'],
        [
          validImport.studentCode,
          validImport.firstName,
          validImport.lastName,
          validImport.email,
          validImport.phone,
          validImport.batch,
          validImport.className,
          validImport.major,
        ],
        [
          existing.studentCode,
          existing.firstName,
          existing.lastName,
          existing.email,
          existing.phone,
          existing.batch,
          existing.className,
          existing.major,
        ],
        [
          outScopeImport.studentCode,
          outScopeImport.firstName,
          outScopeImport.lastName,
          outScopeImport.email,
          outScopeImport.phone,
          outScopeImport.batch,
          outScopeImport.className,
          outScopeImport.major,
        ],
      ]);

      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Import File' }).click();
      const dialog = page.getByRole('dialog');
      await dialog.locator('input[type="file"]').setInputFiles({
        name: 'import_students_partial.xlsx',
        mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        buffer: xlsxBuffer,
      });

      const importPromise = page.waitForResponse(
        (res) => res.url().includes('/student/import') && res.request().method() === 'POST',
      );
      await dialog.getByRole('button', { name: 'Xác nhận Import' }).click();
      const importRes = await importPromise;
      expect(importRes.status()).toBe(200);
      const importJson = await importRes.json();
      expect(importJson.code).toBe(1000);
      expect(importJson.message).toBe('Xử lý file import hoàn tất');
      expect(importJson.data.totalRows).toBe(3);
      expect(importJson.data.successCount).toBe(1);
      expect(importJson.data.warningCount).toBe(1);
      expect(importJson.data.errorCount).toBe(1);

      await expect(dialog.getByRole('heading', { name: 'Kết quả import sinh viên' })).toBeVisible();
      await expect(dialog.getByRole('tab', { name: /Lỗi/ })).toContainText('1');
      await expect(dialog.getByRole('tab', { name: /Cảnh báo/ })).toContainText('1');
      await expect(dialog.getByRole('tab', { name: /Thành công/ })).toContainText('1');

      expect((await findDbStudentRow(validImport.studentCode)).length).toBe(1);
      expect((await findDbStudentRow(outScopeImport.studentCode)).length).toBe(0);
    });

    test(ITC014.title, { annotation: ITC014.annotation }, async ({ page }) => {
      await openStudentManagementPage(page);
      await page.getByRole('button', { name: 'Export file' }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Export danh sách sinh viên' })).toBeVisible();

      const exportPromise = page.waitForResponse(
        (res) => res.url().includes('/student/export') && res.request().method() === 'GET',
      );
      const downloadPromise = page.waitForEvent('download');
      await dialog.getByRole('button', { name: 'Export', exact: true }).click();

      const [exportRes, download] = await Promise.all([exportPromise, downloadPromise]);
      expect(exportRes.status()).toBe(200);
      expect(exportRes.headers()['content-type']).toContain(
        'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      );
      expect(exportRes.headers()['content-disposition']).toContain('danh_sach_sinh_vien.xlsx');
      expect(download.suggestedFilename()).toContain('.xlsx');
      await expect(dialog).toBeHidden();
    });

    test(ITC015.title, { annotation: ITC015.annotation }, async ({ page, request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorName } = await getManagedAndOtherMajor(headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);

      const student = buildTestStudent(makeUniqueSuffix(), managedMajorName, 'Delete');
      createdStudentCodes.push(student.studentCode);
      const publicId = await createStudentViaApi(request, token, student);

      await openStudentManagementPage(page);
      const searchPromise = page.waitForResponse(
        (res) => res.url().includes('/student') && res.url().includes(student.studentCode),
      );
      await page.getByLabel('Tìm kiếm sinh viên').fill(student.studentCode);
      await searchPromise;

      const fullName = `${student.firstName} ${student.lastName}`;
      await page.getByRole('button', { name: `Xóa ${fullName}` }).click();
      const dialog = page.getByRole('dialog');
      await expect(dialog.getByRole('heading', { name: 'Xóa sinh viên khỏi học kỳ' })).toBeVisible();

      const deletePromise = page.waitForResponse(
        (res) =>
          res.url().includes(`/student/${publicId}`) &&
          res.url().includes(`semesterId=${sem.publicId}`) &&
          res.request().method() === 'DELETE',
      );
      await dialog.getByRole('button', { name: 'Xác nhận xóa' }).click();
      const deleteRes = await deletePromise;
      expect(deleteRes.status()).toBe(200);
      const deleteJson = await deleteRes.json();
      expect(deleteJson.code).toBe(1000);
      expect(deleteJson.message).toBe('Xóa sinh viên thành công');

      await expect(page.getByText('Xóa sinh viên thành công')).toBeVisible();
      await expect(dialog).toBeHidden();
      expect((await findDbStudentRow(student.studentCode)).length).toBe(0);
    });

    test(ITC016.title, { annotation: ITC016.annotation }, async ({ request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorId, otherMajorName } = await getManagedAndOtherMajor(headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);
      const apiUrl = getApiBaseUrl();

      // 1. Out-of-scope student -> 403 3032
      const outTarget = await ensureOutOfScopeStudentInSemester(request, managedMajorId, otherMajorName, sem.dbId);
      const outCode = outTarget.studentCode;
      const outListRes = await request.get(`${apiUrl}/student`, {
        params: { semesterId: sem.publicId, keyword: outCode, size: '5' },
        headers: { Cookie: `access_token=${token}` },
      });
      const outPublicId = (await outListRes.json()).data.content.find(
        (s: { studentCode: string }) => s.studentCode === outCode,
      ).publicId as string;

      const outDelRes = await request.delete(`${apiUrl}/student/${outPublicId}`, {
        params: { semesterId: sem.publicId },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(outDelRes.status()).toBe(403);
      expect((await outDelRes.json()).code).toBe(3032);
      expect((await findDbStudentRow(outCode)).length).toBe(1);

      // 2. Non-existent UUID -> 404 3008
      const notFoundRes = await request.delete(`${apiUrl}/student/00000000-0000-0000-0000-000000000000`, {
        params: { semesterId: sem.publicId },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(notFoundRes.status()).toBe(404);
      expect((await notFoundRes.json()).code).toBe(3008);

      // 3. Managed student who already has advisor/topic progress -> 409 3028
      const lockedRows = await dbSelect<{ studentCode: string }>(
        `SELECT s.student_code AS studentCode
           FROM student s
           JOIN thesis_topic t ON t.student_id = s.id
          WHERE s.major_id = ?
            AND t.semester_id = ?
            AND (t.current_stage != 'STAGE_1_REGISTERING_ADVISOR'
                 OR t.lecturer_id IS NOT NULL
                 OR t.advisor_registration_id IS NOT NULL
                 OR EXISTS (SELECT 1 FROM advisor_registration ar WHERE ar.student_id = s.id AND ar.semester_id = t.semester_id))
          LIMIT 1`,
        [managedMajorId, sem.dbId],
      );
      if (lockedRows.length > 0) {
        const lockedCode = lockedRows[0].studentCode;
        const lockedListRes = await request.get(`${apiUrl}/student`, {
          params: { semesterId: sem.publicId, keyword: lockedCode, size: '5' },
          headers: { Cookie: `access_token=${token}` },
        });
        const lockedPublicId = (await lockedListRes.json()).data.content.find(
          (s: { studentCode: string }) => s.studentCode === lockedCode,
        ).publicId as string;

        const lockedDelRes = await request.delete(`${apiUrl}/student/${lockedPublicId}`, {
          params: { semesterId: sem.publicId },
          headers: { Cookie: `access_token=${token}` },
        });
        expect(lockedDelRes.status()).toBe(409);
        const lockedDelJson = await lockedDelRes.json();
        expect(lockedDelJson.code).toBe(3028);
        expect(lockedDelJson.message).toBe('Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa');
        expect((await findDbStudentRow(lockedCode)).length).toBe(1);
      }
    });
  });

  // ===========================================================================
  // SECURITY TESTS (TC-SEC-075 .. TC-SEC-080)
  // ===========================================================================

  test.describe('SecurityTest - Student Management', () => {
    test(TC_SEC_075.title, { annotation: TC_SEC_075.annotation }, async ({ page, request }) => {
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/student`),
        request.post(`${apiUrl}/student`, { data: {} }),
        request.put(`${apiUrl}/student/${fakeId}`, { data: {} }),
        request.delete(`${apiUrl}/student/${fakeId}`),
        request.get(`${apiUrl}/student/export`),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }

      await page.goto(`${LECTURER_URL}${STUDENT_MANAGEMENT_PATH}`);
      await page.waitForURL('**/login');
      await expect(page.getByRole('button', { name: 'Thêm sinh viên' })).toHaveCount(0);
    });

    test(TC_SEC_076.title, { annotation: TC_SEC_076.annotation }, async ({ request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const apiUrl = getApiBaseUrl();

      const logoutRes = await request.post(`${apiUrl}/log-out`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(logoutRes.status()).toBe(200);

      const getRes = await request.get(`${apiUrl}/student`, {
        headers: { Cookie: `access_token=${token}` },
      });
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const postRes = await request.post(`${apiUrl}/student`, {
        data: {},
        headers: { Cookie: `access_token=${token}` },
      });
      expect(postRes.status()).toBe(401);
      expect((await postRes.json()).code).toBe(2000);
    });

    test(TC_SEC_077.title, { annotation: TC_SEC_077.annotation }, async ({ request }) => {
      const apiUrl = getApiBaseUrl();
      const tampered = 'invalid.tampered.jwt.token';
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/student`, { headers: { Cookie: `access_token=${tampered}` } }),
        request.post(`${apiUrl}/student`, { data: {}, headers: { Cookie: `access_token=${tampered}` } }),
        request.put(`${apiUrl}/student/${fakeId}`, { data: {}, headers: { Cookie: `access_token=${tampered}` } }),
        request.delete(`${apiUrl}/student/${fakeId}`, { headers: { Cookie: `access_token=${tampered}` } }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(401);
        expect((await res.json()).code).toBe(2000);
      }
    });

    test(TC_SEC_078.title, { annotation: TC_SEC_078.annotation }, async ({ browser, request }) => {
      const studentEmail = getRoleEmail('E2E_EMAIL_STUDENT');
      const { token } = await loginPostman(request, studentEmail);
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.get(`${apiUrl}/student`, { headers: { Cookie: `access_token=${token}` } }),
        request.get(`${apiUrl}/student/${fakeId}`, { headers: { Cookie: `access_token=${token}` } }),
        request.post(`${apiUrl}/student`, { data: {}, headers: { Cookie: `access_token=${token}` } }),
        request.put(`${apiUrl}/student/${fakeId}`, { data: {}, headers: { Cookie: `access_token=${token}` } }),
        request.delete(`${apiUrl}/student/${fakeId}`, { headers: { Cookie: `access_token=${token}` } }),
        request.get(`${apiUrl}/student/export`, { headers: { Cookie: `access_token=${token}` } }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        expect((await res.json()).code).toBe(2001);
      }

      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(token, apiUrl)]);
        const page = await context.newPage();
        await page.goto(`${LECTURER_URL}${STUDENT_MANAGEMENT_PATH}`);
        await expect(page.getByRole('button', { name: 'Thêm sinh viên' })).toHaveCount(0);
        await expect(page.locator('table tbody tr')).toHaveCount(0);
      } finally {
        await context.close();
      }
    });

    test(TC_SEC_079.title, { annotation: TC_SEC_079.annotation }, async ({ request }) => {
      const supervisorEmail = getRoleEmail('E2E_EMAIL_SUPERVISOR');
      const { token } = await loginPostman(request, supervisorEmail);
      const apiUrl = getApiBaseUrl();
      const fakeId = '00000000-0000-0000-0000-000000000001';

      for (const req of [
        request.post(`${apiUrl}/student`, { data: {}, headers: { Cookie: `access_token=${token}` } }),
        request.put(`${apiUrl}/student/${fakeId}`, { data: {}, headers: { Cookie: `access_token=${token}` } }),
        request.delete(`${apiUrl}/student/${fakeId}`, { headers: { Cookie: `access_token=${token}` } }),
      ]) {
        const res = await req;
        expect(res.status()).toBe(403);
        expect((await res.json()).code).toBe(2001);
      }
    });

    test(TC_SEC_080.title, { annotation: TC_SEC_080.annotation }, async ({ request }) => {
      const headEmail = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
      const { token } = await loginPostman(request, headEmail);
      const { managedMajorId, otherMajorName } = await getManagedAndOtherMajor(headEmail);
      const sem = await getCurrentSemesterDbAndApi(request, token);
      const apiUrl = getApiBaseUrl();

      const newStudent = buildTestStudent(makeUniqueSuffix(), otherMajorName, 'SecOut');
      const postRes = await request.post(`${apiUrl}/student`, {
        data: newStudent,
        headers: { Cookie: `access_token=${token}` },
      });
      expect(postRes.status()).toBe(403);
      expect((await postRes.json()).code).toBe(3018);
      expect((await findDbStudentRow(newStudent.studentCode)).length).toBe(0);

      const outTarget = await ensureOutOfScopeStudentInSemester(request, managedMajorId, otherMajorName, sem.dbId);

      const listRes = await request.get(`${apiUrl}/student`, {
        params: { semesterId: sem.publicId, keyword: outTarget.studentCode, size: '5' },
        headers: { Cookie: `access_token=${token}` },
      });
      const outPublicId = (await listRes.json()).data.content.find(
        (s: { studentCode: string }) => s.studentCode === outTarget.studentCode,
      ).publicId as string;

      const putRes = await request.put(`${apiUrl}/student/${outPublicId}`, {
        data: {
          studentCode: outTarget.studentCode,
          firstName: outTarget.firstName,
          lastName: outTarget.lastName,
          email: outTarget.email,
          phone: outTarget.phone,
          batch: outTarget.batch,
          className: '65HACK1',
        },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(putRes.status()).toBe(403);
      expect((await putRes.json()).code).toBe(3032);

      const delRes = await request.delete(`${apiUrl}/student/${outPublicId}`, {
        params: { semesterId: sem.publicId },
        headers: { Cookie: `access_token=${token}` },
      });
      expect(delRes.status()).toBe(403);
      expect((await delRes.json()).code).toBe(3032);

      const dbAfter = await findDbStudentRow(outTarget.studentCode);
      expect(dbAfter.length).toBe(1);
      expect(dbAfter[0].className).toBe(outTarget.className);
    });
  });
});
