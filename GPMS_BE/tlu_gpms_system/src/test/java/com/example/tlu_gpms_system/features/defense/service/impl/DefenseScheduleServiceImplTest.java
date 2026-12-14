package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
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
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionAutoRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionUpdateRequest;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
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

import static org.mockito.Mockito.lenient;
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
import static org.mockito.Mockito.verifyNoInteractions;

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
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks DefenseScheduleServiceImpl service;

    private Account myAccount;
    private Teacher me;
    private DefenseCouncil council;
    private DefenseCouncilMember myMembership;
    private SemesterDeadline deadline;
    // Mốc GVPB_NOP_NHAN_XET (thời gian phản biện): mặc định đã kết thúc nên được phân ca
    private SemesterDeadline reviewDeadline;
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

        // Thời gian phản biện đã kết thúc từ hôm qua: các test phân ca cũ không bị ràng buộc mới chặn
        reviewDeadline = SemesterDeadline.builder()
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusDays(1))
                .build();
        lenient().when(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).thenReturn(Optional.of(reviewDeadline));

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

    /** Yêu cầu xếp vào 1 ca có đúng khung giờ này (giờ bảo vệ của sinh viên lấy theo ca). */
    private ScheduleDefenseSlotRequest request(int slotOrder, LocalDateTime start, LocalDateTime end, String room) {
        DefenseSession session = DefenseSession.builder().id(900L + slotOrder).council(council).name("Ca " + slotOrder)
                .sessionDate(start.toLocalDate()).startTime(start.toLocalTime()).endTime(end.toLocalTime()).build();
        lenient().when(sessionRepository.findByPublicId(session.getPublicId())).thenReturn(Optional.of(session));
        return ScheduleDefenseSlotRequest.builder()
                .slotOrder(slotOrder).room(room).sessionPublicId(session.getPublicId()).build();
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

    /** Dựng đến bước kiểm tra ca (sinh viên hợp lệ, Hội đồng đã công bố). */
    private void stubScheduleUpToDeadline() {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();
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

    // ===== Sinh viên cùng ca dùng chung giờ =====

    private DefenseSession sessionOf(long id, String name, int startHour, int endHour) {
        return DefenseSession.builder().id(id).council(council).name(name)
                .sessionDate(at(startHour, 0).toLocalDate())
                .startTime(at(startHour, 0).toLocalTime()).endTime(at(endHour, 0).toLocalTime()).build();
    }

    private DefenseAssignment otherStudent(String code, String first, String last) {
        Account account = Account.builder().id(90L).firstName(first).lastName(last).build();
        return assignmentOf(101L, 201L, code, account, DefenseStatus.READY_FOR_DEFENSE,
                ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
    }

    private void scheduleInto(DefenseAssignment a, DefenseSession session, int slotOrder) {
        a.setDefenseStatus(DefenseStatus.SCHEDULED);
        a.setDefenseSession(session);
        a.setSlotOrder(slotOrder);
        a.setDefenseStartTime(session.getSessionDate().atTime(session.getStartTime()));
        a.setDefenseEndTime(session.getSessionDate().atTime(session.getEndTime()));
        a.setRoom("Phòng 301");
    }

    private void stubSession(DefenseSession session) {
        given(sessionRepository.findByPublicId(session.getPublicId())).willReturn(Optional.of(session));
    }

    private ScheduleDefenseSlotRequest intoSession(int slotOrder, DefenseSession session) {
        return ScheduleDefenseSlotRequest.builder().slotOrder(slotOrder).sessionPublicId(session.getPublicId())
                // giờ client gửi phải bị bỏ qua
                .defenseStartTime(at(15, 0)).defenseEndTime(at(16, 0)).build();
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "scheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Trần Thị Mai is already in session Ca 1 (08:00 - 10:00)",
            input = "schedule Lê Trung Đức into Ca 1, the client also sends 15:00 - 16:00",
            returns = "Both students share 08:00 - 10:00; the time sent by the client is ignored")
    void UTC038_scheduleDefenseSlot_sameSession_shareSessionTime() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, ca1, 1);
        stubScheduleUpToDeadline();
        stubSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));

        service.scheduleDefenseSlot(assignment.getPublicId(), intoSession(2, ca1));

        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(10, 0));
        assertThat(assignment.getDefenseSession()).isSameAs(ca1);
        verify(assignmentRepository).save(assignment);
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Student Lê Trung Đức is not in any session",
            input = "request without a session",
            exception = "Vui lòng chọn ca bảo vệ cho sinh viên")
    void UTC039_scheduleDefenseSlot_noSession_throwAppException() {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(),
                ScheduleDefenseSlotRequest.builder().slotOrder(1).defenseStartTime(at(8, 0))
                        .defenseEndTime(at(9, 0)).build()), ErrorCode.DEFENSE_SESSION_REQUIRED);

        verify(assignmentRepository, never()).save(any());
    }

    // ===== createDefenseSession: các ca không chồng giờ =====

    private void stubCouncilForSessions(DefenseSession... existing) {
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L))
                .willReturn(List.of(existing));
    }

    private DefenseSessionRequest newSessionRequest(String name, int startHour, int endHour) {
        return DefenseSessionRequest.builder().name(name).sessionDate(at(startHour, 0).toLocalDate())
                .startTime(at(startHour, 0).toLocalTime()).endTime(at(endHour, 0).toLocalTime()).build();
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Session Ca 1 is 08:00 - 10:00",
            input = "new session 09:00 - 11:00",
            exception = "Ca \"Ca 2\" overlaps Ca \"Ca 1\"")
    void UTC040_createDefenseSession_overlap_throwAppException() {
        stubCouncilForSessions(sessionOf(1L, "Ca 1", 8, 10));

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 2", 9, 11)),
                ErrorCode.DEFENSE_SESSION_OVERLAP);

        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "createDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Session Ca 1 is 08:00 - 10:00",
            input = "new session 10:00 - 12:00",
            returns = "A session starting when the previous one ends is created")
    void UTC041_createDefenseSession_backToBack_saved() {
        stubCouncilForSessions(sessionOf(1L, "Ca 1", 8, 10));

        service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 2", 10, 12));

        verify(sessionRepository).save(any(DefenseSession.class));
    }

    // ===== createDefenseSessionsWithStudents =====

    private DefenseSessionAutoRequest.Item item(DefenseSessionRequest session, DefenseAssignment... students) {
        return DefenseSessionAutoRequest.Item.builder().session(session)
                .defenseAssignmentPublicIds(java.util.Arrays.stream(students)
                        .map(DefenseAssignment::getPublicId).toList())
                .build();
    }

    private DefenseSessionAutoRequest autoRequest(DefenseSessionAutoRequest.Item... items) {
        return DefenseSessionAutoRequest.builder().sessions(List.of(items)).build();
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "createDefenseSessionsWithStudents", type = Type.NORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Two eligible students without a session; the council has one member",
            input = "Ca 1 (08:00 - 10:00) with Lê Trung Đức, Ca 2 (10:00 - 12:00) with Trần Thị Mai",
            returns = "Both sessions are created, students get the session time and slot orders 1 and 2; the member gets one summary notification")
    void UTC042_createDefenseSessionsWithStudents_twoSessions_saveAll() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));
        given(sessionRepository.save(any(DefenseSession.class))).willAnswer(i -> i.getArgument(0));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(myMembership));

        int count = service.createDefenseSessionsWithStudents(council.getPublicId(), autoRequest(
                item(newSessionRequest("Ca 1", 8, 10), assignment), item(newSessionRequest("Ca 2", 10, 12), mai)));

        assertThat(count).isEqualTo(2);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 0));
        assertThat(assignment.getSlotOrder()).isEqualTo(1);
        assertThat(mai.getDefenseStartTime()).isEqualTo(at(10, 0));
        assertThat(mai.getSlotOrder()).isEqualTo(2);
        assertThat(mai.getRoom()).isEqualTo("Phòng 301");
        verify(defenseLockService).lockSemesterForCouncilUpdate(council.getPublicId());
        verify(notificationService).pushNotification(
                "Hội đồng HD01: đã tạo 2 ca bảo vệ và xếp lịch cho 2 sinh viên.", myAccount);
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. The second student in the request already has a defense slot",
            input = "Ca 1 with Lê Trung Đức, Ca 2 with the scheduled student",
            exception = "The student is not eligible; no session and no slot is saved")
    void UTC043_createDefenseSessionsWithStudents_oneInvalid_saveNothing() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, sessionOf(1L, "Ca cũ", 13, 14), 1);
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(), autoRequest(
                        item(newSessionRequest("Ca 1", 8, 10), assignment), item(newSessionRequest("Ca 2", 10, 12), mai))),
                ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);

        assertThat(assignment.getDefenseStartTime()).isNull();
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. The two requested sessions overlap",
            input = "Ca 1 08:00 - 10:00 and Ca 2 09:00 - 11:00",
            exception = "The sessions overlap; nothing is saved")
    void UTC044_createDefenseSessionsWithStudents_sessionsOverlap_saveNothing() {
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(), autoRequest(
                        item(newSessionRequest("Ca 1", 8, 10), assignment), item(newSessionRequest("Ca 2", 9, 11)))),
                ErrorCode.DEFENSE_SESSION_OVERLAP);

        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC045", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. The room is already used by another council at that time",
            input = "Ca 1 with Lê Trung Đức",
            exception = "Room conflict; nothing is saved")
    void UTC045_createDefenseSessionsWithStudents_roomConflict_saveNothing() {
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        org.mockito.Mockito.doThrow(new AppException(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT))
                .when(scheduleGuardService).requireNoCrossCouncilConflict(council, at(8, 0), at(10, 0), "Phòng 301");

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 8, 10), assignment))), ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT);

        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "createDefenseSessionsWithStudents", type = Type.NORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Trần Thị Mai is scheduled 08:00 - 10:00 in room 402 with slot order 5 but belongs to no session, and the council has no grading sheet for her",
            input = "create Ca 1 (09:00 - 11:00) with Trần Thị Mai (overlaps her own old time)",
            returns = "Her old time is overwritten with the session time; her slot order and room are kept")
    void UTC056_createDefenseSessionsWithStudents_studentWithoutSession_overwriteTime() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, sessionOf(9L, "Ca cũ", 8, 10), 5);
        mai.setDefenseSession(null);
        mai.setRoom("402");
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(mai));
        given(sessionRepository.save(any(DefenseSession.class))).willAnswer(call -> call.getArgument(0));

        int count = service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 9, 11), mai)));

        assertThat(count).isEqualTo(1);
        assertThat(mai.getDefenseStartTime()).isEqualTo(at(9, 0));
        assertThat(mai.getDefenseEndTime()).isEqualTo(at(11, 0));
        assertThat(mai.getDefenseSession().getName()).isEqualTo("Ca 1");
        assertThat(mai.getSlotOrder()).isEqualTo(5);
        assertThat(mai.getRoom()).isEqualTo("402");
        verify(scheduleGuardService).requireNoCrossCouncilConflict(council, at(9, 0), at(11, 0), "402");
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Trần Thị Mai has a time but no session, and the council already has a grading sheet for her",
            input = "create a session with Trần Thị Mai",
            exception = "A graded student keeps the old time")
    void UTC057_createDefenseSessionsWithStudents_gradedStudentWithoutSession_saveNothing() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, sessionOf(9L, "Ca cũ", 8, 10), 5);
        mai.setDefenseSession(null);
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(mai));
        given(assignmentRepository.existsCouncilSheetByTopicId(201L)).willReturn(true);

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 13, 15), mai))), ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);

        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
        assertThat(mai.getDefenseStartTime()).isEqualTo(at(8, 0));
    }

    // ===== updateDefenseSession =====

    /** Dựng đến bước đọc ca cần sửa (khóa, quyền, Hội đồng đã công bố). */
    private void stubEditSession(DefenseSession session) {
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();
        stubSession(session);
    }

    private void updateSession(DefenseSession session, DefenseSessionRequest request) {
        updateSession(session, request, snapshotOf(session));
    }

    private void updateSession(DefenseSession session, DefenseSessionRequest request, DefenseSessionRequest original) {
        service.updateDefenseSession(council.getPublicId(), session.getPublicId(),
                DefenseSessionUpdateRequest.builder().session(request).original(original).build());
    }

    private DefenseSessionRequest snapshotOf(DefenseSession session) {
        return DefenseSessionRequest.builder().name(session.getName()).sessionDate(session.getSessionDate())
                .startTime(session.getStartTime()).endTime(session.getEndTime()).build();
    }

    private void assertNothingSaved() {
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(anyString(), any());
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "updateDefenseSession", type = Type.NORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Lê Trung Đức and Trần Thị Mai are in session Ca 1 (08:00 - 10:00); the council has one member",
            input = "change Ca 1 to 09:00 - 11:00 (overlaps its own old time)",
            returns = "The session and both students move to 09:00 - 11:00; each student and the council member are notified")
    void UTC046_updateDefenseSession_newTime_moveAllStudents() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(assignment, ca1, 1);
        scheduleInto(mai, ca1, 2);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(ca1));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(myMembership));

        updateSession(ca1, newSessionRequest("Ca 1", 9, 11));

        assertThat(ca1.getStartTime()).isEqualTo(at(9, 0).toLocalTime());
        assertThat(ca1.getEndTime()).isEqualTo(at(11, 0).toLocalTime());
        assertThat(List.of(assignment, mai)).allSatisfy(a -> {
            assertThat(a.getDefenseStartTime()).isEqualTo(at(9, 0));
            assertThat(a.getDefenseEndTime()).isEqualTo(at(11, 0));
        });
        assertThat(mai.getSlotOrder()).isEqualTo(2);
        verify(sessionRepository).save(ca1);
        verify(scheduleGuardService).requireNoCrossCouncilConflict(council, at(9, 0), at(11, 0), "Phòng 301");
        verify(notificationService, times(3)).pushNotification(anyString(), any());
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "updateDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Session Ca 1 (08:00 - 10:00) has a student who has already defended",
            input = "rename Ca 1 to Ca sáng, same date and time",
            returns = "Only the name changes; students are not touched and nobody is notified")
    void UTC047_updateDefenseSession_renameOnly_keepStudents() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        stubEditSession(ca1);

        updateSession(ca1, newSessionRequest("  Ca sáng ", 8, 10));

        assertThat(ca1.getName()).isEqualTo("Ca sáng");
        verify(sessionRepository).save(ca1);
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(anyString(), any());
    }

    @Test
    @UnitTestCase(id = "UTC048", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Lê Trung Đức in session Ca 1 has completed the defense",
            input = "change Ca 1 to 09:00 - 11:00",
            exception = "A session with a defended student cannot change its time")
    void UTC048_updateDefenseSession_completedStudent_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        scheduleInto(assignment, ca1, 1);
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)),
                ErrorCode.DEFENSE_SESSION_CANNOT_EDIT);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. The council already has a grading sheet for Lê Trung Đức in session Ca 1",
            input = "change Ca 1 to 09:00 - 11:00",
            exception = "A session with a graded student cannot change its time")
    void UTC049_updateDefenseSession_councilSheetExists_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        scheduleInto(assignment, ca1, 1);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(assignmentRepository.existsCouncilSheetByTopicId(200L)).willReturn(true);

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)),
                ErrorCode.DEFENSE_SESSION_CANNOT_EDIT);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Sessions Ca 1 (08:00 - 10:00) and Ca 2 (10:00 - 12:00)",
            input = "change Ca 1 to 09:00 - 11:00",
            exception = "Ca \"Ca 1\" overlaps Ca \"Ca 2\"")
    void UTC050_updateDefenseSession_overlapOtherSession_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseSession ca2 = sessionOf(2L, "Ca 2", 10, 12);
        stubEditSession(ca1);
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L))
                .willReturn(List.of(ca1, ca2));

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)),
                ErrorCode.DEFENSE_SESSION_OVERLAP);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Trần Thị Mai is scheduled 10:00 - 12:00 without a session",
            input = "change Ca 1 to 09:00 - 11:00",
            exception = "The session overlaps a student scheduled outside it")
    void UTC051_updateDefenseSession_overlapStudentOutsideSession_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, sessionOf(9L, "Ca cũ", 10, 12), 2);
        mai.setDefenseSession(null);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(mai));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(ca1));

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)), ErrorCode.DEFENSE_SLOT_OVERLAP);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Lê Trung Đức is in session Ca 1; another council uses Phòng 301 at the new time",
            input = "change Ca 1 to 09:00 - 11:00",
            exception = "The room is used by another council")
    void UTC052_updateDefenseSession_roomConflict_saveNothing() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        scheduleInto(assignment, ca1, 1);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(ca1));
        org.mockito.Mockito.doThrow(new AppException(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT))
                .when(scheduleGuardService).requireNoCrossCouncilConflict(council, at(9, 0), at(11, 0), "Phòng 301");

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)),
                ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT);

        assertNothingSaved();
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 0));
        assertThat(ca1.getStartTime()).isEqualTo(at(8, 0).toLocalTime());
    }

    @Test
    @UnitTestCase(id = "UTC053", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Sessions Ca 1 and Ca 2",
            input = "rename Ca 1 to Ca 2",
            exception = "The session name already exists")
    void UTC053_updateDefenseSession_duplicateName_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        stubEditSession(ca1);
        given(sessionRepository.existsByCouncilIdAndNameIgnoreCase(1L, "Ca 2")).willReturn(true);

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 2", 8, 10)),
                ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Session Ca X belongs to another council",
            input = "edit Ca X through council HD01",
            exception = "The session does not belong to the council")
    void UTC054_updateDefenseSession_sessionOfOtherCouncil_throwAppException() {
        DefenseSession other = sessionOf(3L, "Ca X", 8, 10);
        other.setCouncil(DefenseCouncil.builder().id(2L).code("HD02").build());
        stubEditSession(other);

        assertAppError(() -> updateSession(other, newSessionRequest("Ca X", 9, 11)),
                ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "updateDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The defense milestone is 01/12 - 31/12/2026. Session Ca 1 (08:00 - 10:00)",
            input = "change Ca 1 to 11:00 - 11:00",
            exception = "The start time must be before the end time")
    void UTC055_updateDefenseSession_startNotBeforeEnd_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        stubEditSession(ca1);

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 11, 11)),
                ErrorCode.DEFENSE_SESSION_TIME_INVALID);

        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 is published. Ca 1 was 08:00 - 10:00 when the viewer opened the form; another user has since moved it to 13:00 - 15:00",
            input = "rename to Ca sáng, still sending 08:00 - 10:00",
            exception = "The session was changed by someone else, nothing is overwritten")
    void UTC058_updateDefenseSession_changedByOtherUser_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 13, 15);
        stubEditSession(ca1);

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca sáng", 8, 10), newSessionRequest("Ca 1", 8, 10)),
                ErrorCode.DEFENSE_SESSION_CHANGED);

        assertNothingSaved();
        assertThat(ca1.getName()).isEqualTo("Ca 1");
        assertThat(ca1.getStartTime()).isEqualTo(at(13, 0).toLocalTime());
    }

    // ===== Bổ sung độ bao phủ =====

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC059", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is published, the viewer is its chairperson and the milestone is set. Session Ca 1 (08:00 - 10:00) contains student Lê Trung Đức, scheduled as slot 1 by a lecturer whose account information is missing; session Ca 2 (10:00 - 12:00) has no student",
            input = "councilPublicId = council HD01",
            returns = "Both sessions are listed in order: Ca 1 with 1 student and Ca 2 with 0 students. Student Lê Trung Đức belongs to Ca 1 and the scheduler name is empty")
    void UTC059_getCouncilDefenseSchedule_withSessions_countStudentsPerSession() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseSession ca2 = sessionOf(2L, "Ca 2", 10, 12);
        scheduleInto(assignment, ca1, 1);
        assignment.setScheduledBy(Teacher.builder().id(30L).build());
        UUID councilId = council.getPublicId();
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(assignment));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(ca1, ca2));

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.getSessions()).extracting(s -> s.getName() + ":" + s.getStudentCount())
                .containsExactly("Ca 1:1", "Ca 2:0");
        assertThat(result.getSessions().get(0).getSessionPublicId()).isEqualTo(ca1.getPublicId());
        assertThat(result.getSessions().get(0).getStartTime()).isEqualTo(at(8, 0).toLocalTime());
        assertThat(result.getSessions().get(0).getEndTime()).isEqualTo(at(10, 0).toLocalTime());
        assertThat(result.getSessions().get(0).getSessionDate()).isEqualTo(at(8, 0).toLocalDate());
        DefenseSlotResponse slot = slotOf(result, assignment.getPublicId());
        assertThat(slot.getSessionPublicId()).isEqualTo(ca1.getPublicId());
        assertThat(slot.getScheduledByName()).isEmpty();
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest req)
    @Test
    @UnitTestCase(id = "UTC060", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. Student Lê Trung Đức is ready for defense. Session Ca X belongs to another council HD02",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, sessionPublicId: session Ca X of council HD02}",
            exception = "Ca bảo vệ không thuộc Hội đồng của sinh viên")
    void UTC060_scheduleDefenseSlot_sessionOfOtherCouncil_throwAppException() {
        DefenseSession other = sessionOf(3L, "Ca X", 8, 10);
        other.setCouncil(DefenseCouncil.builder().id(2L).code("HD02").build());
        stubScheduleUpToDeadline();
        stubSession(other);

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(), intoSession(1, other)),
                ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);
        verify(assignmentRepository, never()).save(any());
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest req)
    @Test
    @UnitTestCase(id = "UTC061", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 has not been published yet (\"Nháp\"); Giảng viên Nguyễn Văn Hùng may arrange defense slots",
            input = "councilPublicId = council HD01\n" +
                    "req = {name: \"Ca 1\", sessionDate: 10/12/2026, startTime: 08:00, endTime: 10:00}",
            exception = "Hội đồng chưa được công bố")
    void UTC061_createDefenseSession_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 1", 8, 10)),
                ErrorCode.COUNCIL_NOT_PUBLISHED);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "createDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The council has no session yet",
            input = "councilPublicId = council HD01\n" +
                    "req = {name: \"Ca 1\", sessionDate: 10/12/2026, startTime: 10:00, endTime: 10:00}",
            exception = "Giờ bắt đầu ca bảo vệ phải trước giờ kết thúc")
    void UTC062_createDefenseSession_startEqualsEnd_throwAppException() {
        stubCouncilForSessions();

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 1", 10, 10)),
                ErrorCode.DEFENSE_SESSION_TIME_INVALID);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC063", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. A session named \"ca 1\" already exists in the council",
            input = "councilPublicId = council HD01\n" +
                    "req = {name: \"  Ca 1 \", sessionDate: 10/12/2026, startTime: 13:00, endTime: 15:00}",
            exception = "Tên ca bảo vệ đã tồn tại trong Hội đồng")
    void UTC063_createDefenseSession_duplicateName_throwAppException() {
        stubCouncilForSessions();
        given(sessionRepository.existsByCouncilIdAndNameIgnoreCase(1L, "Ca 1")).willReturn(true);

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("  Ca 1 ", 13, 15)),
                ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);
        verify(sessionRepository, never()).save(any());
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest req)
    @Test
    @UnitTestCase(id = "UTC064", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 has not been published yet (\"Nháp\"); Giảng viên Nguyễn Văn Hùng may arrange defense slots",
            input = "councilPublicId = council HD01\n" +
                    "req = {sessions: [{session: Ca 1 08:00 - 10:00 on 10/12/2026, students: [Lê Trung Đức]}]}",
            exception = "Hội đồng chưa được công bố")
    void UTC064_createDefenseSessionsWithStudents_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 8, 10), assignment))), ErrorCode.COUNCIL_NOT_PUBLISHED);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. Student Trần Thị Mai is not assigned to council HD01",
            input = "councilPublicId = council HD01\n" +
                    "req = {sessions: [{session: Ca 1 08:00 - 10:00 on 10/12/2026, students: [Trần Thị Mai]}]}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC065_createDefenseSessionsWithStudents_studentNotInCouncil_throwAppException() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 8, 10), mai))), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC066", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. Student Trần Thị Mai (2251172500) is already scheduled 09:00 - 10:00 without a session; student Lê Trung Đức is ready for defense",
            input = "councilPublicId = council HD01\n" +
                    "req = {sessions: [{session: Ca 2 08:00 - 10:00 on 10/12/2026, students: [Lê Trung Đức]}]}",
            exception = "Ca \"Ca 2\" bị chồng giờ với sinh viên Trần Thị Mai (2251172500) đã được xếp (09:00 10/12/2026 - 10:00 10/12/2026)")
    void UTC066_createDefenseSessionsWithStudents_overlapScheduledStudent_saveNothing() {
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        mai.setDefenseStatus(DefenseStatus.SCHEDULED);
        mai.setSlotOrder(1);
        mai.setDefenseStartTime(at(9, 0));
        mai.setDefenseEndTime(at(10, 0));
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                        autoRequest(item(newSessionRequest("Ca 2", 8, 10), assignment))), ErrorCode.DEFENSE_SLOT_OVERLAP,
                "Ca \"Ca 2\" bị chồng giờ với sinh viên Trần Thị Mai (2251172500) đã được xếp (09:00 10/12/2026 - 10:00 10/12/2026)");
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published but has no default location; Giảng viên Nguyễn Văn Hùng may arrange defense slots. Student Lê Trung Đức is ready for defense and has no room",
            input = "councilPublicId = council HD01\n" +
                    "req = {sessions: [{session: Ca 1 08:00 - 10:00 on 10/12/2026, students: [Lê Trung Đức]}]}",
            exception = "Chưa nhập phòng bảo vệ và Hội đồng chưa có địa điểm mặc định")
    void UTC067_createDefenseSessionsWithStudents_noRoom_throwAppException() {
        council.setLocation("   ");
        stubCouncilForSessions();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));

        assertAppError(() -> service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 8, 10), assignment))), ErrorCode.DEFENSE_ROOM_REQUIRED);
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC068", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 has not been published yet (\"Nháp\"); Giảng viên Nguyễn Văn Hùng may arrange defense slots. Session Ca 1 is 08:00 - 10:00",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session Ca 1\n" +
                    "request = {session: Ca 1 09:00 - 11:00 on 10/12/2026, original: Ca 1 08:00 - 10:00 on 10/12/2026}",
            exception = "Hội đồng chưa được công bố")
    void UTC068_updateDefenseSession_councilNotPublished_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        council.setStatus(CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> updateSession(ca1, newSessionRequest("Ca 1", 9, 11)), ErrorCode.COUNCIL_NOT_PUBLISHED);
        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC069", method = "updateDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 (07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. Session Ca 1 (08:00 - 10:00) has no student yet",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session Ca 1\n" +
                    "request = {session: Ca 1 13:00 - 15:00 on 10/12/2026, original: Ca 1 08:00 - 10:00 on 10/12/2026}",
            returns = "The session moves to 13:00 - 15:00; no student is changed and nobody is notified")
    void UTC069_updateDefenseSession_emptySessionNewTime_saveSessionOnly() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        stubEditSession(ca1);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(ca1));

        updateSession(ca1, newSessionRequest("Ca 1", 13, 15));

        assertThat(ca1.getStartTime()).isEqualTo(at(13, 0).toLocalTime());
        assertThat(ca1.getEndTime()).isEqualTo(at(15, 0).toLocalTime());
        verify(sessionRepository).save(ca1);
        verify(assignmentRepository, never()).save(any());
        verifyNoInteractions(scheduleGuardService, notificationService, memberRepository);
    }

    // ===== deleteDefenseSession =====

    private void stubDeleteSession(DefenseSession session, DefenseAssignment... inCouncil) {
        given(sessionRepository.findByPublicId(session.getPublicId())).willReturn(Optional.of(session));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(inCouncil));
    }

    // deleteDefenseSession(UUID sessionPublicId)
    @Test
    @UnitTestCase(id = "UTC070", method = "deleteDefenseSession", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng may arrange defense slots of council HD01. Session Ca 1 contains student Lê Trung Đức (scheduled, no council sheet) and student Trần Thị Mai (attached to the session but not scheduled); student Phạm Hà is in session Ca 2",
            input = "sessionPublicId = session Ca 1",
            returns = "Lê Trung Đức is returned to \"Sẵn sàng bảo vệ\" without slot, time, room or session; Trần Thị Mai is only detached from the session; Phạm Hà is not touched; session Ca 1 is deleted",
            log = "Student Lê Trung Đức: \"Lịch bảo vệ đồ án của bạn tại Hội đồng HD01 đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ.\"")
    void UTC070_deleteDefenseSession_withStudents_unscheduleAndDelete() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        DefenseSession ca2 = sessionOf(2L, "Ca 2", 10, 12);
        scheduleInto(assignment, ca1, 1);
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        mai.setDefenseSession(ca1);
        Account haAccount = Account.builder().id(91L).firstName("Phạm").lastName("Hà").build();
        DefenseAssignment ha = assignmentOf(102L, 202L, "2251172501", haAccount, DefenseStatus.READY_FOR_DEFENSE,
                ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        scheduleInto(ha, ca2, 2);
        DefenseAssignment unassigned = assignmentOf(103L, 203L, "2251172502", null, DefenseStatus.READY_FOR_DEFENSE,
                ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        stubDeleteSession(ca1, assignment, mai, ha, unassigned);
        given(assignmentRepository.existsCouncilSheetByTopicId(200L)).willReturn(false);
        given(assignmentRepository.existsCouncilSheetByTopicId(201L)).willReturn(false);

        service.deleteDefenseSession(ca1.getPublicId());

        verify(defenseLockService).lockCouncilWithAssignmentsBySession(ca1.getPublicId());
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.READY_FOR_DEFENSE);
        assertThat(assignment.getSlotOrder()).isNull();
        assertThat(assignment.getDefenseStartTime()).isNull();
        assertThat(assignment.getDefenseEndTime()).isNull();
        assertThat(assignment.getRoom()).isNull();
        assertThat(assignment.getDefenseSession()).isNull();
        assertThat(mai.getDefenseSession()).isNull();
        assertThat(mai.getDefenseStatus()).isEqualTo(DefenseStatus.READY_FOR_DEFENSE);
        assertThat(ha.getDefenseSession()).isSameAs(ca2);
        verify(assignmentRepository).save(assignment);
        verify(assignmentRepository).save(mai);
        verify(assignmentRepository, never()).save(ha);
        verify(assignmentRepository).flush();
        verify(sessionRepository).delete(ca1);
        verify(notificationService).pushNotification(eq(
                "Lịch bảo vệ đồ án của bạn tại Hội đồng HD01 đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC071", method = "deleteDefenseSession", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng may arrange defense slots of council HD01. Student Lê Trung Đức in session Ca 1 has completed the defense",
            input = "sessionPublicId = session Ca 1",
            exception = "Không thể xóa ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ")
    void UTC071_deleteDefenseSession_completedStudent_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        scheduleInto(assignment, ca1, 1);
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        stubDeleteSession(ca1, assignment);

        assertAppError(() -> service.deleteDefenseSession(ca1.getPublicId()), ErrorCode.DEFENSE_SESSION_CANNOT_DELETE);
        verify(sessionRepository, never()).delete(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "deleteDefenseSession", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng may arrange defense slots of council HD01. Student Lê Trung Đức in session Ca 1 is scheduled and a council member has already created a scoring sheet for him",
            input = "sessionPublicId = session Ca 1",
            exception = "Không thể xóa ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ")
    void UTC072_deleteDefenseSession_councilSheetExists_throwAppException() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        scheduleInto(assignment, ca1, 1);
        stubDeleteSession(ca1, assignment);
        given(assignmentRepository.existsCouncilSheetByTopicId(200L)).willReturn(true);

        assertAppError(() -> service.deleteDefenseSession(ca1.getPublicId()), ErrorCode.DEFENSE_SESSION_CANNOT_DELETE);
        verify(sessionRepository, never()).delete(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC073", method = "deleteDefenseSession", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng may arrange defense slots of council HD01. Session Ca 1 has no student",
            input = "sessionPublicId = session Ca 1",
            returns = "Session Ca 1 is deleted; no student is changed and nobody is notified")
    void UTC073_deleteDefenseSession_emptySession_deleteOnly() {
        DefenseSession ca1 = sessionOf(1L, "Ca 1", 8, 10);
        stubDeleteSession(ca1, assignment);

        service.deleteDefenseSession(ca1.getPublicId());

        verify(sessionRepository).delete(ca1);
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(anyString(), any());
    }

    @Test
    @UnitTestCase(id = "UTC074", method = "deleteDefenseSession", type = Type.ABNORMAL,
            precondition = "No session matches the given identifier",
            input = "sessionPublicId = non-existent session identifier",
            exception = "Không tìm thấy ca bảo vệ")
    void UTC074_deleteDefenseSession_sessionNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(sessionRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.deleteDefenseSession(missing), ErrorCode.DEFENSE_SESSION_NOT_FOUND);
        verify(sessionRepository, never()).delete(any());
        verifyNoInteractions(councilPermissionService);
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "createDefenseSessionsWithStudents", type = Type.NORMAL,
            precondition = "Council HD01 (room Phòng 301, 07:00 - 17:00 on 10/12/2026) is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots; the council has one member. Student Trần Thị Mai is already scheduled in session Ca chiều (13:00 - 15:00); student Lê Trung Đức is ready for defense",
            input = "councilPublicId = council HD01\n" +
                    "req = {sessions: [{session: Ca 1 08:00 - 10:00 on 10/12/2026, students: [Lê Trung Đức]}]}",
            returns = "1: session Ca 1 is created and Lê Trung Đức gets 08:00 - 10:00 in Phòng 301 with slot order 2 because slot 1 is used by Trần Thị Mai; Trần Thị Mai is not changed",
            log = "Member: \"Hội đồng HD01: đã tạo 1 ca bảo vệ và xếp lịch cho 1 sinh viên.\"")
    void UTC075_createDefenseSessionsWithStudents_noOverlapWithScheduled_saveSession() {
        DefenseSession afternoon = sessionOf(5L, "Ca chiều", 13, 15);
        DefenseAssignment mai = otherStudent("2251172500", "Trần Thị", "Mai");
        scheduleInto(mai, afternoon, 1);
        stubCouncilForSessions(afternoon);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(assignment, mai));
        given(sessionRepository.save(any(DefenseSession.class))).willAnswer(i -> i.getArgument(0));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(myMembership));

        int count = service.createDefenseSessionsWithStudents(council.getPublicId(),
                autoRequest(item(newSessionRequest("Ca 1", 8, 10), assignment)));

        assertThat(count).isEqualTo(1);
        assertThat(assignment.getDefenseStartTime()).isEqualTo(at(8, 0));
        assertThat(assignment.getDefenseEndTime()).isEqualTo(at(10, 0));
        assertThat(assignment.getRoom()).isEqualTo("Phòng 301");
        assertThat(assignment.getSlotOrder()).isEqualTo(2);
        assertThat(mai.getDefenseStartTime()).isEqualTo(at(13, 0));
        verify(assignmentRepository, never()).save(mai);
        verify(notificationService).pushNotification(
                "Hội đồng HD01: đã tạo 1 ca bảo vệ và xếp lịch cho 1 sinh viên.", myAccount);
    }

    @Test
    @UnitTestCase(id = "UTC076", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. Student Lê Trung Đức is ready for defense. No session matches the chosen identifier",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {slotOrder: 1, sessionPublicId: non-existent session identifier}",
            exception = "Không tìm thấy ca bảo vệ")
    void UTC076_scheduleDefenseSlot_sessionNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        stubScheduleUpToDeadline();
        given(sessionRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.scheduleDefenseSlot(assignment.getPublicId(),
                ScheduleDefenseSlotRequest.builder().slotOrder(1).sessionPublicId(missing).build()),
                ErrorCode.DEFENSE_SESSION_NOT_FOUND);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. No session matches the given identifier",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = non-existent session identifier\n" +
                    "request = {session: Ca 1 09:00 - 11:00 on 10/12/2026, original: Ca 1 08:00 - 10:00 on 10/12/2026}",
            exception = "Không tìm thấy ca bảo vệ")
    void UTC077_updateDefenseSession_sessionNotFound_throwAppException() {
        DefenseSession ghost = sessionOf(9L, "Ca 1", 8, 10);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();
        given(sessionRepository.findByPublicId(ghost.getPublicId())).willReturn(Optional.empty());

        assertAppError(() -> updateSession(ghost, newSessionRequest("Ca 1", 9, 11)), ErrorCode.DEFENSE_SESSION_NOT_FOUND);
        assertNothingSaved();
    }

    @Test
    @UnitTestCase(id = "UTC078", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "No council matches the given identifier",
            input = "councilPublicId = non-existent council identifier\n" +
                    "req = {name: \"Ca 1\", sessionDate: 10/12/2026, startTime: 08:00, endTime: 10:00}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC078_createDefenseSession_councilNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(councilRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.createDefenseSession(missing, newSessionRequest("Ca 1", 8, 10)),
                ErrorCode.COUNCIL_NOT_FOUND);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC079", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. The defense organization milestone is set. The examiner review period (GVPB_NOP_NHAN_XET) ends tomorrow. Student Lê Trung Đức (2251172489) is ready for defense",
            input = "councilPublicId = council HD01",
            returns = "Scheduling is not allowed because \"Chưa hết thời gian phản biện, chưa thể phân ca bảo vệ\". reviewEndAt is the end of the review period. Student Lê Trung Đức cannot be scheduled")
    void UTC079_getCouncilDefenseSchedule_reviewNotEnded_scheduleBlocked() {
        UUID councilId = council.getPublicId();
        LocalDateTime reviewEnd = LocalDateTime.now().plusDays(1);
        reviewDeadline.setEndDate(reviewEnd);
        given(councilRepository.findWithDetailsByPublicId(councilId)).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(councilPermissionService.requirePermission(council, me, VIEW_PLAN)).willReturn(myMembership);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(5L)).willReturn(Optional.of(deadline));
        given(councilPermissionService.hasPermission(myMembership, CREATE_SLOT)).willReturn(true);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(assignment));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilDefenseScheduleResponse result = service.getCouncilDefenseSchedule(councilId);

        assertThat(result.isCanSchedule()).isFalse();
        assertThat(result.getScheduleBlockedReason()).isEqualTo(ScheduleBlockedReason.REVIEW_NOT_ENDED);
        assertThat(result.getScheduleBlockedReason().getDescription())
                .isEqualTo("Chưa hết thời gian phản biện, chưa thể phân ca bảo vệ");
        assertThat(result.getReviewEndAt()).isEqualTo(reviewEnd);
        assertThat(result.getStudents().get(0).isCanSchedule()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC080", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The examiner review period (GVPB_NOP_NHAN_XET) ends tomorrow",
            input = "councilPublicId = council HD01\n" +
                    "req = {name: \"Ca 1\", sessionDate: 10/12/2026, startTime: 08:00, endTime: 10:00}",
            exception = "Chưa hết thời gian phản biện (đến <giờ kết thúc mốc phản biện>), chưa thể phân ca bảo vệ")
    void UTC080_createDefenseSession_reviewNotEnded_throwAppException() {
        reviewDeadline.setEndDate(LocalDateTime.now().plusDays(1));
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 1", 8, 10)),
                ErrorCode.DEFENSE_SCHEDULE_REVIEW_NOT_ENDED);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng may arrange defense slots. The semester has not set the examiner review milestone (GVPB_NOP_NHAN_XET)",
            input = "councilPublicId = council HD01\n" +
                    "req = {name: \"Ca 1\", sessionDate: 10/12/2026, startTime: 08:00, endTime: 10:00}",
            exception = "Học kỳ chưa thiết lập mốc Giảng viên phản biện nộp nhận xét, chưa thể phân ca bảo vệ")
    void UTC081_createDefenseSession_reviewDeadlineNotConfigured_throwAppException() {
        given(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).willReturn(Optional.empty());
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        stubCanCreateSlot();

        assertAppError(() -> service.createDefenseSession(council.getPublicId(), newSessionRequest("Ca 1", 8, 10)),
                ErrorCode.DEFENSE_SCHEDULE_REVIEW_DEADLINE_NOT_CONFIGURED);
        verify(sessionRepository, never()).save(any());
    }
}
