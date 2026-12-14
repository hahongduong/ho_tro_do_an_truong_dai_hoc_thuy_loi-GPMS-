package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseSlotResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScheduleBlockedReason;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScheduleServiceImplTest {

    private static final String CREATE_SLOT = CouncilPermissionService.CREATE_DEFENSE_SLOT;
    private static final String VIEW_PLAN = CouncilPermissionService.VIEW_ASSIGNED_DEFENSE_PLAN;

    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AuthenticationService authenticationService;
    @Mock EvaluationSheetManageService evaluationSheetService;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock NotificationService notificationService;
    @Mock CouncilPermissionService councilPermissionService;
    @Mock
    DefenseLockService defenseLockService;
    @Mock
    DefenseScheduleGuardService scheduleGuardService;
    @Mock
    DefenseSessionRepository sessionRepository;
    @InjectMocks DefenseScheduleServiceImpl service;

    private Account myAccount;
    private Teacher me;
    private DefenseCouncil council;
    private DefenseCouncilMember myMembership;
    private SemesterDeadline deadline;
    private Account studentAccount;
    private DefenseAssignment assignment;
    private ThesisTopic topic;

    @BeforeEach
    void setUp() {
        myAccount = Account.builder().id(70L).firstName("Nguyễn Văn").lastName("Hùng").build();
        me = Teacher.builder().id(7L).account(myAccount).build();

        // Hội đồng HD01 đã công bố, khung lịch 07:00 - 17:00 ngày 10/12/2026
        council = DefenseCouncil.builder()
                .id(1L)
                .code("HD01")
                .name("Hội đồng 01")
                .location("Phòng 301")
                .status(CouncilStatus.PUBLISHED)
                .semester(Semester.builder().id(5L).name("Học kỳ 1 năm học 2026-2027").build())
                .major(Major.builder().name("Kỹ thuật phần mềm").build())
                .defenseStartTime(at(7, 0))
                .defenseEndTime(at(17, 0))
                .build();
        myMembership = DefenseCouncilMember.builder().council(council).teacher(me)
                .role(CouncilMemberRole.CHAIRPERSON).build();

        // Mốc TO_CHUC_HOI_DONG_BAO_VE: 01/12/2026 00:00 - 31/12/2026 23:59
        deadline = SemesterDeadline.builder()
                .startDate(LocalDateTime.of(2026, 12, 1, 0, 0))
                .endDate(LocalDateTime.of(2026, 12, 31, 23, 59))
                .build();

        studentAccount = Account.builder().id(80L).firstName("Lê Trung").lastName("Đức").build();
        assignment = assignmentOf(100L, 200L, "2251172489", studentAccount,
                DefenseStatus.READY_FOR_DEFENSE, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        topic = assignment.getThesisTopic();
    }

    // ===== Dữ liệu và stub dùng chung =====

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 10, hour, minute);
    }

    private DefenseAssignment assignmentOf(long id, long topicId, String studentCode, Account account,
                                           DefenseStatus defenseStatus, ThesisStage stage, TopicStatus topicStatus) {
        Student student = Student.builder().studentCode(studentCode).className("64KTPM1").account(account).build();
        ThesisTopic t = ThesisTopic.builder()
                .id(topicId)
                .name("Hệ thống quản lý thư viện")
                .student(student)
                .currentStage(stage)
                .status(topicStatus)
                .build();
        return DefenseAssignment.builder().id(id).council(council).thesisTopic(t).defenseStatus(defenseStatus).build();
    }

    private ScheduleDefenseSlotRequest request(int slotOrder, LocalDateTime start, LocalDateTime end, String room) {
        return ScheduleDefenseSlotRequest.builder()
                .slotOrder(slotOrder).defenseStartTime(start).defenseEndTime(end).room(room).build();
    }

    /** Giảng viên đang đăng nhập là giảng viên `me`. */
    private void stubCurrentTeacher() {
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.of(me));
    }

    /** Giảng viên là thành viên Hội đồng và có quyền xếp ca. */
    private void stubCanCreateSlot() {
        given(councilPermissionService.requirePermission(council, me, CREATE_SLOT)).willReturn(myMembership);
    }

    /** Dựng đến bước kiểm tra ca (sinh viên hợp lệ, Hội đồng đã công bố, có mốc thời hạn). */
    private void stubScheduleUpToDeadline() {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
    }

    private void assertAppError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOf(AppException.class).extracting("errorCode").isEqualTo(expected);
    }

    private void assertAppError(ThrowingCallable call, ErrorCode expected, String message) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(message)
                .extracting("errorCode").isEqualTo(expected);
    }

    private DefenseSlotResponse slotOf(CouncilDefenseScheduleResponse response, UUID assignmentPublicId) {
        return response.getStudents().stream()
                .filter(s -> s.getDefenseAssignmentPublicId().equals(assignmentPublicId))
                .findFirst().orElseThrow();
    }

    // ===== getCouncilDefenseSchedule =====

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is published. Giảng viên Nguyễn Văn Hùng is the chairperson with the right to arrange defense slots. The semester has the defense organization milestone set. Student Lê Trung Đức (2251172489) is not scheduled yet; student Trần Thị Mai (2251172500) is scheduled as slot 1 and has examiner score 8.5",
            input = "councilPublicId = council HD01",
            returns = "The schedule shows council HD01 of Kỹ thuật phần mềm with the milestone dates and the viewer's role Chủ tịch, and scheduling is allowed. Student Lê Trung Đức (not scheduled, can be scheduled but not removed) is listed first so that he is easy to pick, student Trần Thị Mai (slot 1, examiner score 8.5, can be re-scheduled or removed) is listed last")
    void UTC001_getCouncilDefenseSchedule_publishedAndPermitted_returnScheduleSortedBySlot() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment unscheduled = assignment;
        DefenseAssignment scheduled = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.SCHEDULED, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        scheduled.setSlotOrder(1);
        scheduled.setDefenseStartTime(at(8, 0));
        scheduled.setDefenseEndTime(at(9, 0));
        scheduled.setRoom("Phòng 301");
        ThesisScore score = ThesisScore.builder().thesisTopic(scheduled.getThesisTopic())
                .examinerScore(new BigDecimal("8.5")).build();
        UUID councilId = council.getPublicId();

        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(unscheduled, scheduled));
        given(evaluationSheetService.findThesisScores(List.of(200L, 201L))).willReturn(List.of(score));

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.getCouncilPublicId()).isEqualTo(councilId);
        assertThat(result.getCode()).isEqualTo("HD01");
        assertThat(result.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getDeadlineStartAt()).isEqualTo(deadline.getStartDate());
        assertThat(result.getDeadlineEndAt()).isEqualTo(deadline.getEndDate());
        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.CHAIRPERSON);
        assertThat(result.isCanSchedule()).isTrue();
        assertThat(result.getScheduleBlockedReason()).isNull();
        assertThat(result.getStudents()).extracting(DefenseSlotResponse::getStudentName)
                .containsExactly("Lê Trung Đức", "Trần Thị Mai");
        DefenseSlotResponse first = result.getStudents().get(1);
        assertThat(first.getSlotOrder()).isEqualTo(1);
        assertThat(first.getExaminerScore()).isEqualByComparingTo("8.5");
        assertThat(first.isCanSchedule()).isTrue();
        assertThat(first.isCanUnschedule()).isTrue();
        DefenseSlotResponse last = result.getStudents().get(0);
        assertThat(last.getSlotOrder()).isNull();
        assertThat(last.getExaminerScore()).isNull();
        assertThat(last.isCanSchedule()).isTrue();
        assertThat(last.isCanUnschedule()).isFalse();
        verify(councilPermissionService).requirePermission(eq(council), eq(me), eq(VIEW_PLAN));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getCouncilDefenseSchedule", type = Type.BOUNDARY,
            precondition = "Council HD01 is published, the viewer is its chairperson and the milestone is set. No student has been assigned to the council yet",
            input = "councilPublicId = council HD01",
            returns = "The schedule is returned with an empty student list and scheduling is allowed")
    void UTC002_getCouncilDefenseSchedule_noStudents_returnEmptyList() {
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.getStudents()).isEmpty();
        assertThat(result.isCanSchedule()).isTrue();
        verify(evaluationSheetService, never()).findThesisScores(any());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is published and the milestone is set. Giảng viên Nguyễn Văn Hùng is an ordinary council member whose role may view the plan but may not arrange defense slots. Student Lê Trung Đức (2251172489) has passed the review and is ready for defense",
            input = "councilPublicId = council HD01",
            returns = "The schedule is shown but scheduling is not allowed because \"Vai trò của bạn trong Hội đồng không có quyền xếp ca bảo vệ\". Student Lê Trung Đức cannot be scheduled")
    void UTC003_getCouncilDefenseSchedule_noSlotPermission_scheduleBlocked() {
        myMembership.setRole(CouncilMemberRole.COUNCIL_MEMBER);
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(false);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(assignment));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.COUNCIL_MEMBER);
        assertThat(result.isCanSchedule()).isFalse();
        assertThat(result.getScheduleBlockedReason()).isEqualTo(ScheduleBlockedReason.NO_PERMISSION);
        assertThat(result.getScheduleBlockedReason().getDescription())
                .isEqualTo("Vai trò của bạn trong Hội đồng không có quyền xếp ca bảo vệ");
        assertThat(result.getStudents()).hasSize(1);
        assertThat(result.getStudents().get(0).isCanSchedule()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is still a draft (not published). The viewer is its chairperson and the milestone is set. Student Lê Trung Đức (2251172489) is ready for defense",
            input = "councilPublicId = council HD01",
            returns = "Scheduling is not allowed because \"Hội đồng chưa được công bố\". Student Lê Trung Đức cannot be scheduled")
    void UTC004_getCouncilDefenseSchedule_councilDraft_scheduleBlocked() {
        council.setStatus(CouncilStatus.DRAFT);
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(assignment));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.isCanSchedule()).isFalse();
        assertThat(result.getScheduleBlockedReason()).isEqualTo(ScheduleBlockedReason.COUNCIL_NOT_PUBLISHED);
        assertThat(result.getScheduleBlockedReason().getDescription()).isEqualTo("Hội đồng chưa được công bố");
        assertThat(result.getStudents().get(0).isCanSchedule()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. The semester has not set the defense organization milestone. Student Lê Trung Đức (2251172489) is ready for defense",
            input = "councilPublicId = council HD01",
            returns = "Scheduling is not allowed because \"Học kỳ chưa thiết lập mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\". The milestone dates are empty. Student Lê Trung Đức cannot be scheduled")
    void UTC005_getCouncilDefenseSchedule_deadlineNotConfigured_scheduleBlocked() {
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.empty());
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(assignment));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.isCanSchedule()).isFalse();
        assertThat(result.getScheduleBlockedReason()).isEqualTo(ScheduleBlockedReason.DEADLINE_NOT_CONFIGURED);
        assertThat(result.getScheduleBlockedReason().getDescription())
                .isEqualTo("Học kỳ chưa thiết lập mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN");
        assertThat(result.getDeadlineStartAt()).isNull();
        assertThat(result.getDeadlineEndAt()).isNull();
        assertThat(result.getStudents().get(0).isCanSchedule()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getCouncilDefenseSchedule", type = Type.BOUNDARY,
            precondition = "Council HD01 is published, the viewer is its chairperson and the milestone is set. Student Lê Trung Đức (2251172489) is only at the stage \"Đã duyệt báo cáo\" (review not passed yet); student Trần Thị Mai (2251172500) has passed the review but is only \"Đã gán vào hội đồng\"",
            input = "councilPublicId = council HD01",
            returns = "Scheduling is allowed for the council, but neither student can be scheduled or removed. Both students are listed in the original order and have no examiner score")
    void UTC006_getCouncilDefenseSchedule_studentsNotEligible_cannotSchedule() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment notPassed = assignmentOf(100L, 200L, "2251172489", studentAccount,
                DefenseStatus.READY_FOR_DEFENSE, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        DefenseAssignment notReady = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.ASSIGNED_TO_COUNCIL, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(notPassed, notReady));
        given(evaluationSheetService.findThesisScores(List.of(200L, 201L))).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.isCanSchedule()).isTrue();
        assertThat(result.getStudents()).extracting(DefenseSlotResponse::getStudentName)
                .containsExactly("Lê Trung Đức", "Trần Thị Mai");
        assertThat(result.getStudents()).allSatisfy(s -> {
            assertThat(s.isCanSchedule()).isFalse();
            assertThat(s.isCanUnschedule()).isFalse();
            assertThat(s.getExaminerScore()).isNull();
        });
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "No council matches the given identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC007_getCouncilDefenseSchedule_councilNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(councilRepository.findWithDetailsByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilDefenseSchedule(missing), ErrorCode.COUNCIL_NOT_FOUND);
        verify(councilPermissionService, never()).requirePermission(any(), any(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "Council HD01 exists. The logged-in account has no lecturer profile",
            input = "councilPublicId = council HD01",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC008_getCouncilDefenseSchedule_teacherNotFound_throwAppException() {
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilDefenseSchedule(councilId), ErrorCode.TEACHER_NOT_FOUND);
        verify(councilPermissionService, never()).requirePermission(any(), any(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "Council HD01 exists. Giảng viên Nguyễn Văn Hùng is not a member of this council",
            input = "councilPublicId = council HD01",
            exception = "Bạn không phải là thành viên của Hội đồng này")
    void UTC009_getCouncilDefenseSchedule_notCouncilMember_throwAppException() {
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN))
                .willThrow(new AppException(ErrorCode.NOT_COUNCIL_MEMBER));

        assertAppError(() -> service.getCouncilDefenseSchedule(councilId), ErrorCode.NOT_COUNCIL_MEMBER);
        verify(assignmentRepository, never()).findAllByCouncilIdWithTopicDetails(any());
    }

    // ===== scheduleDefenseSlot =====

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest req)
    @Test
    @UnitTestCase(id = "UTC010", method = "scheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Council HD01 is published (defense time 07:00 - 17:00 on 10/12/2026, default location Phòng 301) and the defense milestone covers the whole of December 2026. Giảng viên Nguyễn Văn Hùng is the chairperson with the right to arrange slots. Student Lê Trung Đức (2251172489) has passed the review and is ready for defense. No other student has a slot. The council has 2 members",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \" Phòng 302 \"}",
            returns = "Student Lê Trung Đức gets slot 1 from 08:00 to 08:45 on 10/12/2026 in Phòng 302 (spaces around the room name are removed), scheduled by Nguyễn Văn Hùng, status \"Đã xếp ca bảo vệ\"",
            log = "Student: \"Bạn đã được xếp lịch bảo vệ đồ án: ca số 1, 08:00 10/12/2026 - 08:45, tại Phòng 302 (Hội đồng HD01).\"; each council member: \"Hội đồng HD01: sinh viên Lê Trung Đức (2251172489) được xếp lịch bảo vệ ca số 1, 08:00 10/12/2026 - 08:45, tại Phòng 302.\"")
    void UTC010_scheduleDefenseSlot_readyStudent_scheduleAndNotify() {
        Account memberAccount1 = Account.builder().id(71L).firstName("Phạm").lastName("An").build();
        Account memberAccount2 = Account.builder().id(72L).firstName("Vũ").lastName("Bình").build();
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(
                DefenseCouncilMember.builder().teacher(Teacher.builder().account(memberAccount1).build()).build(),
                DefenseCouncilMember.builder().teacher(Teacher.builder().account(memberAccount2).build()).build()));

        service.scheduleDefenseSlot(assignment.getPublicId(), request(1, at(8, 0), at(8, 45), " Phòng 302 "));

        verify(councilPermissionService).requirePermission(eq(council), eq(me), eq(CREATE_SLOT));
        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(8, 45));
        assertThat(assignment.getRoom()).isEqualTo("Phòng 302");
        assertThat(assignment.getScheduledBy()).isSameAs(me);
        assertThat(assignment.getScheduledAt()).isNotNull();
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
        verify(notificationService).pushNotification(eq(
                "Bạn đã được xếp lịch bảo vệ đồ án: ca số 1, 08:00 10/12/2026 - 08:45, tại Phòng 302 (Hội đồng HD01)."),
                eq(studentAccount));
        String memberMessage = "Hội đồng HD01: sinh viên Lê Trung Đức (2251172489) được xếp lịch bảo vệ "
                + "ca số 1, 08:00 10/12/2026 - 08:45, tại Phòng 302.";
        verify(notificationService).pushNotification(eq(memberMessage), eq(memberAccount1));
        verify(notificationService).pushNotification(eq(memberMessage), eq(memberAccount2));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "scheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Council HD01 is published (defense time 07:00 - 17:00 on 10/12/2026) and the defense milestone covers the whole of December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) already has slot 1 from 08:00 to 08:45 in Phòng 301. The council has 1 member",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:30 10/12/2026, defenseEndTime: 09:15 10/12/2026, room: \"Phòng 302\"}",
            returns = "The slot of student Lê Trung Đức is changed to 08:30 - 09:15 in Phòng 302 and stays \"Đã xếp ca bảo vệ\" (the student's own old slot is not counted as a conflict)",
            log = "Student: \"Lịch bảo vệ đồ án của bạn đã được thay đổi: ca số 1, 08:30 10/12/2026 - 09:15, tại Phòng 302 (Hội đồng HD01).\"; council member: \"Hội đồng HD01: đã đổi lịch bảo vệ của sinh viên Lê Trung Đức (2251172489) sang ca số 1, 08:30 10/12/2026 - 09:15, tại Phòng 302.\"")
    void UTC011_scheduleDefenseSlot_alreadyScheduled_rescheduleAndNotify() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        assignment.setSlotOrder(1);
        assignment.setDefenseStartTime(at(8, 0));
        assignment.setDefenseEndTime(at(8, 45));
        assignment.setRoom("Phòng 301");
        Account memberAccount = Account.builder().id(71L).firstName("Phạm").lastName("An").build();
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(
                DefenseCouncilMember.builder().teacher(Teacher.builder().account(memberAccount).build()).build()));

        service.scheduleDefenseSlot(assignment.getPublicId(), request(1, at(8, 30), at(9, 15), "Phòng 302"));

        verify(councilPermissionService).requirePermission(eq(council), eq(me), eq(CREATE_SLOT));
        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 30));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(9, 15));
        assertThat(assignment.getRoom()).isEqualTo("Phòng 302");
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
        verify(notificationService).pushNotification(eq(
                "Lịch bảo vệ đồ án của bạn đã được thay đổi: ca số 1, 08:30 10/12/2026 - 09:15, tại Phòng 302 (Hội đồng HD01)."),
                eq(studentAccount));
        verify(notificationService).pushNotification(eq(
                "Hội đồng HD01: đã đổi lịch bảo vệ của sinh viên Lê Trung Đức (2251172489) sang "
                        + "ca số 1, 08:30 10/12/2026 - 09:15, tại Phòng 302."),
                eq(memberAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "scheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Council HD01 is published with default location Phòng 301 and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) is ready for defense. The council has no other slot and no member to notify",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 2, defenseStartTime: 09:00 10/12/2026, defenseEndTime: 09:45 10/12/2026, room: null}",
            returns = "The slot is saved in the council's default location Phòng 301")
    void UTC012_scheduleDefenseSlot_roomNull_useCouncilLocation() {
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.scheduleDefenseSlot(assignment.getPublicId(), request(2, at(9, 0), at(9, 45), null));

        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getRoom()).isEqualTo("Phòng 301");
        assertThat(assignment.getSlotOrder()).isEqualTo(2);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(9, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(9, 45));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Council HD01 is published with default location \"  Phòng 301  \" (with extra spaces) and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) is ready for defense. The council has no other slot and no member to notify",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"   \"}",
            returns = "A room containing only spaces is treated as empty: the slot is saved in the council's default location \"Phòng 301\" (extra spaces removed)")
    void UTC013_scheduleDefenseSlot_roomBlank_useTrimmedCouncilLocation() {
        council.setLocation("  Phòng 301  ");
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.scheduleDefenseSlot(assignment.getPublicId(), request(1, at(8, 0), at(8, 45), "   "));

        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getRoom()).isEqualTo("Phòng 301");
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Council HD01 is published with defense time 07:00 - 17:00 on 10/12/2026 and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) is ready for defense. The council has no other slot and no member to notify",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 07:00 10/12/2026, defenseEndTime: 17:00 10/12/2026, room: \"Phòng 302\"}",
            returns = "The slot is accepted because it starts and ends exactly at the council's defense time, and student Lê Trung Đức is scheduled from 07:00 to 17:00")
    void UTC014_scheduleDefenseSlot_slotEqualsCouncilWindow_accepted() {
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.scheduleDefenseSlot(assignment.getPublicId(), request(1, at(7, 0), at(17, 0), "Phòng 302"));

        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(7, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(17, 0));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) is ready for defense. Student Trần Thị Mai has slot 1 from 08:00 to 09:00 on 10/12/2026",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 2, defenseStartTime: 09:00 10/12/2026, defenseEndTime: 09:45 10/12/2026, room: \"Phòng 302\"}",
            returns = "The slot is accepted because it starts exactly when the previous slot ends (back-to-back slots do not overlap), and student Lê Trung Đức is scheduled as slot 2")
    void UTC015_scheduleDefenseSlot_backToBackSlot_accepted() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment other = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.SCHEDULED, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        other.setSlotOrder(1);
        other.setDefenseStartTime(at(8, 0));
        other.setDefenseEndTime(at(9, 0));
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, other));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.scheduleDefenseSlot(assignment.getPublicId(), request(2, at(9, 0), at(9, 45), "Phòng 302"));

        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getSlotOrder()).isEqualTo(2);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(9, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(9, 45));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức (2251172489) is ready for defense. Student Trần Thị Mai is only ready for defense (no slot arranged), even though old data shows slot 1 from 08:00 to 09:00",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:15 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            returns = "The slot is accepted: the old data of a student who is not scheduled is ignored, so slot 1 at 08:15 - 08:45 is given to student Lê Trung Đức")
    void UTC016_scheduleDefenseSlot_otherStudentNotScheduled_ignoreTheirData() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment other = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.READY_FOR_DEFENSE, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        other.setSlotOrder(1);
        other.setDefenseStartTime(at(8, 0));
        other.setDefenseEndTime(at(9, 0));
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, other));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.scheduleDefenseSlot(assignment.getPublicId(), request(1, at(8, 15), at(8, 45), "Phòng 302"));

        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 15));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(8, 45));
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "No student assignment matches the given identifier",
            input = "defenseAssignmentPublicId = non-existent student assignment identifier\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC017_scheduleDefenseSlot_assignmentNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.scheduleDefenseSlot(missing, req), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is assigned to council HD01. The logged-in account has no lecturer profile",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC018_scheduleDefenseSlot_teacherNotFound_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.TEACHER_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is assigned to council HD01. The viewer's role in the council does not have the right to arrange defense slots",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này")
    void UTC019_scheduleDefenseSlot_noPermission_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, CREATE_SLOT))
                .willThrow(new AppException(ErrorCode.COUNCIL_PERMISSION_DENIED));

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.COUNCIL_PERMISSION_DENIED);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is still a draft (not published). The viewer is its chairperson. Student Lê Trung Đức is ready for defense",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Hội đồng chưa được công bố")
    void UTC020_scheduleDefenseSlot_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.COUNCIL_NOT_PUBLISHED);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense but is only at the stage \"Đã duyệt báo cáo\" (review not passed)",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Chỉ được xếp ca bảo vệ cho sinh viên đã đạt phản biện (Đủ điều kiện bảo vệ hoặc Đã xếp ca)")
    void UTC021_scheduleDefenseSlot_reviewNotPassed_throwAppException() {
        topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED);
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức has passed the review but is only \"Đã gán vào hội đồng\" (not ready for defense)",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Chỉ được xếp ca bảo vệ cho sinh viên đã đạt phản biện (Đủ điều kiện bảo vệ hoặc Đã xếp ca)")
    void UTC022_scheduleDefenseSlot_statusAssignedToCouncil_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL);
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense but the thesis has been suspended (\"Bị đình chỉ / Không đủ điều kiện đi tiếp\")",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Chỉ được xếp ca bảo vệ cho sinh viên đã đạt phản biện (Đủ điều kiện bảo vệ hoặc Đã xếp ca)")
    void UTC023_scheduleDefenseSlot_topicDisqualified_throwAppException() {
        topic.setStatus(TopicStatus.DISQUALIFIED);
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 09:00 10/12/2026, defenseEndTime: 08:00 10/12/2026, room: \"Phòng 302\"}",
            exception = "Thời gian bắt đầu ca bảo vệ phải trước thời gian kết thúc")
    void UTC024_scheduleDefenseSlot_startAfterEnd_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(9, 0), at(8, 0), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_SLOT_TIME_INVALID);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:00 10/12/2026, room: \"Phòng 302\"}",
            exception = "Thời gian bắt đầu ca bảo vệ phải trước thời gian kết thúc")
    void UTC025_scheduleDefenseSlot_startEqualsEnd_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 0), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_SLOT_TIME_INVALID);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense. The semester has not set the defense organization milestone",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng")
    void UTC026_scheduleDefenseSlot_deadlineNotConfigured_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.empty());

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.DEADLINE_NOT_CONFIGURED,
                "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense. The defense milestone runs from 00:00 01/12/2026 to 23:59 31/12/2026",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 30/11/2026, defenseEndTime: 08:45 30/11/2026, room: \"Phòng 302\"}",
            exception = "Ca bảo vệ phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/12/2026 - 23:59 31/12/2026")
    void UTC027_scheduleDefenseSlot_beforeDeadlineWindow_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1,
                LocalDateTime.of(2026, 11, 30, 8, 0), LocalDateTime.of(2026, 11, 30, 8, 45), "Phòng 302");
        stubScheduleUpToDeadline();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.DEFENSE_SLOT_OUT_OF_DEADLINE,
                "Ca bảo vệ phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/12/2026 - 23:59 31/12/2026");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published with defense time 07:00 - 17:00 on 10/12/2026 and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức is ready for defense",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 16:30 10/12/2026, defenseEndTime: 17:01 10/12/2026, room: \"Phòng 302\"}",
            exception = "Ca bảo vệ phải nằm trong khung lịch của Hội đồng: 07:00 10/12/2026 - 17:00 10/12/2026")
    void UTC028_scheduleDefenseSlot_endAfterCouncilWindow_throwAppException() {
        ScheduleDefenseSlotRequest req = request(1, at(16, 30), at(17, 1), "Phòng 302");
        stubScheduleUpToDeadline();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.DEFENSE_SLOT_OUT_OF_COUNCIL_TIME,
                "Ca bảo vệ phải nằm trong khung lịch của Hội đồng: 07:00 10/12/2026 - 17:00 10/12/2026");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức is ready for defense. Student Trần Thị Mai already has slot 2 from 08:00 to 09:00",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 2, defenseStartTime: 10:00 10/12/2026, defenseEndTime: 10:45 10/12/2026, room: \"Phòng 302\"}",
            exception = "Ca số 2 đã được xếp cho sinh viên khác trong Hội đồng")
    void UTC029_scheduleDefenseSlot_slotOrderDuplicate_throwAppException() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment other = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.SCHEDULED, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        other.setSlotOrder(2);
        other.setDefenseStartTime(at(8, 0));
        other.setDefenseEndTime(at(9, 0));
        ScheduleDefenseSlotRequest req = request(2, at(10, 0), at(10, 45), "Phòng 302");
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, other));

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.DEFENSE_SLOT_ORDER_DUPLICATE,
                "Ca số 2 đã được xếp cho sinh viên khác trong Hội đồng");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức is ready for defense. Student Trần Thị Mai already has slot 1 from 08:00 to 09:00 on 10/12/2026",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 2, defenseStartTime: 08:59 10/12/2026, defenseEndTime: 09:30 10/12/2026, room: \"Phòng 302\"}",
            exception = "Ca bảo vệ bị chồng lấn với ca số 1 (08:00 10/12/2026 - 09:00 10/12/2026)")
    void UTC030_scheduleDefenseSlot_overlapOtherSlot_throwAppException() {
        Account maiAccount = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        DefenseAssignment other = assignmentOf(101L, 201L, "2251172500", maiAccount,
                DefenseStatus.SCHEDULED, ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        other.setSlotOrder(1);
        other.setDefenseStartTime(at(8, 0));
        other.setDefenseEndTime(at(9, 0));
        ScheduleDefenseSlotRequest req = request(2, at(8, 59), at(9, 30), "Phòng 302");
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, other));

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req),
                ErrorCode.DEFENSE_SLOT_OVERLAP,
                "Ca bảo vệ bị chồng lấn với ca số 1 (08:00 10/12/2026 - 09:00 10/12/2026)");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published but has no default location, and its milestone covers December 2026. The viewer is the chairperson. Student Lê Trung Đức is ready for defense. No other slot exists",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, defenseStartTime: 08:00 10/12/2026, defenseEndTime: 08:45 10/12/2026, room: \"  \"}",
            exception = "Chưa nhập phòng bảo vệ và Hội đồng chưa có địa điểm mặc định")
    void UTC031_scheduleDefenseSlot_noRoomAndNoLocation_throwAppException() {
        council.setLocation(null);
        ScheduleDefenseSlotRequest req = request(1, at(8, 0), at(8, 45), "  ");
        stubScheduleUpToDeadline();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), req), ErrorCode.DEFENSE_ROOM_REQUIRED);
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(anyString(), any());
    }

    // ===== unscheduleDefenseSlot =====

    // unscheduleDefenseSlot(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "unscheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức (2251172489) has slot 1 from 08:00 to 08:45 in Phòng 302 and the council has not created any defense grading sheet for this student",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            returns = "The slot of student Lê Trung Đức is removed (slot number, time, room and scheduler are cleared) and the student goes back to \"Đủ điều kiện bảo vệ\"",
            log = "Student: \"Lịch bảo vệ đồ án của bạn tại Hội đồng HD01 đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ.\"")
    void UTC032_unscheduleDefenseSlot_scheduledNoSheet_removeSlotAndNotify() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        assignment.setSlotOrder(1);
        assignment.setDefenseStartTime(at(8, 0));
        assignment.setDefenseEndTime(at(8, 45));
        assignment.setRoom("Phòng 302");
        assignment.setScheduledBy(me);
        assignment.setScheduledAt(LocalDateTime.now());
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(assignmentRepository.existsCouncilSheetByTopicId(200L)).willReturn(false);

        service.unscheduleDefenseSlot(assignment.getPublicId());

        verify(councilPermissionService).requirePermission(eq(council), eq(me), eq(CREATE_SLOT));
        verify(assignmentRepository).save(assignment);
        assertThat(assignment.getSlotOrder()).isNull();
        assertThat(assignment.getDefenseStartTime()).isNull();
        assertThat(assignment.getDefenseEndTime()).isNull();
        assertThat(assignment.getRoom()).isNull();
        assertThat(assignment.getScheduledBy()).isNull();
        assertThat(assignment.getScheduledAt()).isNull();
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.READY_FOR_DEFENSE);
        verify(notificationService).pushNotification(eq(
                "Lịch bảo vệ đồ án của bạn tại Hội đồng HD01 đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "No student assignment matches the given identifier",
            input = "defenseAssignmentPublicId = non-existent student assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC033_unscheduleDefenseSlot_assignmentNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.unscheduleDefenseSlot(missing), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a slot in council HD01. The logged-in account has no lecturer profile",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC034_unscheduleDefenseSlot_teacherNotFound_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertAppError(() -> service.unscheduleDefenseSlot(assignment.getPublicId()), ErrorCode.TEACHER_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a slot in council HD01. The viewer's role in the council does not have the right to arrange defense slots",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            exception = "Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này")
    void UTC035_unscheduleDefenseSlot_noPermission_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, CREATE_SLOT))
                .willThrow(new AppException(ErrorCode.COUNCIL_PERMISSION_DENIED));

        assertAppError(() -> service.unscheduleDefenseSlot(assignment.getPublicId()), ErrorCode.COUNCIL_PERMISSION_DENIED);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is ready for defense but has no slot yet",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            exception = "Sinh viên chưa được xếp ca bảo vệ")
    void UTC036_unscheduleDefenseSlot_notScheduled_throwAppException() {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.unscheduleDefenseSlot(assignment.getPublicId()), ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED);
        verify(assignmentRepository, never()).existsCouncilSheetByTopicId(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức has slot 1 from 08:00 to 08:45, and the council has already created a defense grading sheet for this student",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            exception = "Hội đồng đã phát sinh phiếu chấm bảo vệ cho sinh viên này, không thể gỡ ca bảo vệ")
    void UTC037_unscheduleDefenseSlot_councilSheetExists_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        assignment.setSlotOrder(1);
        assignment.setDefenseStartTime(at(8, 0));
        assignment.setDefenseEndTime(at(8, 45));
        assignment.setRoom("Phòng 302");
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(assignmentRepository.existsCouncilSheetByTopicId(200L)).willReturn(true);

        assertAppError(() -> service.unscheduleDefenseSlot(assignment.getPublicId()),
                ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE,
                "Hội đồng đã phát sinh phiếu chấm bảo vệ cho sinh viên này, không thể gỡ ca bảo vệ");
        verify(assignmentRepository, never()).save(any());
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
        verify(notificationService, never()).pushNotification(anyString(), any());
    }
}
