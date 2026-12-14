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

function getRoleEmail(envVar: string): string {
  const email = process.env[envVar]?.trim();
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

function splitName(fullName: string): { firstName: string; lastName: string } {
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length <= 1) {
    return { firstName: '', lastName: parts[0] ?? '' };
  }
  return { firstName: parts.slice(0, -1).join(' '), lastName: parts[parts.length - 1] };
}

function uniqueDigits(len: number): string {
  const raw = String(Date.now()) + String(Math.floor(Math.random() * 1000));
  return raw.slice(-len);
}

interface TempStudent {
  studentPublicId: string;
  studentCode: string;
  email: string;
  phone: string;
  firstName: string;
  lastName: string;
  token: string;
}

interface TeacherSnapshot {
  token: string;
  email: string;
  firstName: string;
  lastName: string;
  phone: string;
}

async function getAdminToken(request: APIRequestContext): Promise<string> {
  const adminEmail = getRoleEmail('E2E_EMAIL_ADMIN');
  return (await loginPostman(request, adminEmail)).token;
}

async function getFirstActiveMajorName(
  request: APIRequestContext,
  adminToken: string,
): Promise<string> {
  const apiUrl = getApiBaseUrl();
  const res = await request.get(`${apiUrl}/major`, {
    headers: { Cookie: `access_token=${adminToken}` },
  });
  expect(res.ok()).toBe(true);
  const body = await res.json();
  const majors = body.data as Array<{ name: string; status?: boolean }>;
  const active = majors.find((m) => m.status !== false) ?? majors[0];
  if (!active) {
    throw new Error('Không tìm thấy ngành học nào trong hệ thống để tạo dữ liệu test');
  }
  return active.name;
}

async function getSupervisorSnapshot(request: APIRequestContext): Promise<TeacherSnapshot> {
  const apiUrl = getApiBaseUrl();
  const email = getRoleEmail('E2E_EMAIL_HEAD_OF_MAJOR');
  const { token, roles } = await loginPostman(request, email);
  if (!roles.includes('SUPERVISOR')) {
    throw new Error('Tài khoản test không có role SUPERVISOR');
  }
  const res = await request.get(`${apiUrl}/teacher/my-info`, {
    headers: { Cookie: `access_token=${token}` },
  });
  expect(res.ok()).toBe(true);
  const data = (await res.json()).data as {
    name: string;
    phone: string | null;
    email: string;
  };
  const { firstName, lastName } = splitName(data.name);
  return {
    token,
    email: data.email,
    firstName,
    lastName,
    phone: data.phone ?? '',
  };
}

async function restoreTeacherSnapshot(
  request: APIRequestContext,
  snap: TeacherSnapshot,
): Promise<void> {
  const apiUrl = getApiBaseUrl();
  await request.put(`${apiUrl}/teacher/my-info`, {
    headers: { Cookie: `access_token=${snap.token}` },
    data: {
      firstName: snap.firstName,
      lastName: snap.lastName,
      phone: snap.phone,
    },
  });
}

async function createTempStudent(
  request: APIRequestContext,
  adminToken: string,
): Promise<TempStudent> {
  const apiUrl = getApiBaseUrl();
  const suffix7 = uniqueDigits(7);
  const suffix6 = suffix7.slice(-6);
  const studentCode = `999${suffix7}`;
  const firstName = 'Phạm Thị';
  const lastName = 'Mai';
  const email = `itc.profile.sv.${suffix7}@gmail.com`;
  const phone = `0997${suffix6}`;
  const majorName = await getFirstActiveMajorName(request, adminToken);

  const createRes = await request.post(`${apiUrl}/student/account`, {
    headers: { Cookie: `access_token=${adminToken}` },
    data: {
      studentCode,
      firstName,
      lastName,
      email,
      phone,
      batch: 'K65',
      className: '65KTPM1',
      major: majorName,
    },
  });
  expect(createRes.status()).toBe(200);
  expect((await createRes.json()).code).toBe(1000);

  const findRes = await request.get(
    `${apiUrl}/student/account?keyword=${encodeURIComponent(studentCode)}`,
    { headers: { Cookie: `access_token=${adminToken}` } },
  );
  expect(findRes.ok()).toBe(true);
  const students = (await findRes.json()).data.content as Array<{
    publicId: string;
    studentCode: string;
  }>;
  const created = students.find((s) => s.studentCode === studentCode);
  if (!created) {
    throw new Error(`Không tìm thấy sinh viên test vừa tạo (${studentCode})`);
  }

  const { token } = await loginPostman(request, email);
  return {
    studentPublicId: created.publicId,
    studentCode,
    email,
    phone,
    firstName,
    lastName,
    token,
  };
}

async function deleteTempStudent(
  request: APIRequestContext,
  adminToken: string,
  studentPublicId: string,
): Promise<void> {
  const apiUrl = getApiBaseUrl();
  const res = await request.delete(`${apiUrl}/student/account/${studentPublicId}`, {
    headers: { Cookie: `access_token=${adminToken}` },
  });
  expect(res.ok()).toBe(true);
}

