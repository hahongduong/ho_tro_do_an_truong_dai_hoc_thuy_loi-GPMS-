package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TeacherAdvisorRegistrationServiceImplTest {

    @Mock
    AuthenticationService authenticationService;
    @Mock
    TeacherService teacherService;
    @Mock
    AdvisorRegistrationRepository registrationRepository;
    @Mock
    AdvisorService advisorService;
    @Mock
    AdvisorRegistrationMapper mapper;
    @Mock
    NotificationService notificationService;
    @Mock
    DeadlineCheckService deadlineCheckService;
    @Mock
    SemesterService semesterService;
    @Mock
    ThesisTopicService thesisTopicService;

    @Mock AdvisorAssignmentLockService advisorAssignmentLockService;
    @InjectMocks
    TeacherAdvisorRegistrationServiceImpl service;

    private static final List<RegistrationStatus> OCCUPYING_STATUSES = List.of(
            RegistrationStatus.TEACHER_APPROVED,
            RegistrationStatus.HOD_APPROVED,
            RegistrationStatus.ASSIGNED_BY_HOD
    );

    private UUID semesterPublicId;
    private UUID teacherPublicId;
    private UUID registrationPublicId;
    private Account teacherAccount;
    private Teacher teacher;
    private Semester ongoingSemester;
    private Account studentAccount;
    private Student student;
    private AdvisorRegistration pendingRegistration;
    private SemesterDeadline openDeadline;
    private SemesterAdvisor activeAdvisorQuota;

    @BeforeEach
    void setUp() {
        semesterPublicId = UUID.randomUUID();
        teacherPublicId = UUID.randomUUID();
        registrationPublicId = UUID.randomUUID();

        teacherAccount = Account.builder()
                .id(10L)
                .email("gv01@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .status(true)
                .build();

        teacher = Teacher.builder()
                .id(100L)
                .publicId(teacherPublicId)
                .teacherCode("GV001")
                .account(teacherAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .publicId(semesterPublicId)
                .name("Học kỳ 1 năm học 2025-2026")
                .status(SemesterStatus.ONGOING)
                .isAdvisorAssignmentLocked(false)
                .build();

        studentAccount = Account.builder()
                .id(20L)
                .email("sv01@gmail.com")
                .firstName("Lê Trung")
                .lastName("Đức")
                .status(true)
                .build();

        student = Student.builder()
                .id(200L)
                .studentCode("2251172489")
                .account(studentAccount)
                .build();

        pendingRegistration = AdvisorRegistration.builder()
                .id(300L)
                .publicId(registrationPublicId)
                .student(student)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .topicName("Hệ thống quản lý đồ án tốt nghiệp")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusDays(1))
                .build();

        openDeadline = SemesterDeadline.builder()
                .id(400L)
                .semester(ongoingSemester)
                .template(DeadlineTemplate.builder().id(1L).name("Đăng ký GVHD").code("DK_GVHD").build())
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().plusDays(5))
                .build();

        activeAdvisorQuota = SemesterAdvisor.builder()
                .id(500L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(5)
                .status(ActiveStatus.ACTIVE)
                .build();
    }

    // ===== Helper dữ liệu test =====

    private void stubAuthenticatedTeacher() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
    }

    private AdvisorRegistration buildPendingRegistration(Long id, UUID publicId, String studentCode,
                                                         String firstName, String lastName, Account account) {
        Student st = Student.builder()
                .id(id + 1000)
                .studentCode(studentCode)
                .account(account)
                .build();
        return AdvisorRegistration.builder()
                .id(id)
                .publicId(publicId)
                .student(st)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .topicName("Đề tài của " + firstName + " " + lastName)
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(5))
                .build();
    }

    // ===== getAllRegistrations =====

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllRegistrations", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in with an active account; in Học kỳ 1 năm học 2025-2026 there is 1 pending registration from student Lê Trung Đức and summary counts are 1 pending, 2 approved, 1 rejected, 4 total",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING\n" +
                    "keyword = \"Lê Trung Đức\"",
            returns = "The returned list contains 1 registration of student \"Lê Trung Đức\" with summary counts: pending = 1, approved = 2, rejected = 1, total = 4")
    void UTC001_getAllRegistrations_filterByStatusAndKeyword_returnMatchingListAndCounts() {
        stubAuthenticatedTeacher();
        AdvisorRegistrationResponse mappedResponse = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .studentCode("2251172489")
                .studentName("Lê Trung Đức")
                .status("PENDING")
                .build();

        given(registrationRepository.findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING), eq("Lê Trung Đức")))
                .willReturn(List.of(pendingRegistration));
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING)))
                .willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED))))
                .willReturn(2L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED))))
                .willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicId(
                eq(teacher.getId()), eq(semesterPublicId)))
                .willReturn(4L);
        given(mapper.toResponse(pendingRegistration)).willReturn(mappedResponse);

        TeacherAdvisorRegistrationListResponse result = service.getAllRegistrations(
                semesterPublicId, RegistrationStatus.PENDING, "Lê Trung Đức");

        assertThat(result.getRegistrations()).hasSize(1);
        assertThat(result.getRegistrations().get(0).getStudentName()).isEqualTo("Lê Trung Đức");
        assertThat(result.getPendingCount()).isEqualTo(1L);
        assertThat(result.getApprovedCount()).isEqualTo(2L);
        assertThat(result.getRejectedCount()).isEqualTo(1L);
        assertThat(result.getTotalCount()).isEqualTo(4L);

        verify(registrationRepository).findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING), eq("Lê Trung Đức"));
        verify(registrationRepository).countByLecturer_IdAndSemester_PublicIdAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING));
        verify(registrationRepository).countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED)));
        verify(registrationRepository).countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED)));
        verify(registrationRepository).countByLecturer_IdAndSemester_PublicId(
                eq(teacher.getId()), eq(semesterPublicId));
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllRegistrations", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in with an active account; in Học kỳ 1 năm học 2025-2026 there are 2 registrations from students Lê Trung Đức and Trần Minh Anh",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            returns = "The returned list contains all 2 registrations without status or keyword filtering, with summary counts: pending = 1, approved = 1, rejected = 0, total = 2")
    void UTC002_getAllRegistrations_noFilters_returnAllRegistrationsAndCounts() {
        stubAuthenticatedTeacher();
        AdvisorRegistration secondReg = buildPendingRegistration(
                301L, UUID.randomUUID(), "2251172490", "Trần Minh", "Anh",
                Account.builder().id(21L).email("sv02@gmail.com").firstName("Trần Minh").lastName("Anh").status(true).build());
        secondReg.setStatus(RegistrationStatus.TEACHER_APPROVED);

        AdvisorRegistrationResponse resp1 = AdvisorRegistrationResponse.builder()
                .registrationPublicId(pendingRegistration.getPublicId()).studentName("Lê Trung Đức").status("PENDING").build();
        AdvisorRegistrationResponse resp2 = AdvisorRegistrationResponse.builder()
                .registrationPublicId(secondReg.getPublicId()).studentName("Trần Minh Anh").status("TEACHER_APPROVED").build();

        given(registrationRepository.findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), isNull(), isNull()))
                .willReturn(List.of(pendingRegistration, secondReg));
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING)))
                .willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED))))
                .willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED))))
                .willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicId(
                eq(teacher.getId()), eq(semesterPublicId)))
                .willReturn(2L);
        given(mapper.toResponse(pendingRegistration)).willReturn(resp1);
        given(mapper.toResponse(secondReg)).willReturn(resp2);

        TeacherAdvisorRegistrationListResponse result = service.getAllRegistrations(semesterPublicId, null, null);

        assertThat(result.getRegistrations())
                .hasSize(2)
                .extracting(AdvisorRegistrationResponse::getStudentName)
                .containsExactly("Lê Trung Đức", "Trần Minh Anh");
        assertThat(result.getPendingCount()).isEqualTo(1L);
        assertThat(result.getApprovedCount()).isEqualTo(1L);
        assertThat(result.getRejectedCount()).isEqualTo(0L);
        assertThat(result.getTotalCount()).isEqualTo(2L);

        verify(registrationRepository).findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), isNull(), isNull());
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllRegistrations", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An is signed in with an active account and has received no advisor registrations in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = \"\"",
            returns = "The returned list is empty and all summary counts (pending, approved, rejected, total) are 0")
    void UTC003_getAllRegistrations_emptyList_returnEmptyListAndZeroCounts() {
        stubAuthenticatedTeacher();
        given(registrationRepository.findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), isNull(), eq("")))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), eq(RegistrationStatus.PENDING)))
                .willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED))))
                .willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                eq(teacher.getId()), eq(semesterPublicId),
                eq(List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED))))
                .willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicId(
                eq(teacher.getId()), eq(semesterPublicId)))
                .willReturn(0L);

        TeacherAdvisorRegistrationListResponse result = service.getAllRegistrations(semesterPublicId, null, "");

        assertThat(result.getRegistrations()).isEmpty();
        assertThat(result.getPendingCount()).isZero();
        assertThat(result.getApprovedCount()).isZero();
        assertThat(result.getRejectedCount()).isZero();
        assertThat(result.getTotalCount()).isZero();

        verify(registrationRepository).findByTeacherAndSemesterAndStatus(
                eq(teacher.getId()), eq(semesterPublicId), isNull(), eq(""));
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "No authenticated user account is present in the current session",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Không tìm thấy thông tin tài khoản đăng nhập")
    void UTC004_getAllRegistrations_unauthenticatedAccount_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> service.getAllRegistrations(semesterPublicId, null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin tài khoản đăng nhập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "The signed-in lecturer account gv01@tlu.edu.vn is locked or inactive",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC005_getAllRegistrations_inactiveTeacherAccount_throwAppException() {
        teacherAccount.setStatus(false);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);

        assertThatThrownBy(() -> service.getAllRegistrations(semesterPublicId, null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "The signed-in account gv01@tlu.edu.vn is active but does not have an associated lecturer profile",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC006_getAllRegistrations_accountNotTeacher_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(eq("gv01@tlu.edu.vn"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAllRegistrations(semesterPublicId, null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // ===== getRegistrationDetail =====

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getRegistrationDetail", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in with an active account; a pending registration from student Lê Trung Đức for topic \"Hệ thống quản lý đồ án tốt nghiệp\" is assigned to this lecturer",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration details of student \"Lê Trung Đức\" with topic \"Hệ thống quản lý đồ án tốt nghiệp\" and status PENDING are returned")
    void UTC007_getRegistrationDetail_validOwner_returnDetail() {
        stubAuthenticatedTeacher();
        AdvisorRegistrationResponse expected = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .studentCode("2251172489")
                .studentName("Lê Trung Đức")
                .topicName("Hệ thống quản lý đồ án tốt nghiệp")
                .status("PENDING")
                .build();

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(mapper.toResponse(pendingRegistration)).willReturn(expected);

        AdvisorRegistrationResponse result = service.getRegistrationDetail(registrationPublicId);

        assertThat(result.getRegistrationPublicId()).isEqualTo(registrationPublicId);
        assertThat(result.getStudentName()).isEqualTo("Lê Trung Đức");
        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(result.getStatus()).isEqualTo("PENDING");
        verify(registrationRepository).findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId()));
    }

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getRegistrationDetail", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in with an active account; the requested registration does not exist or belongs to another lecturer",
            input = "publicId = non-existent or unauthorized registration identifier",
            exception = "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
    void UTC008_getRegistrationDetail_notFoundOrNotOwner_throwAppException() {
        stubAuthenticatedTeacher();
        UUID unknownId = UUID.randomUUID();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(unknownId), eq(teacher.getId())))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRegistrationDetail(unknownId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
        verify(registrationRepository).findByPublicIdAndLecturerId(eq(unknownId), eq(teacher.getId()));
    }

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getRegistrationDetail", type = Type.ABNORMAL,
            precondition = "The signed-in lecturer account gv01@tlu.edu.vn is locked or inactive",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC009_getRegistrationDetail_inactiveTeacherAccount_throwAppException() {
        teacherAccount.setStatus(false);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);

        assertThatThrownBy(() -> service.getRegistrationDetail(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
    }

    // ===== approveRegistration =====

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has active quota 5 students in ongoing Học kỳ 1 năm học 2025-2026 with 2 occupied slots and 0 co-supervised topics; registration period is open; student Lê Trung Đức has a PENDING registration",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration status is updated to TEACHER_APPROVED with a processing timestamp, no other pending registrations are auto-rejected, and the updated registration is returned",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"")
    void UTC010_approveRegistration_quotaRemaining_approveAndNotifyStudent() {
        stubAuthenticatedTeacher();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(2L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .studentName("Lê Trung Đức")
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(pendingRegistration.getProcessedAt()).isNotNull();

        verify(registrationRepository).save(pendingRegistration);
        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."),
                eq(studentAccount));
        verify(registrationRepository, never()).saveAll(anyList());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has active quota 5 students with 1 occupied slot in ongoing Học kỳ 1 năm học 2025-2026; no explicit deadline record is found but the semester registration window is reported open; student Lê Trung Đức has a PENDING registration",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration status is updated to TEACHER_APPROVED with a processing timestamp and returned",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"")
    void UTC011_approveRegistration_fallbackDeadlineOpen_approveSuccessfully() {
        stubAuthenticatedTeacher();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.empty());
        given(deadlineCheckService.isDangKyGvhdOpen(eq(ongoingSemester))).willReturn(true);
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(pendingRegistration.getProcessedAt()).isNotNull();
        verify(deadlineCheckService).isDangKyGvhdOpen(eq(ongoingSemester));
        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."),
                eq(studentAccount));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "approveRegistration", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has active quota 3 students with 1 approved registration and 1 co-supervised topic (2/3 occupied); 2 other PENDING registrations from students Trần Minh Anh and Phạm Quốc Bảo also exist; registration period is open",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "Student Lê Trung Đức's registration is updated to TEACHER_APPROVED (reaching 3/3 quota), and the 2 remaining PENDING registrations are automatically updated to REJECTED and saved",
            log = "Approved student: \"Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"; Auto-rejected students: \"Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.\"")
    void UTC012_approveRegistration_reachExactMaxQuotaWithCoSupervision_autoRejectRemainingPending() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setMaxStudents(3);

        ThesisTopic coTopic = ThesisTopic.builder().id(10L).coLecturer(teacher).build();
        ThesisTopic otherTopic = ThesisTopic.builder().id(11L).coLecturer(Teacher.builder().id(999L).build()).build();

        Account otherStudentAcc1 = Account.builder().id(21L).email("sv02@gmail.com").firstName("Trần Minh").lastName("Anh").status(true).build();
        Account otherStudentAcc2 = Account.builder().id(22L).email("sv03@gmail.com").firstName("Phạm Quốc").lastName("Bảo").status(true).build();
        AdvisorRegistration otherPending1 = buildPendingRegistration(301L, UUID.randomUUID(), "2251172490", "Trần Minh", "Anh", otherStudentAcc1);
        AdvisorRegistration otherPending2 = buildPendingRegistration(302L, UUID.randomUUID(), "2251172491", "Phạm Quốc", "Bảo", otherStudentAcc2);

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(List.of(coTopic, otherTopic));
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(List.of(pendingRegistration, otherPending1, otherPending2));

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AdvisorRegistration>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(registrationRepository).saveAll(savedCaptor.capture());
        List<AdvisorRegistration> autoRejected = savedCaptor.getValue();
        assertThat(autoRejected).containsExactly(otherPending1, otherPending2);
        assertThat(autoRejected).allSatisfy(reg -> {
            assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
            assertThat(reg.getProcessedAt()).isEqualTo(pendingRegistration.getProcessedAt());
        });

        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."),
                eq(studentAccount));
        String autoRejectMsg = "Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";
        verify(notificationService).pushNotification(eq(autoRejectMsg), eq(otherStudentAcc1));
        verify(notificationService).pushNotification(eq(autoRejectMsg), eq(otherStudentAcc2));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "approveRegistration", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has active quota 1 student with 0 occupied slots and no other PENDING registrations exist; student Lê Trung Đức has a PENDING registration during open period",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration is updated to TEACHER_APPROVED (reaching 1/1 quota) and no bulk auto-rejection is executed",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"")
    void UTC013_approveRegistration_reachMaxQuotaNoOtherPending_skipAutoReject() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setMaxStudents(1);

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(0L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(null);
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(List.of(pendingRegistration));

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        verify(registrationRepository, never()).saveAll(anyList());
        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."),
                eq(studentAccount));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "approveRegistration", type = Type.BOUNDARY,
            precondition = "Signed-in lecturer has blank first name and last name with active quota 5 (0 occupied); student Lê Trung Đức has a PENDING registration during open period",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration is updated to TEACHER_APPROVED and the student receives a generic approval notification without lecturer name",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã được giảng viên chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"")
    void UTC014_approveRegistration_blankTeacherName_useGenericNotificationMessage() {
        teacherAccount.setFirstName("   ");
        teacherAccount.setLastName("");
        stubAuthenticatedTeacher();

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(0L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        verify(registrationRepository).save(pendingRegistration);
        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã được giảng viên chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."),
                eq(studentAccount));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An reaches max quota 1/1 upon approving student Lê Trung Đức; 2 other PENDING registrations exist; notification delivery fails for the first auto-rejected student",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "Approval succeeds, both remaining PENDING registrations are saved as REJECTED, and the notification is still delivered to the second auto-rejected student",
            log = "Approved student: \"Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.\"; Second auto-rejected student: \"Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.\"")
    void UTC015_approveRegistration_autoRejectNotificationFailure_continueNotifyingRemainingStudents() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setMaxStudents(1);

        Account otherStudentAcc1 = Account.builder().id(21L).email("sv02@gmail.com").firstName("Trần Minh").lastName("Anh").status(true).build();
        Account otherStudentAcc2 = Account.builder().id(22L).email("sv03@gmail.com").firstName("Phạm Quốc").lastName("Bảo").status(true).build();
        AdvisorRegistration otherPending1 = buildPendingRegistration(301L, UUID.randomUUID(), "2251172490", "Trần Minh", "Anh", otherStudentAcc1);
        AdvisorRegistration otherPending2 = buildPendingRegistration(302L, UUID.randomUUID(), "2251172491", "Phạm Quốc", "Bảo", otherStudentAcc2);

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(0L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(List.of(otherPending1, otherPending2));

        String approvedMsg = "Đơn đăng ký giảng viên hướng dẫn của bạn đã được Nguyễn Văn An chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.";
        String autoRejectMsg = "Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";
        willDoNothing().given(notificationService).pushNotification(eq(approvedMsg), eq(studentAccount));
        willThrow(new RuntimeException("SSE connection lost"))
                .given(notificationService).pushNotification(eq(autoRejectMsg), eq(otherStudentAcc1));
        willDoNothing().given(notificationService).pushNotification(eq(autoRejectMsg), eq(otherStudentAcc2));

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .status("TEACHER_APPROVED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.approveRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(otherPending1.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(otherPending2.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        verify(registrationRepository).saveAll(eq(List.of(otherPending1, otherPending2)));
        verify(notificationService).pushNotification(eq(approvedMsg), eq(studentAccount));
        verify(notificationService).pushNotification(eq(autoRejectMsg), eq(otherStudentAcc2));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in; the registration does not exist or belongs to another lecturer",
            input = "publicId = non-existent or unauthorized registration identifier",
            exception = "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
    void UTC016_approveRegistration_registrationNotFound_throwAppException() {
        stubAuthenticatedTeacher();
        UUID unknownId = UUID.randomUUID();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(unknownId), eq(teacher.getId())))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveRegistration(unknownId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Registration of student Lê Trung Đức has already been processed with status TEACHER_APPROVED",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Đơn đăng ký này đã được xử lý trước đó")
    void UTC017_approveRegistration_alreadyProcessed_throwAppException() {
        stubAuthenticatedTeacher();
        pendingRegistration.setStatus(RegistrationStatus.TEACHER_APPROVED);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Đơn đăng ký này đã được xử lý trước đó")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "The semester Học kỳ 1 năm học 2025-2026 of student Lê Trung Đức's pending registration has status COMPLETED",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Học kỳ không còn trong thời gian xử lý đơn đăng ký GVHD")
    void UTC018_approveRegistration_semesterNotOngoing_throwAppException() {
        stubAuthenticatedTeacher();
        ongoingSemester.setStatus(SemesterStatus.COMPLETED);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ không còn trong thời gian xử lý đơn đăng ký GVHD")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC019", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Advisor assignment list for ongoing Học kỳ 1 năm học 2025-2026 has been locked by Head of Major",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC019_approveRegistration_assignmentLocked_throwAppException() {
        stubAuthenticatedTeacher();
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC020", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "The advisor registration deadline in Học kỳ 1 năm học 2025-2026 has already expired",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Đã hết thời hạn xử lý đơn đăng ký GVHD")
    void UTC020_approveRegistration_deadlineExpired_throwAppException() {
        stubAuthenticatedTeacher();
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(401L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusMinutes(5))
                .build();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Đã hết thời hạn xử lý đơn đăng ký GVHD")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC021", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Pending registration of student Lê Trung Đức has no associated user account for notification delivery",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Không tìm thấy tài khoản sinh viên để gửi thông báo")
    void UTC021_approveRegistration_studentAccountMissing_throwAppException() {
        stubAuthenticatedTeacher();
        student.setAccount(null);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy tài khoản sinh viên để gửi thông báo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An has not been assigned an advisor quota in Học kỳ 1 năm học 2025-2026",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Giảng viên chưa được phân bổ quota trong học kỳ này")
    void UTC022_approveRegistration_teacherNotAssignedInSemester_throwAppException() {
        stubAuthenticatedTeacher();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên chưa được phân bổ quota trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Advisor quota of lecturer Nguyễn Văn An in Học kỳ 1 năm học 2025-2026 is currently INACTIVE",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Quota hướng dẫn của giảng viên hiện không hoạt động")
    void UTC023_approveRegistration_quotaInactive_throwAppException() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setStatus(ActiveStatus.INACTIVE);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Quota hướng dẫn của giảng viên hiện không hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Advisor quota of lecturer Nguyễn Văn An in Học kỳ 1 năm học 2025-2026 has maximum student quota configured as 0",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ")
    void UTC024_approveRegistration_invalidMaxStudents_throwAppException() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setMaxStudents(0);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An has max quota 2 students and already occupies 2 slots (1 main supervision + 1 co-supervision)",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn")
    void UTC025_approveRegistration_quotaExceeded_throwAppException() {
        stubAuthenticatedTeacher();
        activeAdvisorQuota.setMaxStudents(2);
        ThesisTopic coTopic = ThesisTopic.builder().id(10L).coLecturer(teacher).build();

        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacherPublicId)))
                .willReturn(Optional.of(activeAdvisorQuota));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), eq(OCCUPYING_STATUSES), eq(pendingRegistration.getId())))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(eq(ongoingSemester.getId())))
                .willReturn(List.of(coTopic));

        assertThatThrownBy(() -> service.approveRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
        verify(registrationRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // ===== rejectRegistration =====

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC026", method = "rejectRegistration", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in; student Lê Trung Đức has a PENDING registration during open registration period in Học kỳ 1 năm học 2025-2026",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "The registration status is updated to REJECTED with a processing timestamp and returned",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối. Vui lòng kiểm tra thông tin đơn đăng ký.\"")
    void UTC026_rejectRegistration_validPending_rejectAndNotifyStudent() {
        stubAuthenticatedTeacher();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.save(pendingRegistration)).willReturn(pendingRegistration);

        AdvisorRegistrationResponse mapped = AdvisorRegistrationResponse.builder()
                .registrationPublicId(registrationPublicId)
                .studentName("Lê Trung Đức")
                .status("REJECTED")
                .build();
        given(mapper.toResponse(pendingRegistration)).willReturn(mapped);

        AdvisorRegistrationResponse result = service.rejectRegistration(registrationPublicId);

        assertThat(result.getStatus()).isEqualTo("REJECTED");
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(pendingRegistration.getProcessedAt()).isNotNull();

        verify(registrationRepository).save(pendingRegistration);
        verify(notificationService).pushNotification(
                eq("Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối. Vui lòng kiểm tra thông tin đơn đăng ký."),
                eq(studentAccount));
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC027", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is signed in; the requested registration does not exist or belongs to another lecturer",
            input = "publicId = non-existent or unauthorized registration identifier",
            exception = "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
    void UTC027_rejectRegistration_notFound_throwAppException() {
        stubAuthenticatedTeacher();
        UUID unknownId = UUID.randomUUID();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(unknownId), eq(teacher.getId())))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> service.rejectRegistration(unknownId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC028", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Registration of student Lê Trung Đức has already been rejected (status REJECTED)",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Đơn đăng ký này đã được xử lý trước đó")
    void UTC028_rejectRegistration_alreadyProcessed_throwAppException() {
        stubAuthenticatedTeacher();
        pendingRegistration.setStatus(RegistrationStatus.REJECTED);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> service.rejectRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Đơn đăng ký này đã được xử lý trước đó")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
        verify(registrationRepository, never()).save(any());
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC029", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Advisor assignment list for Học kỳ 1 năm học 2025-2026 has already been locked",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC029_rejectRegistration_assignmentLocked_throwAppException() {
        stubAuthenticatedTeacher();
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> service.rejectRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        verify(registrationRepository, never()).save(any());
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC030", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Advisor registration deadline in Học kỳ 1 năm học 2025-2026 has not started yet",
            input = "publicId = registration of student Lê Trung Đức",
            exception = "Đã hết thời hạn xử lý đơn đăng ký GVHD")
    void UTC030_rejectRegistration_deadlineNotStarted_throwAppException() {
        stubAuthenticatedTeacher();
        SemesterDeadline futureDeadline = SemesterDeadline.builder()
                .id(402L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(10))
                .build();
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(futureDeadline));

        assertThatThrownBy(() -> service.rejectRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Đã hết thời hạn xử lý đơn đăng ký GVHD")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC031", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Pending registration has no student information attached for notification delivery",
            input = "publicId = registration without student profile",
            exception = "Không tìm thấy tài khoản sinh viên để gửi thông báo")
    void UTC031_rejectRegistration_studentNull_throwAppException() {
        stubAuthenticatedTeacher();
        pendingRegistration.setStudent(null);
        given(registrationRepository.findByPublicIdAndLecturerId(eq(registrationPublicId), eq(teacher.getId())))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> service.rejectRegistration(registrationPublicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy tài khoản sinh viên để gửi thông báo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // ===== getRegistrationDeadline =====

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has milestone \"Đăng ký GVHD\" configured with start date in the past and end date in the future",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Deadline information for Học kỳ 1 năm học 2025-2026 is returned with name \"Đăng ký GVHD\", active state enabled, configured start and end dates, and status \"OPEN\"")
    void UTC032_getRegistrationDeadline_openWindow_returnOpenStatus() {
        given(semesterService.getSemesterEntity(eq(semesterPublicId))).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));

        AdvisorRegistrationDeadlineResponse result = service.getRegistrationDeadline(semesterPublicId);

        assertThat(result.getSemesterPublicId()).isEqualTo(semesterPublicId);
        assertThat(result.getName()).isEqualTo("Đăng ký GVHD");
        assertThat(result.getStartDate()).isEqualTo(openDeadline.getStartDate());
        assertThat(result.getEndDate()).isEqualTo(openDeadline.getEndDate());
        assertThat(result.getIsActive()).isTrue();
        assertThat(result.getStatus()).isEqualTo("OPEN");
        verify(semesterService).getSemesterEntity(eq(semesterPublicId));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has milestone \"Đăng ký GVHD\" scheduled to start in the future",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Deadline information is returned with name \"Đăng ký GVHD\", active state enabled, and status \"NOT_STARTED\"")
    void UTC033_getRegistrationDeadline_beforeStart_returnNotStartedStatus() {
        SemesterDeadline futureDeadline = SemesterDeadline.builder()
                .id(403L)
                .semester(ongoingSemester)
                .template(DeadlineTemplate.builder().id(1L).name("Đăng ký GVHD").build())
                .startDate(LocalDateTime.now().plusDays(2))
                .endDate(LocalDateTime.now().plusDays(9))
                .build();
        given(semesterService.getSemesterEntity(eq(semesterPublicId))).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(futureDeadline));

        AdvisorRegistrationDeadlineResponse result = service.getRegistrationDeadline(semesterPublicId);

        assertThat(result.getSemesterPublicId()).isEqualTo(semesterPublicId);
        assertThat(result.getName()).isEqualTo("Đăng ký GVHD");
        assertThat(result.getIsActive()).isTrue();
        assertThat(result.getStatus()).isEqualTo("NOT_STARTED");
        verify(semesterService).getSemesterEntity(eq(semesterPublicId));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC034", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has milestone \"Đăng ký GVHD\" whose end date has already passed",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Deadline information is returned with name \"Đăng ký GVHD\", active state enabled, and status \"CLOSED\"")
    void UTC034_getRegistrationDeadline_afterEnd_returnClosedStatus() {
        SemesterDeadline closedDeadline = SemesterDeadline.builder()
                .id(404L)
                .semester(ongoingSemester)
                .template(DeadlineTemplate.builder().id(1L).name("Đăng ký GVHD").build())
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusDays(1))
                .build();
        given(semesterService.getSemesterEntity(eq(semesterPublicId))).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(closedDeadline));

        AdvisorRegistrationDeadlineResponse result = service.getRegistrationDeadline(semesterPublicId);

        assertThat(result.getSemesterPublicId()).isEqualTo(semesterPublicId);
        assertThat(result.getName()).isEqualTo("Đăng ký GVHD");
        assertThat(result.getIsActive()).isTrue();
        assertThat(result.getStatus()).isEqualTo("CLOSED");
        verify(semesterService).getSemesterEntity(eq(semesterPublicId));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC035", method = "getRegistrationDeadline", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 exists but has no advisor registration deadline configured",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Deadline information is returned with status \"NOT_CONFIGURED\" and no name, dates, or active state")
    void UTC035_getRegistrationDeadline_notConfigured_returnNotConfiguredStatus() {
        given(semesterService.getSemesterEntity(eq(semesterPublicId))).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.empty());

        AdvisorRegistrationDeadlineResponse result = service.getRegistrationDeadline(semesterPublicId);

        assertThat(result.getSemesterPublicId()).isEqualTo(semesterPublicId);
        assertThat(result.getName()).isNull();
        assertThat(result.getStartDate()).isNull();
        assertThat(result.getEndDate()).isNull();
        assertThat(result.getIsActive()).isNull();
        assertThat(result.getStatus()).isEqualTo("NOT_CONFIGURED");
        verify(semesterService).getSemesterEntity(eq(semesterPublicId));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC036", method = "getRegistrationDeadline", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has an advisor registration deadline record without start/end dates and without template metadata",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Deadline information is returned with status \"INACTIVE\", active state disabled, and no name or dates")
    void UTC036_getRegistrationDeadline_missingDates_returnInactiveStatus() {
        SemesterDeadline inactiveDeadline = SemesterDeadline.builder()
                .id(405L)
                .semester(ongoingSemester)
                .template(null)
                .startDate(null)
                .endDate(null)
                .build();
        given(semesterService.getSemesterEntity(eq(semesterPublicId))).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(inactiveDeadline));

        AdvisorRegistrationDeadlineResponse result = service.getRegistrationDeadline(semesterPublicId);

        assertThat(result.getSemesterPublicId()).isEqualTo(semesterPublicId);
        assertThat(result.getName()).isNull();
        assertThat(result.getStartDate()).isNull();
        assertThat(result.getEndDate()).isNull();
        assertThat(result.getIsActive()).isFalse();
        assertThat(result.getStatus()).isEqualTo("INACTIVE");
        verify(semesterService).getSemesterEntity(eq(semesterPublicId));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC037", method = "getRegistrationDeadline", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC037_getRegistrationDeadline_semesterNotFound_throwAppException() {
        UUID unknownSemesterId = UUID.randomUUID();
        given(semesterService.getSemesterEntity(eq(unknownSemesterId)))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> service.getRegistrationDeadline(unknownSemesterId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy học kỳ yêu cầu")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterService).getSemesterEntity(eq(unknownSemesterId));
    }

    // ===== processExpiredAdvisorRegistrationDeadlines =====

    // processExpiredAdvisorRegistrationDeadlines()
    @Test
    @UnitTestCase(id = "UTC038", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.NORMAL,
            precondition = "Ongoing Học kỳ 1 năm học 2025-2026 has an expired advisor registration deadline and 2 remaining PENDING registrations from students Lê Trung Đức and Trần Minh Anh",
            input = "N/A",
            returns = "Both PENDING registrations are automatically updated to REJECTED with a processing timestamp and saved",
            log = "\"Thời hạn đăng ký giảng viên hướng dẫn đã kết thúc. Đơn đăng ký của bạn đã được hệ thống tự động chuyển sang trạng thái bị từ chối.\"")
    void UTC038_processExpiredAdvisorRegistrationDeadlines_expiredWithPending_autoRejectAndNotifyAll() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(406L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusHours(1))
                .build();
        Account secondStudentAccount = Account.builder()
                .id(21L).email("sv02@gmail.com").firstName("Trần Minh").lastName("Anh").status(true).build();
        AdvisorRegistration secondPending = buildPendingRegistration(
                301L, UUID.randomUUID(), "2251172490", "Trần Minh", "Anh", secondStudentAccount);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(expiredDeadline));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                eq(ongoingSemester.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(List.of(pendingRegistration, secondPending));

        service.processExpiredAdvisorRegistrationDeadlines();

        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(pendingRegistration.getProcessedAt()).isNotNull();
        assertThat(secondPending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(secondPending.getProcessedAt()).isNotNull();

        verify(registrationRepository).saveAll(eq(List.of(pendingRegistration, secondPending)));
        String expectedMsg = "Thời hạn đăng ký giảng viên hướng dẫn đã kết thúc. Đơn đăng ký của bạn đã được hệ thống tự động chuyển sang trạng thái bị từ chối.";
        verify(notificationService).pushNotification(eq(expectedMsg), eq(studentAccount));
        verify(notificationService).pushNotification(eq(expectedMsg), eq(secondStudentAccount));
    }

    // processExpiredAdvisorRegistrationDeadlines()
    @Test
    @UnitTestCase(id = "UTC039", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.NORMAL,
            precondition = "Ongoing Học kỳ 1 năm học 2025-2026 has an advisor registration deadline that is still open",
            input = "N/A",
            returns = "No registrations are modified and no notifications are sent")
    void UTC039_processExpiredAdvisorRegistrationDeadlines_deadlineNotExpired_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(openDeadline));

        service.processExpiredAdvisorRegistrationDeadlines();

        verify(registrationRepository, never()).findAllWithDetailsBySemesterIdAndStatus(any(), any());
        verify(registrationRepository, never()).saveAll(anyList());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredAdvisorRegistrationDeadlines()
    @Test
    @UnitTestCase(id = "UTC040", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.BOUNDARY,
            precondition = "There are no ongoing semesters in the system",
            input = "N/A",
            returns = "The job completes immediately without checking deadlines or modifying any registrations")
    void UTC040_processExpiredAdvisorRegistrationDeadlines_noOngoingSemesters_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(Collections.emptyList());

        service.processExpiredAdvisorRegistrationDeadlines();

        verify(deadlineCheckService, never()).getDangKyGvhdDeadline(any());
        verify(registrationRepository, never()).saveAll(anyList());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredAdvisorRegistrationDeadlines()
    @Test
    @UnitTestCase(id = "UTC041", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.BOUNDARY,
            precondition = "Ongoing Học kỳ 1 năm học 2025-2026 has an expired advisor registration deadline, but no PENDING registrations remain",
            input = "N/A",
            returns = "No registrations are saved and no notifications are sent")
    void UTC041_processExpiredAdvisorRegistrationDeadlines_expiredNoPending_doNothing() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(407L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusHours(2))
                .build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(expiredDeadline));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                eq(ongoingSemester.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(Collections.emptyList());

        service.processExpiredAdvisorRegistrationDeadlines();

        verify(registrationRepository, never()).saveAll(anyList());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredAdvisorRegistrationDeadlines()
    @Test
    @UnitTestCase(id = "UTC042", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.NORMAL,
            precondition = "Ongoing Học kỳ 1 năm học 2025-2026 has an expired deadline with 2 PENDING registrations: one missing student account and one with student Lê Trung Đức's account",
            input = "N/A",
            returns = "Both PENDING registrations are saved as REJECTED; notification is skipped for the registration missing a student account and sent to student Lê Trung Đức",
            log = "\"Thời hạn đăng ký giảng viên hướng dẫn đã kết thúc. Đơn đăng ký của bạn đã được hệ thống tự động chuyển sang trạng thái bị từ chối.\"")
    void UTC042_processExpiredAdvisorRegistrationDeadlines_oneMissingAccount_rejectAllAndNotifyAvailableAccount() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(408L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusHours(2))
                .build();
        AdvisorRegistration regWithoutAccount = buildPendingRegistration(
                302L, UUID.randomUUID(), "2251172499", "Nguyễn Văn", "Bình", null);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(eq(ongoingSemester.getId())))
                .willReturn(Optional.of(expiredDeadline));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                eq(ongoingSemester.getId()), eq(RegistrationStatus.PENDING)))
                .willReturn(List.of(regWithoutAccount, pendingRegistration));

        service.processExpiredAdvisorRegistrationDeadlines();

        assertThat(regWithoutAccount.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        verify(registrationRepository).saveAll(eq(List.of(regWithoutAccount, pendingRegistration)));
        verify(notificationService).pushNotification(
                eq("Thời hạn đăng ký giảng viên hướng dẫn đã kết thúc. Đơn đăng ký của bạn đã được hệ thống tự động chuyển sang trạng thái bị từ chối."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }
}
