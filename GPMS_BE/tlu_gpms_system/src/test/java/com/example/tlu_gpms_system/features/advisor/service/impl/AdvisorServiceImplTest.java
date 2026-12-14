package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.mapper.AdvisorMapping;
import com.example.tlu_gpms_system.features.advisor.repository.AdvisorTitleQuotaRepository;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorServiceImplTest {

    private static final String SEMESTER_NAME = "Học kỳ 1 năm học 2025-2026";
    private static final String TLU = TeacherOrganization.TLU_NAME;
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String[] EXCEL_HEADER = {"Mã GV", "Học vị", "Họ và tên", "Email", "Hạn mức"};

    @Mock SemesterRepository semesterRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock SemesterAdvisorRepository semesterAdvisorRepository;
    @Mock AuthenticationService authenticationService;
    @Mock NotificationService notificationService;
    @Mock AccountRepository accountRepository;
    @Mock RoleRepository roleRepository;
    @Mock AdvisorTitleQuotaRepository advisorTitleQuotaRepository;
    @Mock AcademicTitleRepository academicTitleRepository;
    @Mock AdvisorMapping advisorMapping;
    @Mock MajorRepository majorRepository;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock ThesisTopicService thesisTopicService;
    @Mock AdvisorRegistrationService advisorRegistrationService;

    @Mock AdvisorAssignmentLockService advisorAssignmentLockService;
    @Mock NotificationMailSender notificationMailSender;
    @Mock TeacherService teacherService;
    @InjectMocks AdvisorServiceImpl advisorService;

    @Captor ArgumentCaptor<List<Account>> accountsCaptor;
    @Captor ArgumentCaptor<List<SemesterAdvisor>> advisorsCaptor;
    @Captor ArgumentCaptor<List<AdvisorTitleQuota>> quotasCaptor;
    @Captor ArgumentCaptor<SemesterAdvisor> advisorCaptor;
    @Captor ArgumentCaptor<Teacher> teacherCaptor;
    @Captor ArgumentCaptor<Account> accountCaptor;

    // ===================== Dữ liệu dùng chung =====================

    private static Role role(String name) {
        Role role = new Role();
        role.setName(name);
        return role;
    }

    private static Account account(Long id, String email, String firstName, String lastName, boolean status,
                                   String... roles) {
        Set<Role> roleSet = new HashSet<>();
        for (String r : roles) {
            roleSet.add(role(r));
        }
        return Account.builder().id(id).email(email).firstName(firstName).lastName(lastName)
                .status(status).roles(roleSet).build();
    }

    private static Account admin() {
        return account(1L, "admin@tlu.edu.vn", "Quản trị", "Viên", true, "ADMIN");
    }

    private static AcademicTitle title(Long id, String code, String name, String abbreviation) {
        return AcademicTitle.builder().id(id).code(code).name(name).abbreviation(abbreviation).build();
    }

    private static Teacher teacher(Long id, Account account, AcademicTitle title, String organization) {
        return Teacher.builder().id(id).account(account).academicTitle(title).organization(organization).build();
    }

    private static Semester semester(SemesterStatus status) {
        return Semester.builder().id(10L).name(SEMESTER_NAME).status(status).build();
    }

    private static SemesterAdvisor advisor(Long id, Semester semester, Teacher teacher, Integer maxStudents) {
        return SemesterAdvisor.builder().id(id).semester(semester).teacher(teacher).maxStudents(maxStudents)
                .status(ActiveStatus.ACTIVE).build();
    }

    private static Major major(Long id, String name) {
        return Major.builder().id(id).name(name).build();
    }

    private static ThesisTopic topic(Teacher lecturer, Teacher coLecturer) {
        return ThesisTopic.builder().lecturer(lecturer).coLecturer(coLecturer).build();
    }

    private static AdvisorTitleQuotaDTO quotaDto(Long titleId, String abbreviation, Integer internal, Integer external) {
        return AdvisorTitleQuotaDTO.builder().academicTitleId(titleId).academicTitle(abbreviation)
                .internalQuota(internal).externalQuota(external).build();
    }

    private static AcademicTitle tsTitle() {
        return title(3L, "DOCTOR", "Tiến sĩ", "TS.");
    }

    // Giảng viên "Nguyễn Văn An", TS., trong trường, mang role LECTURER
    private static Teacher teacherAn(String... roles) {
        Account acc = account(201L, "an.nv@tlu.edu.vn", "Nguyễn Văn", "An", true, roles);
        Teacher t = teacher(101L, acc, tsTitle(), TLU);
        t.setTeacherCode("GV001");
        return t;
    }

    private void stubSemester(Semester semester) {
        given(semesterRepository.findById(10L)).willReturn(Optional.of(semester));
    }

    private static void assertAppError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(code.getMessage())
                .extracting("errorCode")
                .isEqualTo(code);
    }

    private static void assertAppError(ThrowingCallable call, ErrorCode code, String message) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(message)
                .extracting("errorCode")
                .isEqualTo(code);
    }

    private static MockMultipartFile excel(String[]... rows) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            for (int i = 0; i < rows.length; i++) {
                Row row = sheet.createRow(i);
                for (int j = 0; j < rows[i].length; j++) {
                    row.createCell(j).setCellValue(rows[i][j]);
                }
            }
            workbook.write(out);
            return new MockMultipartFile("file", "advisors.xlsx", XLSX_CONTENT_TYPE, out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String[] header() {
        return EXCEL_HEADER;
    }

    private static Set<String> roleNames(Account account) {
        return account.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
    }

    // ===== assignAdvisors =====

    // assignAdvisors(String semesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC001", method = "assignAdvisors", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = null",
            exception = "Danh sách giáo viên không được để trống")
    void UTC001_assignAdvisors_requestNull_throwAppException() {
        assertAppError(() -> advisorService.assignAdvisors("10", null), ErrorCode.TEACHER_LIST_EMPTY);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "assignAdvisors", type = Type.BOUNDARY,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [] (empty list), maxStudentsPerTeacher: 5}",
            exception = "Danh sách giáo viên không được để trống")
    void UTC002_assignAdvisors_teacherIdsEmpty_throwAppException() {
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of()).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.TEACHER_LIST_EMPTY);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "There is no semester in progress today",
            input = "semesterId = \"current\"\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: null}",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC003_assignAdvisors_noCurrentSemester_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder().teacherIds(List.of(101L)).build();

        assertAppError(() -> advisorService.assignAdvisors("current", request), ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has already finished",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 5}",
            exception = "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra")
    void UTC004_assignAdvisors_semesterNotOngoing_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.COMPLETED));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An exists but the second selected lecturer does not exist in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An, non-existent lecturer], maxStudentsPerTeacher: 5}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC005_assignAdvisors_teacherMissing_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(teacherRepository.findAllById(List.of(101L, 102L))).willReturn(List.of(teacherAn("LECTURER")));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L, 102L)).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.TEACHER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The account of lecturer Nguyễn Văn An is locked",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 5}",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC006_assignAdvisors_accountLocked_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("LECTURER");
        an.getAccount().setStatus(false);
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.TEACHER_ACCOUNT_INACTIVE);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The selected person Nguyễn Văn An only has a student account",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [Nguyễn Văn An (student account)], maxStudentsPerTeacher: 5}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC007_assignAdvisors_studentAccount_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("STUDENT");
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.TEACHER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (TS., Trường Đại học Thủy lợi) has the role Giáo viên and is not yet in the supervisor list of this semester",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 6}",
            returns = "Lecturer Nguyễn Văn An is added to the supervisor list of Học kỳ 1 năm học 2025-2026 with a limit of 6 students, assigned by the current administrator, and receives the supervisor role instead of the lecturer role",
            log = "Thầy/Cô đã được phân công giáo viên hướng dẫn Học kỳ 1 năm học 2025-2026")
    void UTC008_assignAdvisors_newTeacher_savedAsSupervisor() {
        Account adminAccount = admin();
        Semester sem = semester(SemesterStatus.ONGOING);
        Teacher an = teacherAn("LECTURER");
        given(authenticationService.getAccountInfo()).willReturn(adminAccount);
        stubSemester(sem);
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.of(role("SUPERVISOR")));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(6).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).findBySemesterIdAndTeacherIdIn(eq(10L), eq(List.of(101L)));
        verify(accountRepository).saveAll(accountsCaptor.capture());
        assertThat(accountsCaptor.getValue()).containsExactly(an.getAccount());
        assertThat(roleNames(an.getAccount())).containsExactly("SUPERVISOR");
        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).hasSize(1);
        SemesterAdvisor saved = advisorsCaptor.getValue().get(0);
        assertThat(saved.getTeacher()).isSameAs(an);
        assertThat(saved.getSemester()).isSameAs(sem);
        assertThat(saved.getMaxStudents()).isEqualTo(6);
        assertThat(saved.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(saved.getAssignedBy()).isSameAs(adminAccount);
        verify(notificationService).pushNotification(
                "Thầy/Cô đã được phân công giáo viên hướng dẫn " + SEMESTER_NAME, an.getAccount());
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An is already in the supervisor list of this semester but is inactive with a limit of 3 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 4}",
            returns = "The existing assignment of lecturer Nguyễn Văn An is reused (no duplicate record), becomes active again with a limit of 4 students")
    void UTC009_assignAdvisors_existingInactiveAdvisor_reactivated() {
        Account adminAccount = admin();
        Semester sem = semester(SemesterStatus.ONGOING);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor existing = advisor(501L, sem, an, 3);
        existing.setStatus(ActiveStatus.INACTIVE);
        given(authenticationService.getAccountInfo()).willReturn(adminAccount);
        stubSemester(sem);
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(10L, List.of(101L)))
                .willReturn(List.of(existing));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(4).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).containsExactly(existing);
        assertThat(existing.getMaxStudents()).isEqualTo(4);
        assertThat(existing.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(existing.getAssignedBy()).isSameAs(adminAccount);
        verify(accountRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (TS., Trường Đại học Thủy lợi) is not yet in the supervisor list and no quota is configured in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: null}",
            returns = "Lecturer Nguyễn Văn An is added with the default limit of 7 students for an internal lecturer with the title TS.")
    void UTC010_assignAdvisors_noRequestedQuota_useDefaultQuotaByTitle() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("SUPERVISOR");
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder().teacherIds(List.of(101L)).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).hasSize(1);
        assertThat(advisorsCaptor.getValue().get(0).getMaxStudents()).isEqualTo(7);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "assignAdvisors", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (TS., Trường Đại học Thủy lợi) is not yet in the supervisor list and no quota is configured in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 0}",
            returns = "A limit of 0 is treated as not provided: lecturer Nguyễn Văn An is added with the default limit of 7 students")
    void UTC011_assignAdvisors_requestedQuotaZero_useDefaultQuotaByTitle() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("SUPERVISOR");
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(0).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue().get(0).getMaxStudents()).isEqualTo(7);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "assignAdvisors", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An is not yet in the supervisor list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An, lecturer Nguyễn Văn An] (selected twice), maxStudentsPerTeacher: 5}",
            returns = "Lecturer Nguyễn Văn An is counted once: only 1 assignment with a limit of 5 students is created")
    void UTC012_assignAdvisors_duplicateTeacherIds_countedOnce() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("SUPERVISOR");
        given(teacherRepository.findAllById(List.of(101L, 101L))).willReturn(List.of(an));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L, 101L)).maxStudentsPerTeacher(5).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).hasSize(1);
        assertThat(advisorsCaptor.getValue().get(0).getMaxStudents()).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An is not yet in the supervisor list and the notification system is temporarily unavailable",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 5}",
            returns = "Lecturer Nguyễn Văn An is still added to the supervisor list with a limit of 5 students even though the notification could not be sent")
    void UTC013_assignAdvisors_notificationFails_stillSaved() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("SUPERVISOR");
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        willThrow(new RuntimeException("Hệ thống thông báo không khả dụng"))
                .given(notificationService).pushNotification(anyString(), any(Account.class));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(5).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).hasSize(1);
        assertThat(advisorsCaptor.getValue().get(0).getMaxStudents()).isEqualTo(5);
    }

    // ===== importAdvisorsExcel =====

    // importAdvisorsExcel(String semesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC014", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = empty .xlsx file (0 bytes)",
            exception = "File Excel tải lên không có dữ liệu")
    void UTC014_importAdvisorsExcel_emptyFile_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = new MockMultipartFile("file", "advisors.xlsx", XLSX_CONTENT_TYPE, new byte[0]);

        assertAppError(() -> advisorService.importAdvisorsExcel("10", file), ErrorCode.FILE_EXCEL_EMPTY);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = file named advisors.docx (not an .xlsx file)",
            exception = "Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx")
    void UTC015_importAdvisorsExcel_notXlsxFile_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = new MockMultipartFile("file", "advisors.docx", "application/msword", new byte[]{1, 2, 3});

        assertAppError(() -> advisorService.importAdvisorsExcel("10", file), ErrorCode.INVALID_EXCEL_FORMAT);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has already finished",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            exception = "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra")
    void UTC016_importAdvisorsExcel_semesterNotOngoing_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.COMPLETED));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        assertAppError(() -> advisorService.importAdvisorsExcel("10", file), ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "importAdvisorsExcel", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file containing only the header row and no data rows",
            exception = "File Excel tải lên không có dữ liệu")
    void UTC017_importAdvisorsExcel_headerOnly_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = excel(header());

        assertAppError(() -> advisorService.importAdvisorsExcel("10", file), ErrorCode.FILE_EXCEL_EMPTY);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email = \"abc@\", Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 0 skipped, 1 failed. No lecturer is added to the semester",
            log = "Row 2: \"Email không đúng định dạng\"")
    void UTC018_importAdvisorsExcel_invalidEmail_rowFailed() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "abc@", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getSkippedCount()).isZero();
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(2);
        assertThat(result.getErrors().get(0).getEmail()).isEqualTo("abc@");
        assertThat(result.getErrors().get(0).getReason()).isEqualTo("Email không đúng định dạng");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị empty, Họ và tên \"Nguyễn Văn An\" (no title in the name), Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 1 failed",
            log = "Row 2: \"Vui lòng chọn học hàm / học vị\"")
    void UTC019_importAdvisorsExcel_academicTitleMissing_rowFailed() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(2);
        assertThat(result.getErrors().get(0).getReason()).isEqualTo("Vui lòng chọn học hàm / học vị");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The title \"Cử nhân\" does not exist in the list of academic titles",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị \"Cử nhân\", Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 1 failed",
            log = "Row 2: \"Học hàm, học vị không hợp lệ\"")
    void UTC020_importAdvisorsExcel_academicTitleInvalid_rowFailed() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "Cử nhân", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(2);
        assertThat(result.getErrors().get(0).getReason()).isEqualTo("Học hàm, học vị không hợp lệ");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (role Giảng viên) exists but the account is locked and is not in the supervisor list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 1 successful, 0 failed. The account of Nguyễn Văn An is unlocked, promoted to Giảng viên hướng dẫn and added to the supervisor list with quota 5")
    void UTC021_importAdvisorsExcel_teacherAccountLocked_reactivateAndAssign() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("LECTURER");
        an.getAccount().setStatus(false);
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.of(role("SUPERVISOR")));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isZero();
        verify(accountRepository).save(accountCaptor.capture());
        assertThat(accountCaptor.getValue().getStatus()).isTrue();
        assertThat(roleNames(accountCaptor.getValue())).containsExactly("SUPERVISOR");
        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getTeacher()).isSameAs(an);
        assertThat(advisorCaptor.getValue().getMaxStudents()).isEqualTo(5);
        verify(teacherService, never()).createNewTeachers(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The lecturer record of Nguyễn Văn An is linked to an account that only has the student role",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 1 failed",
            log = "Row 2: \"Tài khoản không phải giáo viên, không được import\"")
    void UTC022_importAdvisorsExcel_teacherAccountOnlyStudentRole_rowFailed() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("STUDENT");
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(2);
        assertThat(result.getErrors().get(0).getReason()).isEqualTo("Tài khoản không phải giáo viên, không được import");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Email an.nv@tlu.edu.vn already belongs to a student account and there is no lecturer with this email",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 1 failed. No account or lecturer is created",
            log = "Row 2: \"Tài khoản không phải giáo viên, không được import\"")
    void UTC023_importAdvisorsExcel_emailUsedByStudent_rowFailed() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        // Email thuộc tài khoản sinh viên nên không có hồ sơ giáo viên -> không phải giáo viên, không import
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.empty());
        given(accountRepository.findByEmail("an.nv@tlu.edu.vn"))
                .willReturn(Optional.of(account(301L, "an.nv@tlu.edu.vn", "Nguyễn Văn", "An", true, "STUDENT")));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(2);
        assertThat(result.getErrors().get(0).getReason())
                .isEqualTo("Tài khoản không phải giáo viên, không được import");
        verify(teacherService, never()).validateNewTeachers(anyList());
        verify(teacherService, never()).createNewTeachers(anyList());
        verify(accountRepository, never()).save(any(Account.class));
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Email an.nv@tlu.edu.vn is new to the system (no lecturer profile) and the row passes the lecturer creation checks",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 1 successful, 0 failed. Lecturer Nguyễn Văn An is created, promoted from Giảng viên to Giảng viên hướng dẫn and added to the supervisor list with quota 5")
    void UTC024_importAdvisorsExcel_teacherNotInSystem_createdAndAssigned() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.empty());
        Teacher created = teacherAn("LECTURER");
        given(teacherService.validateNewTeachers(anyList())).willReturn(java.util.Collections.singletonList(null));
        given(teacherService.createNewTeachers(anyList())).willReturn(List.of(created));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.of(role("SUPERVISOR")));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.getErrors()).isEmpty();
        verify(teacherService).createNewTeachers(anyList());
        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getTeacher()).isSameAs(created);
        assertThat(advisorCaptor.getValue().getMaxStudents()).isEqualTo(5);
        assertThat(roleNames(created.getAccount())).containsExactly("SUPERVISOR");
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (TS.) is already in the supervisor list of this semester",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 0 successful, 1 skipped, 0 failed. The existing assignment is not changed")
    void UTC025_importAdvisorsExcel_teacherAlreadyInSemester_rowSkipped() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(result.getSkippedCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.getErrors()).isEmpty();
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (TS., teacher code GV001) exists with an active account and the role Giáo viên, and is not yet in the supervisor list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The result reports 1 row in total, 1 successful, 0 skipped, 0 failed. Lecturer Nguyễn Văn An is added to the supervisor list with a limit of 5 students, assigned by the current administrator, and receives the supervisor role. No new lecturer is created")
    void UTC026_importAdvisorsExcel_existingTeacher_addedToSemester() {
        Account adminAccount = admin();
        Semester sem = semester(SemesterStatus.ONGOING);
        given(authenticationService.getAccountInfo()).willReturn(adminAccount);
        stubSemester(sem);
        Teacher an = teacherAn("LECTURER");
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.of(role("SUPERVISOR")));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getSkippedCount()).isZero();
        assertThat(result.getFailedCount()).isZero();
        assertThat(result.getErrors()).isEmpty();
        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        SemesterAdvisor saved = advisorCaptor.getValue();
        assertThat(saved.getTeacher()).isSameAs(an);
        assertThat(saved.getSemester()).isSameAs(sem);
        assertThat(saved.getMaxStudents()).isEqualTo(5);
        assertThat(saved.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(saved.getAssignedBy()).isSameAs(adminAccount);
        verify(accountRepository).save(an.getAccount());
        assertThat(roleNames(an.getAccount())).containsExactly("SUPERVISOR");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (role Giáo viên, no teacher code, title TS.) is already in the supervisor list of this semester. The title ThS. exists",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV009, Học vị ThS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The row is skipped. The role, teacher code and title of lecturer Nguyễn Văn An are not changed")
    void UTC027_importAdvisorsExcel_teacherAlreadyInSemester_teacherNotModified() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("LECTURER");
        an.setTeacherCode(null);
        AcademicTitle ths = title(1L, "MASTER", "Thạc sĩ", "ThS.");
        given(academicTitleRepository.findByText("ThS.")).willReturn(Optional.of(ths));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        MockMultipartFile file = excel(header(), new String[]{"GV009", "ThS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getSkippedCount()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isZero();
        assertThat(roleNames(an.getAccount())).containsExactly("LECTURER");
        assertThat(an.getTeacherCode()).isNull();
        assertThat(an.getAcademicTitle().getAbbreviation()).isEqualTo("TS.");
        verify(accountRepository, never()).save(any(Account.class));
        verify(teacherRepository, never()).save(any(Teacher.class));
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Lê Văn Cường (TS., teacher code GV010) exists and is not yet in the supervisor list. Lecturer Nguyễn Văn An is already in the supervisor list of this semester",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 3 data rows: row 2 Lê Văn Cường (cuong@tlu.edu.vn, TS.) valid; row 3 email = \"abc@\"; row 4 Nguyễn Văn An (an.nv@tlu.edu.vn, TS.) already in the semester",
            returns = "The result reports 3 rows in total, 1 successful, 1 skipped, 1 failed. Only 1 lecturer is added to the supervisor list",
            log = "Row 3: \"Email không đúng định dạng\"")
    void UTC028_importAdvisorsExcel_mixedRows_countsAreSeparated() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        Teacher cuong = teacher(103L, account(203L, "cuong@tlu.edu.vn", "Lê Văn", "Cường", true, "SUPERVISOR"),
                tsTitle(), TLU);
        cuong.setTeacherCode("GV010");
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 103L)).willReturn(Optional.empty());
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(teacherRepository.findByEmail("cuong@tlu.edu.vn")).willReturn(Optional.of(cuong));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        MockMultipartFile file = excel(header(),
                new String[]{"GV010", "TS.", "Lê Văn Cường", "cuong@tlu.edu.vn", "6"},
                new String[]{"GV011", "TS.", "Phạm Thị Dung", "abc@", "6"},
                new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(3);
        assertThat(result.getSuccessCount()).isEqualTo(1);
        assertThat(result.getSkippedCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isEqualTo(1);
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getRowNumber()).isEqualTo(3);
        assertThat(result.getErrors().get(0).getReason()).isEqualTo("Email không đúng định dạng");
        verify(semesterAdvisorRepository, times(1)).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. An unexpected system error \"Mất kết nối\" happens while looking up the lecturer of the row",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "The import is aborted: the error is thrown so the whole transaction is rolled back; no supervisor assignment is saved",
            log = "RuntimeException \"Mất kết nối\"")
    void UTC029_importAdvisorsExcel_unexpectedError_throwAndRollback() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(tsTitle()));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willThrow(new RuntimeException("Mất kết nối"));
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        assertThatThrownBy(() -> advisorService.importAdvisorsExcel("10", file))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Mất kết nối");
        verify(teacherService, never()).createNewTeachers(anyList());
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    // ===== getAssignedAdvisors =====

    // getAssignedAdvisors(String semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC030", method = "getAssignedAdvisors", type = Type.ABNORMAL,
            precondition = "No semester matches the identifier and there is no semester in progress",
            input = "semesterId = \"abc\" (not an existing semester)\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC030_getAssignedAdvisors_semesterNotFound_throwAppException() {
        assertAppError(() -> advisorService.getAssignedAdvisors("abc", null), ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 2 supervisors: Nguyễn Văn An (receiving 3 students as main supervisor and 1 as co-supervisor, 2 registrations waiting for approval) and Trần Thị Bình (no student, no pending registration)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null",
            returns = "The list contains 2 supervisors. Nguyễn Văn An shows 4 current students and 2 pending registrations; Trần Thị Bình shows 0 current students and 0 pending registrations")
    void UTC031_getAssignedAdvisors_noKeyword_returnAllWithCounts() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        Teacher binh = teacher(102L, account(202L, "binh.tt@tlu.edu.vn", "Trần Thị", "Bình", true, "SUPERVISOR"),
                tsTitle(), TLU);
        SemesterAdvisor saAn = advisor(501L, sem, an, 8);
        SemesterAdvisor saBinh = advisor(502L, sem, binh, 5);
        SemesterAdvisorResponse respAn = SemesterAdvisorResponse.builder().teacherId(101L).build();
        SemesterAdvisorResponse respBinh = SemesterAdvisorResponse.builder().teacherId(102L).build();
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L)).willReturn(List.of(saAn, saBinh));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topic(binh, an)));
        given(advisorMapping.toResponse(saAn)).willReturn(respAn);
        given(advisorMapping.toResponse(saBinh)).willReturn(respBinh);
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(3L);
        given(advisorRegistrationService.countPendingRegistrationsByLecturer(10L, 101L)).willReturn(2L);

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", null);

        assertThat(result).containsExactly(respAn, respBinh);
        assertThat(respAn.getCurrentStudents()).isEqualTo(4);
        assertThat(respAn.getPendingRegistrations()).isEqualTo(2);
        assertThat(respBinh.getCurrentStudents()).isZero();
        assertThat(respBinh.getPendingRegistrations()).isZero();
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 2 supervisors: Nguyễn Văn An and Trần Thị Bình",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  BÌNH \"",
            returns = "The list contains only supervisor Trần Thị Bình (the search ignores letter case and surrounding spaces)")
    void UTC032_getAssignedAdvisors_keyword_filterByName() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        Teacher binh = teacher(102L, account(202L, "binh.tt@tlu.edu.vn", "Trần Thị", "Bình", true, "SUPERVISOR"),
                tsTitle(), TLU);
        SemesterAdvisor saAn = advisor(501L, sem, an, 8);
        SemesterAdvisor saBinh = advisor(502L, sem, binh, 5);
        SemesterAdvisorResponse respBinh = SemesterAdvisorResponse.builder().teacherId(102L).build();
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L)).willReturn(List.of(saAn, saBinh));
        given(advisorMapping.toResponse(saBinh)).willReturn(respBinh);

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", "  BÌNH ");

        assertThat(result).containsExactly(respBinh);
        verify(advisorMapping, never()).toResponse(saAn);
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "getAssignedAdvisors", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has no active supervisor but has 1 inactive supervisor Nguyễn Văn An",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null",
            returns = "The list falls back to all assigned supervisors and contains 1 supervisor Nguyễn Văn An")
    void UTC033_getAssignedAdvisors_noActiveAdvisor_fallbackToAllAdvisors() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor saAn = advisor(501L, sem, an, 8);
        saAn.setStatus(ActiveStatus.INACTIVE);
        SemesterAdvisorResponse respAn = SemesterAdvisorResponse.builder().teacherId(101L).build();
        given(semesterAdvisorRepository.findAllBySemesterId(10L)).willReturn(List.of(saAn));
        given(advisorMapping.toResponse(saAn)).willReturn(respAn);

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", null);

        assertThat(result).containsExactly(respAn);
        verify(semesterAdvisorRepository).findAllActiveWithTeacherDetailsBySemesterId(10L);
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "getAssignedAdvisors", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 1 supervisor Nguyễn Văn An",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"không tồn tại\"",
            returns = "The returned list is empty")
    void UTC034_getAssignedAdvisors_keywordNoMatch_returnEmpty() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L))
                .willReturn(List.of(advisor(501L, sem, an, 8)));

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", "không tồn tại");

        assertThat(result).isEmpty();
    }

    // ===== getAdvisorTitleQuotas =====

    // getAdvisorTitleQuotas(String semesterId)
    @Test
    @UnitTestCase(id = "UTC035", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "A system-wide quota table exists: title TS. allows 7 students for internal lecturers and 4 for external lecturers. The user can manage all majors",
            input = "semesterId = \"current\"",
            returns = "The returned list contains the system-wide quota of title TS.: 7 students for internal lecturers and 4 students for external lecturers")
    void UTC035_getAdvisorTitleQuotas_currentSemester_returnSystemWideConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(7).externalQuota(4).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 7, 4);
        given(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("current");

        assertThat(result).containsExactly(dto);
    }

    // getAdvisorTitleQuotas(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC036", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has its own quota table for major Kỹ thuật phần mềm: title TS. allows 8 students for internal lecturers. The user can manage all majors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "The returned list contains the quota of the major Kỹ thuật phần mềm in this semester: title TS. allows 8 students for internal lecturers")
    void UTC036_getAdvisorTitleQuotas_majorConfigOfSemester_returnIt() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(majorRepository.findById(5L)).willReturn(Optional.of(major(5L, "Kỹ thuật phần mềm")));
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(8).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 8, null);
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorId(10L, 5L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("10", "5");

        assertThat(result).containsExactly(dto);
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no quota table of its own, but Học kỳ 1 năm học 2025-2026 has a common quota table: title TS. allows 6 students for internal lecturers",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "The returned list falls back to the common quota table of the semester: title TS. allows 6 students for internal lecturers")
    void UTC037_getAdvisorTitleQuotas_noMajorConfig_fallbackToSemesterCommonConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(majorRepository.findById(5L)).willReturn(Optional.of(major(5L, "Kỹ thuật phần mềm")));
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(6).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 6, null);
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("10", "5");

        assertThat(result).containsExactly(dto);
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "No quota is configured anywhere. The system has 2 academic titles: Thạc sĩ (ThS.) and Tiến sĩ (TS.)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null",
            returns = "The returned list contains one empty quota row (no limit set) for each academic title: Thạc sĩ (ThS.) and Tiến sĩ (TS.)")
    void UTC038_getAdvisorTitleQuotas_noConfig_returnRowsFromAcademicTitles() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(academicTitleRepository.findAllByOrderBySortOrderAsc())
                .willReturn(List.of(title(1L, "MASTER", "Thạc sĩ", "ThS."), tsTitle()));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("10", null);

        assertThat(result).extracting(AdvisorTitleQuotaDTO::getTitleName).containsExactly("Thạc sĩ", "Tiến sĩ");
        assertThat(result).extracting(AdvisorTitleQuotaDTO::getAcademicTitle).containsExactly("ThS.", "TS.");
        assertThat(result).extracting(AdvisorTitleQuotaDTO::getInternalQuota).containsOnlyNulls();
        assertThat(result).extracting(AdvisorTitleQuotaDTO::getExternalQuota).containsOnlyNulls();
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "getAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "No quota is configured anywhere and the system has no academic title",
            input = "semesterId = \"current\"\n" +
                    "majorId = null",
            returns = "The returned list contains the 4 built-in titles without limits: Thạc sĩ (ThS.), Tiến sĩ (TS.), Phó Giáo sư (PGS.TS.), Giáo sư (GS.TS.)")
    void UTC039_getAdvisorTitleQuotas_noConfigNoTitle_returnBuiltInTitles() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("current", null);

        assertThat(result).extracting(AdvisorTitleQuotaDTO::getTitleName)
                .containsExactly("Thạc sĩ", "Tiến sĩ", "Phó Giáo sư", "Giáo sư");
        assertThat(result).extracting(AdvisorTitleQuotaDTO::getAcademicTitle)
                .containsExactly("ThS.", "TS.", "PGS.TS.", "GS.TS.");
        assertThat(result).extracting(AdvisorTitleQuotaDTO::getInternalQuota).containsOnlyNulls();
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has a quota table: title TS. allows 8 students for internal lecturers. The user can manage all majors",
            input = "semesterId = \"current\"\n" +
                    "majorId = public identifier of major Kỹ thuật phần mềm",
            returns = "The returned list contains the quota of the major Kỹ thuật phần mềm: title TS. allows 8 students for internal lecturers")
    void UTC040_getAdvisorTitleQuotas_majorByPublicId_returnMajorConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        Major ktpm = major(5L, "Kỹ thuật phần mềm");
        UUID publicId = UUID.randomUUID();
        given(majorRepository.findByPublicId(publicId)).willReturn(Optional.of(ktpm));
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(8).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 8, null);
        given(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorId(5L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("current", publicId.toString());

        assertThat(result).containsExactly(dto);
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "getAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "No major has the identifier 999",
            input = "semesterId = \"current\"\n" +
                    "majorId = \"999\" (non-existent major)",
            exception = "Ngành học không tồn tại")
    void UTC041_getAdvisorTitleQuotas_majorNotFound_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());

        assertAppError(() -> advisorService.getAdvisorTitleQuotas("current", "999"), ErrorCode.MAJOR_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "getAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "semesterId = \"current\"\n" +
                    "majorId = Kỹ thuật phần mềm",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC042_getAdvisorTitleQuotas_majorOutOfScope_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(2L)));
        given(majorRepository.findById(5L)).willReturn(Optional.of(major(5L, "Kỹ thuật phần mềm")));

        assertAppError(() -> advisorService.getAdvisorTitleQuotas("current", "5"), ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "The head of major Kỹ thuật phần mềm (only manages this major) is logged in. This major has a quota table: title TS. allows 8 students for internal lecturers",
            input = "semesterId = \"current\"\n" +
                    "majorId = null",
            returns = "The returned list contains the quota of the major managed by the user: title TS. allows 8 students for internal lecturers")
    void UTC043_getAdvisorTitleQuotas_noMajorParam_useManagedMajor() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(5L)));
        given(majorRepository.findById(5L)).willReturn(Optional.of(major(5L, "Kỹ thuật phần mềm")));
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(8).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 8, null);
        given(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorId(5L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("current", null);

        assertThat(result).containsExactly(dto);
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "getAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "The logged-in user does not manage any major",
            input = "semesterId = \"current\"\n" +
                    "majorId = null",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC044_getAdvisorTitleQuotas_userManagesNoMajor_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertAppError(() -> advisorService.getAdvisorTitleQuotas("current", null), ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    // ===== saveAdvisorTitleQuotas =====

    // saveAdvisorTitleQuotas(String semesterId, String majorId, List<AdvisorTitleQuotaDTO> quotas)
    @Test
    @UnitTestCase(id = "UTC045", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "A system-wide quota table exists: title TS. allows 7 students for internal lecturers",
            input = "semesterId = \"current\"\n" +
                    "majorId = null\n" +
                    "quotas = null",
            returns = "Nothing is saved. The current system-wide quota table is returned: title TS. allows 7 students for internal lecturers")
    void UTC045_saveAdvisorTitleQuotas_quotasNull_returnCurrentConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(7).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 7, null);
        given(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas("current", null, null);

        assertThat(result).containsExactly(dto);
        verify(advisorTitleQuotaRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "A system-wide quota table exists: title TS. allows 7 students for internal lecturers",
            input = "semesterId = \"current\"\n" +
                    "majorId = null\n" +
                    "quotas = [] (empty list)",
            returns = "Nothing is saved. The current system-wide quota table is returned: title TS. allows 7 students for internal lecturers")
    void UTC046_saveAdvisorTitleQuotas_quotasEmpty_returnCurrentConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").internalQuota(7).build();
        AdvisorTitleQuotaDTO dto = quotaDto(3L, "TS.", 7, null);
        given(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(dto));

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas("current", null, List.of());

        assertThat(result).containsExactly(dto);
        verify(advisorTitleQuotaRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has no quota table yet. The academic title Tiến sĩ (TS.) and the major Kỹ thuật phần mềm exist. The user can manage all majors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The quota of title Tiến sĩ (TS.) is saved with 7 students for internal lecturers and 4 students for external lecturers, both in the common table of the semester and in the table of the major Kỹ thuật phần mềm. The saved quota table is returned")
    void UTC047_saveAdvisorTitleQuotas_newQuota_savedForCommonAndEachMajor() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        AcademicTitle ts = tsTitle();
        Major ktpm = major(5L, "Kỹ thuật phần mềm");
        given(academicTitleRepository.findAll()).willReturn(List.of(ts));
        given(majorRepository.findAll()).willReturn(List.of(ktpm));
        List<AdvisorTitleQuotaDTO> saved = List.of(quotaDto(3L, "TS.", 7, 4));
        given(advisorMapping.toListQuotaDTO(anyList())).willReturn(saved);

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas("10", null,
                List.of(quotaDto(3L, "TS.", 7, 4)));

        assertThat(result).isSameAs(saved);
        verify(advisorTitleQuotaRepository, times(2)).saveAll(quotasCaptor.capture());
        List<List<AdvisorTitleQuota>> calls = quotasCaptor.getAllValues();
        assertThat(calls.get(0)).hasSize(1);
        AdvisorTitleQuota commonQuota = calls.get(0).get(0);
        assertThat(commonQuota.getMajor()).isNull();
        assertThat(commonQuota.getSemester()).isSameAs(sem);
        assertThat(commonQuota.getAcademicTitleRef()).isSameAs(ts);
        assertThat(commonQuota.getInternalQuota()).isEqualTo(7);
        assertThat(commonQuota.getExternalQuota()).isEqualTo(4);
        assertThat(calls.get(1)).hasSize(1);
        AdvisorTitleQuota majorQuota = calls.get(1).get(0);
        assertThat(majorQuota.getMajor()).isSameAs(ktpm);
        assertThat(majorQuota.getInternalQuota()).isEqualTo(7);
        assertThat(majorQuota.getExternalQuota()).isEqualTo(4);
    }

    @Test
    @UnitTestCase(id = "UTC048", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 already has a common quota for title Tiến sĩ (TS.): 5 students for internal lecturers and 3 for external lecturers. The system has no major. The user can manage all majors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The existing quota of title Tiến sĩ (TS.) is updated to 7 students for internal lecturers and 4 students for external lecturers (no duplicate row is created)")
    void UTC048_saveAdvisorTitleQuotas_existingQuota_updated() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));
        AcademicTitle ts = tsTitle();
        AdvisorTitleQuota existing = AdvisorTitleQuota.builder().id(1L).academicTitleRef(ts).academicTitle("TS.")
                .titleCode("DOCTOR").titleName("Tiến sĩ").internalQuota(5).externalQuota(3).build();
        given(academicTitleRepository.findAll()).willReturn(List.of(ts));
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(existing));
        given(advisorMapping.toListQuotaDTO(anyList())).willReturn(List.of(quotaDto(3L, "TS.", 7, 4)));

        advisorService.saveAdvisorTitleQuotas("10", null, List.of(quotaDto(3L, "TS.", 7, 4)));

        verify(advisorTitleQuotaRepository).saveAll(quotasCaptor.capture());
        assertThat(quotasCaptor.getValue()).containsExactly(existing);
        assertThat(existing.getInternalQuota()).isEqualTo(7);
        assertThat(existing.getExternalQuota()).isEqualTo(4);
    }

    // Chuẩn bị kịch bản đồng bộ hạn mức: GV An (TS., trong trường) đang có hạn mức oldMax, đã nhận usedStudents SV
    private SemesterAdvisor saveQuotaAndSyncScenario(int oldMax, long usedStudents, int newInternalQuota) {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, oldMax);
        given(academicTitleRepository.findAll()).willReturn(List.of(tsTitle()));
        given(advisorMapping.toListQuotaDTO(anyList())).willReturn(List.of(quotaDto(3L, "TS.", newInternalQuota, 4)));
        given(semesterAdvisorRepository.findAllBySemesterId(10L)).willReturn(List.of(sa));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(usedStudents);

        advisorService.saveAdvisorTitleQuotas("10", null, List.of(quotaDto(3L, "TS.", newInternalQuota, 4)));
        return sa;
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has supervisor Nguyễn Văn An (TS., internal) with a limit of 5 students and 2 students already received",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The limit of supervisor Nguyễn Văn An is synchronized to the new value of 7 students")
    void UTC049_saveAdvisorTitleQuotas_newQuotaHigher_syncAdvisorLimit() {
        SemesterAdvisor sa = saveQuotaAndSyncScenario(5, 2, 7);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).containsExactly(sa);
        assertThat(sa.getMaxStudents()).isEqualTo(7);
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has supervisor Nguyễn Văn An (TS., internal) with a limit of 9 students and exactly 7 students already received",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The new limit of 7 equals the number of students already received, so the limit of supervisor Nguyễn Văn An is lowered to 7 students")
    void UTC050_saveAdvisorTitleQuotas_newQuotaEqualsCurrentStudents_syncAdvisorLimit() {
        SemesterAdvisor sa = saveQuotaAndSyncScenario(9, 7, 7);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).containsExactly(sa);
        assertThat(sa.getMaxStudents()).isEqualTo(7);
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has supervisor Nguyễn Văn An (TS., internal) with a limit of 9 students and 8 students already received",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The new limit of 7 is lower than the 8 students already received, so the limit of supervisor Nguyễn Văn An stays at 9 students")
    void UTC051_saveAdvisorTitleQuotas_newQuotaBelowCurrentStudents_keepAdvisorLimit() {
        SemesterAdvisor sa = saveQuotaAndSyncScenario(9, 8, 7);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
        assertThat(sa.getMaxStudents()).isEqualTo(9);
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "saveAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC052_saveAdvisorTitleQuotas_majorOutOfScope_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(2L)));
        stubSemester(semester(SemesterStatus.ONGOING));
        given(majorRepository.findById(5L)).willReturn(Optional.of(major(5L, "Kỹ thuật phần mềm")));

        assertAppError(() -> advisorService.saveAdvisorTitleQuotas("10", "5", List.of(quotaDto(3L, "TS.", 7, 4))),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(advisorTitleQuotaRepository, never()).saveAll(anyList());
    }

    // ===== resolveQuota =====

    // resolveQuota(Teacher teacher, Semester semester, Integer requestedQuota)
    @Test
    @UnitTestCase(id = "UTC053", method = "resolveQuota", type = Type.NORMAL,
            input = "teacher = Nguyễn Văn An (TS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = 6",
            returns = "The limit is 6 students (the requested value is used as is)")
    void UTC053_resolveQuota_requestedQuota_useRequested() {
        Integer result = advisorService.resolveQuota(teacherAn("SUPERVISOR"), semester(SemesterStatus.ONGOING), 6);

        assertThat(result).isEqualTo(6);
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "resolveQuota", type = Type.BOUNDARY,
            input = "teacher = Nguyễn Văn An (TS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = 0",
            returns = "The limit is 0 students (zero is a valid requested value)")
    void UTC054_resolveQuota_requestedQuotaZero_returnZero() {
        Integer result = advisorService.resolveQuota(teacherAn("SUPERVISOR"), semester(SemesterStatus.ONGOING), 0);

        assertThat(result).isZero();
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "resolveQuota", type = Type.BOUNDARY,
            precondition = "No quota is configured in the system",
            input = "teacher = Lê Văn Cường (ThS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = -1",
            returns = "A negative requested value is ignored and the default limit of 5 students for an internal lecturer with the title ThS. is used")
    void UTC055_resolveQuota_requestedQuotaNegative_useDefaultByTitle() {
        Teacher cuong = teacher(103L, account(203L, "cuong@tlu.edu.vn", "Lê Văn", "Cường", true, "SUPERVISOR"),
                title(1L, "MASTER", "Thạc sĩ", "ThS."), TLU);

        Integer result = advisorService.resolveQuota(cuong, semester(SemesterStatus.ONGOING), -1);

        assertThat(result).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "resolveQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has a quota table: title TS. allows 9 students for internal lecturers and 5 for external lecturers",
            input = "teacher = Nguyễn Văn An (TS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "The limit is 9 students, taken from the configured quota for internal lecturers with the title TS.")
    void UTC056_resolveQuota_configuredInternalQuota_useConfigured() {
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").build();
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(quotaDto(3L, "TS.", 9, 5)));

        Integer result = advisorService.resolveQuota(teacherAn("SUPERVISOR"), semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(9);
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "resolveQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has a quota table: title TS. allows 9 students for internal lecturers and 5 for external lecturers",
            input = "teacher = Hoàng Văn Em (TS., Đại học Bách Khoa, external lecturer)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "The limit is 5 students, taken from the configured quota for external lecturers with the title TS.")
    void UTC057_resolveQuota_configuredExternalQuota_useConfigured() {
        Teacher em = teacher(104L, account(204L, "em.hv@gmail.com", "Hoàng Văn", "Em", true, "SUPERVISOR"),
                tsTitle(), "Đại học Bách Khoa");
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").build();
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(quotaDto(3L, "TS.", 9, 5)));

        Integer result = advisorService.resolveQuota(em, semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "resolveQuota", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has a quota table where title TS. allows 0 students for internal lecturers",
            input = "teacher = Nguyễn Văn An (TS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "A configured quota of 0 is treated as not configured and the default limit of 7 students for an internal lecturer with the title TS. is used")
    void UTC058_resolveQuota_configuredQuotaZero_useDefaultByTitle() {
        AdvisorTitleQuota entity = AdvisorTitleQuota.builder().academicTitle("TS.").build();
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(entity));
        given(advisorMapping.toListQuotaDTO(List.of(entity))).willReturn(List.of(quotaDto(3L, "TS.", 0, 0)));

        Integer result = advisorService.resolveQuota(teacherAn("SUPERVISOR"), semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(7);
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "resolveQuota", type = Type.NORMAL,
            precondition = "No quota is configured in the system",
            input = "teacher = Phạm Văn Giang (GS.TS., Trường Đại học Thủy lợi)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "The default limit is 10 students for an internal lecturer with the title GS.TS.")
    void UTC059_resolveQuota_defaultInternalProfessor_returnTen() {
        Teacher giang = teacher(105L, account(205L, "giang.pv@tlu.edu.vn", "Phạm Văn", "Giang", true, "SUPERVISOR"),
                title(5L, "PROFESSOR", "Giáo sư", "GS.TS."), TLU);

        Integer result = advisorService.resolveQuota(giang, semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(10);
    }

    @Test
    @UnitTestCase(id = "UTC060", method = "resolveQuota", type = Type.NORMAL,
            precondition = "No quota is configured in the system",
            input = "teacher = Vũ Thị Hoa (PGS.TS., Đại học Bách Khoa, external lecturer)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "The default limit is 5 students for an external lecturer with the title PGS.TS.")
    void UTC060_resolveQuota_defaultExternalAssociateProfessor_returnFive() {
        Teacher hoa = teacher(106L, account(206L, "hoa.vt@gmail.com", "Vũ Thị", "Hoa", true, "SUPERVISOR"),
                title(4L, "ASSOCIATE_PROFESSOR", "Phó Giáo sư", "PGS.TS."), "Đại học Bách Khoa");

        Integer result = advisorService.resolveQuota(hoa, semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "resolveQuota", type = Type.NORMAL,
            precondition = "No quota is configured in the system. The lecturer has no academic title recorded but the name on the account starts with the title PGS.TS.",
            input = "teacher = PGS.TS. Trần Quốc Bảo (Trường Đại học Thủy lợi, no academic title recorded)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "The title PGS.TS. is read from the name and the default limit is 8 students for an internal lecturer")
    void UTC061_resolveQuota_titleFromName_useDefaultByTitle() {
        Teacher bao = teacher(107L, account(207L, "bao.tq@tlu.edu.vn", "PGS.TS. Trần Quốc", "Bảo", true, "SUPERVISOR"),
                null, TLU);

        Integer result = advisorService.resolveQuota(bao, semester(SemesterStatus.ONGOING), null);

        assertThat(result).isEqualTo(8);
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "resolveQuota", type = Type.BOUNDARY,
            input = "teacher = null\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "No limit is returned (empty value)")
    void UTC062_resolveQuota_teacherNull_returnNull() {
        Integer result = advisorService.resolveQuota(null, semester(SemesterStatus.ONGOING), null);

        assertThat(result).isNull();
    }

    // ===== updateAdvisorQuota =====

    // updateAdvisorQuota(String semesterId, String teacherOrAdvisorId, Integer maxStudents)
    @Test
    @UnitTestCase(id = "UTC063", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"   \" (blank)\n" +
                    "maxStudents = 8",
            exception = "Yêu cầu không hợp lệ")
    void UTC063_updateAdvisorQuota_blankAdvisorId_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());

        assertAppError(() -> advisorService.updateAdvisorQuota("10", "   ", 8), ErrorCode.INVALID_REQUEST);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC064", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists but the selected lecturer is not in its supervisor list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"55\" (lecturer not assigned in this semester)\n" +
                    "maxStudents = 8",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC064_updateAdvisorQuota_advisorNotFound_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));

        assertAppError(() -> advisorService.updateAdvisorQuota("10", "55", 8), ErrorCode.ADVISOR_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has already finished and supervisor Nguyễn Văn An is in its list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = 8",
            exception = "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra")
    void UTC065_updateAdvisorQuota_semesterNotOngoing_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.COMPLETED);
        stubSemester(sem);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, teacherAn("SUPERVISOR"), 5)));

        assertAppError(() -> advisorService.updateAdvisorQuota("10", "101", 8), ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC066", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and already receives 3 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = 2",
            exception = "Không thể giảm hạn mức xuống 2 vì giảng viên TS. Nguyễn Văn An hiện đang hướng dẫn 3 sinh viên")
    void UTC066_updateAdvisorQuota_belowCurrentStudents_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(3L);
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");

        assertAppError(() -> advisorService.updateAdvisorQuota("10", "101", 2), ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                "Không thể giảm hạn mức xuống 2 vì giảng viên TS. Nguyễn Văn An hiện đang hướng dẫn 3 sinh viên");

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and already receives 2 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = 8",
            returns = "The limit of supervisor Nguyễn Văn An is updated to 8 students, recorded as assigned by the current administrator, and the updated supervisor information is returned. Pending registrations are not rejected")
    void UTC067_updateAdvisorQuota_increaseQuota_savedAndReturned() {
        Account adminAccount = admin();
        given(authenticationService.getAccountInfo()).willReturn(adminAccount);
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(2L);
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));
        SemesterAdvisorResponse response = SemesterAdvisorResponse.builder().teacherId(101L).maxStudents(8).build();
        given(advisorMapping.toResponse(sa)).willReturn(response);

        SemesterAdvisorResponse result = advisorService.updateAdvisorQuota("10", "101", 8);

        assertThat(result).isSameAs(response);
        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getMaxStudents()).isEqualTo(8);
        assertThat(advisorCaptor.getValue().getAssignedBy()).isSameAs(adminAccount);
        verify(advisorRegistrationService, never()).autoRejectPendingForLecturerWhenQuotaFull(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC068", method = "updateAdvisorQuota", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and already receives 3 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = 3",
            returns = "The limit is lowered to exactly 3 students (equal to the students already received). The remaining pending registrations of this supervisor are automatically rejected because the quota is now full")
    void UTC068_updateAdvisorQuota_equalCurrentStudents_savedAndRejectPending() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(3L);
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));
        given(advisorMapping.toResponse(sa)).willReturn(SemesterAdvisorResponse.builder().maxStudents(3).build());

        advisorService.updateAdvisorQuota("10", "101", 3);

        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getMaxStudents()).isEqualTo(3);
        verify(advisorRegistrationService).autoRejectPendingForLecturerWhenQuotaFull(10L, 101L);
    }

    @Test
    @UnitTestCase(id = "UTC069", method = "updateAdvisorQuota", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and already receives 3 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = null",
            returns = "The limit of supervisor Nguyễn Văn An is cleared (no limit set) without any check on the students already received, and no pending registration is rejected")
    void UTC069_updateAdvisorQuota_maxStudentsNull_clearLimit() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        SemesterAdvisor sa = advisor(501L, sem, teacherAn("SUPERVISOR"), 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));
        given(advisorMapping.toResponse(sa)).willReturn(SemesterAdvisorResponse.builder().build());

        advisorService.updateAdvisorQuota("10", "101", null);

        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getMaxStudents()).isNull();
        verify(advisorRegistrationService, never()).autoRejectPendingForLecturerWhenQuotaFull(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC070", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is the semester in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and no student yet",
            input = "semesterId = \"current\"\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An\n" +
                    "maxStudents = 6",
            returns = "The semester in progress is used and the limit of supervisor Nguyễn Văn An is updated to 6 students")
    void UTC070_updateAdvisorQuota_currentSemester_useOngoingSemester() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        given(semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)).willReturn(Optional.of(sem));
        SemesterAdvisor sa = advisor(501L, sem, teacherAn("SUPERVISOR"), 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));
        SemesterAdvisorResponse response = SemesterAdvisorResponse.builder().maxStudents(6).build();
        given(advisorMapping.toResponse(sa)).willReturn(response);

        SemesterAdvisorResponse result = advisorService.updateAdvisorQuota("current", "101", 6);

        assertThat(result).isSameAs(response);
        verify(semesterAdvisorRepository).save(advisorCaptor.capture());
        assertThat(advisorCaptor.getValue().getMaxStudents()).isEqualTo(6);
    }

    // ===== getActiveSemesterAdvisors =====

    // getActiveSemesterAdvisors(Long semesterId)
    @Test
    @UnitTestCase(id = "UTC071", method = "getActiveSemesterAdvisors", type = Type.BOUNDARY,
            input = "semesterId = null",
            returns = "The returned list is empty")
    void UTC071_getActiveSemesterAdvisors_semesterIdNull_returnEmpty() {
        List<SemesterAdvisor> result = advisorService.getActiveSemesterAdvisors(null);

        assertThat(result).isEmpty();
        verify(semesterAdvisorRepository, never()).findAllActiveWithTeacherDetailsBySemesterId(any());
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "getActiveSemesterAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 1 active supervisor Nguyễn Văn An",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list contains the active supervisor Nguyễn Văn An")
    void UTC072_getActiveSemesterAdvisors_validSemester_returnActiveAdvisors() {
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), teacherAn("SUPERVISOR"), 5);
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L)).willReturn(List.of(sa));

        List<SemesterAdvisor> result = advisorService.getActiveSemesterAdvisors(10L);

        assertThat(result).containsExactly(sa);
    }

    // ===== findSemesterAdvisorByTeacherPublicId =====

    // findSemesterAdvisorByTeacherPublicId(Long semesterId, UUID teacherPublicId)
    @Test
    @UnitTestCase(id = "UTC073", method = "findSemesterAdvisorByTeacherPublicId", type = Type.BOUNDARY,
            input = "semesterId = null\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "No supervisor assignment is returned (empty result)")
    void UTC073_findSemesterAdvisorByTeacherPublicId_semesterIdNull_returnEmpty() {
        Optional<SemesterAdvisor> result = advisorService.findSemesterAdvisorByTeacherPublicId(null, UUID.randomUUID());

        assertThat(result).isEmpty();
        verify(semesterAdvisorRepository, never()).findBySemesterIdAndTeacherPublicId(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC074", method = "findSemesterAdvisorByTeacherPublicId", type = Type.BOUNDARY,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = null",
            returns = "No supervisor assignment is returned (empty result)")
    void UTC074_findSemesterAdvisorByTeacherPublicId_teacherPublicIdNull_returnEmpty() {
        Optional<SemesterAdvisor> result = advisorService.findSemesterAdvisorByTeacherPublicId(10L, null);

        assertThat(result).isEmpty();
        verify(semesterAdvisorRepository, never()).findBySemesterIdAndTeacherPublicId(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "findSemesterAdvisorByTeacherPublicId", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is a supervisor of Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "The supervisor assignment of lecturer Nguyễn Văn An in this semester is returned")
    void UTC075_findSemesterAdvisorByTeacherPublicId_found_returnAdvisor() {
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(10L, an.getPublicId()))
                .willReturn(Optional.of(sa));

        Optional<SemesterAdvisor> result = advisorService.findSemesterAdvisorByTeacherPublicId(10L, an.getPublicId());

        assertThat(result).containsSame(sa);
    }

    // ===== ensureSemesterAdvisor =====

    // ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId)
    @Test
    @UnitTestCase(id = "UTC076", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            input = "semesterId = null\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            exception = "Yêu cầu không hợp lệ")
    void UTC076_ensureSemesterAdvisor_semesterIdNull_throwAppException() {
        assertAppError(() -> advisorService.ensureSemesterAdvisor(null, UUID.randomUUID()), ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC077_ensureSemesterAdvisor_teacherPublicIdNull_throwAppException() {
        assertAppError(() -> advisorService.ensureSemesterAdvisor(10L, null), ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC078", method = "ensureSemesterAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is already an active supervisor of Học kỳ 1 năm học 2025-2026 with a limit of 5 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "The existing supervisor assignment of lecturer Nguyễn Văn An is returned unchanged, no new assignment is created")
    void UTC078_ensureSemesterAdvisor_existingActive_returnExisting() {
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(10L, an.getPublicId()))
                .willReturn(Optional.of(sa));

        SemesterAdvisor result = advisorService.ensureSemesterAdvisor(10L, an.getPublicId());

        assertThat(result).isSameAs(sa);
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC079", method = "ensureSemesterAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is an inactive supervisor of Học kỳ 1 năm học 2025-2026 with a limit of 5 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "The existing supervisor assignment of lecturer Nguyễn Văn An becomes active again and is returned")
    void UTC079_ensureSemesterAdvisor_existingInactive_reactivated() {
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), an, 5);
        sa.setStatus(ActiveStatus.INACTIVE);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(10L, an.getPublicId()))
                .willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        SemesterAdvisor result = advisorService.ensureSemesterAdvisor(10L, an.getPublicId());

        assertThat(result).isSameAs(sa);
        assertThat(result.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        verify(semesterAdvisorRepository).save(sa);
    }

    @Test
    @UnitTestCase(id = "UTC080", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is not a supervisor yet and the semester does not exist",
            input = "semesterId = non-existent semester\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC080_ensureSemesterAdvisor_semesterNotFound_throwAppException() {
        assertAppError(() -> advisorService.ensureSemesterAdvisor(99L, UUID.randomUUID()), ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists but the lecturer does not exist in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of a non-existent lecturer",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC081_ensureSemesterAdvisor_teacherNotFound_throwAppException() {
        stubSemester(semester(SemesterStatus.ONGOING));

        assertAppError(() -> advisorService.ensureSemesterAdvisor(10L, UUID.randomUUID()), ErrorCode.TEACHER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC082", method = "ensureSemesterAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (TS., Trường Đại học Thủy lợi) is not yet a supervisor of Học kỳ 1 năm học 2025-2026 and no quota is configured in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "A new active supervisor assignment is created for lecturer Nguyễn Văn An with the default limit of 7 students, assigned by the current administrator")
    void UTC082_ensureSemesterAdvisor_notAssigned_createWithDefaultQuota() {
        Account adminAccount = admin();
        given(authenticationService.getAccountInfo()).willReturn(adminAccount);
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        SemesterAdvisor result = advisorService.ensureSemesterAdvisor(10L, an.getPublicId());

        assertThat(result.getTeacher()).isSameAs(an);
        assertThat(result.getSemester()).isSameAs(sem);
        assertThat(result.getMaxStudents()).isEqualTo(7);
        assertThat(result.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(result.getAssignedBy()).isSameAs(adminAccount);
    }

    // ===== removeAdvisor =====

    // removeAdvisor(String semesterId, String teacherOrAdvisorId)
    @Test
    @UnitTestCase(id = "UTC083", method = "removeAdvisor", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC083_removeAdvisor_advisorIdNull_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());

        assertAppError(() -> advisorService.removeAdvisor("10", null), ErrorCode.INVALID_REQUEST);

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC084", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists but the selected lecturer is not in its supervisor list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"55\" (lecturer not assigned in this semester)",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC084_removeAdvisor_advisorNotFound_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));

        assertAppError(() -> advisorService.removeAdvisor("10", "55"), ErrorCode.ADVISOR_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC085", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "The head of major has locked the advisor assignment list of their major in Học kỳ 1 năm học 2025-2026. Supervisor Nguyễn Văn An is in the list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC085_removeAdvisor_assignmentLocked_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        given(advisorAssignmentLockService.isLockedForCurrentScope(10L)).willReturn(true);
        stubSemester(sem);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, teacherAn("SUPERVISOR"), 5)));

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ASSIGNMENT_ALREADY_LOCKED);

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC086", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has already finished. Supervisor Nguyễn Văn An is in the list",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra")
    void UTC086_removeAdvisor_semesterNotOngoing_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.COMPLETED);
        stubSemester(sem);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, teacherAn("SUPERVISOR"), 5)));

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC087", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An is the main supervisor of a thesis topic of a student",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn")
    void UTC087_removeAdvisor_hasMainTopic_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topic(an, null)));
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ADVISOR_HAS_STUDENTS,
                "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn");

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC088", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An is the co-supervisor of a thesis topic whose main supervisor is another lecturer",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn")
    void UTC088_removeAdvisor_hasCoSupervisedTopic_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        Teacher binh = teacher(102L, account(202L, "binh.tt@tlu.edu.vn", "Trần Thị", "Bình", true, "SUPERVISOR"),
                tsTitle(), TLU);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topic(binh, an)));
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ADVISOR_HAS_STUDENTS,
                "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn");

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC089", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has accepted 2 students (registrations approved) but has no thesis topic assigned yet",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đang nhận hướng dẫn 2 sinh viên")
    void UTC089_removeAdvisor_hasAcceptedStudents_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(2L);

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ADVISOR_HAS_STUDENTS,
                "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì đang nhận hướng dẫn 2 sinh viên");

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC090", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has no accepted student but 1 registration is still waiting for the lecturer's approval",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            exception = "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì còn 1 đơn đăng ký của sinh viên đang chờ giảng viên duyệt. Giảng viên cần duyệt hoặc từ chối các đơn này trước.")
    void UTC090_removeAdvisor_hasPendingRegistrations_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L))
                .willReturn(Optional.of(advisor(501L, sem, an, 5)));
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");
        given(advisorRegistrationService.countPendingRegistrationsByLecturer(10L, 101L)).willReturn(1L);

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ADVISOR_HAS_STUDENTS,
                "Không thể loại bỏ giảng viên TS. Nguyễn Văn An khỏi học kỳ vì còn 1 đơn đăng ký của sinh viên "
                        + "đang chờ giảng viên duyệt. Giảng viên cần duyệt hoặc từ chối các đơn này trước.");

        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC091", method = "removeAdvisor", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress and its supervisor list is not locked. Supervisor Nguyễn Văn An has no student, no thesis topic and no pending registration",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = supervisor Nguyễn Văn An",
            returns = "Supervisor Nguyễn Văn An is removed from the supervisor list of the semester and the account returns to the lecturer role instead of the supervisor role")
    void UTC091_removeAdvisor_noStudents_removedAndRoleDemoted() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");
        given(roleRepository.findById("LECTURER")).willReturn(Optional.of(role("LECTURER")));

        advisorService.removeAdvisor("10", "101");

        verify(semesterAdvisorRepository).delete(sa);
        verify(accountRepository).save(an.getAccount());
        assertThat(roleNames(an.getAccount())).containsExactly("LECTURER");
    }

    // ===== exportSupervisors =====

    // exportSupervisors(String semesterId, String keyword, String department, String unitType, String status)
    private void stubSupervisorsForExport(Semester sem) {
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        Teacher binh = teacher(102L, account(202L, "binh.tt@gmail.com", "Trần Thị", "Bình", true, "SUPERVISOR"),
                tsTitle(), "Đại học Bách Khoa");
        Teacher cuong = teacher(103L, account(203L, "cuong@tlu.edu.vn", "Lê Văn", "Cường", true, "SUPERVISOR"),
                tsTitle(), TLU);
        SemesterAdvisor saAn = advisor(501L, sem, an, 5);
        SemesterAdvisor saBinh = advisor(502L, sem, binh, 5);
        SemesterAdvisor saCuong = advisor(503L, sem, cuong, 5);
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L))
                .willReturn(List.of(saAn, saBinh, saCuong));
        given(advisorMapping.toResponse(saAn)).willReturn(SemesterAdvisorResponse.builder().name("Nguyễn Văn An")
                .email("an.nv@tlu.edu.vn").majorName("Kỹ thuật phần mềm").organization(TLU)
                .unitType("INTERNAL").status("ACTIVE").maxStudents(5).build());
        given(advisorMapping.toResponse(saBinh)).willReturn(SemesterAdvisorResponse.builder().name("Trần Thị Bình")
                .email("binh.tt@gmail.com").organization("Đại học Bách Khoa")
                .unitType("EXTERNAL").status("ACTIVE").maxStudents(5).build());
        given(advisorMapping.toResponse(saCuong)).willReturn(SemesterAdvisorResponse.builder().name("Lê Văn Cường")
                .email("cuong@tlu.edu.vn").majorName("Kỹ thuật phần mềm").organization(TLU)
                .unitType("INTERNAL").status("INACTIVE").maxStudents(5).build());
    }

    private static List<String> exportedEmails(byte[] bytes) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Danh sách GVHD");
            List<String> emails = new java.util.ArrayList<>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                emails.add(sheet.getRow(i).getCell(4).getStringCellValue());
            }
            return emails;
        }
    }

    @Test
    @UnitTestCase(id = "UTC092", method = "exportSupervisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 3 supervisors: Nguyễn Văn An, Trần Thị Bình and Lê Văn Cường",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "department = \"all\"\n" +
                    "unitType = \"all\"\n" +
                    "status = \"all\"",
            returns = "An Excel file is returned with the sheet \"Danh sách GVHD\" listing all 3 supervisors")
    void UTC092_exportSupervisors_noFilter_exportAllAdvisors() throws IOException {
        stubSupervisorsForExport(semester(SemesterStatus.ONGOING));

        byte[] result = advisorService.exportSupervisors("10", null, "all", "all", "all");

        assertThat(exportedEmails(result)).containsExactly("an.nv@tlu.edu.vn", "binh.tt@gmail.com", "cuong@tlu.edu.vn");
    }

    @Test
    @UnitTestCase(id = "UTC093", method = "exportSupervisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has 3 supervisors: Nguyễn Văn An (Kỹ thuật phần mềm, internal, active), Trần Thị Bình (Đại học Bách Khoa, external, active) and Lê Văn Cường (Kỹ thuật phần mềm, internal, inactive)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "department = \"kỹ thuật phần mềm\"\n" +
                    "unitType = \"internal\"\n" +
                    "status = \"active\"",
            returns = "An Excel file is returned that lists only supervisor Nguyễn Văn An (the only one matching the department, the internal unit type and the active status, regardless of letter case)")
    void UTC093_exportSupervisors_filters_exportMatchingAdvisorsOnly() throws IOException {
        stubSupervisorsForExport(semester(SemesterStatus.ONGOING));

        byte[] result = advisorService.exportSupervisors("10", null, "kỹ thuật phần mềm", "internal", "active");

        assertThat(exportedEmails(result)).containsExactly("an.nv@tlu.edu.vn");
    }

    // ===== Các ràng buộc bổ sung: khóa theo ngành, hạn mức, định danh =====

    // assignAdvisors(String semesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC094", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The head of major has locked the advisor assignment list of their major",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 5}",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC094_assignAdvisors_majorLocked_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(advisorAssignmentLockService.isLockedForCurrentScope(10L)).willReturn(true);
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(5).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.ASSIGNMENT_ALREADY_LOCKED);

        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    // assignAdvisors(String semesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC095", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An is already a supervisor with a limit of 5 students and is supervising 3 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: 2}",
            exception = "Không thể giảm hạn mức xuống 2 vì giảng viên TS. Nguyễn Văn An hiện đang hướng dẫn 3 sinh viên")
    void UTC095_assignAdvisors_quotaBelowCurrentStudents_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor existing = advisor(501L, sem, an, 5);
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(10L, List.of(101L)))
                .willReturn(List.of(existing));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(3L);
        given(advisorMapping.mapTeacherFullNameWithTitle(an)).willReturn("TS. Nguyễn Văn An");
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(101L)).maxStudentsPerTeacher(2).build();

        assertAppError(() -> advisorService.assignAdvisors("10", request), ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                "Không thể giảm hạn mức xuống 2 vì giảng viên TS. Nguyễn Văn An hiện đang hướng dẫn 3 sinh viên");

        assertThat(existing.getMaxStudents()).isEqualTo(5);
        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    // assignAdvisors(String semesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC096", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An is already a supervisor with a custom limit of 9 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [lecturer Nguyễn Văn An], maxStudentsPerTeacher: null}",
            returns = "The existing assignment keeps the limit of 9 students (not reset to the default limit by title)")
    void UTC096_assignAdvisors_existingNoRequestedQuota_keepCurrentQuota() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor existing = advisor(501L, sem, an, 9);
        given(teacherRepository.findAllById(List.of(101L))).willReturn(List.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(10L, List.of(101L)))
                .willReturn(List.of(existing));
        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder().teacherIds(List.of(101L)).build();

        advisorService.assignAdvisors("10", request);

        verify(semesterAdvisorRepository).saveAll(advisorsCaptor.capture());
        assertThat(advisorsCaptor.getValue()).containsExactly(existing);
        assertThat(existing.getMaxStudents()).isEqualTo(9);
    }

    // removeAdvisor(String semesterId, String teacherOrAdvisorId)
    @Test
    @UnitTestCase(id = "UTC097", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer with id 101 is not in the supervisor list. The number 101 is only treated as a lecturer id, never as an assignment record id",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"101\" (lecturer id)",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC097_removeAdvisor_teacherNotInSemester_notFallbackToAdvisorId() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.empty());

        assertAppError(() -> advisorService.removeAdvisor("10", "101"), ErrorCode.ADVISOR_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).findById(any());
        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    // removeAdvisor(String semesterId, String teacherOrAdvisorId)
    @Test
    @UnitTestCase(id = "UTC098", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Semester with id 99 does not exist. The unknown semester id must not fall back to the current semester",
            input = "semesterId = \"99\"\n" +
                    "teacherOrAdvisorId = lecturer Nguyễn Văn An",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC098_removeAdvisor_unknownSemesterId_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(semesterRepository.findById(99L)).willReturn(Optional.empty());

        assertAppError(() -> advisorService.removeAdvisor("99", "101"), ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterRepository, never()).findSemesterByDate(any());
        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    // removeAdvisorById(String advisorId)
    @Test
    @UnitTestCase(id = "UTC099", method = "removeAdvisorById", type = Type.NORMAL,
            precondition = "Supervisor assignment record 501 of lecturer Nguyễn Văn An belongs to Học kỳ 1 năm học 2025-2026, which is in progress. The lecturer has no students",
            input = "advisorId = \"501\"",
            returns = "Assignment record 501 is removed. The number is only treated as an assignment record id")
    void UTC099_removeAdvisorById_numericId_removeByAdvisorId() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), teacherAn("SUPERVISOR"), 5);
        given(semesterAdvisorRepository.findById(501L)).willReturn(Optional.of(sa));
        given(roleRepository.findById("LECTURER")).willReturn(Optional.of(role("LECTURER")));

        advisorService.removeAdvisorById("501");

        verify(semesterAdvisorRepository).delete(sa);
        verify(semesterAdvisorRepository, never()).findBySemesterIdAndTeacherId(any(), any());
    }

    // ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId)
    @Test
    @UnitTestCase(id = "UTC100", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is not a supervisor of Học kỳ 1 năm học 2025-2026 and their account is locked",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC100_ensureSemesterAdvisor_accountLocked_throwAppException() {
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("LECTURER");
        an.getAccount().setStatus(false);
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));

        assertAppError(() -> advisorService.ensureSemesterAdvisor(10L, an.getPublicId()),
                ErrorCode.TEACHER_ACCOUNT_INACTIVE);

        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    // ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId)
    @Test
    @UnitTestCase(id = "UTC101", method = "ensureSemesterAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (role Giáo viên, active account) is not a supervisor of Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "A supervisor assignment is created and the account of lecturer Nguyễn Văn An gets the supervisor role instead of the role Giáo viên")
    void UTC101_ensureSemesterAdvisor_lecturerRole_promotedToSupervisor() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("LECTURER");
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.of(role("SUPERVISOR")));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        SemesterAdvisor result = advisorService.ensureSemesterAdvisor(10L, an.getPublicId());

        assertThat(result.getTeacher()).isSameAs(an);
        assertThat(roleNames(an.getAccount())).containsExactly("SUPERVISOR");
        verify(accountRepository).save(an.getAccount());
    }

    // saveAdvisorTitleQuotas(String semesterId, String majorIdParam, List<AdvisorTitleQuotaDTO> dtoList)
    @Test
    @UnitTestCase(id = "UTC102", method = "saveAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 has already finished",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{TS., internal 7, external 4}]",
            exception = "Học kỳ đã kết thúc, không thể thay đổi hạn mức hướng dẫn")
    void UTC102_saveAdvisorTitleQuotas_completedSemester_throwAppException() {
        stubSemester(semester(SemesterStatus.COMPLETED));

        assertAppError(() -> advisorService.saveAdvisorTitleQuotas("10", null,
                List.of(quotaDto(3L, "TS.", 7, 4))), ErrorCode.SEMESTER_COMPLETED_QUOTA_NOT_EDITABLE);

        verify(advisorTitleQuotaRepository, never()).saveAll(anyList());
    }

    // ===================== Bổ sung độ bao phủ =====================

    private static ThesisTopic topicWithStudent(Teacher lecturer) {
        return ThesisTopic.builder().lecturer(lecturer)
                .student(com.example.tlu_gpms_system.features.account.entity.Student.builder().studentCode("2251172489").build())
                .build();
    }

    // importAdvisorsExcel(String semesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC103", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. Lecturer Nguyễn Văn An (role Giảng viên hướng dẫn, no teacher code, title ThS.) has an active account and is not in the supervisor list. Teacher code GV001 is not used by anyone",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 1 data row: Mã GV GV001, Học vị TS., Họ và tên Nguyễn Văn An, Email an.nv@tlu.edu.vn, Hạn mức 5",
            returns = "1 row successful. Lecturer Nguyễn Văn An is added to the supervisor list; his teacher code is filled with GV001 and his title is updated from ThS. to TS.")
    void UTC103_importAdvisorsExcel_teacherWithoutCode_fillCodeAndTitle() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("SUPERVISOR");
        an.setTeacherCode(null);
        an.setAcademicTitle(title(1L, "MASTER", "Thạc sĩ", "ThS."));
        AcademicTitle ts = tsTitle();
        given(academicTitleRepository.findByText("TS.")).willReturn(Optional.of(ts));
        given(teacherRepository.findByEmail("an.nv@tlu.edu.vn")).willReturn(Optional.of(an));
        given(teacherRepository.existsByTeacherCode("GV001")).willReturn(false);
        MockMultipartFile file = excel(header(), new String[]{"GV001", "TS.", "Nguyễn Văn An", "an.nv@tlu.edu.vn", "5"});

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getSuccessCount()).isEqualTo(1);
        verify(teacherRepository).save(teacherCaptor.capture());
        assertThat(teacherCaptor.getValue().getTeacherCode()).isEqualTo("GV001");
        assertThat(teacherCaptor.getValue().getAcademicTitle()).isSameAs(ts);
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @UnitTestCase(id = "UTC104", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress. The titles are only found by their codes (ASSOCIATE_PROFESSOR, PROFESSOR, DOCTOR, MASTER) or by the abbreviation TS.; none of the 5 e-mails belongs to a lecturer in the system",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file with 5 data rows whose Học vị are \"pgs\", \"gs\", \"ts\", \"ths\" and \"TS\" (e-mails a1@tlu.edu.vn to a5@tlu.edu.vn)",
            returns = "Every title is recognized (Phó Giáo sư, Giáo sư, Tiến sĩ, Thạc sĩ, Tiến sĩ) but all 5 new lecturers fail the creation checks with \"Giáo viên chưa có trong hệ thống, không thể tạo mới: Số điện thoại không được để trống\"")
    void UTC104_importAdvisorsExcel_titleVariants_recognizedButTeacherMissing() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        given(academicTitleRepository.findByCode("ASSOCIATE_PROFESSOR"))
                .willReturn(Optional.of(title(4L, "ASSOCIATE_PROFESSOR", "Phó Giáo sư", "PGS.TS.")));
        given(academicTitleRepository.findByCode("PROFESSOR"))
                .willReturn(Optional.of(title(5L, "PROFESSOR", "Giáo sư", "GS.TS.")));
        given(academicTitleRepository.findByCode("DOCTOR")).willReturn(Optional.of(tsTitle()));
        given(academicTitleRepository.findByCode("MASTER")).willReturn(Optional.of(title(1L, "MASTER", "Thạc sĩ", "ThS.")));
        // Chỉ "TS." của dòng thứ 5 tìm được theo viết tắt; các lần tra khác không có kết quả
        java.util.concurrent.atomic.AtomicInteger tsLookups = new java.util.concurrent.atomic.AtomicInteger();
        given(academicTitleRepository.findByAbbreviation(anyString())).willAnswer(inv ->
                "TS.".equals(inv.getArgument(0)) && tsLookups.incrementAndGet() > 1
                        ? Optional.of(tsTitle()) : Optional.empty());
        MockMultipartFile file = excel(header(),
                new String[]{"GV01", "pgs", "Nguyễn A", "a1@tlu.edu.vn", "5"},
                new String[]{"GV02", "gs", "Nguyễn B", "a2@tlu.edu.vn", "5"},
                new String[]{"GV03", "ts", "Nguyễn C", "a3@tlu.edu.vn", "5"},
                new String[]{"GV04", "ths", "Nguyễn D", "a4@tlu.edu.vn", "5"},
                new String[]{"GV05", "TS", "Nguyễn E", "a5@tlu.edu.vn", "5"});
        given(teacherService.validateNewTeachers(anyList()))
                .willReturn(java.util.Collections.nCopies(5, "Số điện thoại không được để trống"));

        TeacherImportResponse result = advisorService.importAdvisorsExcel("10", file);

        assertThat(result.getTotalRows()).isEqualTo(5);
        assertThat(result.getFailedCount()).isEqualTo(5);
        assertThat(result.getErrors()).extracting("reason").containsOnly(
                "Giáo viên chưa có trong hệ thống, không thể tạo mới: Số điện thoại không được để trống");
        verify(teacherService, never()).createNewTeachers(anyList());
        verify(teacherRepository).findByEmail("a1@tlu.edu.vn");
        verify(teacherRepository).findByEmail("a5@tlu.edu.vn");
        verify(academicTitleRepository).findByCode("ASSOCIATE_PROFESSOR");
        verify(academicTitleRepository).findByCode("PROFESSOR");
        verify(academicTitleRepository).findByCode("MASTER");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    // getAssignedAdvisors(String semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC105", method = "getAssignedAdvisors", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has 2 active supervisor records: TS. Nguyễn Văn An (1 accepted registration, 1 topic as main supervisor) and a record whose lecturer data is missing",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null",
            returns = "Both records are listed: Nguyễn Văn An with 1 current student; the record without lecturer with 0 current students")
    void UTC105_getAssignedAdvisors_recordWithoutTeacher_zeroStudents() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor saAn = advisor(501L, sem, an, 5);
        SemesterAdvisor saEmpty = advisor(502L, sem, null, 5);
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L)).willReturn(List.of(saAn, saEmpty));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topicWithStudent(an)));
        SemesterAdvisorResponse respAn = SemesterAdvisorResponse.builder().teacherId(101L).build();
        SemesterAdvisorResponse respEmpty = SemesterAdvisorResponse.builder().build();
        given(advisorMapping.toResponse(saAn)).willReturn(respAn);
        given(advisorMapping.toResponse(saEmpty)).willReturn(respEmpty);
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willReturn(1L);

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", null);

        assertThat(result).containsExactly(respAn, respEmpty);
        assertThat(respAn.getCurrentStudents()).isEqualTo(1);
        assertThat(respEmpty.getCurrentStudents()).isZero();
        verify(advisorRegistrationService, never()).countUsedQuotaByLecturer(eq(10L), eq(null));
    }

    @Test
    @UnitTestCase(id = "UTC106", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has 2 active supervisor records: TS. Nguyễn Văn An of the major Kỹ thuật phần mềm and a record whose lecturer data is missing",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  Kỹ thuật  \"",
            returns = "Only Nguyễn Văn An is listed because his major name contains the keyword; the record without lecturer is left out")
    void UTC106_getAssignedAdvisors_keywordMatchesMajor_skipRecordWithoutTeacher() {
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        an.setMajor(major(5L, "Kỹ thuật phần mềm"));
        an.getAccount().setFirstName(null);
        SemesterAdvisor saAn = advisor(501L, sem, an, 5);
        SemesterAdvisor saEmpty = advisor(502L, sem, null, 5);
        given(semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(10L)).willReturn(List.of(saEmpty, saAn));
        SemesterAdvisorResponse respAn = SemesterAdvisorResponse.builder().teacherId(101L).build();
        given(advisorMapping.toResponse(saAn)).willReturn(respAn);

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("10", "  Kỹ thuật  ");

        assertThat(result).containsExactly(respAn);
        verify(advisorMapping, never()).toResponse(saEmpty);
    }

    @Test
    @UnitTestCase(id = "UTC107", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is identified by its public identifier and has no supervisor yet",
            input = "semesterId = public identifier of Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null",
            returns = "The semester is found by its public identifier and an empty list is returned")
    void UTC107_getAssignedAdvisors_semesterByPublicId_returnEmpty() {
        Semester sem = semester(SemesterStatus.ONGOING);
        UUID publicId = UUID.randomUUID();
        given(semesterRepository.findByPublicId(publicId)).willReturn(Optional.of(sem));

        List<SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors(publicId.toString(), null);

        assertThat(result).isEmpty();
        verify(semesterAdvisorRepository).findAllBySemesterId(10L);
    }

    @Test
    @UnitTestCase(id = "UTC108", method = "getAssignedAdvisors", type = Type.ABNORMAL,
            precondition = "No semester has the given public identifier",
            input = "semesterId = unknown public identifier\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC108_getAssignedAdvisors_unknownPublicId_throwAppException() {
        UUID publicId = UUID.randomUUID();
        given(semesterRepository.findByPublicId(publicId)).willReturn(Optional.empty());

        assertAppError(() -> advisorService.getAssignedAdvisors(publicId.toString(), null), ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterAdvisorRepository, never()).findAllBySemesterId(any());
    }

    // getAdvisorTitleQuotas(String semesterId, String majorIdParam)
    @Test
    @UnitTestCase(id = "UTC109", method = "getAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "The user can manage all majors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = \"abc\" (neither a number nor a public identifier)",
            exception = "Không tìm thấy ngành")
    void UTC109_getAdvisorTitleQuotas_invalidMajorId_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));

        assertAppError(() -> advisorService.getAdvisorTitleQuotas("10", "abc"), ErrorCode.MAJOR_NOT_FOUND);
        verify(majorRepository, never()).findById(any());
    }

    // getAdvisorTitleQuotas(String semesterId)
    @Test
    @UnitTestCase(id = "UTC110", method = "getAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "No quota is configured anywhere and the list of academic titles cannot be read",
            input = "semesterId = null",
            returns = "The 4 built-in titles are returned in order: MASTER, DOCTOR, ASSOCIATE_PROFESSOR, PROFESSOR, all without quota")
    void UTC110_getAdvisorTitleQuotas_titleListUnreadable_returnBuiltInTitles() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        given(academicTitleRepository.findAllByOrderBySortOrderAsc()).willThrow(new RuntimeException("db down"));

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas(null);

        assertThat(result).extracting(AdvisorTitleQuotaDTO::getTitleCode)
                .containsExactly("MASTER", "DOCTOR", "ASSOCIATE_PROFESSOR", "PROFESSOR");
        assertThat(result).allSatisfy(q -> assertThat(q.getInternalQuota()).isNull());
    }

    // saveAdvisorTitleQuotas(String semesterId, List<AdvisorTitleQuotaDTO> dtoList)
    @Test
    @UnitTestCase(id = "UTC111", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "No quota is configured anywhere; the academic titles table is empty",
            input = "semesterId = null\n" +
                    "quotas = null",
            returns = "Nothing is saved; the current quota table (the 4 built-in titles) is returned")
    void UTC111_saveAdvisorTitleQuotas_withoutMajorQuotasNull_returnCurrentConfig() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas(null, null);

        assertThat(result).hasSize(4);
        verify(advisorTitleQuotaRepository, never()).saveAll(anyList());
    }

    // saveAdvisorTitleQuotas(String semesterId, String majorIdParam, List<AdvisorTitleQuotaDTO> dtoList)
    @Test
    @UnitTestCase(id = "UTC112", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "The default (semester-independent) quota table is empty, the list of academic titles cannot be read, the system has no major and no semester is in progress",
            input = "semesterId = null\n" +
                    "majorId = null\n" +
                    "quotas = [{titleCode: \"DOCTOR\", academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "A new default quota row Tiến sĩ (DOCTOR, TS.) with 7 internal / 4 external students is saved without a title link; no supervisor limit is synchronized because no semester is in progress")
    void UTC112_saveAdvisorTitleQuotas_defaultConfigTitlesUnreadable_saveNewRow() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        given(academicTitleRepository.findAll()).willThrow(new RuntimeException("db down"));
        AdvisorTitleQuotaDTO dto = AdvisorTitleQuotaDTO.builder().titleCode("DOCTOR").academicTitle("TS.")
                .internalQuota(7).externalQuota(4).build();

        advisorService.saveAdvisorTitleQuotas(null, null, List.of(dto));

        verify(advisorTitleQuotaRepository).saveAll(quotasCaptor.capture());
        AdvisorTitleQuota saved = quotasCaptor.getValue().get(0);
        assertThat(saved.getSemester()).isNull();
        assertThat(saved.getMajor()).isNull();
        assertThat(saved.getAcademicTitleRef()).isNull();
        assertThat(saved.getTitleCode()).isEqualTo("DOCTOR");
        assertThat(saved.getTitleName()).isEqualTo("Tiến sĩ");
        assertThat(saved.getAcademicTitle()).isEqualTo("TS.");
        assertThat(saved.getInternalQuota()).isEqualTo(7);
        verify(semesterRepository).findFirstByStatus(SemesterStatus.ONGOING);
        verify(semesterAdvisorRepository, never()).findAllBySemesterId(any());
    }

    @Test
    @UnitTestCase(id = "UTC113", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress and has no supervisor. Its common quota table has row #7 (ThS.); the table of the major Kỹ thuật phần mềm has a TS. row. Title Tiến sĩ exists",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{id: 7, academicTitleId: Tiến sĩ, internalQuota: 7, externalQuota: 4}]",
            returns = "Common row #7 is found by its id and becomes Tiến sĩ (TS.) with 7 / 4 students; the TS. row of the major Kỹ thuật phần mềm is found by title and updated to 7 / 4 for that major")
    void UTC113_saveAdvisorTitleQuotas_matchByRowIdAndByCategory_updateRows() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        stubSemester(semester(SemesterStatus.ONGOING));
        AcademicTitle ts = tsTitle();
        Major ktpm = major(5L, "Kỹ thuật phần mềm");
        AdvisorTitleQuota common = AdvisorTitleQuota.builder().id(7L).academicTitle("ThS.").titleCode("MASTER")
                .titleName("Thạc sĩ").internalQuota(5).externalQuota(3).build();
        AdvisorTitleQuota ofMajor = AdvisorTitleQuota.builder().id(8L).academicTitle("TS.").titleCode("DOCTOR")
                .titleName("Tiến sĩ").internalQuota(6).externalQuota(3).build();
        given(academicTitleRepository.findAll()).willReturn(List.of(ts));
        given(majorRepository.findAll()).willReturn(List.of(ktpm));
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(common));
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorId(10L, 5L)).willReturn(List.of(ofMajor));
        AdvisorTitleQuotaDTO dto = AdvisorTitleQuotaDTO.builder().id(7L).academicTitleId(3L)
                .internalQuota(7).externalQuota(4).build();

        advisorService.saveAdvisorTitleQuotas("10", null, List.of(dto));

        assertThat(common.getAcademicTitle()).isEqualTo("TS.");
        assertThat(common.getTitleCode()).isEqualTo("DOCTOR");
        assertThat(common.getTitleName()).isEqualTo("Tiến sĩ");
        assertThat(common.getAcademicTitleRef()).isSameAs(ts);
        assertThat(common.getInternalQuota()).isEqualTo(7);
        assertThat(ofMajor.getMajor()).isSameAs(ktpm);
        assertThat(ofMajor.getInternalQuota()).isEqualTo(7);
        assertThat(ofMajor.getExternalQuota()).isEqualTo(4);
        verify(advisorTitleQuotaRepository, times(2)).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC114", method = "saveAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress and has 2 supervisor records: TS. Nguyễn Văn An (main supervisor of 1 topic) and a record whose lecturer data is missing. Counting the students of Nguyễn Văn An fails",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "quotas = [{academicTitleId: Tiến sĩ, academicTitle: \"TS.\", internalQuota: 7, externalQuota: 4}]",
            returns = "The quotas are saved; the record without lecturer is skipped and the limit of Nguyễn Văn An stays 5 because the synchronization error is only logged")
    void UTC114_saveAdvisorTitleQuotas_syncError_keepAdvisorLimit() {
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor saAn = advisor(501L, sem, an, 5);
        given(academicTitleRepository.findAll()).willReturn(List.of(tsTitle()));
        given(semesterAdvisorRepository.findAllBySemesterId(10L)).willReturn(List.of(advisor(502L, sem, null, 5), saAn));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topicWithStudent(an)));
        given(advisorRegistrationService.countUsedQuotaByLecturer(10L, 101L)).willThrow(new RuntimeException("db down"));

        advisorService.saveAdvisorTitleQuotas("10", null, List.of(quotaDto(3L, "TS.", 7, 4)));

        verify(advisorTitleQuotaRepository).saveAll(anyList());
        assertThat(saAn.getMaxStudents()).isEqualTo(5);
        verify(semesterAdvisorRepository, never()).saveAll(anyList());
    }

    // resolveQuota(Teacher teacher, Semester semester, Integer requestedQuota)
    @Test
    @UnitTestCase(id = "UTC115", method = "resolveQuota", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 configures TS. = 7 internal / 4 external students. Internal lecturer \"An\" has no title and no first name",
            input = "teacher = internal lecturer An without title\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "5 (default for an internal lecturer without a recognized title)")
    void UTC115_resolveQuota_noTitleNoFirstName_returnDefault() {
        Semester sem = semester(SemesterStatus.ONGOING);
        Teacher an = teacher(101L, account(201L, "an.nv@tlu.edu.vn", null, "An", true, "SUPERVISOR"), null, TLU);
        AdvisorTitleQuota tsRow = AdvisorTitleQuota.builder().id(1L).academicTitle("TS.").build();
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(tsRow));
        given(advisorMapping.toListQuotaDTO(List.of(tsRow))).willReturn(List.of(quotaDto(3L, "TS.", 7, 4)));

        Integer result = advisorService.resolveQuota(an, sem, null);

        assertThat(result).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC116", method = "resolveQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 configures the TS. category (no title link) = 6 internal / 3 external students. Internal lecturer Nguyễn Văn An has a TS. title record different from the configured one",
            input = "teacher = internal lecturer Nguyễn Văn An (TS.)\n" +
                    "semester = Học kỳ 1 năm học 2025-2026\n" +
                    "requestedQuota = null",
            returns = "6 (the configured internal quota found by the title category TS.)")
    void UTC116_resolveQuota_matchByTitleCategory_useConfigured() {
        Semester sem = semester(SemesterStatus.ONGOING);
        Teacher an = teacherAn("SUPERVISOR");
        an.setAcademicTitle(title(99L, "DOCTOR_OLD", "Tiến sĩ", "TS."));
        AdvisorTitleQuota tsRow = AdvisorTitleQuota.builder().id(1L).academicTitle("TS.").build();
        given(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(10L)).willReturn(List.of(tsRow));
        given(advisorMapping.toListQuotaDTO(List.of(tsRow))).willReturn(List.of(quotaDto(null, "TS.", 6, 3)));

        Integer result = advisorService.resolveQuota(an, sem, null);

        assertThat(result).isEqualTo(6);
    }

    // ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId)
    @Test
    @UnitTestCase(id = "UTC117", method = "ensureSemesterAdvisor", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An (role Giáo viên, active account) is not a supervisor of Học kỳ 1 năm học 2025-2026. The supervisor role does not exist in the system yet",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            returns = "The supervisor role \"Giảng viên hướng dẫn\" is created and given to Nguyễn Văn An; a supervisor assignment is created")
    void UTC117_ensureSemesterAdvisor_supervisorRoleMissing_createRole() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn("LECTURER");
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));
        given(roleRepository.findById("SUPERVISOR")).willReturn(Optional.empty());
        given(roleRepository.save(any(Role.class))).willAnswer(inv -> inv.getArgument(0));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.ensureSemesterAdvisor(10L, an.getPublicId());

        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(roleCaptor.capture());
        assertThat(roleCaptor.getValue().getName()).isEqualTo("SUPERVISOR");
        assertThat(roleCaptor.getValue().getDescription()).isEqualTo("Giảng viên hướng dẫn");
        assertThat(roleNames(an.getAccount())).containsExactly("SUPERVISOR");
    }

    @Test
    @UnitTestCase(id = "UTC118", method = "ensureSemesterAdvisor", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An has an active account without any role and is not a supervisor of Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherPublicId = public identifier of lecturer Nguyễn Văn An",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC118_ensureSemesterAdvisor_accountWithoutRole_throwAppException() {
        stubSemester(semester(SemesterStatus.ONGOING));
        Teacher an = teacherAn();
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));

        assertAppError(() -> advisorService.ensureSemesterAdvisor(10L, an.getPublicId()), ErrorCode.TEACHER_NOT_FOUND);
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    // updateAdvisorQuota(String semesterId, String teacherOrAdvisorId, Integer maxStudents)
    @Test
    @UnitTestCase(id = "UTC119", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An has a limit of 5 students and is main supervisor of 1 topic",
            input = "semesterId = null\n" +
                    "teacherOrAdvisorId = \"101\" (lecturer Nguyễn Văn An)\n" +
                    "maxStudents = 6",
            returns = "The semester in progress (taken from the supervisor record) is used and the limit becomes 6 students")
    void UTC119_updateAdvisorQuota_semesterNull_useAdvisorSemester() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        given(semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)).willReturn(Optional.of(sem));
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topicWithStudent(an)));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.updateAdvisorQuota(null, "101", 6);

        assertThat(sa.getMaxStudents()).isEqualTo(6);
        verify(semesterAdvisorRepository).save(sa);
    }

    @Test
    @UnitTestCase(id = "UTC120", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "No semester is in progress",
            input = "semesterId = null\n" +
                    "teacherOrAdvisorId = \"101\" (lecturer Nguyễn Văn An)\n" +
                    "maxStudents = 6",
            exception = "Không tìm thấy giảng viên hướng dẫn")
    void UTC120_updateAdvisorQuota_noSemesterInProgress_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());

        assertAppError(() -> advisorService.updateAdvisorQuota(null, "101", 6), ErrorCode.ADVISOR_NOT_FOUND);
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC121", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. Supervisor record of TS. Nguyễn Văn An (limit 5) is identified by its public identifier",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = public identifier of the supervisor record\n" +
                    "maxStudents = 6",
            returns = "The supervisor record is found by its public identifier and the limit becomes 6 students")
    void UTC121_updateAdvisorQuota_byAdvisorPublicId_updateLimit() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        SemesterAdvisor sa = advisor(501L, sem, teacherAn("SUPERVISOR"), 5);
        UUID publicId = UUID.randomUUID();
        given(semesterAdvisorRepository.findByPublicId(publicId)).willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.updateAdvisorQuota("10", publicId.toString(), 6);

        assertThat(sa.getMaxStudents()).isEqualTo(6);
        verify(teacherRepository, never()).findByPublicId(any());
    }

    @Test
    @UnitTestCase(id = "UTC122", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An (limit 5) is identified by the lecturer's public identifier",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = public identifier of lecturer Nguyễn Văn An\n" +
                    "maxStudents = 6",
            returns = "The supervisor record of Nguyễn Văn An in the semester is found and the limit becomes 6 students")
    void UTC122_updateAdvisorQuota_byTeacherPublicId_updateLimit() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(teacherRepository.findByPublicId(an.getPublicId())).willReturn(Optional.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.updateAdvisorQuota("10", an.getPublicId().toString(), 6);

        assertThat(sa.getMaxStudents()).isEqualTo(6);
    }

    @Test
    @UnitTestCase(id = "UTC123", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. Supervisor TS. Nguyễn Văn An (teacher code GV001) has a limit of 5 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"GV001\"\n" +
                    "maxStudents = 6",
            returns = "The lecturer is found by teacher code GV001 and the limit becomes 6 students")
    void UTC123_updateAdvisorQuota_byTeacherCode_updateLimit() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Semester sem = semester(SemesterStatus.ONGOING);
        stubSemester(sem);
        Teacher an = teacherAn("SUPERVISOR");
        SemesterAdvisor sa = advisor(501L, sem, an, 5);
        given(teacherRepository.findByTeacherCode("GV001")).willReturn(Optional.of(an));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 101L)).willReturn(Optional.of(sa));
        given(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.updateAdvisorQuota("10", "GV001", 6);

        assertThat(sa.getMaxStudents()).isEqualTo(6);
        verify(teacherRepository, never()).findByEmail(any());
    }

    @Test
    @UnitTestCase(id = "UTC124", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. No lecturer has the teacher code or e-mail \"khong.co@tlu.edu.vn\"",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = \"khong.co@tlu.edu.vn\"\n" +
                    "maxStudents = 6",
            exception = "Không tìm thấy giảng viên hướng dẫn")
    void UTC124_updateAdvisorQuota_unknownEmail_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));

        assertAppError(() -> advisorService.updateAdvisorQuota("10", "khong.co@tlu.edu.vn", 6), ErrorCode.ADVISOR_NOT_FOUND);
        verify(teacherRepository).findByEmail("khong.co@tlu.edu.vn");
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }

    // removeAdvisorById(String advisorId)
    @Test
    @UnitTestCase(id = "UTC125", method = "removeAdvisorById", type = Type.ABNORMAL,
            input = "advisorId = \"   \"",
            exception = "Yêu cầu không hợp lệ")
    void UTC125_removeAdvisorById_blankId_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());

        assertAppError(() -> advisorService.removeAdvisorById("   "), ErrorCode.INVALID_REQUEST);
        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC126", method = "removeAdvisorById", type = Type.ABNORMAL,
            precondition = "Supervisor record 501 of lecturer Nguyễn Văn An is not linked to any semester",
            input = "advisorId = \"501\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC126_removeAdvisorById_recordWithoutSemester_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(semesterAdvisorRepository.findById(501L)).willReturn(Optional.of(advisor(501L, null, teacherAn("SUPERVISOR"), 5)));

        assertAppError(() -> advisorService.removeAdvisorById("501"), ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterAdvisorRepository, never()).delete(any(SemesterAdvisor.class));
    }

    @Test
    @UnitTestCase(id = "UTC127", method = "removeAdvisorById", type = Type.BOUNDARY,
            precondition = "Supervisor record 501 of lecturer Nguyễn Văn An belongs to Học kỳ 1 năm học 2025-2026 (in progress); the lecturer has no student and his account has no role list. The role Giáo viên does not exist in the system yet",
            input = "advisorId = \"501\"",
            returns = "Record 501 is removed; the role Giáo viên is created and given to Nguyễn Văn An")
    void UTC127_removeAdvisorById_accountWithoutRoles_createLecturerRole() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        Teacher an = teacherAn();
        an.getAccount().setRoles(null);
        SemesterAdvisor sa = advisor(501L, semester(SemesterStatus.ONGOING), an, 5);
        given(semesterAdvisorRepository.findById(501L)).willReturn(Optional.of(sa));
        given(roleRepository.findById("LECTURER")).willReturn(Optional.empty());
        given(roleRepository.save(any(Role.class))).willAnswer(inv -> inv.getArgument(0));

        advisorService.removeAdvisorById("501");

        verify(semesterAdvisorRepository).delete(sa);
        assertThat(roleNames(an.getAccount())).containsExactly("LECTURER");
        verify(accountRepository).save(an.getAccount());
    }

    @Test
    @UnitTestCase(id = "UTC128", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress. The given public identifier belongs to no supervisor record, no lecturer, no teacher code and no e-mail",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherOrAdvisorId = unknown public identifier\n" +
                    "maxStudents = 6",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC128_updateAdvisorQuota_unknownPublicId_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(admin());
        stubSemester(semester(SemesterStatus.ONGOING));
        String unknown = UUID.randomUUID().toString();

        assertThatThrownBy(() -> advisorService.updateAdvisorQuota("10", unknown, 6))
                .isInstanceOf(AppException.class).extracting("errorCode").isEqualTo(ErrorCode.ADVISOR_NOT_FOUND);
        verify(teacherRepository).findByTeacherCode(unknown);
        verify(teacherRepository).findByEmail(unknown);
        verify(semesterAdvisorRepository, never()).save(any(SemesterAdvisor.class));
    }
}