async function openEditModalAndFill(
  page: Page,
  values: { firstName?: string; lastName?: string; phone?: string },
): Promise<void> {
  await page.getByRole('button', { name: 'Sửa thông tin' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  if (values.firstName !== undefined) {
    await dialog.getByLabel(/Họ và tên đệm/).fill(values.firstName);
  }
  if (values.lastName !== undefined) {
    await dialog.getByLabel(/^Tên/).fill(values.lastName);
  }
  if (values.phone !== undefined) {
    await dialog.getByLabel(/Số điện thoại/).fill(values.phone);
  }
}

// =============================================================================
// FUNCTIONAL TEST CASES (ITC011 .. ITC024)
// =============================================================================

const ITC011 = defineItc({
  id: 'ITC011',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'View Personal Profile',
  description: 'Verify that a Head of Major can view their personal and contact profile information via GET /teacher/my-info',
  procedure: '1. Log in as a Head of Major.\n'
           + '2. Open the "/department/profile" screen.',
  expected: '1. The API GET /teacher/my-info returns HTTP 200 with code = 1000.\n'
          + '2. The response data contains teacherCode, academicTitleName, name, email, phone, organization, majorName, and facultyName.\n'
          + '3. The database confirms the account and teacher record match the returned profile values.\n'
          + '4. The profile page displays "Thông tin cá nhân", "Thông tin liên hệ", role label "Trưởng bộ môn", and the teacher name, email, and phone.',
  precondition: '1. An active Head of Major account with a teacher profile exists in the system.',
});

const ITC012 = defineItc({
  id: 'ITC012',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'View Personal Profile',
  description: 'Verify that a Supervisor can view their personal and contact profile information via GET /teacher/my-info',
  procedure: '1. Log in as a Supervisor.\n'
           + '2. Open the "/lecturer/profile" screen.',
  expected: '1. The API GET /teacher/my-info returns HTTP 200 with code = 1000.\n'
          + '2. The response data contains teacherCode, academicTitleName, name, email, phone, organization, majorName, and facultyName.\n'
          + '3. The database confirms the account and teacher record match the returned profile values.\n'
          + '4. The profile page displays "Thông tin cá nhân", "Thông tin liên hệ", role label "Giảng viên", and the teacher name, email, and phone.',
  precondition: '1. An active Supervisor account with a teacher profile exists in the system.',
});

const ITC013 = defineItc({
  id: 'ITC013',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'View Personal Profile',
  description: 'Verify that a Student can view their contact, thesis, and academic profile information via GET /student/my-info',
  procedure: '1. Log in as a Student.\n'
           + '2. Open the "/student/profile" screen.',
  expected: '1. The API GET /student/my-info returns HTTP 200 with code = 1000.\n'
          + '2. The response data contains name, studentCode, batch, className, email, phone, majorName, and facultyName.\n'
          + '3. The database confirms the account and student record match the returned profile values.\n'
          + '4. The profile page displays "Thông tin liên hệ", "Thông tin đồ án", "Thông tin học vụ", and the student code, class, email, and phone.',
  precondition: '1. An active Student account with a student profile exists in the system.',
});

const ITC014 = defineItc({
  id: 'ITC014',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that a Head of Major can successfully update their first name, last name, and phone number with valid input',
  procedure: '1. Log in as a Head of Major and open "/department/profile".\n'
           + '2. Click "Sửa thông tin", enter "  Nguyễn   Hoàng  " in "Họ và tên đệm", "  Minh  " in "Tên", and a valid new phone number in "Số điện thoại", then click "Lưu thay đổi".',
  expected: '1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message "Đã cập nhật: Họ, Tên, Số điện thoại".\n'
          + '2. The database updates first_name = "Nguyễn Hoàng", last_name = "Minh", and the new phone on the account while keeping email unchanged.\n'
          + '3. The UI closes the edit modal, displays toast "Đã cập nhật: Họ, Tên, Số điện thoại", and displays the updated full name and phone.',
  precondition: '1. An active Head of Major account exists and no other account uses the new phone number.',
});

const ITC015 = defineItc({
  id: 'ITC015',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that a Supervisor can successfully update their first name, last name, and phone number with valid input',
  procedure: '1. Log in as a Supervisor and open "/lecturer/profile".\n'
           + '2. Click "Sửa thông tin", enter "  Trần   Quốc  " in "Họ và tên đệm", "  Tuấn  " in "Tên", and a valid new phone number in "Số điện thoại", then click "Lưu thay đổi".',
  expected: '1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message "Đã cập nhật: Họ, Tên, Số điện thoại".\n'
          + '2. The database updates first_name = "Trần Quốc", last_name = "Tuấn", and the new phone on the account while keeping email unchanged.\n'
          + '3. The UI closes the edit modal, displays toast "Đã cập nhật: Họ, Tên, Số điện thoại", and displays the updated full name and phone.',
  precondition: '1. An active Supervisor account exists and no other account uses the new phone number.',
});

const ITC016 = defineItc({
  id: 'ITC016',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that a Student can successfully update their first name, last name, and phone number with valid input',
  procedure: '1. Log in as a Student and open "/student/profile".\n'
           + '2. Click "Sửa thông tin", enter "  Lê   Thị  " in "Họ và tên đệm", "  Hương  " in "Tên", and a valid new phone number in "Số điện thoại", then click "Lưu thay đổi".',
  expected: '1. The API PUT /student/my-info returns HTTP 200 with code = 1000 and message "Đã cập nhật: Họ, Tên, Số điện thoại".\n'
          + '2. The database updates first_name = "Lê Thị", last_name = "Hương", and the new phone on the account while keeping email unchanged.\n'
          + '3. The UI closes the edit modal, displays toast "Đã cập nhật: Họ, Tên, Số điện thoại", and displays the updated full name and formatted phone.',
  precondition: '1. An active Student account exists and no other account uses the new phone number.',
});

const ITC017 = defineItc({
  id: 'ITC017',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that submitting unchanged profile values for a Head of Major returns warning code 1104 without modifying the database',
  procedure: '1. Log in as a Head of Major and open "/department/profile".\n'
           + '2. Click "Sửa thông tin" and click "Lưu thay đổi" without modifying any field.',
  expected: '1. The API PUT /teacher/my-info returns HTTP 200 with code = 1104 and message "Thông tin giảng viên không thay đổi".\n'
          + '2. The database retains the original account first_name, last_name, and phone.\n'
          + '3. The UI closes the edit modal and displays warning toast "Thông tin giảng viên không thay đổi".',
  precondition: '1. An active Head of Major account exists.',
});

const ITC018 = defineItc({
  id: 'ITC018',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that submitting unchanged profile values for a Supervisor returns warning code 1104 without modifying the database',
  procedure: '1. Log in as a Supervisor and open "/lecturer/profile".\n'
           + '2. Click "Sửa thông tin" and click "Lưu thay đổi" without modifying any field.',
  expected: '1. The API PUT /teacher/my-info returns HTTP 200 with code = 1104 and message "Thông tin giảng viên không thay đổi".\n'
          + '2. The database retains the original account first_name, last_name, and phone.\n'
          + '3. The UI closes the edit modal and displays warning toast "Thông tin giảng viên không thay đổi".',
  precondition: '1. An active Supervisor account exists.',
});

const ITC019 = defineItc({
  id: 'ITC019',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that submitting unchanged profile values for a Student returns warning code 1103 without modifying the database',
  procedure: '1. Log in as a Student and open "/student/profile".\n'
           + '2. Click "Sửa thông tin" and click "Lưu thay đổi" without modifying any field.',
  expected: '1. The API PUT /student/my-info returns HTTP 200 with code = 1103 and message "Thông tin sinh viên không thay đổi".\n'
          + '2. The database retains the original account first_name, last_name, and phone.\n'
          + '3. The UI closes the edit modal and displays warning toast "Thông tin sinh viên không thay đổi".',
  precondition: '1. An active Student account exists.',
});

const ITC020 = defineItc({
  id: 'ITC020',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Update Personal Profile',
  description: 'Verify that a Supervisor can update only their phone number while keeping first name and last name unchanged',
  procedure: '1. Log in as a Supervisor and open "/lecturer/profile".\n'
           + '2. Click "Sửa thông tin", replace only "Số điện thoại" with a valid new phone number, and click "Lưu thay đổi".',
  expected: '1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message "Đã cập nhật: Số điện thoại".\n'
          + '2. The database updates only phone on the account while preserving first_name and last_name.\n'
          + '3. The UI closes the edit modal, displays toast "Đã cập nhật: Số điện thoại", and displays the new phone.',
  precondition: '1. An active Supervisor account exists and no other account uses the new phone number.',
});

const ITC021 = defineItc({
  id: 'ITC021',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Validate Profile Update Input',
  description: 'Verify that entering an invalid phone number on the Supervisor profile modal is rejected with validation message',
  procedure: '1. Log in as a Supervisor and open "/lecturer/profile".\n'
           + '2. Click "Sửa thông tin", enter "12345" in "Số điện thoại", and click "Lưu thay đổi".',
  expected: '1. The form prevents invalid submission and displays the field error "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0" (if sent to backend, PUT /teacher/my-info returns HTTP 400 with code = 4000 and the same message).\n'
          + '2. The edit modal remains open and the database retains the original phone number.',
  precondition: '1. An active Supervisor account exists.',
});

const ITC022 = defineItc({
  id: 'ITC022',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Validate Profile Update Input',
  description: 'Verify that entering an invalid first name containing digits on the Student profile modal is rejected with validation message',
  procedure: '1. Log in as a Student and open "/student/profile".\n'
           + '2. Click "Sửa thông tin", enter "Le123" in "Họ và tên đệm", and click "Lưu thay đổi".',
  expected: '1. The form prevents invalid submission and displays the field error "Họ không được chứa số và kí tự đặc biệt" (if sent to backend, PUT /student/my-info returns HTTP 400 with code = 4000 and the same message).\n'
          + '2. The edit modal remains open and the database retains the original first_name.',
  precondition: '1. An active Student account exists.',
});

const ITC023 = defineItc({
  id: 'ITC023',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Validate Profile Update Input',
  description: 'Verify that updating a Supervisor profile with a phone number already owned by another account returns HTTP 409 code 3014',
  procedure: '1. Log in as a Supervisor and open "/lecturer/profile".\n'
           + '2. Click "Sửa thông tin", enter a phone number already belonging to another account in "Số điện thoại", and click "Lưu thay đổi".',
  expected: '1. The API PUT /teacher/my-info returns HTTP 409 with code = 3014 and message "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống".\n'
          + '2. The database retains the Supervisor account original phone number.\n'
          + '3. The edit modal remains open and displays the field error "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống".',
  precondition: '1. An active Supervisor account exists and another active account already uses the target phone number.',
});

const ITC024 = defineItc({
  id: 'ITC024',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  fn: 'Validate Profile Update Input',
  description: 'Verify that updating a Student profile with a phone number already owned by another account returns HTTP 409 code 3014',
  procedure: '1. Log in as a Student and open "/student/profile".\n'
           + '2. Click "Sửa thông tin", enter a phone number already belonging to another account in "Số điện thoại", and click "Lưu thay đổi".',
  expected: '1. The API PUT /student/my-info returns HTTP 409 with code = 3014 and message "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống".\n'
          + '2. The database retains the Student account original phone number.\n'
          + '3. The edit modal remains open and displays the field error "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống".',
  precondition: '1. An active Student account exists and another active account already uses the target phone number.',
});

// =============================================================================
// SECURITY TEST CASES (TC-SEC-064 .. TC-SEC-069)
// =============================================================================

const TC_SEC_064 = defineItcSec({
  id: 'TC-SEC-064',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'An unauthenticated user opens "/department/profile" and calls teacher profile APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/department/profile" on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info',
  then: 'GET /my-info, GET /teacher/my-info, and PUT /teacher/my-info return HTTP 401 with code = 2000; the browser redirects to "/login" and displays no teacher profile',
});

const TC_SEC_065 = defineItcSec({
  id: 'TC-SEC-065',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'An unauthenticated user opens "/student/profile" and calls student profile APIs',
  roleSession: 'Unauthenticated (Anonymous)',
  technique: 'EP',
  given: 'The browser has no active login session (no access_token cookie)',
  when: 'Open "/student/profile" on the Student portal and call GET /student/my-info and PUT /student/my-info',
  then: 'GET /my-info, GET /student/my-info, and PUT /student/my-info return HTTP 401 with code = 2000; the browser redirects to "/login" and displays no student profile',
});

const TC_SEC_066 = defineItcSec({
  id: 'TC-SEC-066',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'A Student opens "/department/profile" and calls teacher profile APIs',
  roleSession: 'Student (STUDENT), logged in',
  technique: 'EP',
  given: 'Logged in with a Student account (without teacher or head of major roles)',
  when: 'Open "/department/profile" on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info',
  then: 'The UI blocks portal access with message "Tài khoản của bạn không có quyền truy cập cổng cán bộ."; GET /teacher/my-info and PUT /teacher/my-info return HTTP 403 with code = 2001',
});

const TC_SEC_067 = defineItcSec({
  id: 'TC-SEC-067',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'A Head of Major opens "/student/profile" and calls student profile APIs',
  roleSession: 'Head of Major (HEAD_OF_MAJOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Head of Major account (without STUDENT role)',
  when: 'Open "/student/profile" on the Student portal and call GET /student/my-info and PUT /student/my-info',
  then: 'The UI blocks portal access with message "Tài khoản của bạn không có quyền truy cập cổng sinh viên."; GET /student/my-info and PUT /student/my-info return HTTP 403 with code = 2001',
});

const TC_SEC_068 = defineItcSec({
  id: 'TC-SEC-068',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'A Supervisor opens "/department/profile" directly and calls student profile APIs',
  roleSession: 'Supervisor (SUPERVISOR), logged in',
  technique: 'EP',
  given: 'Logged in with a Supervisor account (without HEAD_OF_MAJOR or STUDENT roles)',
  when: 'Open "/department/profile" directly on the Lecturer portal and call GET /student/my-info and PUT /student/my-info',
  then: 'The browser redirects away from "/department/profile" to "/lecturer" without showing "Trưởng bộ môn"; GET /student/my-info and PUT /student/my-info return HTTP 403 with code = 2001',
});

const TC_SEC_069 = defineItcSec({
  id: 'TC-SEC-069',
  feature: 'account',
  module: 'MyInfoProfile',
  sheet: 'MyInfoProfile',
  scenario: 'An Admin opens "/lecturer/profile" directly and calls teacher profile APIs',
  roleSession: 'Admin (ADMIN), logged in',
  technique: 'EP',
  given: 'Logged in with an Admin account (without teacher or head of major roles)',
  when: 'Open "/lecturer/profile" directly on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info',
  then: 'The browser redirects away from "/lecturer/profile" to "/admin"; GET /teacher/my-info and PUT /teacher/my-info return HTTP 403 with code = 2001',
});

// =============================================================================
// TESTS
// =============================================================================

test.describe(ITC011.fn, () => {
  test.describe('Head of Major view profile', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC011.title, { annotation: ITC011.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/department/profile`);
      const res = await myInfoPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.data.email).toBeTruthy();
      expect(body.data.name).toBeTruthy();

      const rows = await dbSelect<{
        firstName: string;
        lastName: string;
        phone: string | null;
        email: string;
        teacherCode: string | null;
      }>(
        `SELECT a.first_name AS firstName, a.last_name AS lastName, a.phone AS phone,
                a.email AS email, t.teacher_code AS teacherCode
           FROM teacher t
           JOIN account a ON a.id = t.account_id
          WHERE a.email = ?`,
        [body.data.email],
      );
      expect(rows).toHaveLength(1);
      expect(rows[0].teacherCode ?? null).toBe(body.data.teacherCode ?? null);
      expect(`${rows[0].firstName} ${rows[0].lastName}`.trim()).toBe(body.data.name);

      await expect(page.getByRole('heading', { name: 'Thông tin cá nhân' })).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Thông tin liên hệ' })).toBeVisible();
      await expect(page.getByText('Trưởng bộ môn').first()).toBeVisible();
      await expect(page.getByText(body.data.email)).toBeVisible();
    });
  });

  test.describe('Supervisor view profile', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC012.title, { annotation: ITC012.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/lecturer/profile`);
      const res = await myInfoPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.data.email).toBeTruthy();
      expect(body.data.name).toBeTruthy();

      const rows = await dbSelect<{
        firstName: string;
        lastName: string;
        phone: string | null;
        teacherCode: string | null;
      }>(
        `SELECT a.first_name AS firstName, a.last_name AS lastName, a.phone AS phone,
                t.teacher_code AS teacherCode
           FROM teacher t
           JOIN account a ON a.id = t.account_id
          WHERE a.email = ?`,
        [body.data.email],
      );
      expect(rows).toHaveLength(1);
      expect(`${rows[0].firstName} ${rows[0].lastName}`.trim()).toBe(body.data.name);
      expect(rows[0].phone ?? null).toBe(body.data.phone ?? null);

      await expect(page.getByRole('heading', { name: 'Thông tin cá nhân' })).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Thông tin liên hệ' })).toBeVisible();
      await expect(page.getByText('Giảng viên', { exact: true }).first()).toBeVisible();
      await expect(page.getByText(body.data.email)).toBeVisible();
    });
  });

  test.describe('Student view profile', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    let tempStudent: TempStudent | null = null;
    let adminToken = '';

    test.afterEach(async ({ request }) => {
      if (tempStudent) {
        await deleteTempStudent(request, adminToken, tempStudent.studentPublicId);
        tempStudent = null;
      }
    });

    test(ITC013.title, { annotation: ITC013.annotation }, async ({ page, request }) => {
      adminToken = await getAdminToken(request);
      tempStudent = await createTempStudent(request, adminToken);
      await page.context().addCookies([buildAccessTokenCookie(tempStudent.token)]);

      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/student/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/student/profile`);
      const res = await myInfoPromise;

      expect(res.status()).toBe(200);
      const body = await res.json();
      expect(body.code).toBe(1000);
      expect(body.data.studentCode).toBe(tempStudent.studentCode);
      expect(body.data.email).toBe(tempStudent.email);

      const rows = await dbSelect<{
        firstName: string;
        lastName: string;
        phone: string;
        studentCode: string;
        className: string;
      }>(
        `SELECT a.first_name AS firstName, a.last_name AS lastName, a.phone AS phone,
                s.student_code AS studentCode, s.class_name AS className
           FROM student s
           JOIN account a ON a.id = s.account_id
          WHERE s.student_code = ?`,
        [tempStudent.studentCode],
      );
      expect(rows).toHaveLength(1);
      expect(rows[0].firstName).toBe(tempStudent.firstName);
      expect(rows[0].lastName).toBe(tempStudent.lastName);
      expect(rows[0].phone).toBe(tempStudent.phone);

      await expect(page.getByRole('heading', { name: 'Thông tin liên hệ' })).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Thông tin đồ án' })).toBeVisible();
      await expect(page.getByRole('heading', { name: 'Thông tin học vụ' })).toBeVisible();
      await expect(page.getByText(tempStudent.studentCode)).toBeVisible();
      await expect(page.getByText(tempStudent.email)).toBeVisible();
    });
  });
});

test.describe(ITC014.fn, () => {
  test.describe('Head of Major update profile', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC014.title, { annotation: ITC014.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);
      const newPhone = `0987${uniqueDigits(6)}`;

      try {
        await page.goto(`${LECTURER_URL}/department/profile`);
        await openEditModalAndFill(page, {
          firstName: '  Nguyễn   Hoàng  ',
          lastName: '  Minh  ',
          phone: newPhone,
        });
        await expect(page.getByRole('dialog').getByLabel(/^Email/)).toBeDisabled();

        const putPromise = page.waitForResponse(
          (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
        );
        await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
        const putRes = await putPromise;

        expect(putRes.status()).toBe(200);
        expect(putRes.request().postDataJSON()).toEqual({
          firstName: 'Nguyễn Hoàng',
          lastName: 'Minh',
          phone: newPhone,
        });
        const putBody = await putRes.json();
        expect(putBody.code).toBe(1000);
        expect(putBody.message).toBe('Đã cập nhật: Họ, Tên, Số điện thoại');

        await expect(page.getByRole('dialog')).toHaveCount(0);
        await expect(page.getByText('Đã cập nhật: Họ, Tên, Số điện thoại')).toBeVisible();
        await expect(page.getByRole('heading', { level: 1 })).toContainText('Nguyễn Hoàng Minh');
        await expect(page.getByText(newPhone)).toBeVisible();

        const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
          'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
          [snap.email],
        );
        expect(rows).toHaveLength(1);
        expect(rows[0].firstName).toBe('Nguyễn Hoàng');
        expect(rows[0].lastName).toBe('Minh');
        expect(rows[0].phone).toBe(newPhone);
      } finally {
        await restoreTeacherSnapshot(request, snap);
      }
    });

    test(ITC017.title, { annotation: ITC017.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/department/profile`);
      await expect(page.getByRole('heading', { name: 'Thông tin cá nhân' })).toBeVisible();

      await page.getByRole('button', { name: 'Sửa thông tin' }).click();
      await expect(page.getByRole('dialog')).toBeVisible();

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(200);
      const putBody = await putRes.json();
      expect(putBody.code).toBe(1104);
      expect(putBody.message).toBe('Thông tin giảng viên không thay đổi');

      await expect(page.getByRole('dialog')).toHaveCount(0);
      await expect(page.getByText('Thông tin giảng viên không thay đổi')).toBeVisible();
    });
  });

  test.describe('Supervisor update profile', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(ITC015.title, { annotation: ITC015.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);
      const newPhone = `0977${uniqueDigits(6)}`;

      try {
        await page.goto(`${LECTURER_URL}/lecturer/profile`);
        await openEditModalAndFill(page, {
          firstName: '  Trần   Quốc  ',
          lastName: '  Tuấn  ',
          phone: newPhone,
        });

        const putPromise = page.waitForResponse(
          (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
        );
        await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
        const putRes = await putPromise;

        expect(putRes.status()).toBe(200);
        expect(putRes.request().postDataJSON()).toEqual({
          firstName: 'Trần Quốc',
          lastName: 'Tuấn',
          phone: newPhone,
        });
        const putBody = await putRes.json();
        expect(putBody.code).toBe(1000);
        expect(putBody.message).toBe('Đã cập nhật: Họ, Tên, Số điện thoại');

        await expect(page.getByRole('dialog')).toHaveCount(0);
        await expect(page.getByText('Đã cập nhật: Họ, Tên, Số điện thoại')).toBeVisible();
        await expect(page.getByRole('heading', { level: 1 })).toContainText('Trần Quốc Tuấn');
        await expect(page.getByText(newPhone)).toBeVisible();

        const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
          'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
          [snap.email],
        );
        expect(rows).toHaveLength(1);
        expect(rows[0].firstName).toBe('Trần Quốc');
        expect(rows[0].lastName).toBe('Tuấn');
        expect(rows[0].phone).toBe(newPhone);
      } finally {
        await restoreTeacherSnapshot(request, snap);
      }
    });

    test(ITC018.title, { annotation: ITC018.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);

      await page.goto(`${LECTURER_URL}/lecturer/profile`);
      await expect(page.getByRole('heading', { name: 'Thông tin cá nhân' })).toBeVisible();

      await page.getByRole('button', { name: 'Sửa thông tin' }).click();
      await expect(page.getByRole('dialog')).toBeVisible();

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(200);
      const putBody = await putRes.json();
      expect(putBody.code).toBe(1104);
      expect(putBody.message).toBe('Thông tin giảng viên không thay đổi');

      await expect(page.getByRole('dialog')).toHaveCount(0);
      await expect(page.getByText('Thông tin giảng viên không thay đổi')).toBeVisible();

      const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
        'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
        [snap.email],
      );
      expect(rows[0].firstName).toBe(snap.firstName);
      expect(rows[0].lastName).toBe(snap.lastName);
      expect(rows[0].phone).toBe(snap.phone);
    });

    test(ITC020.title, { annotation: ITC020.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);
      const newPhone = `0965${uniqueDigits(6)}`;

      try {
        await page.goto(`${LECTURER_URL}/lecturer/profile`);
        await openEditModalAndFill(page, { phone: newPhone });

        const putPromise = page.waitForResponse(
          (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
        );
        await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
        const putRes = await putPromise;

        expect(putRes.status()).toBe(200);
        const putBody = await putRes.json();
        expect(putBody.code).toBe(1000);
        expect(putBody.message).toBe('Đã cập nhật: Số điện thoại');

        await expect(page.getByRole('dialog')).toHaveCount(0);
        await expect(page.getByText('Đã cập nhật: Số điện thoại')).toBeVisible();
        await expect(page.getByText(newPhone)).toBeVisible();

        const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
          'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
          [snap.email],
        );
        expect(rows[0].firstName).toBe(snap.firstName);
        expect(rows[0].lastName).toBe(snap.lastName);
        expect(rows[0].phone).toBe(newPhone);
      } finally {
        await restoreTeacherSnapshot(request, snap);
      }
    });
  });

  test.describe('Student update profile', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    let tempStudent: TempStudent | null = null;
    let adminToken = '';

    test.beforeEach(async ({ page, request }) => {
      adminToken = await getAdminToken(request);
      tempStudent = await createTempStudent(request, adminToken);
      await page.context().addCookies([buildAccessTokenCookie(tempStudent.token)]);
    });

    test.afterEach(async ({ request }) => {
      if (tempStudent) {
        await deleteTempStudent(request, adminToken, tempStudent.studentPublicId);
        tempStudent = null;
      }
    });

    test(ITC016.title, { annotation: ITC016.annotation }, async ({ page }) => {
      const newPhone = `0966${uniqueDigits(6)}`;
      await page.goto(`${STUDENT_URL}/student/profile`);
      await openEditModalAndFill(page, {
        firstName: '  Lê   Thị  ',
        lastName: '  Hương  ',
        phone: newPhone,
      });
      await expect(page.getByRole('dialog').getByLabel(/^Email/)).toBeDisabled();

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/student/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(200);
      expect(putRes.request().postDataJSON()).toEqual({
        firstName: 'Lê Thị',
        lastName: 'Hương',
        phone: newPhone,
      });
      const putBody = await putRes.json();
      expect(putBody.code).toBe(1000);
      expect(putBody.message).toBe('Đã cập nhật: Họ, Tên, Số điện thoại');

      await expect(page.getByRole('dialog')).toHaveCount(0);
      await expect(page.getByText('Đã cập nhật: Họ, Tên, Số điện thoại')).toBeVisible();
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lê Thị Hương');
      const formattedPhone = `${newPhone.slice(0, 4)} ${newPhone.slice(4, 7)} ${newPhone.slice(7)}`;
      await expect(page.getByText(formattedPhone)).toBeVisible();

      const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
        'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
        [tempStudent!.email],
      );
      expect(rows).toHaveLength(1);
      expect(rows[0].firstName).toBe('Lê Thị');
      expect(rows[0].lastName).toBe('Hương');
      expect(rows[0].phone).toBe(newPhone);
    });

    test(ITC019.title, { annotation: ITC019.annotation }, async ({ page }) => {
      await page.goto(`${STUDENT_URL}/student/profile`);
      await expect(page.getByRole('heading', { name: 'Thông tin liên hệ' })).toBeVisible();

      await page.getByRole('button', { name: 'Sửa thông tin' }).click();
      await expect(page.getByRole('dialog')).toBeVisible();

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/student/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(200);
      const putBody = await putRes.json();
      expect(putBody.code).toBe(1103);
      expect(putBody.message).toBe('Thông tin sinh viên không thay đổi');

      await expect(page.getByRole('dialog')).toHaveCount(0);
      await expect(page.getByText('Thông tin sinh viên không thay đổi')).toBeVisible();

      const rows = await dbSelect<{ firstName: string; lastName: string; phone: string }>(
        'SELECT first_name AS firstName, last_name AS lastName, phone AS phone FROM account WHERE email = ?',
        [tempStudent!.email],
      );
      expect(rows[0].firstName).toBe(tempStudent!.firstName);
      expect(rows[0].lastName).toBe(tempStudent!.lastName);
      expect(rows[0].phone).toBe(tempStudent!.phone);
    });
  });
});

