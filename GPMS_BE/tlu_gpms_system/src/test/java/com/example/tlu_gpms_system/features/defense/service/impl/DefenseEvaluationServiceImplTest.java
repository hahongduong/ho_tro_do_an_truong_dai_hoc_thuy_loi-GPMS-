package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.service.RubricSheetFileService;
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
import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseScoreTrialRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreTrialResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.event.DefenseCompletedEvent;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseMinutesRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseEvaluationServiceImplTest {

    // Mô tả dùng chung trong annotation báo cáo
    private static final String PRE_OK = "Council Hội đồng 1 of the major Kỹ thuật phần mềm is published. Student Phạm Văn Hùng (2251172001), supervised by TS. Nguyễn Văn An, has passed the review, is in progress and has a defense slot. The current lecturer Trần Văn Minh is a member of the council with the needed permission";
    private static final String IN_ASSIGN = "defenseAssignmentPublicId = student Phạm Văn Hùng in Hội đồng 1";
    private static final String IN_COUNCIL = "councilPublicId = Hội đồng 1";

    private static final String MSG_NOT_PUBLISHED = "Hội đồng chưa được công bố";
    private static final String MSG_NOT_ALLOWED = "Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, không thể thao tác chấm điểm / biên bản bảo vệ";
    private static final String MSG_ASSIGN_NOT_FOUND = "Không tìm thấy phân công sinh viên trong Hội đồng";
    private static final String MSG_NO_TEMPLATE = "Học kỳ chưa được cấu hình Rubric phiếu Hội đồng";
    private static final String MSG_TRIAL_INVALID = "Bảng thử điểm phải đủ điểm từng GVHD, 2 GVPB, từ 3 đến 5 thành viên Hội đồng và mỗi điểm trong khoảng 0 - 10";
    private static final String MSG_MINUTES_FINALIZED = "Biên bản bảo vệ đã được chốt, không thể chỉnh sửa";
    private static final String MSG_MINUTES_NOT_FOUND = "Thư ký chưa lập biên bản bảo vệ cho sinh viên này";
    private static final String MSG_SCORE_INCOMPLETE = "Chưa đủ điểm Hướng dẫn, Phản biện hoặc Hội đồng để hoàn tất bảo vệ";
    private static final String MSG_MINUTES_NOT_FINALIZED = "Thư ký chưa chốt biên bản bảo vệ";

    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseMinutesRepository minutesRepository;
    @Mock ExaminerAssignmentRepository examinerAssignmentRepository;
    @Mock com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository sessionRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AuthenticationService authenticationService;
    @Mock EvaluationSheetManageService evaluationSheetService;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock ThesisTopicService thesisTopicService;
    @Mock CouncilPermissionService councilPermissionService;
    @Mock DefenseScoreSnapshotService scoreSnapshotService;
    @Mock DefenseRevisionService defenseRevisionService;
    @Mock ThesisReportService thesisReportService;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock
    DefenseLockService defenseLockService;
    @Mock
    RubricSheetFileService rubricSheetFileService;
    @InjectMocks DefenseEvaluationServiceImpl service;

    private Account meAccount;
    private Teacher me;          // Trần Văn Minh
    private Teacher advisor;     // TS. Nguyễn Văn An
    private Teacher coAdvisor;
    private Semester semester;
    private EvaluationTemplate template;
    private DefenseCouncil council;
    private DefenseCouncilMember member;
    private Student s1;          // Phạm Văn Hùng
    private ThesisTopic topic;
    private DefenseAssignment assignment;

    @BeforeEach
    void setUp() {
        meAccount = Account.builder().id(101L).firstName("Trần Văn").lastName("Minh").build();
        me = Teacher.builder().id(1L).account(meAccount).build();
        advisor = Teacher.builder().id(2L)
                .account(Account.builder().id(102L).firstName("Nguyễn Văn").lastName("An").email("an@tlu.edu.vn").build()).build();
        coAdvisor = Teacher.builder().id(3L)
                .account(Account.builder().id(103L).firstName("Lê Minh").lastName("Cường").build()).build();
        template = EvaluationTemplate.builder().id(1L).build();
        semester = Semester.builder().id(10L).councilTemplate(template).build();
        council = DefenseCouncil.builder().id(5L).code("HD01").name("Hội đồng 1").location("Phòng 301")
                .status(CouncilStatus.PUBLISHED).semester(semester)
                .major(Major.builder().id(1L).name("Kỹ thuật phần mềm").build()).build();
        member = DefenseCouncilMember.builder().council(council).teacher(me).role(CouncilMemberRole.SECRETARY).build();
        s1 = student(501L, "2251172001", "Phạm Văn", "Hùng");
        topic = topic(11L, s1, advisor, ThesisStage.STAGE_5_REVIEW_PASSED);
        assignment = assignment(21L, topic, DefenseStatus.SCHEDULED, 1);
    }

    // ===================== helpers =====================

    private Student student(Long id, String code, String first, String last) {
        return Student.builder().id(id).studentCode(code).className("63CNTT")
                .account(Account.builder().id(200 + id).firstName(first).lastName(last).build()).build();
    }

    private ThesisTopic topic(Long id, Student student, Teacher lecturer, ThesisStage stage) {
        return ThesisTopic.builder().id(id).student(student).lecturer(lecturer).name("Hệ thống quản lý thư viện")
                .currentStage(stage).status(TopicStatus.IN_PROGRESS).build();
    }

    private DefenseAssignment assignment(Long id, ThesisTopic t, DefenseStatus status, Integer slot) {
        return DefenseAssignment.builder().id(id).council(council).thesisTopic(t).defenseStatus(status)
                .slotOrder(slot).room("P301").build();
    }

    /** Gắn sinh viên vào ca "Ca 1" bắt đầu lúc start (giờ của sinh viên lấy theo ca) */
    private void inSession(LocalDateTime start) {
        assignment.setDefenseSession(com.example.tlu_gpms_system.features.defense.entity.DefenseSession.builder()
                .id(31L).council(council).name("Ca 1")
                .sessionDate(start.toLocalDate()).startTime(start.toLocalTime())
                .endTime(start.toLocalTime().plusMinutes(45)).build());
        assignment.setDefenseStartTime(start);
        assignment.setDefenseEndTime(start.plusMinutes(45));
    }

    /** Ca bảo vệ chứa sinh viên đã bắt đầu (1 giờ trước): chấm Hội đồng đang mở */
    private LocalDateTime slotStarted() {
        LocalDateTime start = LocalDateTime.now().minusHours(1).withSecond(0).withNano(0);
        inSession(start);
        return start;
    }

    private void stubMe() {
        given(authenticationService.getAccountInfo()).willReturn(meAccount);
        given(accountQueryService.findTeacherByAccountId(101L)).willReturn(Optional.of(me));
    }

    private void stubAssignment() {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
    }

    private void stubPermission(String permission) {
        given(councilPermissionService.requirePermission(eq(council), eq(me), eq(permission))).willReturn(member);
    }

    private void assertAppError(Runnable action, ErrorCode expected, String message) {
        assertThatThrownBy(action::run).isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(expected);
        assertThatThrownBy(action::run).hasMessage(message);
    }

    private List<BigDecimal> bd(String... values) {
        return java.util.Arrays.stream(values).map(BigDecimal::new).toList();
    }

    private DefenseScoreTrialRequest trialRequest(List<BigDecimal> advisors, List<BigDecimal> examiners, List<BigDecimal> council) {
        return DefenseScoreTrialRequest.builder().advisorScores(advisors).examinerScores(examiners).councilScores(council).build();
    }

    private DefenseMinutes minutes(DefenseMinutesStatus status) {
        return DefenseMinutes.builder().defenseAssignment(assignment).status(status).secretary(me).build();
    }

    private DefenseMinutes filledMinutes(Boolean revisionRequired, String requirement) {
        DefenseMinutes m = minutes(DefenseMinutesStatus.DRAFT);
        m.setPresentationSummary("Sinh viên trình bày rõ ràng");
        m.setQaContent("Trả lời đúng các câu hỏi");
        m.setCouncilConclusion("Đạt yêu cầu");
        m.setRevisionRequired(revisionRequired);
        m.setRevisionRequirement(requirement);
        return m;
    }

    private DefenseScoreSnapshot snapshot(DefenseScoreCalculator.Outcome outcome, int submittedCouncil) {
        return new DefenseScoreSnapshot(assignment, List.of(), Map.of(), List.of(), Map.of(), List.of(), Map.of(),
                submittedCouncil, outcome, Map.of(), Map.of());
    }

    private DefenseScoreCalculator.Outcome passedOutcome() {
        return DefenseScoreCalculator.calculate(bd("8"), bd("7", "9"), bd("7", "8", "9", "8", "7"));
    }

    private DefenseScoreCalculator.Outcome failedOutcome() {
        return DefenseScoreCalculator.calculate(bd("5"), bd("5", "5"), bd("5", "5", "5"));
    }

    // Chuẩn bị chung cho completeDefense: GV hiện tại có quyền hoàn tất, phiếu điểm và điểm Hướng dẫn / Phản biện đã có
    private void prepareComplete(DefenseScoreCalculator.Outcome outcome, int submittedCouncil) {
        stubMe();
        stubAssignment();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);
        // Chỉ hoàn tất được khi đã tới giờ bảo vệ của sinh viên
        assignment.setDefenseStartTime(java.time.LocalDateTime.now().minusHours(1));
        given(scoreSnapshotService.recalculate(assignment)).willReturn(snapshot(outcome, submittedCouncil));
    }

    private void stubThesisScore() {
        given(evaluationSheetService.findThesisScore(11L)).willReturn(Optional.of(
                ThesisScore.builder().thesisTopic(topic).advisorScore(new BigDecimal("8.0"))
                        .examinerScore(new BigDecimal("8.0")).build()));
    }

    // ===================== getCouncilGradingBoard =====================

    // getCouncilGradingBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            input = IN_COUNCIL,
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC001_getCouncilGradingBoard_councilNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(councilRepository.findWithDetailsByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilGradingBoard(id), ErrorCode.COUNCIL_NOT_FOUND, "Không tìm thấy Hội đồng bảo vệ");
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 exists. The logged-in account has no lecturer profile",
            input = IN_COUNCIL,
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC002_getCouncilGradingBoard_teacherNotFound_throwAppException() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(meAccount);
        given(accountQueryService.findTeacherByAccountId(101L)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilGradingBoard(council.getPublicId()), ErrorCode.TEACHER_NOT_FOUND,
                "Không tìm thấy thông tin giảng viên");
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 exists. The current lecturer Trần Văn Minh is not a member of the council",
            input = IN_COUNCIL,
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC003_getCouncilGradingBoard_notMember_throwAppException() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMe();
        given(councilPermissionService.requirePermission(council, me, CouncilPermissionService.GRADE_COUNCIL))
                .willThrow(new AppException(ErrorCode.FORBIDDEN));

        assertAppError(() -> service.getCouncilGradingBoard(council.getPublicId()), ErrorCode.FORBIDDEN,
                "Bạn không có quyền truy cập (access denied)");
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getCouncilGradingBoard", type = Type.NORMAL,
            precondition = "Council Hội đồng 1 is published; the current lecturer is its secretary and may view minutes and complete defenses but not edit minutes. The council has 3 students: Phạm Văn Hùng (slot 2, defense scheduled, already submitted a score of 8.25 by the current lecturer, minutes in draft, final report uploaded), Ngô Thị Lan (slot 1, eligible for defense, no score yet) and a student who has not passed the review. The grading period is open",
            input = IN_COUNCIL,
            returns = "The board is shown for the secretary. Only the 2 students who passed the review are listed, ordered by slot: Ngô Thị Lan first, then Phạm Văn Hùng with the score 8.3, a submitted sheet, a draft minutes status and the report file. Both students can be edited. The viewing flags are: view minutes yes, edit minutes no, complete defense yes, view all scores yes. The grading period is shown as open")
    void UTC004_getCouncilGradingBoard_normal_listEligibleStudents() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        Student s2 = student(502L, "2251172002", "Ngô Thị", "Lan");
        Student s3 = student(503L, "2251172003", "Đỗ Minh", "Quân");
        ThesisTopic t2 = topic(12L, s2, advisor, ThesisStage.STAGE_5_REVIEW_PASSED);
        ThesisTopic t3 = topic(13L, s3, advisor, ThesisStage.STAGE_4_REPORT_APPROVED);
        DefenseAssignment a1 = assignment(21L, topic, DefenseStatus.SCHEDULED, 2);
        DefenseAssignment a2 = assignment(22L, t2, DefenseStatus.READY_FOR_DEFENSE, 1);
        DefenseAssignment a3 = assignment(23L, t3, DefenseStatus.SCHEDULED, 3);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(5L)).willReturn(List.of(a1, a2, a3));
        EvaluationSheet mine = EvaluationSheet.builder().thesisTopic(topic).evaluator(me)
                .status(EvaluationSheetStatus.SUBMITTED).totalScore(new BigDecimal("8.25")).build();
        EvaluationSheet others = EvaluationSheet.builder().thesisTopic(t2).evaluator(advisor)
                .status(EvaluationSheetStatus.SUBMITTED).totalScore(new BigDecimal("9.00")).build();
        given(evaluationSheetService.findSheetsByTopicIds(eq(List.of(11L, 12L, 13L)), eq(EvaluationType.COUNCIL)))
                .willReturn(List.of(mine, others));
        DefenseMinutes draft = DefenseMinutes.builder().defenseAssignment(a1).status(DefenseMinutesStatus.DRAFT).build();
        given(minutesRepository.findAllByDefenseAssignmentIdIn(eq(List.of(21L, 22L, 23L)))).willReturn(List.of(draft));
        given(thesisReportService.findFinalReportFiles(eq(List.of(11L, 12L, 13L)))).willReturn(Map.of(11L, "bao-cao.pdf"));
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(LocalDateTime.of(2026, 6, 1, 8, 0))
                        .endDate(LocalDateTime.of(2026, 6, 30, 17, 0)).build()));
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(10L)).willReturn(true);
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.VIEW_MINUTES)).willReturn(true);
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.UPDATE_MINUTES)).willReturn(false);
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.COMPLETE_DEFENSE)).willReturn(true);
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES)).willReturn(true);

        CouncilGradingBoardResponse result = service.getCouncilGradingBoard(council.getPublicId());

        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.SECRETARY);
        assertThat(result.getMyName()).isEqualTo("Trần Văn Minh");
        assertThat(result.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getStudents()).extracting(CouncilGradingItemResponse::getStudentCode)
                .containsExactly("2251172002", "2251172001");
        CouncilGradingItemResponse first = result.getStudents().get(0);
        assertThat(first.getMySheetStatus()).isNull();
        assertThat(first.getMyScore()).isNull();
        CouncilGradingItemResponse second = result.getStudents().get(1);
        assertThat(second.getMySheetStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(second.getMyScore()).isEqualByComparingTo("8.3");
        assertThat(second.getMinutesStatus()).isEqualTo(DefenseMinutesStatus.DRAFT);
        assertThat(second.getReportFileUrl()).isEqualTo("bao-cao.pdf");
        assertThat(first.isEditable()).isTrue();
        assertThat(second.isEditable()).isTrue();
        assertThat(result.isGradingOpen()).isTrue();
        assertThat(result.getGradingStartAt()).isEqualTo(LocalDateTime.of(2026, 6, 1, 8, 0));
        assertThat(result.isCanViewMinutes()).isTrue();
        assertThat(result.isCanEditMinutes()).isFalse();
        assertThat(result.isCanCompleteDefense()).isTrue();
        assertThat(result.isCanViewAllScores()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getCouncilGradingBoard", type = Type.BOUNDARY,
            precondition = "Council Hội đồng 1 has not been published yet. Student Phạm Văn Hùng, who passed the review, has only saved a draft sheet with a score of 8.25",
            input = IN_COUNCIL,
            returns = "The student is listed with the sheet status draft and no score shown. The student cannot be edited because the council is not published")
    void UTC005_getCouncilGradingBoard_councilNotPublished_notEditable() {
        council.setStatus(CouncilStatus.DRAFT);
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(5L)).willReturn(List.of(assignment));
        EvaluationSheet draft = EvaluationSheet.builder().thesisTopic(topic).evaluator(me)
                .status(EvaluationSheetStatus.DRAFT).totalScore(new BigDecimal("8.25")).build();
        given(evaluationSheetService.findSheetsByTopicIds(eq(List.of(11L)), eq(EvaluationType.COUNCIL))).willReturn(List.of(draft));
        given(councilPermissionService.hasPermission(any(), any())).willReturn(false);

        CouncilGradingBoardResponse result = service.getCouncilGradingBoard(council.getPublicId());

        assertThat(result.getStudents()).hasSize(1);
        assertThat(result.getStudents().get(0).getMySheetStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(result.getStudents().get(0).getMyScore()).isNull();
        assertThat(result.getStudents().get(0).isEditable()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getCouncilGradingBoard", type = Type.BOUNDARY,
            precondition = "Council Hội đồng 1 is published but has no student assigned and no grading period has been set",
            input = IN_COUNCIL,
            returns = "The student list is empty and the grading period start and end are not shown")
    void UTC006_getCouncilGradingBoard_noAssignmentsNoDeadline_emptyBoard() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(5L)).willReturn(List.of());
        given(councilPermissionService.hasPermission(any(), any())).willReturn(false);

        CouncilGradingBoardResponse result = service.getCouncilGradingBoard(council.getPublicId());

        assertThat(result.getStudents()).isEmpty();
        assertThat(result.getGradingStartAt()).isNull();
        assertThat(result.getGradingEndAt()).isNull();
        verify(minutesRepository, never()).findAllByDefenseAssignmentIdIn(any());
    }

    // ===================== getCouncilEvaluation =====================

    // getCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = non-existent student in a council",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC007_getCouncilEvaluation_assignmentNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilEvaluation(id), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getCouncilEvaluation", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The defense session containing the student has started. The semester has no council grading rubric configured",
            input = IN_ASSIGN,
            exception = MSG_NO_TEMPLATE)
    void UTC008_getCouncilEvaluation_noTemplate_throwAppException() {
        semester.setCouncilTemplate(null);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.getCouncilEvaluation(assignment.getPublicId()),
                ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED, MSG_NO_TEMPLATE);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getCouncilEvaluation", type = Type.NORMAL,
            precondition = PRE_OK + ". The current lecturer has saved a sheet for the student. The defense session containing the student started 1 hour ago",
            input = IN_ASSIGN,
            returns = "The grading form of student Phạm Văn Hùng (2251172001) is shown with the lecturer's role Thư ký, the council Hội đồng 1, the saved sheet; grading is open from the session start time with no closing time (closes when the defense is completed) and the form can be edited")
    void UTC009_getCouncilEvaluation_normal_showEditableForm() {
        LocalDateTime start = slotStarted();
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        EvaluationSheet sheet = EvaluationSheet.builder().thesisTopic(topic).evaluator(me).build();
        EvaluationSheetDetailResponse detail = mock(EvaluationSheetDetailResponse.class);
        given(evaluationSheetService.findSheet(11L, 1L, EvaluationType.COUNCIL)).willReturn(Optional.of(sheet));
        given(evaluationSheetService.getSheetDetail(template, sheet)).willReturn(detail);

        CouncilEvaluationResponse result = service.getCouncilEvaluation(assignment.getPublicId());

        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.SECRETARY);
        assertThat(result.getStudentCode()).isEqualTo("2251172001");
        assertThat(result.getStudentName()).isEqualTo("Phạm Văn Hùng");
        assertThat(result.getCouncilCode()).isEqualTo("HD01");
        assertThat(result.isEditable()).isTrue();
        assertThat(result.isGradingOpen()).isTrue();
        assertThat(result.getGradingStartAt()).isEqualTo(start);
        assertThat(result.getGradingEndAt()).isNull();
        assertThat(result.getSheet()).isSameAs(detail);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "getCouncilEvaluation", type = Type.BOUNDARY,
            precondition = "Council Hội đồng 1 is published. Student Phạm Văn Hùng has not passed the review yet (still at the report-approved stage). The current lecturer has no sheet and no grading period has been set",
            input = IN_ASSIGN,
            returns = "An empty grading form is shown, the grading period is not shown and the form cannot be edited")
    void UTC010_getCouncilEvaluation_notEligibleNoSheet_notEditable() {
        topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        EvaluationSheetDetailResponse detail = mock(EvaluationSheetDetailResponse.class);
        given(evaluationSheetService.findSheet(11L, 1L, EvaluationType.COUNCIL)).willReturn(Optional.empty());
        given(evaluationSheetService.getSheetDetail(template, null)).willReturn(detail);

        CouncilEvaluationResponse result = service.getCouncilEvaluation(assignment.getPublicId());

        assertThat(result.isEditable()).isFalse();
        assertThat(result.getGradingStartAt()).isNull();
        assertThat(result.getGradingEndAt()).isNull();
        assertThat(result.getSheet()).isSameAs(detail);
    }

    // ===================== saveCouncilEvaluation =====================

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest req)
    private static final String IN_SAVE_SUBMIT = IN_ASSIGN + "\nreq = {criteriaScores: [], generalComment: \"Bài làm tốt\", submit: true}";

    private CouncilEvaluationRequest saveRequest(boolean submit) {
        return CouncilEvaluationRequest.builder().generalComment("Bài làm tốt").submit(submit).build();
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = non-existent student in a council\n" +
                    "req = {criteriaScores: [], generalComment: \"Bài làm tốt\", submit: true}",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC011_saveCouncilEvaluation_assignmentNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.saveCouncilEvaluation(id, saveRequest(true)),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 has not been published yet. The current lecturer is a member with grading permission",
            input = IN_SAVE_SUBMIT,
            exception = MSG_NOT_PUBLISHED)
    void UTC012_saveCouncilEvaluation_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.COUNCIL_NOT_PUBLISHED, MSG_NOT_PUBLISHED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. Student Phạm Văn Hùng has not passed the review yet (still at the report-approved stage)",
            input = IN_SAVE_SUBMIT,
            exception = MSG_NOT_ALLOWED)
    void UTC013_saveCouncilEvaluation_notPassedReview_throwAppException() {
        topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. Student Phạm Văn Hùng passed the review but has been disqualified",
            input = IN_SAVE_SUBMIT,
            exception = MSG_NOT_ALLOWED)
    void UTC014_saveCouncilEvaluation_topicDisqualified_throwAppException() {
        topic.setStatus(TopicStatus.DISQUALIFIED);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. The defense of student Phạm Văn Hùng has already been completed",
            input = IN_SAVE_SUBMIT,
            exception = MSG_NOT_ALLOWED)
    void UTC015_saveCouncilEvaluation_defenseCompleted_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student belongs to defense session \"Ca 1\" starting at 08:00 01/01/2099 (not started yet)",
            input = IN_SAVE_SUBMIT,
            exception = "Chỉ được chấm điểm Hội đồng từ giờ bắt đầu ca \"Ca 1\": 08:00 01/01/2099")
    void UTC016_saveCouncilEvaluation_sessionNotStarted_throwAppException() {
        inSession(LocalDateTime.of(2099, 1, 1, 8, 0));
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_GRADING_NOT_STARTED,
                "Chỉ được chấm điểm Hội đồng từ giờ bắt đầu ca \"Ca 1\": 08:00 01/01/2099");
        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "saveCouncilEvaluation", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The student has a defense time that already started (old data) but does not belong to any defense session",
            input = IN_SAVE_SUBMIT,
            exception = "Sinh viên chưa được xếp ca bảo vệ")
    void UTC075_saveCouncilEvaluation_timeWithoutSession_throwAppException() {
        assignment.setDefenseStartTime(LocalDateTime.now().minusHours(1));
        assignment.setDefenseEndTime(LocalDateTime.now());
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED, "Sinh viên chưa được xếp ca bảo vệ");
        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC074", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. Student Phạm Văn Hùng passed the review but has not been given a defense slot yet (Đủ điều kiện bảo vệ)",
            input = IN_SAVE_SUBMIT,
            exception = "Sinh viên chưa được xếp ca bảo vệ")
    void UTC074_saveCouncilEvaluation_notScheduled_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED, "Sinh viên chưa được xếp ca bảo vệ");
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The defense session containing the student has started. The semester has no council grading rubric configured",
            input = IN_SAVE_SUBMIT,
            exception = MSG_NO_TEMPLATE)
    void UTC017_saveCouncilEvaluation_noTemplate_throwAppException() {
        slotStarted();
        semester.setCouncilTemplate(null);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.saveCouncilEvaluation(assignment.getPublicId(), saveRequest(true)),
                ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED, MSG_NO_TEMPLATE);
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "saveCouncilEvaluation", type = Type.NORMAL,
            precondition = PRE_OK + ". The defense session containing the student has started",
            input = IN_SAVE_SUBMIT,
            returns = "The sheet of the current lecturer is submitted with the comment \"Bài làm tốt\" and the defense scores of the student are recalculated")
    void UTC018_saveCouncilEvaluation_submit_saveSheetAndRecalculate() {
        slotStarted();
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        CouncilEvaluationRequest req = saveRequest(true);

        service.saveCouncilEvaluation(assignment.getPublicId(), req);

        verify(evaluationSheetService).saveSheet(eq(topic), eq(me), eq(template), eq(req.getCriteriaScores()),
                eq("Bài làm tốt"), eq(true));
        verify(scoreSnapshotService).recalculate(assignment);
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "saveCouncilEvaluation", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The defense session containing the student has started",
            input = IN_ASSIGN + "\nreq = {criteriaScores: [], generalComment: \"Bài làm tốt\", submit: false}",
            returns = "The sheet of the current lecturer is saved as a draft (not submitted) and the defense scores of the student are recalculated")
    void UTC019_saveCouncilEvaluation_draft_saveSheetAsDraft() {
        slotStarted();
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        CouncilEvaluationRequest req = saveRequest(false);

        service.saveCouncilEvaluation(assignment.getPublicId(), req);

        verify(evaluationSheetService).saveSheet(eq(topic), eq(me), eq(template), eq(req.getCriteriaScores()),
                eq("Bài làm tốt"), eq(false));
        verify(scoreSnapshotService).recalculate(assignment);
    }

    // ===================== trialScore =====================

    // trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request)
    private static final String PRE_TRIAL = "Council Hội đồng 1 is published. The current lecturer Trần Văn Minh has the permission to view all council scores. Student Phạm Văn Hùng is supervised by TS. Nguyễn Văn An only";

    private void prepareTrial() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "trialScore", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = non-existent student in a council\n" +
                    "request = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8, 9]}",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC020_trialScore_assignmentNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.trialScore(id, trialRequest(bd("8"), bd("7", "9"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "trialScore", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. The current lecturer has the permission to view all council scores. Student Phạm Văn Hùng has no supervisor",
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8, 9]}",
            exception = MSG_TRIAL_INVALID)
    void UTC021_trialScore_noAdvisor_throwAppException() {
        topic.setLecturer(null);
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8"), bd("7", "9"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8, 6], examinerScores: [7, 9], councilScores: [7, 8, 9]}",
            exception = MSG_TRIAL_INVALID)
    void UTC022_trialScore_advisorScoreCountMismatch_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8", "6"), bd("7", "9"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7], councilScores: [7, 8, 9]}",
            exception = MSG_TRIAL_INVALID)
    void UTC023_trialScore_onlyOneExaminerScore_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8"), bd("7"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8]}",
            exception = MSG_TRIAL_INVALID)
    void UTC024_trialScore_twoCouncilScores_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8"), bd("7", "9"), bd("7", "8"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8, 9, 8, 7, 8]}",
            exception = MSG_TRIAL_INVALID)
    void UTC025_trialScore_sixCouncilScores_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(),
                trialRequest(bd("8"), bd("7", "9"), bd("7", "8", "9", "8", "7", "8"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [10.1], examinerScores: [7, 9], councilScores: [7, 8, 9]}",
            exception = MSG_TRIAL_INVALID)
    void UTC026_trialScore_scoreAboveTen_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("10.1"), bd("7", "9"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "trialScore", type = Type.ABNORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8, -0.1]}",
            exception = MSG_TRIAL_INVALID)
    void UTC027_trialScore_negativeScore_throwAppException() {
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8"), bd("7", "9"), bd("7", "8", "-0.1"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "trialScore", type = Type.NORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [7, 9], councilScores: [7, 8, 9, 8, 7]}",
            returns = "The trial shows: supervisor score 8.0, examiner score 8.0, council score 7.8, final score 7.9, result passed, no score deviates by 1.5 or more")
    void UTC028_trialScore_normal_returnPassedWithoutDeviation() {
        prepareTrial();

        DefenseScoreTrialResponse result = service.trialScore(assignment.getPublicId(),
                trialRequest(bd("8"), bd("7", "9"), bd("7", "8", "9", "8", "7")));

        assertThat(result.getAdvisorScore()).isEqualByComparingTo("8.0");
        assertThat(result.getExaminerScore()).isEqualByComparingTo("8.0");
        assertThat(result.getCouncilScore()).isEqualByComparingTo("7.8");
        assertThat(result.getFinalScore()).isEqualByComparingTo("7.9");
        assertThat(result.getResult()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(result.isHasDeviation()).isFalse();
        assertThat(result.getCouncil()).hasSize(5);
        assertThat(result.getExaminers()).hasSize(2);
        assertThat(result.getAdvisors()).hasSize(1);
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "trialScore", type = Type.NORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8], examinerScores: [8, 8], councilScores: [4, 8, 8, 8, 8]}",
            returns = "The trial shows council score 7.2 and final score 7.5, result passed. A deviation warning is shown: the council member who gave 4 deviates by 3.20 from the average")
    void UTC029_trialScore_deviatedScore_returnWarning() {
        prepareTrial();

        DefenseScoreTrialResponse result = service.trialScore(assignment.getPublicId(),
                trialRequest(bd("8"), bd("8", "8"), bd("4", "8", "8", "8", "8")));

        assertThat(result.getCouncilScore()).isEqualByComparingTo("7.2");
        assertThat(result.getFinalScore()).isEqualByComparingTo("7.5");
        assertThat(result.getResult()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(result.isHasDeviation()).isTrue();
        assertThat(result.getCouncil().get(0).getDeviated()).isTrue();
        assertThat(result.getCouncil().get(0).getDeviation()).isEqualByComparingTo("3.20");
        assertThat(result.getCouncil().get(1).getDeviated()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "trialScore", type = Type.NORMAL,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [5], examinerScores: [5, 5], councilScores: [5, 5, 5]}",
            returns = "The trial shows council score 5.0 and final score 5.0, result failed")
    void UTC030_trialScore_belowPass_returnFailed() {
        prepareTrial();

        DefenseScoreTrialResponse result = service.trialScore(assignment.getPublicId(),
                trialRequest(bd("5"), bd("5", "5"), bd("5", "5", "5")));

        assertThat(result.getCouncilScore()).isEqualByComparingTo("5.0");
        assertThat(result.getFinalScore()).isEqualByComparingTo("5.0");
        assertThat(result.getResult()).isEqualTo(DefenseScoreResult.FAILED);
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "trialScore", type = Type.BOUNDARY,
            precondition = PRE_TRIAL,
            input = IN_ASSIGN + "\nrequest = {advisorScores: [5.5], examinerScores: [5.5, 5.5], councilScores: [5.5, 5.5, 5.5]}",
            returns = "The trial shows council score 5.5 and final score 5.5, result passed (exactly the pass score, with the minimum of 3 council members)")
    void UTC031_trialScore_exactlyPassScore_returnPassed() {
        prepareTrial();

        DefenseScoreTrialResponse result = service.trialScore(assignment.getPublicId(),
                trialRequest(bd("5.5"), bd("5.5", "5.5"), bd("5.5", "5.5", "5.5")));

        assertThat(result.getCouncilScore()).isEqualByComparingTo("5.5");
        assertThat(result.getFinalScore()).isEqualByComparingTo("5.5");
        assertThat(result.getResult()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "trialScore", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. The current lecturer has the permission to view all council scores. Student Phạm Văn Hùng is supervised by TS. Nguyễn Văn An and co-supervised by PGS. Lê Minh Cường. " +
                    "The co-supervisor does not grade, so only 1 supervisor score is expected",
            input = IN_ASSIGN + "\nrequest = {advisorScores: [8, 6], examinerScores: [7, 7], councilScores: [7, 8, 9]}",
            exception = MSG_TRIAL_INVALID)
    void UTC032_trialScore_coAdvisorScoreSent_throwAppException() {
        topic.setCoLecturer(coAdvisor);
        prepareTrial();

        assertAppError(() -> service.trialScore(assignment.getPublicId(), trialRequest(bd("8", "6"), bd("7", "7"), bd("7", "8", "9"))),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID, MSG_TRIAL_INVALID);
    }

    // ===================== recalculateByTopicId =====================

    // recalculateByTopicId(Long topicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "recalculateByTopicId", type = Type.BOUNDARY,
            precondition = "The topic of student Phạm Văn Hùng is not assigned to any council",
            input = "topicId = topic of student Phạm Văn Hùng",
            returns = "Nothing is recalculated")
    void UTC033_recalculateByTopicId_noAssignment_noRecalculation() {
        given(assignmentRepository.findByThesisTopicId(11L)).willReturn(Optional.empty());

        service.recalculateByTopicId(11L);

        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "recalculateByTopicId", type = Type.ABNORMAL,
            precondition = "The defense of student Phạm Văn Hùng has already been completed",
            input = "topicId = topic of student Phạm Văn Hùng",
            returns = "Nothing is recalculated (completed defenses keep their scores)")
    void UTC034_recalculateByTopicId_defenseCompleted_noRecalculation() {
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        given(assignmentRepository.findByThesisTopicId(11L)).willReturn(Optional.of(assignment));

        service.recalculateByTopicId(11L);

        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "recalculateByTopicId", type = Type.NORMAL,
            precondition = "Student Phạm Văn Hùng has a defense slot that is not completed yet",
            input = "topicId = topic of student Phạm Văn Hùng",
            returns = "The defense scores of the student are recalculated")
    void UTC035_recalculateByTopicId_scheduled_recalculate() {
        given(assignmentRepository.findByThesisTopicId(11L)).willReturn(Optional.of(assignment));

        service.recalculateByTopicId(11L);

        verify(scoreSnapshotService).recalculate(assignment);
    }

    // ===================== getDefenseMinutes =====================

    // getDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC036", method = "getDefenseMinutes", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = non-existent student in a council",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC036_getDefenseMinutes_assignmentNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.getDefenseMinutes(id), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "getDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". The current lecturer may create minutes. No minutes exist yet",
            input = IN_ASSIGN,
            returns = "The student's information is shown with the supervisor TS. Nguyễn Văn An (an@tlu.edu.vn), no minutes content, and the minutes can be edited")
    void UTC037_getDefenseMinutes_noMinutes_editableToCreate() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_MINUTES);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.CREATE_MINUTES)).willReturn(true);

        DefenseMinutesResponse result = service.getDefenseMinutes(assignment.getPublicId());

        assertThat(result.getStudentCode()).isEqualTo("2251172001");
        assertThat(result.getSupervisorName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getSupervisorEmail()).isEqualTo("an@tlu.edu.vn");
        assertThat(result.getMinutesPublicId()).isNull();
        assertThat(result.getStatus()).isNull();
        assertThat(result.isEditable()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "getDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". The current lecturer may update minutes. Draft minutes written by secretary Trần Văn Minh exist with the conclusion \"Đạt yêu cầu\" and no update time",
            input = IN_ASSIGN,
            returns = "The draft minutes are shown with the secretary \"Trần Văn Minh\", the conclusion \"Đạt yêu cầu\", the status draft, the creation time as the last update time, and the minutes can be edited")
    void UTC038_getDefenseMinutes_draftMinutes_showContentEditable() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_MINUTES);
        DefenseMinutes m = filledMinutes(false, null);
        LocalDateTime created = LocalDateTime.of(2026, 6, 10, 9, 0);
        m.setCreatedAt(created);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.UPDATE_MINUTES)).willReturn(true);

        DefenseMinutesResponse result = service.getDefenseMinutes(assignment.getPublicId());

        assertThat(result.getSecretaryName()).isEqualTo("Trần Văn Minh");
        assertThat(result.getCouncilConclusion()).isEqualTo("Đạt yêu cầu");
        assertThat(result.getStatus()).isEqualTo(DefenseMinutesStatus.DRAFT);
        assertThat(result.getUpdatedAt()).isEqualTo(created);
        assertThat(result.isEditable()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "getDefenseMinutes", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The current lecturer may update minutes, but the minutes have already been finalized",
            input = IN_ASSIGN,
            returns = "The finalized minutes are shown and cannot be edited")
    void UTC039_getDefenseMinutes_finalized_notEditable() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_MINUTES);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(minutes(DefenseMinutesStatus.FINALIZED)));
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.UPDATE_MINUTES)).willReturn(true);

        DefenseMinutesResponse result = service.getDefenseMinutes(assignment.getPublicId());

        assertThat(result.getStatus()).isEqualTo(DefenseMinutesStatus.FINALIZED);
        assertThat(result.isEditable()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "getDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". No minutes exist yet but the current lecturer may only view minutes, not create them",
            input = IN_ASSIGN,
            returns = "The student's information is shown and the minutes cannot be edited")
    void UTC040_getDefenseMinutes_noCreatePermission_notEditable() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_MINUTES);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        given(councilPermissionService.hasPermission(member, CouncilPermissionService.CREATE_MINUTES)).willReturn(false);

        DefenseMinutesResponse result = service.getDefenseMinutes(assignment.getPublicId());

        assertThat(result.isEditable()).isFalse();
    }

    // ===================== saveDefenseMinutes =====================

    // saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest req)
    private DefenseMinutesRequest minutesRequest(String summary, String qa, String conclusion, Boolean revision, String requirement) {
        return DefenseMinutesRequest.builder().presentationSummary(summary).qaContent(qa).councilConclusion(conclusion)
                .revisionRequired(revision).revisionRequirement(requirement).build();
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = non-existent student in a council\n" +
                    "req = {presentationSummary: \"Tóm tắt\", qaContent: \"Hỏi đáp\", councilConclusion: \"Đạt\", revisionRequired: false, revisionRequirement: null}",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC041_saveDefenseMinutes_assignmentNotFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> service.saveDefenseMinutes(id, minutesRequest("Tóm tắt", "Hỏi đáp", "Đạt", false, null)),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 has not been published yet. No minutes exist. The current lecturer may create minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: \"Tóm tắt\", qaContent: \"Hỏi đáp\", councilConclusion: \"Đạt\", revisionRequired: false, revisionRequirement: null}",
            exception = MSG_NOT_PUBLISHED)
    void UTC042_saveDefenseMinutes_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        stubAssignment();
        stubMe();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        stubPermission(CouncilPermissionService.CREATE_MINUTES);

        assertAppError(() -> service.saveDefenseMinutes(assignment.getPublicId(), minutesRequest("Tóm tắt", "Hỏi đáp", "Đạt", false, null)),
                ErrorCode.COUNCIL_NOT_PUBLISHED, MSG_NOT_PUBLISHED);
        verify(minutesRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. Student Phạm Văn Hùng has not passed the review yet. No minutes exist. The current lecturer may create minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: \"Tóm tắt\", qaContent: \"Hỏi đáp\", councilConclusion: \"Đạt\", revisionRequired: false, revisionRequirement: null}",
            exception = MSG_NOT_ALLOWED)
    void UTC043_saveDefenseMinutes_notEvaluable_throwAppException() {
        topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED);
        stubAssignment();
        stubMe();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        stubPermission(CouncilPermissionService.CREATE_MINUTES);

        assertAppError(() -> service.saveDefenseMinutes(assignment.getPublicId(), minutesRequest("Tóm tắt", "Hỏi đáp", "Đạt", false, null)),
                ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The minutes have already been finalized. The current lecturer may update minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: \"Tóm tắt\", qaContent: \"Hỏi đáp\", councilConclusion: \"Đạt\", revisionRequired: false, revisionRequirement: null}",
            exception = MSG_MINUTES_FINALIZED)
    void UTC044_saveDefenseMinutes_finalized_throwAppException() {
        stubAssignment();
        stubMe();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(minutes(DefenseMinutesStatus.FINALIZED)));
        stubPermission(CouncilPermissionService.UPDATE_MINUTES);

        assertAppError(() -> service.saveDefenseMinutes(assignment.getPublicId(), minutesRequest("Tóm tắt", "Hỏi đáp", "Đạt", false, null)),
                ErrorCode.DEFENSE_MINUTES_FINALIZED, MSG_MINUTES_FINALIZED);
        verify(minutesRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC045", method = "saveDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". No minutes exist yet. The current lecturer may create minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: \"  Tóm tắt  \", qaContent: \"   \", councilConclusion: \" Đạt \", revisionRequired: true, revisionRequirement: \"  Sửa chương 3 \"}",
            returns = "New draft minutes are created by the current lecturer as secretary with the summary \"Tóm tắt\", an empty Q&A (spaces only is treated as empty), the conclusion \"Đạt\", revision required and the requirement \"Sửa chương 3\"")
    void UTC045_saveDefenseMinutes_newMinutes_createDraftTrimmed() {
        stubAssignment();
        stubMe();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        stubPermission(CouncilPermissionService.CREATE_MINUTES);

        service.saveDefenseMinutes(assignment.getPublicId(),
                minutesRequest("  Tóm tắt  ", "   ", " Đạt ", true, "  Sửa chương 3 "));

        ArgumentCaptor<DefenseMinutes> captor = ArgumentCaptor.forClass(DefenseMinutes.class);
        verify(minutesRepository).save(captor.capture());
        DefenseMinutes saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(DefenseMinutesStatus.DRAFT);
        assertThat(saved.getDefenseAssignment()).isSameAs(assignment);
        assertThat(saved.getSecretary()).isSameAs(me);
        assertThat(saved.getPresentationSummary()).isEqualTo("Tóm tắt");
        assertThat(saved.getQaContent()).isNull();
        assertThat(saved.getCouncilConclusion()).isEqualTo("Đạt");
        assertThat(saved.getRevisionRequired()).isTrue();
        assertThat(saved.getRevisionRequirement()).isEqualTo("Sửa chương 3");
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "saveDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". Draft minutes exist with the requirement \"Sửa chương 3\". The current lecturer may update minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: \"Tóm tắt\", qaContent: \"Hỏi đáp\", councilConclusion: \"Đạt\", revisionRequired: false, revisionRequirement: \"Sửa chương 3\"}",
            returns = "The existing draft minutes are updated, no revision is required and the old revision requirement is removed")
    void UTC046_saveDefenseMinutes_noRevision_clearRequirement() {
        stubAssignment();
        stubMe();
        DefenseMinutes existing = filledMinutes(true, "Sửa chương 3");
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(existing));
        stubPermission(CouncilPermissionService.UPDATE_MINUTES);

        service.saveDefenseMinutes(assignment.getPublicId(), minutesRequest("Tóm tắt", "Hỏi đáp", "Đạt", false, "Sửa chương 3"));

        verify(minutesRepository).save(existing);
        assertThat(existing.getRevisionRequired()).isFalse();
        assertThat(existing.getRevisionRequirement()).isNull();
        assertThat(existing.getPresentationSummary()).isEqualTo("Tóm tắt");
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "saveDefenseMinutes", type = Type.BOUNDARY,
            precondition = PRE_OK + ". Draft minutes exist. The current lecturer may update minutes",
            input = IN_ASSIGN + "\nreq = {presentationSummary: null, qaContent: null, councilConclusion: null, revisionRequired: null, revisionRequirement: \" Bổ sung số liệu \"}",
            returns = "The draft minutes are saved with empty content, no choice about revision yet, and the requirement \"Bổ sung số liệu\" is kept")
    void UTC047_saveDefenseMinutes_revisionUnset_keepRequirement() {
        stubAssignment();
        stubMe();
        DefenseMinutes existing = minutes(DefenseMinutesStatus.DRAFT);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(existing));
        stubPermission(CouncilPermissionService.UPDATE_MINUTES);

        service.saveDefenseMinutes(assignment.getPublicId(), minutesRequest(null, null, null, null, " Bổ sung số liệu "));

        verify(minutesRepository).save(existing);
        assertThat(existing.getPresentationSummary()).isNull();
        assertThat(existing.getRevisionRequired()).isNull();
        assertThat(existing.getRevisionRequirement()).isEqualTo("Bổ sung số liệu");
    }

    // ===================== finalizeDefenseMinutes =====================

    // finalizeDefenseMinutes(UUID defenseAssignmentPublicId)
    private void prepareFinalize() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.UPDATE_MINUTES);
    }

    @Test
    @UnitTestCase(id = "UTC048", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 has not been published yet. The current lecturer may update minutes",
            input = IN_ASSIGN,
            exception = MSG_NOT_PUBLISHED)
    void UTC048_finalizeDefenseMinutes_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        prepareFinalize();

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.COUNCIL_NOT_PUBLISHED, MSG_NOT_PUBLISHED);
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The secretary has not created any minutes",
            input = IN_ASSIGN,
            exception = MSG_MINUTES_NOT_FOUND)
    void UTC049_finalizeDefenseMinutes_noMinutes_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.DEFENSE_MINUTES_NOT_FOUND, MSG_MINUTES_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The minutes have already been finalized",
            input = IN_ASSIGN,
            exception = MSG_MINUTES_FINALIZED)
    void UTC050_finalizeDefenseMinutes_alreadyFinalized_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(minutes(DefenseMinutesStatus.FINALIZED)));

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.DEFENSE_MINUTES_FINALIZED, MSG_MINUTES_FINALIZED);
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The draft minutes have a summary and a conclusion but the question and answer content is blank",
            input = IN_ASSIGN,
            exception = "Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt")
    void UTC051_finalizeDefenseMinutes_missingContent_throwAppException() {
        prepareFinalize();
        DefenseMinutes m = filledMinutes(false, null);
        m.setQaContent("   ");
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.DEFENSE_MINUTES_INCOMPLETE,
                "Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt");
        verify(minutesRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The draft minutes have full content but it is not chosen whether the student must revise the report",
            input = IN_ASSIGN,
            exception = "Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản")
    void UTC052_finalizeDefenseMinutes_revisionFlagMissing_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(filledMinutes(null, null)));

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.DEFENSE_REVISION_FLAG_REQUIRED,
                "Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản");
    }

    @Test
    @UnitTestCase(id = "UTC053", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The draft minutes have full content and require a revision but the revision requirement is blank",
            input = IN_ASSIGN,
            exception = "Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo")
    void UTC053_finalizeDefenseMinutes_revisionRequirementMissing_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(filledMinutes(true, "  ")));

        assertAppError(() -> service.finalizeDefenseMinutes(assignment.getPublicId()), ErrorCode.DEFENSE_REVISION_REQUIREMENT_REQUIRED,
                "Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo");
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "finalizeDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". The draft minutes have full content and no revision is required",
            input = IN_ASSIGN,
            returns = "The minutes are finalized by the current lecturer as secretary and the finalization time is recorded")
    void UTC054_finalizeDefenseMinutes_complete_finalize() {
        prepareFinalize();
        DefenseMinutes m = filledMinutes(false, null);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));

        service.finalizeDefenseMinutes(assignment.getPublicId());

        assertThat(m.getStatus()).isEqualTo(DefenseMinutesStatus.FINALIZED);
        assertThat(m.getFinalizedAt()).isNotNull();
        assertThat(m.getSecretary()).isSameAs(me);
        verify(minutesRepository).save(m);
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "finalizeDefenseMinutes", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The draft minutes have full content, require a revision and have the requirement \"Sửa chương 3\"",
            input = IN_ASSIGN,
            returns = "The minutes are finalized together with the revision requirement \"Sửa chương 3\"")
    void UTC055_finalizeDefenseMinutes_withRevisionRequirement_finalize() {
        prepareFinalize();
        DefenseMinutes m = filledMinutes(true, "Sửa chương 3");
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));

        service.finalizeDefenseMinutes(assignment.getPublicId());

        assertThat(m.getStatus()).isEqualTo(DefenseMinutesStatus.FINALIZED);
        assertThat(m.getRevisionRequirement()).isEqualTo("Sửa chương 3");
        verify(minutesRepository).save(m);
    }

    // ===================== completeDefense =====================

    // completeDefense(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC056", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 has not been published yet. The current lecturer may complete defenses",
            input = IN_ASSIGN,
            exception = MSG_NOT_PUBLISHED)
    void UTC056_completeDefense_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.COUNCIL_NOT_PUBLISHED, MSG_NOT_PUBLISHED);
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. The defense of student Phạm Văn Hùng has already been completed. The current lecturer may complete defenses",
            input = IN_ASSIGN,
            exception = MSG_NOT_ALLOWED)
    void UTC057_completeDefense_alreadyCompleted_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". Only 2 of the 5 council members have submitted their sheets",
            input = IN_ASSIGN,
            exception = "Mới có 2/5 thành viên Hội đồng nộp phiếu chấm bảo vệ, cần tối thiểu 3 phiếu")
    void UTC058_completeDefense_fewerThanThreeSheets_throwAppException() {
        prepareComplete(DefenseScoreCalculator.calculate(bd("8"), bd("7", "9"), bd("7", "8")), 2);

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_COUNCIL_SCORE_INCOMPLETE,
                "Mới có 2/5 thành viên Hội đồng nộp phiếu chấm bảo vệ, cần tối thiểu 3 phiếu");
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". 3 council members have submitted their sheets but the supervisor has not submitted a score",
            input = IN_ASSIGN,
            exception = MSG_SCORE_INCOMPLETE)
    void UTC059_completeDefense_advisorScoreMissing_throwAppException() {
        prepareComplete(DefenseScoreCalculator.calculate(List.of(), bd("7", "9"), bd("7", "8", "9")), 3);
        stubThesisScore();

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_SCORE_INCOMPLETE, MSG_SCORE_INCOMPLETE);
    }

    @Test
    @UnitTestCase(id = "UTC060", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All sheets are submitted but the supervisor and examiner scores have not been recorded for the student",
            input = IN_ASSIGN,
            exception = MSG_SCORE_INCOMPLETE)
    void UTC060_completeDefense_noRecordedScore_throwAppException() {
        prepareComplete(passedOutcome(), 5);
        given(evaluationSheetService.findThesisScore(11L)).willReturn(Optional.empty());

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_SCORE_INCOMPLETE, MSG_SCORE_INCOMPLETE);
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "completeDefense", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All sheets are submitted, the supervisor score is recorded but the examiner score is not",
            input = IN_ASSIGN,
            exception = MSG_SCORE_INCOMPLETE)
    void UTC061_completeDefense_examinerScoreNotRecorded_throwAppException() {
        prepareComplete(passedOutcome(), 5);
        given(evaluationSheetService.findThesisScore(11L)).willReturn(Optional.of(
                ThesisScore.builder().thesisTopic(topic).advisorScore(new BigDecimal("8.0")).examinerScore(null).build()));

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_SCORE_INCOMPLETE, MSG_SCORE_INCOMPLETE);
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All scores are complete but the secretary has not created any minutes",
            input = IN_ASSIGN,
            exception = MSG_MINUTES_NOT_FINALIZED)
    void UTC062_completeDefense_noMinutes_throwAppException() {
        prepareComplete(passedOutcome(), 5);
        stubThesisScore();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED, MSG_MINUTES_NOT_FINALIZED);
    }

    @Test
    @UnitTestCase(id = "UTC063", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All scores are complete but the minutes are still a draft",
            input = IN_ASSIGN,
            exception = MSG_MINUTES_NOT_FINALIZED)
    void UTC063_completeDefense_draftMinutes_throwAppException() {
        prepareComplete(passedOutcome(), 5);
        stubThesisScore();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(minutes(DefenseMinutesStatus.DRAFT)));

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED, MSG_MINUTES_NOT_FINALIZED);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC064", method = "completeDefense", type = Type.NORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All 5 council sheets are submitted, the scores give a passing result, the minutes are finalized without a revision requirement. The other 2 students of the council have completed their defense or failed the review",
            input = IN_ASSIGN,
            returns = "The defense is completed by the current lecturer. The student's topic moves to the defense-completed stage and is marked completed. The council is completed because every student is done. The result notification is sent to the student without a revision")
    void UTC064_completeDefense_passedNoRevision_completeTopicAndCouncil() {
        prepareComplete(passedOutcome(), 5);
        stubThesisScore();
        DefenseMinutes m = minutes(DefenseMinutesStatus.FINALIZED);
        m.setRevisionRequired(false);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));
        DefenseAssignment doneA = assignment(22L, topic(12L, student(502L, "2251172002", "Ngô Thị", "Lan"), advisor,
                ThesisStage.STAGE_6_DEFENSE_COMPLETED), DefenseStatus.COMPLETED, 2);
        DefenseAssignment failedB = assignment(23L, topic(13L, student(503L, "2251172003", "Đỗ Minh", "Quân"), advisor,
                ThesisStage.STAGE_4_REPORT_APPROVED), DefenseStatus.FAILED_REVIEW, 3);
        given(assignmentRepository.findAllByCouncilId(5L)).willReturn(List.of(assignment, doneA, failedB));

        service.completeDefense(assignment.getPublicId());

        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.COMPLETED);
        assertThat(assignment.getCompletedAt()).isNotNull();
        assertThat(assignment.getCompletedBy()).isSameAs(me);
        verify(assignmentRepository).save(assignment);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_6_DEFENSE_COMPLETED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.COMPLETED);
        verify(thesisTopicService).save(topic);
        verify(defenseRevisionService, never()).createRevision(any(), any());
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.COMPLETED);
        verify(councilRepository).save(council);
        verify(eventPublisher).publishEvent(new DefenseCompletedEvent(21L, false));
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "completeDefense", type = Type.NORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". The scores give a passing result and the minutes are finalized with a revision requirement. Another student of the council has not defended yet",
            input = IN_ASSIGN,
            returns = "The defense is completed and the topic moves to the defense-completed stage but stays in progress, waiting for the revised report. A revision request is created. The council stays published because another student has not finished. The notification tells that a revision is required")
    void UTC065_completeDefense_passedWithRevision_createRevision() {
        prepareComplete(passedOutcome(), 5);
        stubThesisScore();
        DefenseMinutes m = minutes(DefenseMinutesStatus.FINALIZED);
        m.setRevisionRequired(true);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));
        DefenseAssignment pendingOther = assignment(22L, topic(12L, student(502L, "2251172002", "Ngô Thị", "Lan"), advisor,
                ThesisStage.STAGE_5_REVIEW_PASSED), DefenseStatus.SCHEDULED, 2);
        given(assignmentRepository.findAllByCouncilId(5L)).willReturn(List.of(assignment, pendingOther));

        service.completeDefense(assignment.getPublicId());

        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_6_DEFENSE_COMPLETED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(defenseRevisionService).createRevision(assignment, m);
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.PUBLISHED);
        verify(councilRepository, never()).save(any());
        verify(eventPublisher).publishEvent(new DefenseCompletedEvent(21L, true));
    }

    @Test
    @UnitTestCase(id = "UTC066", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started" + ". All sheets are submitted and the scores give a failing result (council score 5.0, final score 5.0), the minutes are finalized",
            input = IN_ASSIGN,
            returns = "The defense is completed but the student's topic is disqualified with the reason \"Điểm trung bình Hội đồng dưới trung bình\" and stays at the review-passed stage. No revision request is created")
    void UTC066_completeDefense_failed_disqualifyTopic() {
        prepareComplete(failedOutcome(), 3);
        stubThesisScore();
        DefenseMinutes m = minutes(DefenseMinutesStatus.FINALIZED);
        m.setRevisionRequired(true);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));
        given(assignmentRepository.findAllByCouncilId(5L)).willReturn(List.of(assignment));

        service.completeDefense(assignment.getPublicId());

        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.COMPLETED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo("Điểm trung bình Hội đồng dưới trung bình");
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_5_REVIEW_PASSED);
        verify(defenseRevisionService, never()).createRevision(any(), any());
        verify(thesisTopicService).save(topic);
        verify(eventPublisher).publishEvent(new DefenseCompletedEvent(21L, false));
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "getDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". Examiner Lê Minh Cường has submitted the review sheet. Examiner TS. Nguyễn Văn An has questions in a draft sheet only",
            input = IN_ASSIGN,
            returns = "Only the 2 questions of the examiner Lê Minh Cường (PB 2) are returned; the draft questions of the other examiner are not shown")
    void UTC067_getDefenseMinutes_onlySubmittedExaminerQuestions() {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_MINUTES);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());
        given(evaluationSheetService.findSubmittedSheets(11L, EvaluationType.EXAMINER))
                .willReturn(List.of(EvaluationSheet.builder().evaluator(coAdvisor).build()));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(21L)).willReturn(List.of(
                examinerAssignment(1, advisor, "Câu hỏi nháp 1", "Câu hỏi nháp 2"),
                examinerAssignment(2, coAdvisor, "Kiến trúc hệ thống?", "Cách kiểm thử?")));

        DefenseMinutesResponse result = service.getDefenseMinutes(assignment.getPublicId());

        assertThat(result.getExaminerQuestions()).singleElement().satisfies(q -> {
            assertThat(q.getExaminerOrder()).isEqualTo(2);
            assertThat(q.getExaminerName()).isEqualTo("Lê Minh Cường");
            assertThat(q.getQuestion1()).isEqualTo("Kiến trúc hệ thống?");
            assertThat(q.getQuestion2()).isEqualTo("Cách kiểm thử?");
        });
    }

    private ExaminerAssignment examinerAssignment(int order, Teacher examiner, String question1, String question2) {
        return ExaminerAssignment.builder()
                .defenseAssignment(assignment)
                .councilMember(DefenseCouncilMember.builder().council(council).teacher(examiner).build())
                .examinerOrder(order)
                .question1(question1)
                .question2(question2)
                .build();
    }

    // ===================== getGraderSheet (xem thử phiếu điểm lệch) =====================

    private DefenseCouncilMember graderMember(Long teacherId, String name) {
        Teacher teacher = Teacher.builder().id(teacherId)
                .account(Account.builder().id(300 + teacherId).firstName("Giảng viên").lastName(name).build()).build();
        return DefenseCouncilMember.builder().council(council).teacher(teacher).role(CouncilMemberRole.COUNCIL_MEMBER).build();
    }

    private EvaluationSheet graderSheet(Teacher teacher, String total) {
        return EvaluationSheet.builder().evaluator(teacher).status(EvaluationSheetStatus.SUBMITTED)
                .totalScore(new BigDecimal(total)).template(template).build();
    }

    // 4 thành viên: người thứ 2 chưa nộp; GVHD và 2 GVPB đã nộp
    private DefenseScoreSnapshot graderSnapshot(boolean allExaminersSubmitted) {
        List<DefenseCouncilMember> members = List.of(graderMember(31L, "A"), graderMember(32L, "B"),
                graderMember(33L, "C"), graderMember(34L, "D"));
        Map<Long, EvaluationSheet> memberSheets = Map.of(
                31L, graderSheet(members.get(0).getTeacher(), "8.45000"),
                33L, graderSheet(members.get(2).getTeacher(), "6.50000"),
                34L, graderSheet(members.get(3).getTeacher(), "8.20000"));
        DefenseCouncilMember pb1 = graderMember(41L, "PB1");
        DefenseCouncilMember pb2 = graderMember(42L, "PB2");
        List<ExaminerAssignment> examiners = List.of(
                ExaminerAssignment.builder().councilMember(pb1).examinerOrder(1).build(),
                ExaminerAssignment.builder().councilMember(pb2).examinerOrder(2).build());
        Map<Long, EvaluationSheet> examinerSheets = allExaminersSubmitted
                ? Map.of(41L, graderSheet(pb1.getTeacher(), "7.00000"), 42L, graderSheet(pb2.getTeacher(), "9.00000"))
                : Map.of(41L, graderSheet(pb1.getTeacher(), "7.00000"));
        return new DefenseScoreSnapshot(assignment, List.of(advisor), Map.of(advisor.getId(), graderSheet(advisor, "8.00000")),
                examiners, examinerSheets, members, memberSheets, 3, passedOutcome(), Map.of(), Map.of());
    }

    private UUID memberId(DefenseScoreSnapshot snapshot, int index) {
        return snapshot.members().get(index).getTeacher().getPublicId();
    }

    private void stubGraderSheet(DefenseScoreSnapshot snapshot) {
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES);
        given(scoreSnapshotService.load(assignment)).willReturn(snapshot);
    }

    @Test
    @UnitTestCase(id = "UTC068", method = "getGraderSheet", type = Type.NORMAL,
            precondition = PRE_OK + ". The third council member scored 6.5; the second member has not submitted",
            input = "group = COUNCIL, graderPublicId = third member",
            returns = "The third member\'s sheet is shown with unrounded scores; the absent member is left out so the grader is the 2nd of 3 council scores. Nothing is saved")
    void UTC068_getGraderSheet_councilMember_returnSheetAndTrialInput() {
        DefenseScoreSnapshot snapshot = graderSnapshot(true);
        stubGraderSheet(snapshot);
        given(evaluationSheetService.getSheetDetail(eq(template), any()))
                .willReturn(com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse
                        .builder().groups(List.of()).build());

        var result = service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.COUNCIL,
                memberId(snapshot, 2));

        assertThat(result.getTeacherName()).isEqualTo("Giảng viên C");
        assertThat(result.getTotalScore()).isEqualByComparingTo("6.5");
        assertThat(result.getTrialInput().getCouncilScores())
                .containsExactly(new BigDecimal("8.45000"), new BigDecimal("6.50000"), new BigDecimal("8.20000"));
        assertThat(result.getTrialInput().getTargetIndex()).isEqualTo(1);
        verify(scoreSnapshotService, never()).recalculate(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC069", method = "getGraderSheet", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The second examiner has not submitted",
            input = "group = EXAMINER, graderPublicId = first examiner",
            returns = "The first examiner\'s sheet is shown but there is not enough data to try scores")
    void UTC069_getGraderSheet_notEnoughScores_noTrialInput() {
        DefenseScoreSnapshot snapshot = graderSnapshot(false);
        stubGraderSheet(snapshot);
        given(evaluationSheetService.getSheetDetail(eq(template), any()))
                .willReturn(com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse
                        .builder().groups(List.of()).build());

        var result = service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.EXAMINER,
                snapshot.examiners().get(0).getCouncilMember().getTeacher().getPublicId());

        assertThat(result.getTeacherName()).isEqualTo("Giảng viên PB1");
        assertThat(result.getTrialInput()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC070", method = "getGraderSheet", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The second council member has not submitted",
            input = "group = COUNCIL, graderPublicId = second member",
            exception = "Người chấm này chưa nộp phiếu hoặc không có trong bảng điểm của sinh viên")
    void UTC070_getGraderSheet_notSubmitted_throwAppException() {
        DefenseScoreSnapshot snapshot = graderSnapshot(true);
        stubGraderSheet(snapshot);

        assertThatThrownBy(() -> service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.COUNCIL, memberId(snapshot, 1)))
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC071", method = "getGraderSheet", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The requested lecturer is a council member, not a supervisor",
            input = "group = ADVISOR, graderPublicId = a lecturer who is not (or no longer) in that group",
            exception = "Người chấm này chưa nộp phiếu hoặc không có trong bảng điểm của sinh viên")
    void UTC071_getGraderSheet_graderNotInGroup_throwAppException() {
        DefenseScoreSnapshot snapshot = graderSnapshot(true);
        stubGraderSheet(snapshot);

        assertThatThrownBy(() -> service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.ADVISOR, memberId(snapshot, 0)))
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "getGraderSheet", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The current lecturer is not allowed to see the council\'s final scores",
            input = "group = COUNCIL, graderPublicId = first member",
            exception = "The permission error is returned and no score is loaded")
    void UTC072_getGraderSheet_noPermission_throwAppException() {
        stubAssignment();
        stubMe();
        doThrow(new AppException(ErrorCode.FORBIDDEN)).when(councilPermissionService)
                .requirePermission(council, me, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES);

        assertThatThrownBy(() -> service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.COUNCIL, UUID.randomUUID()))
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);

        verify(scoreSnapshotService, never()).load(any());
    }

    @Test
    @UnitTestCase(id = "UTC073", method = "getGraderSheet", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The current lecturer may see final scores but is a reviewer of this student and has not submitted the review sheet",
            input = "group = ADVISOR, graderPublicId = the supervisor",
            exception = "The reviewer must submit before seeing other sheets")
    void UTC073_getGraderSheet_pendingReviewer_throwAppException() {
        DefenseCouncilMember mine = DefenseCouncilMember.builder().council(council).teacher(me)
                .role(CouncilMemberRole.CHAIRPERSON).build();
        DefenseScoreSnapshot snapshot = new DefenseScoreSnapshot(assignment, List.of(advisor),
                Map.of(advisor.getId(), graderSheet(advisor, "8.00000")),
                List.of(ExaminerAssignment.builder().councilMember(mine).examinerOrder(1).build()), Map.of(),
                List.of(), Map.of(), 0, passedOutcome(), Map.of(), Map.of());
        stubGraderSheet(snapshot);

        assertThatThrownBy(() -> service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.ADVISOR,
                advisor.getPublicId()))
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);

        verify(evaluationSheetService, never()).getSheetDetail(any(), any());
    }

    // ===================== exportCouncilEvaluation =====================

    // exportCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC076", method = "exportCouncilEvaluation", type = Type.NORMAL,
            precondition = PRE_OK + ". The current lecturer has saved a council grading sheet for the student",
            input = IN_ASSIGN,
            returns = "The rubric summary file \"PhieuHoiDong.docx\" is generated from the semester council template and the lecturer's sheet, without examiner questions")
    void UTC076_exportCouncilEvaluation_withSheet_renderFile() {
        EvaluationSheet sheet = EvaluationSheet.builder().thesisTopic(topic).evaluator(me).build();
        com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile file =
                new com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile("PhieuHoiDong.docx", new byte[]{1});
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        given(evaluationSheetService.findSheet(11L, 1L, EvaluationType.COUNCIL)).willReturn(Optional.of(sheet));
        given(rubricSheetFileService.render(template, sheet, me, topic, null, null)).willReturn(file);

        var result = service.exportCouncilEvaluation(assignment.getPublicId());

        assertThat(result).isSameAs(file);
        verify(rubricSheetFileService).render(eq(template), eq(sheet), eq(me), eq(topic), eq(null), eq(null));
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "exportCouncilEvaluation", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The current lecturer has not created a council grading sheet yet",
            input = IN_ASSIGN,
            returns = "A blank rubric summary file \"PhieuHoiDong.docx\" is generated without a sheet")
    void UTC077_exportCouncilEvaluation_noSheet_renderBlankFile() {
        com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile file =
                new com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile("PhieuHoiDong.docx", new byte[]{1});
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);
        given(evaluationSheetService.findSheet(11L, 1L, EvaluationType.COUNCIL)).willReturn(Optional.empty());
        given(rubricSheetFileService.render(template, null, me, topic, null, null)).willReturn(file);

        var result = service.exportCouncilEvaluation(assignment.getPublicId());

        assertThat(result).isSameAs(file);
    }

    @Test
    @UnitTestCase(id = "UTC078", method = "exportCouncilEvaluation", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The semester has no council grading rubric configured",
            input = IN_ASSIGN,
            exception = MSG_NO_TEMPLATE)
    void UTC078_exportCouncilEvaluation_noTemplate_throwAppException() {
        semester.setCouncilTemplate(null);
        stubAssignment();
        stubMe();
        stubPermission(CouncilPermissionService.GRADE_COUNCIL);

        assertAppError(() -> service.exportCouncilEvaluation(assignment.getPublicId()),
                ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED, MSG_NO_TEMPLATE);
        verify(rubricSheetFileService, never()).render(any(), any(), any(), any(), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC079", method = "exportCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "No student assignment matches the given identifier",
            input = "defenseAssignmentPublicId = non-existent student assignment identifier",
            exception = MSG_ASSIGN_NOT_FOUND)
    void UTC079_exportCouncilEvaluation_assignmentNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.exportCouncilEvaluation(missing), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND, MSG_ASSIGN_NOT_FOUND);
        verify(rubricSheetFileService, never()).render(any(), any(), any(), any(), any(), any());
    }

    // ===================== reopenDefenseMinutes =====================

    // reopenDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC080", method = "reopenDefenseMinutes", type = Type.NORMAL,
            precondition = PRE_OK + ". The secretary has finalized the minutes and the defense is not completed yet",
            input = IN_ASSIGN,
            returns = "The minutes return to draft and the finalized time is cleared so the secretary can edit them again")
    void UTC080_reopenDefenseMinutes_finalized_backToDraft() {
        DefenseMinutes m = filledMinutes(false, null);
        m.setStatus(DefenseMinutesStatus.FINALIZED);
        m.setFinalizedAt(LocalDateTime.of(2026, 12, 10, 10, 0));
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));

        service.reopenDefenseMinutes(assignment.getPublicId());

        verify(defenseLockService).lockAssignment(assignment.getPublicId());
        assertThat(m.getStatus()).isEqualTo(DefenseMinutesStatus.DRAFT);
        assertThat(m.getFinalizedAt()).isNull();
        verify(minutesRepository).save(m);
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "reopenDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The minutes are still a draft",
            input = IN_ASSIGN,
            exception = "Chỉ mở lại được biên bản đã chốt")
    void UTC081_reopenDefenseMinutes_draft_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(minutes(DefenseMinutesStatus.DRAFT)));

        assertAppError(() -> service.reopenDefenseMinutes(assignment.getPublicId()),
                ErrorCode.DEFENSE_MINUTES_NOT_REOPENABLE, "Chỉ mở lại được biên bản đã chốt");
        verify(minutesRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC082", method = "reopenDefenseMinutes", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The secretary has not created any minutes",
            input = IN_ASSIGN,
            exception = MSG_MINUTES_NOT_FOUND)
    void UTC082_reopenDefenseMinutes_noMinutes_throwAppException() {
        prepareFinalize();
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.empty());

        assertAppError(() -> service.reopenDefenseMinutes(assignment.getPublicId()),
                ErrorCode.DEFENSE_MINUTES_NOT_FOUND, MSG_MINUTES_NOT_FOUND);
        verify(minutesRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC083", method = "reopenDefenseMinutes", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 is published. The defense of student Phạm Văn Hùng has already been completed. The current lecturer may update minutes",
            input = IN_ASSIGN,
            exception = MSG_NOT_ALLOWED)
    void UTC083_reopenDefenseMinutes_defenseCompleted_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        prepareFinalize();

        assertAppError(() -> service.reopenDefenseMinutes(assignment.getPublicId()),
                ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED, MSG_NOT_ALLOWED);
        verify(minutesRepository, never()).save(any());
    }

    // ===================== completeDefense (bổ sung) =====================

    private DefenseCouncilMember councilMember(Long teacherId, String first, String last) {
        Account account = first == null ? null
                : Account.builder().id(400 + teacherId).firstName(first).lastName(last).build();
        return DefenseCouncilMember.builder().council(council).teacher(Teacher.builder().id(teacherId).account(account).build())
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
    }

    private EvaluationSheet councilSheet(Teacher teacher, EvaluationSheetStatus status) {
        return EvaluationSheet.builder().thesisTopic(topic).evaluator(teacher).status(status)
                .totalScore(status == EvaluationSheetStatus.SUBMITTED ? new BigDecimal("8.0") : null).build();
    }

    /** 3 thành viên đã nộp, 1 thành viên đang để nháp (Giảng viên Bình hoặc giảng viên thiếu tài khoản), 1 chưa mở phiếu. */
    private DefenseScoreSnapshot snapshotWithDraft(DefenseCouncilMember draftMember) {
        List<DefenseCouncilMember> members = List.of(councilMember(31L, "Giảng viên", "An"),
                councilMember(32L, "Giảng viên", "Hà"), councilMember(33L, "Giảng viên", "Lan"),
                draftMember, councilMember(35L, "Giảng viên", "Tú"));
        Map<Long, EvaluationSheet> sheets = Map.of(
                31L, councilSheet(members.get(0).getTeacher(), EvaluationSheetStatus.SUBMITTED),
                32L, councilSheet(members.get(1).getTeacher(), EvaluationSheetStatus.SUBMITTED),
                33L, councilSheet(members.get(2).getTeacher(), EvaluationSheetStatus.SUBMITTED),
                draftMember.getTeacher().getId(), councilSheet(draftMember.getTeacher(), EvaluationSheetStatus.DRAFT));
        return new DefenseScoreSnapshot(assignment, List.of(), Map.of(), List.of(), Map.of(), members, sheets,
                3, passedOutcome(), Map.of(), Map.of());
    }

    private void prepareCompleteWith(DefenseScoreSnapshot snapshot) {
        stubMe();
        stubAssignment();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);
        assignment.setDefenseStartTime(LocalDateTime.now().minusHours(1));
        given(scoreSnapshotService.recalculate(assignment)).willReturn(snapshot);
        stubThesisScore();
        DefenseMinutes m = minutes(DefenseMinutesStatus.FINALIZED);
        m.setRevisionRequired(false);
        given(minutesRepository.findByDefenseAssignmentId(21L)).willReturn(Optional.of(m));
    }

    // completeDefense(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC084", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started. 3 of 5 council members submitted, Giảng viên Bình still keeps a draft sheet; the scores give a passing result and the minutes are finalized",
            input = IN_ASSIGN,
            exception = "Còn thành viên đang để phiếu nháp: Giảng viên Bình. Xác nhận coi những người này vắng để hoàn tất")
    void UTC084_completeDefense_memberWithDraftNotConfirmed_throwAppException() {
        prepareCompleteWith(snapshotWithDraft(councilMember(34L, "Giảng viên", "Bình")));

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_COUNCIL_DRAFT_PENDING,
                "Còn thành viên đang để phiếu nháp: Giảng viên Bình. Xác nhận coi những người này vắng để hoàn tất");
        verify(assignmentRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC085", method = "completeDefense", type = Type.NORMAL,
            precondition = PRE_OK + ". The student's defense time has already started. 3 of 5 council members submitted, one member whose account information is missing still keeps a draft sheet; the scores give a passing result, the minutes are finalized without revision. Another student of the council has not defended yet",
            input = IN_ASSIGN + "\n" +
                    "confirmAbsent = true",
            returns = "The draft member is treated as absent and the defense is completed: the topic moves to the defense-completed stage and is marked completed; the council stays published; the result notification is sent without a revision")
    void UTC085_completeDefense_confirmAbsent_completeDespiteDraft() {
        prepareCompleteWith(snapshotWithDraft(councilMember(34L, null, null)));
        DefenseAssignment waiting = assignment(22L, topic(12L, student(502L, "2251172002", "Ngô Thị", "Lan"), advisor,
                ThesisStage.STAGE_5_REVIEW_PASSED), DefenseStatus.SCHEDULED, 2);
        given(assignmentRepository.findAllByCouncilId(5L)).willReturn(List.of(assignment, waiting));

        service.completeDefense(assignment.getPublicId(), true);

        verify(defenseLockService).lockCouncilAndAssignment(assignment.getPublicId());
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.COMPLETED);
        assertThat(assignment.getCompletedBy()).isSameAs(me);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_6_DEFENSE_COMPLETED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.COMPLETED);
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.PUBLISHED);
        verify(councilRepository, never()).save(any());
        verify(eventPublisher).publishEvent(new DefenseCompletedEvent(21L, false));
    }

    @Test
    @UnitTestCase(id = "UTC086", method = "completeDefense", type = Type.BOUNDARY,
            precondition = PRE_OK + ". The student's defense time has already started. The score data has no council member list (3 sheets counted as submitted); the scores give a passing result and the minutes are finalized. Another student of the council has not defended yet",
            input = IN_ASSIGN,
            returns = "No draft member is found and the defense is completed: the topic is marked completed")
    void UTC086_completeDefense_noMemberList_noDraftCheck() {
        prepareCompleteWith(new DefenseScoreSnapshot(assignment, List.of(), Map.of(), List.of(), Map.of(), null, null,
                3, passedOutcome(), Map.of(), Map.of()));
        DefenseAssignment waiting = assignment(22L, topic(12L, student(502L, "2251172002", "Ngô Thị", "Lan"), advisor,
                ThesisStage.STAGE_5_REVIEW_PASSED), DefenseStatus.SCHEDULED, 2);
        given(assignmentRepository.findAllByCouncilId(5L)).willReturn(List.of(assignment, waiting));

        service.completeDefense(assignment.getPublicId());

        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.COMPLETED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.COMPLETED);
        verify(eventPublisher).publishEvent(new DefenseCompletedEvent(21L, false));
    }

    @Test
    @UnitTestCase(id = "UTC087", method = "completeDefense", type = Type.ABNORMAL,
            precondition = PRE_OK + ". The student's defense time has already started. The score data is marked complete but has no council score and no final score; supervisor and examiner scores are recorded",
            input = IN_ASSIGN,
            exception = MSG_SCORE_INCOMPLETE)
    void UTC087_completeDefense_completeOutcomeWithoutScores_throwAppException() {
        DefenseScoreCalculator.Outcome noScore = new DefenseScoreCalculator.Outcome(true, List.of(), List.of(), List.of(),
                null, null, DefenseScoreResult.PENDING);
        prepareComplete(noScore, 5);
        stubThesisScore();

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_SCORE_INCOMPLETE, MSG_SCORE_INCOMPLETE);
        verify(minutesRepository, never()).findByDefenseAssignmentId(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC088", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 of the major Kỹ thuật phần mềm is published. Student Phạm Văn Hùng (2251172001), supervised by TS. Nguyễn Văn An, has passed the review and is in progress but has no defense slot yet. The current lecturer Trần Văn Minh is a member of the council with the needed permission" + ". The defense organization milestone of the semester starts at 07:30 10/01/2099",
            input = IN_ASSIGN,
            exception = "Chỉ được hoàn tất bảo vệ từ 07:30 10/01/2099")
    void UTC088_completeDefense_noSlotBeforeMilestone_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        assignment.setSlotOrder(null);
        stubMe();
        stubAssignment();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(LocalDateTime.of(2099, 1, 10, 7, 30))
                        .endDate(LocalDateTime.of(2099, 1, 31, 23, 59)).build()));

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEFENSE_COMPLETE_TOO_EARLY,
                "Chỉ được hoàn tất bảo vệ từ 07:30 10/01/2099");
        verify(scoreSnapshotService, never()).recalculate(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC089", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "Council Hội đồng 1 of the major Kỹ thuật phần mềm is published. Student Phạm Văn Hùng (2251172001), supervised by TS. Nguyễn Văn An, has passed the review and is in progress but has no defense slot yet. The current lecturer Trần Văn Minh is a member of the council with the needed permission" + ". The semester has no defense organization milestone",
            input = IN_ASSIGN,
            exception = "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng")
    void UTC089_completeDefense_noSlotNoMilestone_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        stubMe();
        stubAssignment();
        stubPermission(CouncilPermissionService.COMPLETE_DEFENSE);
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.empty());

        assertAppError(() -> service.completeDefense(assignment.getPublicId()), ErrorCode.DEADLINE_NOT_CONFIGURED,
                "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng");
        verify(scoreSnapshotService, never()).recalculate(any());
    }

    // ===================== getGraderSheet (bổ sung) =====================

    private void stubSheetDetail() {
        given(evaluationSheetService.getSheetDetail(eq(template), any()))
                .willReturn(com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse
                        .builder().groups(List.of()).build());
    }

    // getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group, UUID graderPublicId)
    @Test
    @UnitTestCase(id = "UTC090", method = "getGraderSheet", type = Type.NORMAL,
            precondition = PRE_OK + ". The supervisor TS. Nguyễn Văn An scored 8.0, both examiners and 3 of 4 council members submitted",
            input = "defenseAssignmentPublicId = student Phạm Văn Hùng in Hội đồng 1\n" +
                    "group = ADVISOR\n" +
                    "graderPublicId = supervisor Nguyễn Văn An",
            returns = "The supervisor's sheet (total 8.0) is shown with trial data: supervisor score [8.0], examiner scores [7.0, 9.0], 3 council scores; the supervisor is the 1st score of his group")
    void UTC090_getGraderSheet_advisor_returnTrialInputForAdvisor() {
        DefenseScoreSnapshot snapshot = graderSnapshot(true);
        stubGraderSheet(snapshot);
        stubSheetDetail();

        var result = service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.ADVISOR, advisor.getPublicId());

        assertThat(result.getTeacherName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getStudentName()).isEqualTo("Phạm Văn Hùng");
        assertThat(result.getTotalScore()).isEqualByComparingTo("8.0");
        assertThat(result.getTrialInput().getAdvisorScores()).containsExactly(new BigDecimal("8.00000"));
        assertThat(result.getTrialInput().getExaminerScores())
                .containsExactly(new BigDecimal("7.00000"), new BigDecimal("9.00000"));
        assertThat(result.getTrialInput().getCouncilScores()).hasSize(3);
        assertThat(result.getTrialInput().getTargetIndex()).isEqualTo(0);
    }

    @Test
    @UnitTestCase(id = "UTC091", method = "getGraderSheet", type = Type.NORMAL,
            precondition = PRE_OK + ". The supervisor, both examiners (PB1 7.0, PB2 9.0) and 3 of 4 council members submitted",
            input = "defenseAssignmentPublicId = student Phạm Văn Hùng in Hội đồng 1\n" +
                    "group = EXAMINER\n" +
                    "graderPublicId = second examiner Giảng viên PB2",
            returns = "The second examiner's sheet (total 9.0) is shown with trial data; the grader is the 2nd score of the examiner group")
    void UTC091_getGraderSheet_secondExaminer_returnTrialInputForExaminer() {
        DefenseScoreSnapshot snapshot = graderSnapshot(true);
        stubGraderSheet(snapshot);
        stubSheetDetail();

        var result = service.getGraderSheet(assignment.getPublicId(), DefenseScoreGroup.EXAMINER,
                snapshot.examiners().get(1).getCouncilMember().getTeacher().getPublicId());

        assertThat(result.getTeacherName()).isEqualTo("Giảng viên PB2");
        assertThat(result.getTotalScore()).isEqualByComparingTo("9.0");
        assertThat(result.getTrialInput().getTargetIndex()).isEqualTo(1);
    }
}
