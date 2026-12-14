package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.repository.StudentRegistrationRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorRegistrationServiceImplTest {

    private static final List<RegistrationStatus> OCCUPYING_STATUSES = List.of(
            RegistrationStatus.TEACHER_APPROVED,
            RegistrationStatus.HOD_APPROVED,
            RegistrationStatus.ASSIGNED_BY_HOD
    );

    private static final List<RegistrationStatus> ACTIVE_STATUSES = List.of(
            RegistrationStatus.PENDING,
            RegistrationStatus.TEACHER_APPROVED,
            RegistrationStatus.HOD_APPROVED,
            RegistrationStatus.ASSIGNED_BY_HOD
    );

    @Mock
    private AdvisorRegistrationRepository registrationRepository;
    @Mock
    private StudentRegistrationRepository studentRepository;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private AdvisorRegistrationMapper mapper;
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private AdvisorService advisorService;
    @Mock
    private SemesterService semesterService;
    @Mock
    private DeadlineCheckService deadlineCheckService;
    @Mock
    private NotificationService notificationService;

    @Mock AdvisorAssignmentLockService advisorAssignmentLockService;
    @InjectMocks
    private AdvisorRegistrationServiceImpl advisorRegistrationService;

    private Account studentAccount;
    private Student student;
    private Account teacherAccount1;
    private Teacher teacher1;
    private Account teacherAccount2;
    private Teacher teacher2;
    private Semester ongoingSemester;
    private Semester otherSemester;
    private SemesterAdvisor activeAdvisor1;
    private SemesterDeadline openDeadline;
    private ThesisTopic eligibleTopic;

    @BeforeEach
    void setUp() {
        studentAccount = Account.builder()
                .id(100L)
                .email("duc.lt@gmail.com")
                .firstName("Lê Trung")
                .lastName("Đức")
                .status(true)
                .build();

        student = Student.builder()
                .id(1L)
                .publicId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .studentCode("2251172345")
                .batch("K64")
                .className("64KTPM1")
                .account(studentAccount)
                .build();

        teacherAccount1 = Account.builder()
                .id(200L)
                .email("an.nv@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .status(true)
                .build();

        teacher1 = Teacher.builder()
                .id(10L)
                .publicId(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .teacherCode("GV001")
                .organization("Trường Đại học Thủy lợi")
                .account(teacherAccount1)
                .build();

        teacherAccount2 = Account.builder()
                .id(201L)
                .email("binh.tt@tlu.edu.vn")
                .firstName("Trần Thị")
                .lastName("Bình")
                .status(true)
                .build();

        teacher2 = Teacher.builder()
                .id(11L)
                .publicId(UUID.fromString("33333333-3333-3333-3333-333333333333"))
                .teacherCode("GV002")
                .organization("Trường Đại học Thủy lợi")
                .account(teacherAccount2)
                .build();

        LocalDate today = LocalDate.now();
        ongoingSemester = Semester.builder()
                .id(50L)
                .publicId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"))
                .name("Học kỳ 1 năm học 2025-2026")
                .startDate(today.minusMonths(1))
                .endDate(today.plusMonths(3))
                .isAdvisorAssignmentLocked(false)
                .build();

        otherSemester = Semester.builder()
                .id(51L)
                .publicId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"))
                .name("Học kỳ 2 năm học 2024-2025")
                .startDate(today.minusMonths(6))
                .endDate(today.minusDays(1))
                .isAdvisorAssignmentLocked(true)
                .build();

        activeAdvisor1 = SemesterAdvisor.builder()
                .id(300L)
                .semester(ongoingSemester)
                .teacher(teacher1)
                .maxStudents(5)
                .status(ActiveStatus.ACTIVE)
                .build();

        DeadlineTemplate template = DeadlineTemplate.builder()
                .id(1L)
                .code("DK_GVHD")
                .name("Đăng ký GVHD")
                .build();

        openDeadline = SemesterDeadline.builder()
                .id(400L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().plusDays(3))
                .build();

        eligibleTopic = ThesisTopic.builder()
                .id(500L)
                .student(student)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();
    }

    private void stubAuthenticatedStudent() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
    }

    private AdvisorRegistration buildRegistration(Long id, Teacher lecturer, RegistrationStatus status, String topicName) {
        return AdvisorRegistration.builder()
                .id(id)
                .publicId(UUID.randomUUID())
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(lecturer)
                .topicName(topicName)
                .status(status)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();
    }

    private AdvisorRegistrationResponse buildRegistrationResponse(AdvisorRegistration reg) {
        return AdvisorRegistrationResponse.builder()
                .registrationPublicId(reg.getPublicId())
                .studentPublicId(student.getPublicId())
                .semesterPublicId(reg.getSemester().getPublicId())
                .teacherPublicId(reg.getLecturer() != null ? reg.getLecturer().getPublicId() : null)
                .studentCode(student.getStudentCode())
                .studentName("Lê Trung Đức")
                .teacherName(reg.getLecturer() != null && reg.getLecturer().getAccount() != null
                        ? reg.getLecturer().getAccount().getFirstName() + " " + reg.getLecturer().getAccount().getLastName()
                        : null)
                .topicName(reg.getTopicName())
                .status(reg.getStatus().name())
                .statusDescription(reg.getStatus().getDescription())
                .build();
    }

    // ===== getCurrentRegistration =====

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC001", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (assignment not locked) and has a latest pending advisor registration with lecturer Nguyễn Văn An",
            input = "N/A",
            returns = "The current registration for lecturer Nguyễn Văn An is returned with status PENDING (\"Chờ duyệt\")")
    void UTC001_getCurrentRegistration_pendingRegistrationUnlocked_returnRegistration() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        AdvisorRegistration pendingReg = buildRegistration(1L, teacher1, RegistrationStatus.PENDING, "Hệ thống quản lý đồ án");
        AdvisorRegistrationResponse mapped = buildRegistrationResponse(pendingReg);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(pendingReg));
        given(mapper.toResponse(pendingReg)).willReturn(mapped);

        AdvisorRegistrationResponse result = advisorRegistrationService.getCurrentRegistration();

        assertThat(result).isNotNull();
        assertThat(result.getTeacherName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.PENDING.name());
        assertThat(result.getStatusDescription()).isEqualTo("Chờ duyệt");
        verify(registrationRepository).findHistoryForStudentAndSemester(eq(student.getId()), eq(ongoingSemester.getId()));
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC002", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (assignment not locked) and has an ASSIGNED_BY_HOD record followed by an HOD_APPROVED registration",
            input = "N/A",
            returns = "The ASSIGNED_BY_HOD record is hidden and the HOD_APPROVED registration is returned with masked status TEACHER_APPROVED (\"GV đã chấp thuận\")")
    void UTC002_getCurrentRegistration_unlockedHidesAssignedAndMasksHodApproved_returnMaskedStatus() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        AdvisorRegistration assignedReg = buildRegistration(2L, teacher2, RegistrationStatus.ASSIGNED_BY_HOD, null);
        AdvisorRegistration hodApprovedReg = buildRegistration(1L, teacher1, RegistrationStatus.HOD_APPROVED, "Hệ thống quản lý đồ án");
        AdvisorRegistrationResponse mapped = buildRegistrationResponse(hodApprovedReg);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg, hodApprovedReg));
        given(mapper.toResponse(hodApprovedReg)).willReturn(mapped);

        AdvisorRegistrationResponse result = advisorRegistrationService.getCurrentRegistration();

        assertThat(result).isNotNull();
        assertThat(result.getRegistrationPublicId()).isEqualTo(hodApprovedReg.getPublicId());
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.name());
        assertThat(result.getStatusDescription()).isEqualTo("GV đã chấp thuận");
        verify(mapper, never()).toResponse(assignedReg);
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC003", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (assignment already locked) and the latest registration is ASSIGNED_BY_HOD with lecturer Trần Thị Bình",
            input = "N/A",
            returns = "The ASSIGNED_BY_HOD registration with lecturer Trần Thị Bình is returned with status ASSIGNED_BY_HOD (\"TBM phân công\")")
    void UTC003_getCurrentRegistration_lockedShowsAssignedByHod_returnAssignedRegistration() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        AdvisorRegistration assignedReg = buildRegistration(2L, teacher2, RegistrationStatus.ASSIGNED_BY_HOD, "Đề tài được phân công");
        AdvisorRegistrationResponse mapped = buildRegistrationResponse(assignedReg);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg));
        given(mapper.toResponse(assignedReg)).willReturn(mapped);

        AdvisorRegistrationResponse result = advisorRegistrationService.getCurrentRegistration();

        assertThat(result).isNotNull();
        assertThat(result.getTeacherName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD.name());
        assertThat(result.getStatusDescription()).isEqualTo("TBM phân công");
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC004", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (assignment already locked) and the latest registration is HOD_APPROVED",
            input = "N/A",
            returns = "The registration is returned with its actual status HOD_APPROVED (\"TBM đã duyệt\")")
    void UTC004_getCurrentRegistration_lockedShowsActualHodApproved_returnHodApproved() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        AdvisorRegistration hodApprovedReg = buildRegistration(1L, teacher1, RegistrationStatus.HOD_APPROVED, "Hệ thống quản lý đồ án");
        AdvisorRegistrationResponse mapped = buildRegistrationResponse(hodApprovedReg);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(hodApprovedReg));
        given(mapper.toResponse(hodApprovedReg)).willReturn(mapped);

        AdvisorRegistrationResponse result = advisorRegistrationService.getCurrentRegistration();

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED.name());
        assertThat(result.getStatusDescription()).isEqualTo("TBM đã duyệt");
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC005", method = "getCurrentRegistration", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (assignment not locked) and has only an ASSIGNED_BY_HOD record (no visible registration)",
            input = "N/A",
            returns = "No current registration is returned (null)")
    void UTC005_getCurrentRegistration_onlyHiddenAssignedRecordWhenUnlocked_returnNull() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        AdvisorRegistration assignedReg = buildRegistration(1L, teacher2, RegistrationStatus.ASSIGNED_BY_HOD, null);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg));

        AdvisorRegistrationResponse result = advisorRegistrationService.getCurrentRegistration();

        assertThat(result).isNull();
        verifyNoInteractions(mapper);
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC006", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "No authenticated user account is available in the current session",
            input = "N/A",
            exception = "Không xác định được tài khoản đăng nhập")
    void UTC006_getCurrentRegistration_missingAccount_throwUnauthorized() {
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .hasMessage("Không xác định được tài khoản đăng nhập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(registrationRepository);
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC007", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "The logged-in account does not belong to any student profile",
            input = "N/A",
            exception = "Tài khoản hiện tại không thuộc sinh viên")
    void UTC007_getCurrentRegistration_accountNotStudent_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount1);
        given(studentRepository.findByAccountId(teacherAccount1.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không thuộc sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(registrationRepository);
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC008", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and there is no ongoing semester in the system",
            input = "N/A",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC008_getCurrentRegistration_noOngoingSemester_throwCurrentSemesterNotFound() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(Collections.emptyList());

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.CURRENT_SEMESTER_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        verifyNoInteractions(registrationRepository);
    }

    // getCurrentRegistration()
    @Test
    @UnitTestCase(id = "UTC009", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and more than one semester is configured as ongoing simultaneously",
            input = "N/A",
            exception = "Có nhiều hơn một học kỳ đang diễn ra")
    void UTC009_getCurrentRegistration_multipleOngoingSemesters_throwSemesterConfigInvalid() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, otherSemester));

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .hasMessage("Có nhiều hơn một học kỳ đang diễn ra")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);
        verifyNoInteractions(registrationRepository);
    }

    // ===== getRegistrationHistory =====

    // getRegistrationHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 3 records in Học kỳ 1 năm học 2025-2026 (assignment not locked): ASSIGNED_BY_HOD, HOD_APPROVED, and REJECTED",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned history contains 2 registrations (ASSIGNED_BY_HOD is hidden): the HOD_APPROVED entry is displayed as TEACHER_APPROVED (\"GV đã chấp thuận\") and the REJECTED entry keeps its status")
    void UTC010_getRegistrationHistory_unlockedFiltersAssignedAndMasksHodApproved_returnFilteredHistory() {
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        AdvisorRegistration assignedReg = buildRegistration(3L, teacher2, RegistrationStatus.ASSIGNED_BY_HOD, null);
        AdvisorRegistration hodReg = buildRegistration(2L, teacher1, RegistrationStatus.HOD_APPROVED, "Đề tài A");
        AdvisorRegistration rejectedReg = buildRegistration(1L, teacher2, RegistrationStatus.REJECTED, "Đề tài cũ");
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg, hodReg, rejectedReg));
        given(mapper.toResponse(hodReg)).willReturn(buildRegistrationResponse(hodReg));
        given(mapper.toResponse(rejectedReg)).willReturn(buildRegistrationResponse(rejectedReg));

        List<AdvisorRegistrationResponse> result = advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.name());
        assertThat(result.get(0).getStatusDescription()).isEqualTo("GV đã chấp thuận");
        assertThat(result.get(1).getStatus()).isEqualTo(RegistrationStatus.REJECTED.name());
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        verify(mapper, never()).toResponse(assignedReg);
    }

    // getRegistrationHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 records in Học kỳ 2 năm học 2024-2025 (assignment locked): ASSIGNED_BY_HOD and HOD_APPROVED",
            input = "semesterPublicId = Học kỳ 2 năm học 2024-2025",
            returns = "Both registrations are returned with their original statuses ASSIGNED_BY_HOD and HOD_APPROVED")
    void UTC011_getRegistrationHistory_lockedReturnsAllOriginalStatuses_returnFullHistory() {
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(otherSemester.getPublicId())).willReturn(otherSemester);
        given(advisorAssignmentLockService.isLocked(eq(otherSemester.getId()), any())).willReturn(true);
        AdvisorRegistration assignedReg = buildRegistration(2L, teacher2, RegistrationStatus.ASSIGNED_BY_HOD, "Đề tài phân công");
        assignedReg.setSemester(otherSemester);
        AdvisorRegistration hodReg = buildRegistration(1L, teacher1, RegistrationStatus.HOD_APPROVED, "Đề tài A");
        hodReg.setSemester(otherSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), otherSemester.getId()))
                .willReturn(List.of(assignedReg, hodReg));
        given(mapper.toResponse(assignedReg)).willReturn(buildRegistrationResponse(assignedReg));
        given(mapper.toResponse(hodReg)).willReturn(buildRegistrationResponse(hodReg));

        List<AdvisorRegistrationResponse> result = advisorRegistrationService.getRegistrationHistory(otherSemester.getPublicId());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD.name());
        assertThat(result.get(1).getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED.name());
        verify(semesterService).getSemesterEntity(eq(otherSemester.getPublicId()));
    }

    // getRegistrationHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "getRegistrationHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has no registration history in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "An empty list is returned")
    void UTC012_getRegistrationHistory_noRegistrations_returnEmptyList() {
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        List<AdvisorRegistrationResponse> result = advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(result).isEmpty();
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
    }

    // getRegistrationHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "getRegistrationHistory", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and the requested semester does not exist",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC013_getRegistrationHistory_semesterNotFound_throwSemesterNotFound() {
        UUID missingSemesterId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(missingSemesterId))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> advisorRegistrationService.getRegistrationHistory(missingSemesterId))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.SEMESTER_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterService).getSemesterEntity(eq(missingSemesterId));
        verifyNoInteractions(registrationRepository);
    }

    // ===== getAvailableAdvisors =====

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "getAvailableAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has 3 active advisor assignments: Nguyễn Văn An (max 5, 2 main occupied + 1 co-supervised, 3 pending), Trần Thị Bình (max 2, 1 main occupied + 1 co-supervised, full), and an inactive-account lecturer",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Only lecturer Nguyễn Văn An is returned with 3 occupied slots, 2 remaining slots, and 3 pending registrations")
    void UTC014_getAvailableAdvisors_filtersFullAndInactiveAccounts_returnAvailableOnly() {
        Account lockedAccount = Account.builder().id(202L).firstName("Phạm").lastName("Cường").status(false).build();
        Teacher lockedTeacher = Teacher.builder().id(12L).publicId(UUID.randomUUID()).account(lockedAccount).build();

        SemesterAdvisor fullAdvisor = SemesterAdvisor.builder()
                .id(301L).semester(ongoingSemester).teacher(teacher2).maxStudents(2).status(ActiveStatus.ACTIVE).build();
        SemesterAdvisor lockedAdvisor = SemesterAdvisor.builder()
                .id(302L).semester(ongoingSemester).teacher(lockedTeacher).maxStudents(5).status(ActiveStatus.ACTIVE).build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId()))
                .willReturn(List.of(activeAdvisor1, fullAdvisor, lockedAdvisor));

        List<Object[]> pendingRows = new ArrayList<>();
        pendingRows.add(new Object[]{teacher1.getId(), 3L});
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(pendingRows);

        ThesisTopic coTopic1 = ThesisTopic.builder().id(601L).coLecturer(teacher1).build();
        ThesisTopic coTopic2 = ThesisTopic.builder().id(602L).coLecturer(teacher2).build();
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(List.of(coTopic1, coTopic2));

        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(2L);
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher2.getId(), OCCUPYING_STATUSES))
                .willReturn(1L);

        AvailableAdvisorResponse expectedResp = AvailableAdvisorResponse.builder()
                .teacherPublicId(teacher1.getPublicId())
                .teacherName("Nguyễn Văn An")
                .maxStudents(5)
                .occupiedStudents(3L)
                .remainingSlots(2L)
                .pendingCount(3L)
                .build();
        given(mapper.toAvailableAdvisorResponse(activeAdvisor1, 3L, 3L)).willReturn(expectedResp);

        List<AvailableAdvisorResponse> result = advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTeacherName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.get(0).getOccupiedStudents()).isEqualTo(3L);
        assertThat(result.get(0).getRemainingSlots()).isEqualTo(2L);
        assertThat(result.get(0).getPendingCount()).isEqualTo(3L);
        verify(mapper).toAvailableAdvisorResponse(eq(activeAdvisor1), eq(3L), eq(3L));
        verify(mapper, never()).toAvailableAdvisorResponse(eq(fullAdvisor), anyLong(), anyLong());
        verify(mapper, never()).toAvailableAdvisorResponse(eq(lockedAdvisor), anyLong(), anyLong());
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "getAvailableAdvisors", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has 1 active advisor whose maximum student quota is not configured (null)",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "An empty list is returned because lecturers without a configured quota cannot accept registrations")
    void UTC015_getAvailableAdvisors_nullMaxStudents_returnEmptyList() {
        SemesterAdvisor unconfiguredAdvisor = SemesterAdvisor.builder()
                .id(305L).semester(ongoingSemester).teacher(teacher1).maxStudents(null).status(ActiveStatus.ACTIVE).build();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId())).willReturn(List.of(unconfiguredAdvisor));
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(0L);

        List<AvailableAdvisorResponse> result = advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).isEmpty();
        verifyNoInteractions(mapper);
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "getAvailableAdvisors", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has lecturer Nguyễn Văn An with max 5 students, 4 occupied slots (1 slot remaining), and 0 pending registrations",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Lecturer Nguyễn Văn An is returned with 4 occupied slots, 1 remaining slot, and 0 pending registrations")
    void UTC016_getAvailableAdvisors_oneRemainingSlot_returnAdvisor() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId())).willReturn(List.of(activeAdvisor1));
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(4L);

        AvailableAdvisorResponse resp = AvailableAdvisorResponse.builder()
                .teacherPublicId(teacher1.getPublicId())
                .teacherName("Nguyễn Văn An")
                .maxStudents(5)
                .occupiedStudents(4L)
                .remainingSlots(1L)
                .pendingCount(0L)
                .build();
        given(mapper.toAvailableAdvisorResponse(activeAdvisor1, 4L, 0L)).willReturn(resp);

        List<AvailableAdvisorResponse> result = advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOccupiedStudents()).isEqualTo(4L);
        assertThat(result.get(0).getRemainingSlots()).isEqualTo(1L);
        assertThat(result.get(0).getPendingCount()).isEqualTo(0L);
        verify(mapper).toAvailableAdvisorResponse(eq(activeAdvisor1), eq(4L), eq(0L));
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is currently ongoing",
            input = "semesterPublicId = null",
            exception = "Chỉ được xem danh sách giảng viên của học kỳ hiện tại")
    void UTC017_getAvailableAdvisors_nullSemesterId_throwInvalidRequest() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));

        assertThatThrownBy(() -> advisorRegistrationService.getAvailableAdvisors(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Chỉ được xem danh sách giảng viên của học kỳ hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verifyNoInteractions(advisorService);
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is currently ongoing, while Học kỳ 2 năm học 2024-2025 is a past semester",
            input = "semesterPublicId = Học kỳ 2 năm học 2024-2025",
            exception = "Chỉ được xem danh sách giảng viên của học kỳ hiện tại")
    void UTC018_getAvailableAdvisors_nonOngoingSemesterId_throwInvalidRequest() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));

        assertThatThrownBy(() -> advisorRegistrationService.getAvailableAdvisors(otherSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Chỉ được xem danh sách giảng viên của học kỳ hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verifyNoInteractions(advisorService);
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC019", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            precondition = "No semester is currently ongoing in the system",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC019_getAvailableAdvisors_noOngoingSemester_throwCurrentSemesterNotFound() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(Collections.emptyList());

        assertThatThrownBy(() -> advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.CURRENT_SEMESTER_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        verifyNoInteractions(advisorService);
    }

    // ===== submit =====

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "submit", type = Type.NORMAL,
            precondition = "Active student Lê Trung Đức is eligible in Học kỳ 1 năm học 2025-2026 (unlocked, registration deadline open), has no prior registration, and lecturer Nguyễn Văn An is active with remaining quota",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"  Hệ thống quản lý đồ án  \"}",
            returns = "A new PENDING registration for lecturer Nguyễn Văn An is saved with the trimmed topic name \"Hệ thống quản lý đồ án\" and returned")
    void UTC020_submit_validFirstRegistration_saveAndReturnPendingRegistration() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(2L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mapper.toResponse(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("  Hệ thống quản lý đồ án  ")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.submit(request);

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(registrationRepository).save(captor.capture());
        AdvisorRegistration saved = captor.getValue();
        assertThat(saved.getStudent()).isEqualTo(student);
        assertThat(saved.getSemester()).isEqualTo(ongoingSemester);
        assertThat(saved.getDeadline()).isEqualTo(openDeadline);
        assertThat(saved.getLecturer()).isEqualTo(teacher1);
        assertThat(saved.getTopicName()).isEqualTo("Hệ thống quản lý đồ án");
        assertThat(saved.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(saved.getSubmittedAt()).isNotNull();

        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý đồ án");
        assertThat(result.getTeacherName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.PENDING.name());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "submit", type = Type.NORMAL,
            precondition = "Active eligible student Lê Trung Đức had a previous registration REJECTED in Học kỳ 1 năm học 2025-2026 (deadline open), and lecturer Nguyễn Văn An is active with remaining quota",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Ứng dụng hỗ trợ học tập\"}",
            returns = "A new PENDING registration is created and returned after the previous rejection")
    void UTC021_submit_previousRegistrationRejected_saveNewRegistration() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        AdvisorRegistration rejectedReg = buildRegistration(1L, teacher2, RegistrationStatus.REJECTED, "Đề tài cũ");
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(rejectedReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mapper.toResponse(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Ứng dụng hỗ trợ học tập")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.submit(request);

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(registrationRepository).save(captor.capture());
        assertThat(captor.getValue().getLecturer()).isEqualTo(teacher1);
        assertThat(captor.getValue().getTopicName()).isEqualTo("Ứng dụng hỗ trợ học tập");
        assertThat(captor.getValue().getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.PENDING.name());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "submit", type = Type.BOUNDARY,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open) to lecturer Nguyễn Văn An with remaining quota",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"   \"}",
            returns = "A new PENDING registration is saved with the topic name left empty (null) because the topic name is optional")
    void UTC022_submit_blankTopicName_saveWithNullTopicName() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(0L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mapper.toResponse(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("   ")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.submit(request);

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(registrationRepository).save(captor.capture());
        assertThat(captor.getValue().getTopicName()).isNull();
        assertThat(result.getTopicName()).isNull();
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "submit", type = Type.BOUNDARY,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open) to lecturer Nguyễn Văn An who has 4/5 occupied slots (last remaining slot)",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: 500-character string}",
            returns = "The registration is saved with the 500-character topic name and status PENDING")
    void UTC023_submit_maxTopicLengthAndLastAvailableSlot_saveSuccessfully() {
        String topic500 = "A".repeat(500);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(4L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(mapper.toResponse(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName(topic500)
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.submit(request);

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(registrationRepository).save(captor.capture());
        assertThat(captor.getValue().getTopicName()).hasSize(500);
        assertThat(result.getTopicName()).isEqualTo(topic500);
        assertThat(result.getStatus()).isEqualTo(RegistrationStatus.PENDING.name());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "submit", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's account is locked (inactive)",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Tài khoản sinh viên đang bị khóa hoặc không hoạt động")
    void UTC024_submit_inactiveStudentAccount_throwForbidden() {
        studentAccount.setStatus(false);
        stubAuthenticatedStudent();
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản sinh viên đang bị khóa hoặc không hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "submit", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức is logged in, and advisor assignment for Học kỳ 1 năm học 2025-2026 has already been locked by the Head of Major",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC025_submit_assignmentAlreadyLocked_throwAssignmentAlreadyLocked() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.ASSIGNMENT_ALREADY_LOCKED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "submit", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức is not in the thesis student list for Học kỳ 1 năm học 2025-2026",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
    void UTC026_submit_studentNotInThesisList_throwForbidden() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "submit", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức's thesis topic in Học kỳ 1 năm học 2025-2026 is already at stage STAGE_1_ADVISOR_ASSIGNED (past advisor registration stage)",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Bạn không ở giai đoạn đăng ký giảng viên hướng dẫn")
    void UTC027_submit_wrongThesisStage_throwForbidden() {
        eligibleTopic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không ở giai đoạn đăng ký giảng viên hướng dẫn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "submit", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức's thesis topic in Học kỳ 1 năm học 2025-2026 has status DISQUALIFIED",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Đồ án của bạn không ở trạng thái được phép đăng ký GVHD")
    void UTC028_submit_topicStatusNotInProgress_throwForbidden() {
        eligibleTopic.setStatus(TopicStatus.DISQUALIFIED);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đồ án của bạn không ở trạng thái được phép đăng ký GVHD")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026, where no advisor registration deadline is configured",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này")
    void UTC029_submit_deadlineNotConfigured_throwResourceNotFound() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.empty());
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026, after the advisor registration deadline has expired",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn")
    void UTC030_submit_deadlineExpired_throwForbidden() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(401L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusHours(1))
                .build();
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(expiredDeadline));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đợt đăng ký GVHD chưa mở hoặc đã hết hạn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức already has an existing PENDING advisor registration in Học kỳ 1 năm học 2025-2026 (deadline open)",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới")
    void UTC031_submit_existingNonRejectedRegistration_throwResourceAlreadyExists() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        AdvisorRegistration existingPending = buildRegistration(1L, teacher1, RegistrationStatus.PENDING, "Đề tài hiện tại");
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingPending));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_ALREADY_EXISTS);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức has no prior registration in Học kỳ 1 năm học 2025-2026 (deadline open)",
            input = "request = {teacherPublicId: null, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Chưa chọn giảng viên hướng dẫn")
    void UTC032_submit_nullTeacherPublicId_throwInvalidRequest() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(null)
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chưa chọn giảng viên hướng dẫn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open), but lecturer Trần Thị Bình is not assigned as an advisor in this semester",
            input = "request = {teacherPublicId: lecturer Trần Thị Bình, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Giảng viên chưa được phân công hướng dẫn trong học kỳ này")
    void UTC033_submit_teacherNotAssignedInSemester_throwTeacherNotAssigned() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher2.getPublicId()))
                .willReturn(Optional.empty());
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên chưa được phân công hướng dẫn trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
        verify(advisorService).findSemesterAdvisorByTeacherPublicId(eq(ongoingSemester.getId()), eq(teacher2.getPublicId()));
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open), but the retrieved advisor assignment belongs to Học kỳ 2 năm học 2024-2025",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Giảng viên không thuộc danh sách GVHD của học kỳ hiện tại")
    void UTC034_submit_advisorWrongSemester_throwInvalidRequest() {
        SemesterAdvisor wrongSemesterAdvisor = SemesterAdvisor.builder()
                .id(310L).semester(otherSemester).teacher(teacher1).maxStudents(5).status(ActiveStatus.ACTIVE).build();
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(wrongSemesterAdvisor));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên không thuộc danh sách GVHD của học kỳ hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open), but lecturer Nguyễn Văn An's advisor assignment status is INACTIVE",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Giảng viên hiện không được phép nhận đăng ký trong học kỳ này")
    void UTC035_submit_advisorAssignmentInactive_throwInvalidRequest() {
        activeAdvisor1.setStatus(ActiveStatus.INACTIVE);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên hiện không được phép nhận đăng ký trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open), but lecturer Nguyễn Văn An's account is locked",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC036_submit_teacherAccountInactive_throwTeacherAccountInactive() {
        teacherAccount1.setStatus(false);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open) to lecturer Nguyễn Văn An who already reached max quota 5 (4 main occupied + 1 co-supervised)",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này")
    void UTC037_submit_advisorQuotaExceededIncludingCoSupervised_throwQuotaExceeded() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(4L);
        ThesisTopic coTopic = ThesisTopic.builder().id(610L).coLecturer(teacher1).build();
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(List.of(coTopic));
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
        verify(registrationRepository, never()).save(any());
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "submit", type = Type.ABNORMAL,
            precondition = "Active eligible student Lê Trung Đức submits in Học kỳ 1 năm học 2025-2026 (deadline open) to lecturer Nguyễn Văn An with remaining quota",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC038_submit_topicNameExceeds500Chars_throwInvalidRequest() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlots(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("A".repeat(501))
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được vượt quá 500 ký tự")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // ===== update =====

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "update", type = Type.NORMAL,
            precondition = "Active student Lê Trung Đức has a PENDING registration in Học kỳ 1 năm học 2025-2026 (unlocked, deadline open) with lecturer Nguyễn Văn An, and lecturer Trần Thị Bình is active with remaining quota",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: \"  Đề tài mới  \"}",
            returns = "The existing PENDING registration is updated to lecturer Trần Thị Bình with trimmed topic name \"Đề tài mới\" and returned")
    void UTC039_update_validPendingRegistration_updateLecturerAndTopic() {
        SemesterAdvisor activeAdvisor2 = SemesterAdvisor.builder()
                .id(302L).semester(ongoingSemester).teacher(teacher2).maxStudents(5).status(ActiveStatus.ACTIVE).build();
        AdvisorRegistration existingReg = buildRegistration(77L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher2.getPublicId()))
                .willReturn(Optional.of(activeAdvisor2));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                ongoingSemester.getId(), teacher2.getId(), OCCUPYING_STATUSES, existingReg.getId()))
                .willReturn(2L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(existingReg)).willReturn(existingReg);
        given(mapper.toResponse(existingReg)).willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher2.getPublicId())
                .topicName("  Đề tài mới  ")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.update(request);

        assertThat(existingReg.getLecturer()).isEqualTo(teacher2);
        assertThat(existingReg.getTopicName()).isEqualTo("Đề tài mới");
        assertThat(result.getTeacherName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getTopicName()).isEqualTo("Đề tài mới");
        verify(registrationRepository).countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher2.getId()), eq(OCCUPYING_STATUSES), eq(existingReg.getId()));
        verify(registrationRepository).save(eq(existingReg));
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "update", type = Type.NORMAL,
            precondition = "Active student Lê Trung Đức has a PENDING registration whose linked deadline is null, while Học kỳ 1 năm học 2025-2026 has an open advisor registration deadline and lecturer Nguyễn Văn An has remaining quota",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài cập nhật\"}",
            returns = "The semester deadline is validated and the registration is updated with topic name \"Đề tài cập nhật\"")
    void UTC040_update_registrationWithoutLinkedDeadline_fallbackToSemesterDeadline() {
        AdvisorRegistration existingReg = buildRegistration(78L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        existingReg.setDeadline(null);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES, existingReg.getId()))
                .willReturn(1L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(existingReg)).willReturn(existingReg);
        given(mapper.toResponse(existingReg)).willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài cập nhật")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.update(request);

        assertThat(result.getTopicName()).isEqualTo("Đề tài cập nhật");
        verify(deadlineCheckService).getDangKyGvhdDeadline(eq(ongoingSemester.getId()));
        verify(registrationRepository).save(eq(existingReg));
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "update", type = Type.BOUNDARY,
            precondition = "Active student Lê Trung Đức has a PENDING registration in Học kỳ 1 năm học 2025-2026 (deadline open), and lecturer Nguyễn Văn An has 4/5 occupied slots excluding this registration",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"\"}",
            returns = "The registration is updated with the topic name cleared (null) and saved successfully")
    void UTC041_update_emptyTopicAndLastSlot_clearTopicAndSave() {
        AdvisorRegistration existingReg = buildRegistration(79L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES, existingReg.getId()))
                .willReturn(4L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(registrationRepository.save(existingReg)).willReturn(existingReg);
        given(mapper.toResponse(existingReg)).willAnswer(invocation -> buildRegistrationResponse(invocation.getArgument(0)));

        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("")
                .build();

        AdvisorRegistrationResponse result = advisorRegistrationService.update(request);

        assertThat(existingReg.getTopicName()).isNull();
        assertThat(result.getTopicName()).isNull();
        verify(registrationRepository).save(eq(existingReg));
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC042", method = "update", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's account is locked (inactive)",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài mới\"}",
            exception = "Tài khoản sinh viên đang bị khóa hoặc không hoạt động")
    void UTC042_update_inactiveStudentAccount_throwForbidden() {
        studentAccount.setStatus(false);
        stubAuthenticatedStudent();
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản sinh viên đang bị khóa hoặc không hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức tries to update a registration after advisor assignment in Học kỳ 1 năm học 2025-2026 has been locked",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài mới\"}",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC043_update_assignmentLocked_throwAssignmentAlreadyLocked() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.ASSIGNMENT_ALREADY_LOCKED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức is logged in during Học kỳ 1 năm học 2025-2026 (unlocked), and submits an update for Học kỳ 2 năm học 2024-2025",
            input = "request = {semesterPublicId: Học kỳ 2 năm học 2024-2025, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài mới\"}",
            exception = "Học kỳ đăng ký không hợp lệ hoặc không còn là học kỳ hiện tại")
    void UTC044_update_mismatchedSemester_throwInvalidRequest() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(otherSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ đăng ký không hợp lệ hoặc không còn là học kỳ hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức has no advisor registration in Học kỳ 1 năm học 2025-2026",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài mới\"}",
            exception = "Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại")
    void UTC045_update_noRegistrationFound_throwRegistrationNotFound() {
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC046", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức's latest registration in Học kỳ 1 năm học 2025-2026 has already been TEACHER_APPROVED",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: \"Đề tài mới\"}",
            exception = "Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt")
    void UTC046_update_registrationNotPending_throwRegistrationStatusInvalid() {
        AdvisorRegistration approvedReg = buildRegistration(80L, teacher1, RegistrationStatus.TEACHER_APPROVED, "Đề tài cũ");
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(approvedReg));
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức has a PENDING registration in Học kỳ 1 năm học 2025-2026, but the registration deadline has expired",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Đề tài mới\"}",
            exception = "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn")
    void UTC047_update_deadlineExpired_throwForbidden() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(402L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusMinutes(30))
                .build();
        AdvisorRegistration existingReg = buildRegistration(81L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        existingReg.setDeadline(expiredDeadline);
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đợt đăng ký GVHD chưa mở hoặc đã hết hạn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC048", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức has a PENDING registration in Học kỳ 1 năm học 2025-2026 (deadline open), and the target lecturer Trần Thị Bình already has 5/5 occupied slots excluding this registration",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: \"Đề tài mới\"}",
            exception = "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này")
    void UTC048_update_targetAdvisorQuotaFull_throwQuotaExceeded() {
        SemesterAdvisor fullAdvisor2 = SemesterAdvisor.builder()
                .id(303L).semester(ongoingSemester).teacher(teacher2).maxStudents(5).status(ActiveStatus.ACTIVE).build();
        AdvisorRegistration existingReg = buildRegistration(82L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher2.getPublicId()))
                .willReturn(Optional.of(fullAdvisor2));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                ongoingSemester.getId(), teacher2.getId(), OCCUPYING_STATUSES, existingReg.getId()))
                .willReturn(5L);
        given(thesisTopicService.getTopicsInSemesterWithDetails(ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Đề tài mới")
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
        verify(registrationRepository, never()).save(any());
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC049", method = "update", type = Type.ABNORMAL,
            precondition = "Active student Lê Trung Đức has a PENDING registration in Học kỳ 1 năm học 2025-2026 (deadline open) and lecturer Nguyễn Văn An is active",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Nguyễn Văn An, topicName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC049_update_topicNameExceeds500Chars_throwInvalidRequest() {
        AdvisorRegistration existingReg = buildRegistration(83L, teacher1, RegistrationStatus.PENDING, "Đề tài cũ");
        stubAuthenticatedStudent();
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher1.getPublicId()))
                .willReturn(Optional.of(activeAdvisor1));
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("B".repeat(501))
                .build();

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được vượt quá 500 ký tự")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        verify(registrationRepository, never()).save(any());
    }

    // ===== getRegistrationOverview =====

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC050", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Advisor assignment in Học kỳ 1 năm học 2025-2026 is locked; student Lê Trung Đức has official advisor Nguyễn Văn An and confirmed topic \"Hệ thống quản lý đồ án tốt nghiệp\"; deadline \"Đăng ký GVHD\" is currently open",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview shows advisor \"Nguyễn Văn An\", topic \"Hệ thống quản lý đồ án tốt nghiệp\", deadline \"Đăng ký GVHD\" (active, status OPEN), and locked assignment status")
    void UTC050_getRegistrationOverview_lockedWithOfficialTopicAndOpenDeadline_returnFullOverview() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        ThesisTopic confirmedTopic = ThesisTopic.builder()
                .id(501L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(confirmedTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getSemesterPublicId()).isEqualTo(ongoingSemester.getPublicId());
        assertThat(result.getMentorName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getCoMentorName()).isNull();
        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(result.getDeadlineName()).isEqualTo("Đăng ký GVHD");
        assertThat(result.getDeadlineStartDate()).isEqualTo(openDeadline.getStartDate());
        assertThat(result.getDeadlineEndDate()).isEqualTo(openDeadline.getEndDate());
        assertThat(result.getDeadlineActive()).isTrue();
        assertThat(result.getDeadlineStatus()).isEqualTo("OPEN");
        assertThat(result.getIsAssignmentLocked()).isTrue();
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC051", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Advisor assignment in Học kỳ 1 năm học 2025-2026 is locked; student Lê Trung Đức's thesis topic has no confirmed name yet, its linked HOD_APPROVED registration has topic \"Ứng dụng AI hỗ trợ sinh viên\", and the registration deadline has not started yet",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview falls back to the linked registration topic \"Ứng dụng AI hỗ trợ sinh viên\", shows advisor \"Nguyễn Văn An\", an active deadline with status NOT_STARTED, and locked assignment status")
    void UTC051_getRegistrationOverview_fallbackLinkedRegistrationAndNotStarted_returnFallbackTopic() {
        given(advisorAssignmentLockService.isLocked(eq(ongoingSemester.getId()), any())).willReturn(true);
        AdvisorRegistration linkedReg = buildRegistration(90L, teacher1, RegistrationStatus.HOD_APPROVED, "Ứng dụng AI hỗ trợ sinh viên");
        ThesisTopic unconfirmedTopic = ThesisTopic.builder()
                .id(502L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .name("   ")
                .advisorRegistration(linkedReg)
                .build();
        SemesterDeadline futureDeadline = SemesterDeadline.builder()
                .id(403L)
                .semester(ongoingSemester)
                .template(openDeadline.getTemplate())
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(5))
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(unconfirmedTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(futureDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getMentorName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getTopicName()).isEqualTo("Ứng dụng AI hỗ trợ sinh viên");
        assertThat(result.getDeadlineActive()).isTrue();
        assertThat(result.getDeadlineStatus()).isEqualTo("NOT_STARTED");
        assertThat(result.getIsAssignmentLocked()).isTrue();
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC052", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Advisor assignment in Học kỳ 2 năm học 2024-2025 is locked; student Lê Trung Đức's thesis topic has no confirmed name or linked registration, registration history contains a HOD_APPROVED entry with topic \"Xây dựng cổng thông tin sinh viên\", and the registration deadline has closed",
            input = "semesterPublicId = Học kỳ 2 năm học 2024-2025",
            returns = "Overview falls back to history topic \"Xây dựng cổng thông tin sinh viên\", shows advisor \"Trần Thị Bình\", an active deadline with status CLOSED, and locked assignment status")
    void UTC052_getRegistrationOverview_fallbackHistoryAndClosedDeadline_returnHistoryTopic() {
        ThesisTopic topicWithoutLink = ThesisTopic.builder()
                .id(503L)
                .student(student)
                .semester(otherSemester)
                .lecturer(teacher2)
                .name(null)
                .advisorRegistration(null)
                .build();
        AdvisorRegistration rejectedReg = buildRegistration(91L, teacher1, RegistrationStatus.REJECTED, "Đề tài bị từ chối");
        AdvisorRegistration hodReg = buildRegistration(92L, teacher2, RegistrationStatus.HOD_APPROVED, "Xây dựng cổng thông tin sinh viên");
        SemesterDeadline closedDeadline = SemesterDeadline.builder()
                .id(404L)
                .semester(otherSemester)
                .template(openDeadline.getTemplate())
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusDays(1))
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(otherSemester.getPublicId())).willReturn(otherSemester);
        given(advisorAssignmentLockService.isLocked(eq(otherSemester.getId()), any())).willReturn(true);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), otherSemester.getId()))
                .willReturn(Optional.of(topicWithoutLink));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), otherSemester.getId()))
                .willReturn(List.of(rejectedReg, hodReg));
        given(deadlineCheckService.getDangKyGvhdDeadline(otherSemester.getId())).willReturn(Optional.of(closedDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(otherSemester.getPublicId());

        assertThat(result.getMentorName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getTopicName()).isEqualTo("Xây dựng cổng thông tin sinh viên");
        assertThat(result.getDeadlineActive()).isTrue();
        assertThat(result.getDeadlineStatus()).isEqualTo("CLOSED");
        assertThat(result.getIsAssignmentLocked()).isTrue();
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC053", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Advisor assignment in Học kỳ 1 năm học 2025-2026 is not locked yet (even though a topic exists), and no registration deadline is configured",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview hides advisor and topic information (both null), reports deadline status NOT_CONFIGURED with no deadline name or active flag, and unlocked assignment status")
    void UTC053_getRegistrationOverview_unlockedAndNoDeadlineConfigured_hideMentorAndReturnNotConfigured() {
        ThesisTopic draftTopic = ThesisTopic.builder()
                .id(504L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .coLecturer(teacher2)
                .name("Đề tài chưa công bố")
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(draftTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.empty());

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getSemesterPublicId()).isEqualTo(ongoingSemester.getPublicId());
        assertThat(result.getMentorName()).isNull();
        assertThat(result.getCoMentorName()).isNull();
        assertThat(result.getTopicName()).isNull();
        assertThat(result.getDeadlineName()).isNull();
        assertThat(result.getDeadlineActive()).isNull();
        assertThat(result.getDeadlineStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(result.getIsAssignmentLocked()).isFalse();
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC054", method = "getRegistrationOverview", type = Type.BOUNDARY,
            precondition = "Advisor assignment in Học kỳ 1 năm học 2025-2026 is not locked, and the configured registration deadline has a start date but no end date",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview reports an active deadline with status OPEN (no end date yet), no deadline name, and unlocked assignment status")
    void UTC054_getRegistrationOverview_deadlineWithoutEndDate_returnOpenStatus() {
        SemesterDeadline partialDeadline = SemesterDeadline.builder()
                .id(405L)
                .semester(ongoingSemester)
                .template(null)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(null)
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(partialDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getDeadlineName()).isNull();
        assertThat(result.getDeadlineActive()).isTrue();
        assertThat(result.getDeadlineStatus()).isEqualTo("OPEN");
        assertThat(result.getIsAssignmentLocked()).isFalse();
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC055", method = "getRegistrationOverview", type = Type.ABNORMAL,
            precondition = "The logged-in account does not belong to any student profile",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            exception = "Tài khoản hiện tại không thuộc sinh viên")
    void UTC055_getRegistrationOverview_accountNotStudent_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount1);
        given(studentRepository.findByAccountId(teacherAccount1.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không thuộc sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(semesterService);
    }

    // ===== countActiveRegistrationsByLecturer =====

    // countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC056", method = "countActiveRegistrationsByLecturer", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has 4 active registrations (PENDING, TEACHER_APPROVED, HOD_APPROVED, ASSIGNED_BY_HOD) in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "The returned count of active registrations is 4")
    void UTC056_countActiveRegistrationsByLecturer_validIds_returnCount() {
        given(registrationRepository.countAssignedByLecturer(ongoingSemester.getId(), teacher1.getId(), ACTIVE_STATUSES))
                .willReturn(4L);

        long count = advisorRegistrationService.countActiveRegistrationsByLecturer(ongoingSemester.getId(), teacher1.getId());

        assertThat(count).isEqualTo(4L);
        verify(registrationRepository).countAssignedByLecturer(
                eq(ongoingSemester.getId()), eq(teacher1.getId()), eq(ACTIVE_STATUSES));
    }

    // countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC057", method = "countActiveRegistrationsByLecturer", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "semesterId = null\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "0 is returned without querying registration data")
    void UTC057_countActiveRegistrationsByLecturer_nullSemesterId_returnZero() {
        long count = advisorRegistrationService.countActiveRegistrationsByLecturer(null, teacher1.getId());

        assertThat(count).isEqualTo(0L);
        verifyNoInteractions(registrationRepository);
    }

    // ===== countPendingRegistrationsByLecturer =====

    // countPendingRegistrationsByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC058", method = "countPendingRegistrationsByLecturer", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has 2 PENDING registrations in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "The returned count of pending registrations is 2")
    void UTC058_countPendingRegistrationsByLecturer_validIds_returnCount() {
        List<RegistrationStatus> pendingOnly = List.of(RegistrationStatus.PENDING);
        given(registrationRepository.countAssignedByLecturer(ongoingSemester.getId(), teacher1.getId(), pendingOnly))
                .willReturn(2L);

        long count = advisorRegistrationService.countPendingRegistrationsByLecturer(ongoingSemester.getId(), teacher1.getId());

        assertThat(count).isEqualTo(2L);
        verify(registrationRepository).countAssignedByLecturer(
                eq(ongoingSemester.getId()), eq(teacher1.getId()), eq(pendingOnly));
    }

    // countPendingRegistrationsByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC059", method = "countPendingRegistrationsByLecturer", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = null",
            returns = "0 is returned without querying registration data")
    void UTC059_countPendingRegistrationsByLecturer_nullLecturerId_returnZero() {
        long count = advisorRegistrationService.countPendingRegistrationsByLecturer(ongoingSemester.getId(), null);

        assertThat(count).isEqualTo(0L);
        verifyNoInteractions(registrationRepository);
    }

    // ===== countUsedQuotaByLecturer =====

    // countUsedQuotaByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC060", method = "countUsedQuotaByLecturer", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has 3 quota-occupying registrations (TEACHER_APPROVED, HOD_APPROVED, ASSIGNED_BY_HOD) in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "The returned used quota count is 3")
    void UTC060_countUsedQuotaByLecturer_validIds_returnUsedQuota() {
        given(registrationRepository.countAssignedByLecturer(ongoingSemester.getId(), teacher1.getId(), OCCUPYING_STATUSES))
                .willReturn(3L);

        long count = advisorRegistrationService.countUsedQuotaByLecturer(ongoingSemester.getId(), teacher1.getId());

        assertThat(count).isEqualTo(3L);
        verify(registrationRepository).countAssignedByLecturer(
                eq(ongoingSemester.getId()), eq(teacher1.getId()), eq(OCCUPYING_STATUSES));
    }

    // countUsedQuotaByLecturer(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC061", method = "countUsedQuotaByLecturer", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "semesterId = null\n" +
                    "lecturerId = null",
            returns = "0 is returned without querying registration data")
    void UTC061_countUsedQuotaByLecturer_nullIds_returnZero() {
        long count = advisorRegistrationService.countUsedQuotaByLecturer(null, null);

        assertThat(count).isEqualTo(0L);
        verifyNoInteractions(registrationRepository);
    }

    // ===== hasRegistrationsWithLecturer =====

    // hasRegistrationsWithLecturer(Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC062", method = "hasRegistrationsWithLecturer", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has at least one advisor registration in the system",
            input = "lecturerId = lecturer Nguyễn Văn An",
            returns = "true is returned")
    void UTC062_hasRegistrationsWithLecturer_existingRegistrations_returnTrue() {
        given(registrationRepository.existsByLecturerId(teacher1.getId())).willReturn(true);

        boolean exists = advisorRegistrationService.hasRegistrationsWithLecturer(teacher1.getId());

        assertThat(exists).isTrue();
        verify(registrationRepository).existsByLecturerId(eq(teacher1.getId()));
    }

    // hasRegistrationsWithLecturer(Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC063", method = "hasRegistrationsWithLecturer", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "lecturerId = null",
            returns = "false is returned without querying registration data")
    void UTC063_hasRegistrationsWithLecturer_nullLecturerId_returnFalse() {
        boolean exists = advisorRegistrationService.hasRegistrationsWithLecturer(null);

        assertThat(exists).isFalse();
        verifyNoInteractions(registrationRepository);
    }

    // ===== autoRejectPendingForLecturerWhenQuotaFull =====

    // autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC064", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has 2 PENDING registrations from students Lê Trung Đức and Phạm Minh Anh in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "Both pending registrations are updated to REJECTED with a processing timestamp, saved, and notifications are sent to both students",
            log = "\"Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.\"")
    void UTC064_autoRejectPendingForLecturerWhenQuotaFull_twoPendingRegistrations_rejectAllAndNotify() {
        Account studentAccount2 = Account.builder().id(101L).firstName("Phạm Minh").lastName("Anh").status(true).build();
        Student student2 = Student.builder().id(2L).studentCode("2251172346").account(studentAccount2).build();
        AdvisorRegistration reg1 = buildRegistration(95L, teacher1, RegistrationStatus.PENDING, "Đề tài 1");
        AdvisorRegistration reg2 = AdvisorRegistration.builder()
                .id(96L)
                .publicId(UUID.randomUUID())
                .student(student2)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .status(RegistrationStatus.PENDING)
                .build();
        List<AdvisorRegistration> pendingList = List.of(reg1, reg2);
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), teacher1.getId(), RegistrationStatus.PENDING))
                .willReturn(pendingList);

        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(ongoingSemester.getId(), teacher1.getId());

        String expectedMessage = "Đơn đăng ký giảng viên hướng dẫn gửi tới Nguyễn Văn An đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";
        assertThat(reg1.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reg1.getProcessedAt()).isNotNull();
        assertThat(reg2.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reg2.getProcessedAt()).isNotNull();
        verify(registrationRepository).saveAll(eq(pendingList));
        verify(notificationService).pushNotification(eq(expectedMessage), eq(studentAccount));
        verify(notificationService).pushNotification(eq(expectedMessage), eq(studentAccount2));
    }

    // autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC065", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.NORMAL,
            precondition = "A lecturer without account name has 2 PENDING registrations in Học kỳ 1 năm học 2025-2026, and sending notification to the first student fails",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer without display name",
            returns = "Both registrations are still rejected and saved, and the fallback notification without lecturer name is still delivered to the second student despite the first notification failure",
            log = "\"Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.\"")
    void UTC065_autoRejectPendingForLecturerWhenQuotaFull_namelessTeacherAndNotificationError_continueNotifying() {
        Teacher namelessTeacher = Teacher.builder().id(19L).account(null).build();
        Account studentAccount2 = Account.builder().id(102L).firstName("Hoàng").lastName("Nam").status(true).build();
        Student student2 = Student.builder().id(3L).studentCode("2251172347").account(studentAccount2).build();
        AdvisorRegistration reg1 = buildRegistration(97L, namelessTeacher, RegistrationStatus.PENDING, "Đề tài 1");
        AdvisorRegistration reg2 = AdvisorRegistration.builder()
                .id(98L)
                .publicId(UUID.randomUUID())
                .student(student2)
                .semester(ongoingSemester)
                .lecturer(namelessTeacher)
                .status(RegistrationStatus.PENDING)
                .build();
        List<AdvisorRegistration> pendingList = List.of(reg1, reg2);
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), namelessTeacher.getId(), RegistrationStatus.PENDING))
                .willReturn(pendingList);

        String fallbackMessage = "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";
        doThrow(new RuntimeException("SSE failed"))
                .when(notificationService).pushNotification(fallbackMessage, studentAccount);

        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(ongoingSemester.getId(), namelessTeacher.getId());

        assertThat(reg1.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reg2.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        verify(registrationRepository).saveAll(eq(pendingList));
        verify(notificationService).pushNotification(eq(fallbackMessage), eq(studentAccount));
        verify(notificationService).pushNotification(eq(fallbackMessage), eq(studentAccount2));
    }

    // autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC066", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "semesterId = null\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "No registrations are queried, updated, or notified")
    void UTC066_autoRejectPendingForLecturerWhenQuotaFull_nullSemesterId_doNothing() {
        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(null, teacher1.getId());

        verifyNoInteractions(registrationRepository);
        verifyNoInteractions(notificationService);
    }

    // autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId)
    @Test
    @UnitTestCase(id = "UTC067", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has no PENDING registrations in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "lecturerId = lecturer Nguyễn Văn An",
            returns = "No registrations are saved and no notifications are sent")
    void UTC067_autoRejectPendingForLecturerWhenQuotaFull_noPendingRegistrations_doNothing() {
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), teacher1.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());

        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(ongoingSemester.getId(), teacher1.getId());

        verify(registrationRepository).findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                eq(ongoingSemester.getId()), eq(teacher1.getId()), eq(RegistrationStatus.PENDING));
        verify(registrationRepository, never()).saveAll(anyList());
        verifyNoInteractions(notificationService);
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC068", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Advisor assignment in Học kỳ 1 năm học 2025-2026 is locked; student Lê Trung Đức has both main supervisor Nguyễn Văn An and co-supervisor Trần Thị Bình",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview returns both mentorName = \"Nguyễn Văn An\" and coMentorName = \"Trần Thị Bình\"")
    void UTC068_getRegistrationOverview_lockedWithCoLecturer_returnBothMentorAndCoMentor() {
        ongoingSemester.setIsAdvisorAssignmentLocked(true);
        ThesisTopic topicWithCoLecturer = ThesisTopic.builder()
                .id(505L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .coLecturer(teacher2)
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topicWithCoLecturer));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getMentorName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getCoMentorName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(result.getIsAssignmentLocked()).isTrue();
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC069", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức belongs to major Kỹ thuật phần mềm (id = 1), whose advisor assignment is locked in Học kỳ 1 năm học 2025-2026; student has both main supervisor Nguyễn Văn An and co-supervisor Trần Thị Bình",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview returns isAssignmentLocked = true, mentorName = \"Nguyễn Văn An\", and coMentorName = \"Trần Thị Bình\"")
    void UTC069_getRegistrationOverview_studentWithMajorLocked_returnMentorAndCoMentor() {
        Major major = Major.builder().id(1L).code("SE").name("Kỹ thuật phần mềm").build();
        student.setMajor(major);
        given(advisorAssignmentLockService.isLocked(ongoingSemester.getId(), 1L)).willReturn(true);
        ThesisTopic topicWithCoLecturer = ThesisTopic.builder()
                .id(506L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .coLecturer(teacher2)
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topicWithCoLecturer));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getIsAssignmentLocked()).isTrue();
        assertThat(result.getMentorName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getCoMentorName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC070", method = "getRegistrationOverview", type = Type.BOUNDARY,
            precondition = "Semester.isAdvisorAssignmentLocked is true because another major was locked, but student Lê Trung Đức's major Hệ thống thông tin (id = 2) is not locked yet",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Overview keeps isAssignmentLocked = false and hides mentorName, coMentorName, and topicName")
    void UTC070_getRegistrationOverview_studentMajorUnlockedEvenWhenSemesterFlagTrue_hideMentor() {
        Major unlockedMajor = Major.builder().id(2L).code("IS").name("Hệ thống thông tin").build();
        student.setMajor(unlockedMajor);
        ongoingSemester.setIsAdvisorAssignmentLocked(true);
        given(advisorAssignmentLockService.isLocked(ongoingSemester.getId(), 2L)).willReturn(false);
        ThesisTopic topicWithCoLecturer = ThesisTopic.builder()
                .id(507L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher1)
                .coLecturer(teacher2)
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        stubAuthenticatedStudent();
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topicWithCoLecturer));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse result = advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(result.getIsAssignmentLocked()).isFalse();
        assertThat(result.getMentorName()).isNull();
        assertThat(result.getCoMentorName()).isNull();
        assertThat(result.getTopicName()).isNull();
    }
}