test.describe(ITC021.fn, () => {
  test.describe('Supervisor profile validation', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    let tempOtherStudent: TempStudent | null = null;
    let adminToken = '';

    test.afterEach(async ({ request }) => {
      if (tempOtherStudent) {
        await deleteTempStudent(request, adminToken, tempOtherStudent.studentPublicId);
        tempOtherStudent = null;
      }
    });

    test(ITC021.title, { annotation: ITC021.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);
      let putCalled = false;
      page.on('request', (req) => {
        if (req.url().endsWith('/teacher/my-info') && req.method() === 'PUT') {
          putCalled = true;
        }
      });

      await page.goto(`${LECTURER_URL}/lecturer/profile`);
      await openEditModalAndFill(page, { phone: '12345' });
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog).toBeVisible();
      await expect(
        dialog.getByText('Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0'),
      ).toBeVisible();
      expect(putCalled).toBe(false);

      const rows = await dbSelect<{ phone: string }>(
        'SELECT phone FROM account WHERE email = ?',
        [snap.email],
      );
      expect(rows[0].phone).toBe(snap.phone);
    });

    test(ITC023.title, { annotation: ITC023.annotation }, async ({ page, request }) => {
      const snap = await getSupervisorSnapshot(request);
      adminToken = await getAdminToken(request);
      tempOtherStudent = await createTempStudent(request, adminToken);

      await page.goto(`${LECTURER_URL}/lecturer/profile`);
      await openEditModalAndFill(page, { phone: tempOtherStudent.phone });

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/teacher/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(409);
      const putBody = await putRes.json();
      expect(putBody.code).toBe(3014);
      expect(putBody.message).toBe('Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống');

      const dialog = page.getByRole('dialog');
      await expect(dialog).toBeVisible();
      await expect(
        dialog.getByText('Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống'),
      ).toBeVisible();

      const rows = await dbSelect<{ phone: string }>(
        'SELECT phone FROM account WHERE email = ?',
        [snap.email],
      );
      expect(rows[0].phone).toBe(snap.phone);
    });
  });

  test.describe('Student profile validation', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    let tempStudent: TempStudent | null = null;
    let tempOtherStudent: TempStudent | null = null;
    let adminToken = '';

    test.beforeEach(async ({ page, request }) => {
      adminToken = await getAdminToken(request);
      tempStudent = await createTempStudent(request, adminToken);
      await page.context().addCookies([buildAccessTokenCookie(tempStudent.token)]);
    });

    test.afterEach(async ({ request }) => {
      if (tempOtherStudent) {
        await deleteTempStudent(request, adminToken, tempOtherStudent.studentPublicId);
        tempOtherStudent = null;
      }
      if (tempStudent) {
        await deleteTempStudent(request, adminToken, tempStudent.studentPublicId);
        tempStudent = null;
      }
    });

    test(ITC022.title, { annotation: ITC022.annotation }, async ({ page }) => {
      let putCalled = false;
      page.on('request', (req) => {
        if (req.url().endsWith('/student/my-info') && req.method() === 'PUT') {
          putCalled = true;
        }
      });

      await page.goto(`${STUDENT_URL}/student/profile`);
      await openEditModalAndFill(page, { firstName: 'Le123' });
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog).toBeVisible();
      await expect(dialog.getByText('Họ không được chứa số và kí tự đặc biệt')).toBeVisible();
      expect(putCalled).toBe(false);

      const rows = await dbSelect<{ firstName: string }>(
        'SELECT first_name AS firstName FROM account WHERE email = ?',
        [tempStudent!.email],
      );
      expect(rows[0].firstName).toBe(tempStudent!.firstName);
    });

    test(ITC024.title, { annotation: ITC024.annotation }, async ({ page, request }) => {
      tempOtherStudent = await createTempStudent(request, adminToken);

      await page.goto(`${STUDENT_URL}/student/profile`);
      await openEditModalAndFill(page, { phone: tempOtherStudent.phone });

      const putPromise = page.waitForResponse(
        (r) => r.url().endsWith('/student/my-info') && r.request().method() === 'PUT',
      );
      await page.getByRole('button', { name: 'Lưu thay đổi' }).click();
      const putRes = await putPromise;

      expect(putRes.status()).toBe(409);
      const putBody = await putRes.json();
      expect(putBody.code).toBe(3014);
      expect(putBody.message).toBe('Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống');

      const dialog = page.getByRole('dialog');
      await expect(dialog).toBeVisible();
      await expect(
        dialog.getByText('Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống'),
      ).toBeVisible();

      const rows = await dbSelect<{ phone: string }>(
        'SELECT phone FROM account WHERE email = ?',
        [tempStudent!.email],
      );
      expect(rows[0].phone).toBe(tempStudent!.phone);
    });
  });
});

test.describe('SecurityTest - MyInfo Profile', () => {
  test.describe('Unauthenticated access', () => {
    test.use({ storageState: { cookies: [], origins: [] } });

    test(TC_SEC_064.title, { annotation: TC_SEC_064.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${LECTURER_URL}/department/profile`);
      expect((await myInfoPromise).status()).toBe(401);
      await expect(page).toHaveURL(/\/login$/);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/teacher/my-info`);
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const putRes = await page.request.put(`${apiUrl}/teacher/my-info`, {
        data: { firstName: 'A', lastName: 'B', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(401);
      expect((await putRes.json()).code).toBe(2000);
    });

    test(TC_SEC_065.title, { annotation: TC_SEC_065.annotation }, async ({ page }) => {
      const myInfoPromise = page.waitForResponse(
        (r) => r.url().endsWith('/my-info') && r.request().method() === 'GET',
      );
      await page.goto(`${STUDENT_URL}/student/profile`);
      expect((await myInfoPromise).status()).toBe(401);
      await expect(page).toHaveURL(/\/login$/);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/student/my-info`);
      expect(getRes.status()).toBe(401);
      expect((await getRes.json()).code).toBe(2000);

      const putRes = await page.request.put(`${apiUrl}/student/my-info`, {
        data: { firstName: 'A', lastName: 'B', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(401);
      expect((await putRes.json()).code).toBe(2000);
    });
  });

  test.describe('Student calls teacher profile', () => {
    test.use({ storageState: '.auth/student.json' });

    test(TC_SEC_066.title, { annotation: TC_SEC_066.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/department/profile`);
      await expect(
        page.getByText('Tài khoản của bạn không có quyền truy cập cổng cán bộ.'),
      ).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/teacher/my-info`);
      expect(getRes.status()).toBe(403);
      expect((await getRes.json()).code).toBe(2001);

      const putRes = await page.request.put(`${apiUrl}/teacher/my-info`, {
        data: { firstName: 'Nguyễn', lastName: 'An', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(403);
      expect((await putRes.json()).code).toBe(2001);
    });
  });

  test.describe('Head of Major calls student profile', () => {
    test.use({ storageState: '.auth/head_of_major.json' });

    test(TC_SEC_067.title, { annotation: TC_SEC_067.annotation }, async ({ page }) => {
      await page.goto(`${STUDENT_URL}/student/profile`);
      await expect(
        page.getByText('Tài khoản của bạn không có quyền truy cập cổng sinh viên.'),
      ).toBeVisible();

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/student/my-info`);
      expect(getRes.status()).toBe(403);
      expect((await getRes.json()).code).toBe(2001);

      const putRes = await page.request.put(`${apiUrl}/student/my-info`, {
        data: { firstName: 'Phạm', lastName: 'Mai', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(403);
      expect((await putRes.json()).code).toBe(2001);
    });
  });

  test.describe('Supervisor cross-role profile access', () => {
    test.use({ storageState: '.auth/supervisor.json' });

    test(TC_SEC_068.title, { annotation: TC_SEC_068.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/department/profile`);
      await expect(page).toHaveURL(/\/lecturer$/);
      await expect(page.getByText('Trưởng bộ môn')).toHaveCount(0);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/student/my-info`);
      expect(getRes.status()).toBe(403);
      expect((await getRes.json()).code).toBe(2001);

      const putRes = await page.request.put(`${apiUrl}/student/my-info`, {
        data: { firstName: 'Phạm', lastName: 'Mai', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(403);
      expect((await putRes.json()).code).toBe(2001);
    });
  });

  test.describe('Admin calls teacher profile', () => {
    test.use({ storageState: '.auth/admin.json' });

    test(TC_SEC_069.title, { annotation: TC_SEC_069.annotation }, async ({ page }) => {
      await page.goto(`${LECTURER_URL}/lecturer/profile`);
      await expect(page).toHaveURL(/\/admin$/);

      const apiUrl = getApiBaseUrl();
      const getRes = await page.request.get(`${apiUrl}/teacher/my-info`);
      expect(getRes.status()).toBe(403);
      expect((await getRes.json()).code).toBe(2001);

      const putRes = await page.request.put(`${apiUrl}/teacher/my-info`, {
        data: { firstName: 'Nguyễn', lastName: 'An', phone: '0912345678' },
      });
      expect(putRes.status()).toBe(403);
      expect((await putRes.json()).code).toBe(2001);
    });
  });
});
