package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScoreBoardAccess;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseMinutesRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseRevisionRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpSubscription;
import org.springframework.messaging.simp.user.SimpSubscriptionMatcher;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScoreBoardServiceImplTest {

    private static final String PRECONDITION = "The viewer is the chairperson of the council (may see all council "
            + "scores) and is also one of the two reviewers of the student. The supervisor has submitted a score of 8.0. ";

    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseMinutesRepository minutesRepository;
    @Mock DefenseRevisionRepository revisionRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AuthenticationService authenticationService;
    @Mock CouncilPermissionService councilPermissionService;
    @Mock DefenseScoreSnapshotService scoreSnapshotService;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock SimpMessagingTemplate messagingTemplate;
    @Mock SimpUserRegistry simpUserRegistry;
    @InjectMocks DefenseScoreBoardServiceImpl service;

    private Account account;
    private Teacher me;
    private Teacher advisor;
    private Major major;
    private DefenseCouncil council;
    private DefenseCouncilMember myMembership;
    private DefenseAssignment assignment;

    @BeforeEach
    void setUp() {
        account = Account.builder().id(70L).firstName("Nguyễn Văn").lastName("Hùng").build();
        me = Teacher.builder().id(7L).account(account).build();
        advisor = Teacher.builder().id(8L)
                .account(Account.builder().id(80L).firstName("Đỗ").lastName("Cường").build()).build();
        major = Major.builder().id(3L).build();
        council = DefenseCouncil.builder().id(1L).code("HD01").major(major)
                .semester(Semester.builder().id(5L).build()).build();
        myMembership = DefenseCouncilMember.builder().council(council).teacher(me)
                .role(CouncilMemberRole.CHAIRPERSON).build();
        assignment = DefenseAssignment.builder().id(100L).council(council)
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();

        // Dữ liệu dùng chung cho các case getScoreBoard / resolveAccess; case khác không dùng hết nên để lenient
        lenient().when(assignmentRepository.findByPublicId(assignment.getPublicId())).thenReturn(Optional.of(assignment));
        lenient().when(authenticationService.getAccountInfo()).thenReturn(account);
        lenient().when(accountQueryService.findTeacherByAccountId(70L)).thenReturn(Optional.of(me));
        lenient().when(memberRepository.findMembership(1L, 5L, 7L)).thenReturn(Optional.of(myMembership));
        lenient().when(councilPermissionService.hasPermission(myMembership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private EvaluationSheet sheet(Teacher teacher, EvaluationSheetStatus status, String total) {
        return EvaluationSheet.builder().evaluator(teacher).status(status).totalScore(new BigDecimal(total)).build();
    }

    private void stubSnapshot(EvaluationSheetStatus myReviewStatus) {
        ExaminerAssignment mine = ExaminerAssignment.builder().councilMember(myMembership).examinerOrder(1).build();
        given(scoreSnapshotService.load(assignment)).willReturn(new DefenseScoreSnapshot(assignment,
                List.of(advisor), Map.of(8L, sheet(advisor, EvaluationSheetStatus.SUBMITTED, "8.00000")),
                List.of(mine), Map.of(7L, sheet(me, myReviewStatus, "7.00000")),
                List.of(), Map.of(), 0, null, Map.of(), Map.of()));
    }

    // Bảng điểm của 1 sinh viên: GVHD đã nộp 8.0, đã tính xong điểm (Hội đồng 7.5, Tổng kết 7.8, Đạt), viewer không phải GVPB
    private DefenseScoreSnapshot completedSnapshot(DefenseAssignment a) {
        DefenseScoreCalculator.Outcome outcome = new DefenseScoreCalculator.Outcome(true, List.of(), List.of(), List.of(),
                new BigDecimal("7.5"), new BigDecimal("7.8"), DefenseScoreResult.PASSED);
        EvaluationSheet advisorSheet = sheet(advisor, EvaluationSheetStatus.SUBMITTED, "8.00000");
        advisorSheet.setId(900L);
        return new DefenseScoreSnapshot(a,
                List.of(advisor), Map.of(8L, advisorSheet),
                List.of(), Map.of(), List.of(), Map.of(), 0, outcome, Map.of(), Map.of());
    }

    private void loginWithRoles(String... roles) {
        List<SimpleGrantedAuthority> authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("70", null, authorities));
    }

    private DefenseAssignment councilStudent(long id, Integer slotOrder, ThesisStage stage, Student student, Teacher lecturer) {
        ThesisTopic topic = ThesisTopic.builder().id(id).name("Đề tài " + id).student(student).lecturer(lecturer)
                .currentStage(stage).build();
        return DefenseAssignment.builder().id(id).council(council).thesisTopic(topic).slotOrder(slotOrder)
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();
    }

    // ===== getScoreBoard =====

    @Test
    @UnitTestCase(id = "UTC001", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = PRECONDITION + "The viewer's review sheet is still a draft",
            input = "defenseAssignmentPublicId = that student",
            returns = "The supervision score and the totals are hidden although the viewer is the chairperson")
    void UTC001_getScoreBoard_pendingReviewer_hideAdvisorScore() {
        stubSnapshot(EvaluationSheetStatus.DRAFT);

        DefenseScoreBoardResponse board = service.getScoreBoard(assignment.getPublicId());

        assertThat(board.getAdvisor().getScore()).isNull();
        assertThat(board.getFinalScore()).isNull();
        assertThat(board.isScoreHidden()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "resolveAccess", type = Type.ABNORMAL,
            precondition = PRECONDITION + "The viewer's review sheet is still a draft",
            input = "subscribe to the full live score board of that student",
            returns = "Only limited access, so the full live board is not available")
    void UTC002_resolveAccess_pendingReviewer_limited() {
        stubSnapshot(EvaluationSheetStatus.DRAFT);

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.LIMITED);
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "resolveAccess", type = Type.NORMAL,
            precondition = PRECONDITION + "The viewer has submitted the review sheet",
            input = "subscribe to the full live score board of that student",
            returns = "Full access as chairperson")
    void UTC003_resolveAccess_submittedReviewer_full() {
        stubSnapshot(EvaluationSheetStatus.SUBMITTED);

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.FULL);
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getScoreBoard", type = Type.NORMAL,
            precondition = "The viewer is an administrator without a lecturer profile. The supervisor has submitted a score of 8.0, "
                    + "the council score is 7.5 and the final score is 7.8 (Passed). The board has not been updated live yet",
            input = "defenseAssignmentPublicId = that student",
            returns = "The full board is shown: supervision score 8.0, council score 7.5, final score 7.8, result Passed, "
                    + "board version 0, no sheet is marked as the viewer's own")
    void UTC004_getScoreBoard_adminWithoutTeacherProfile_fullBoard() {
        loginWithRoles("ADMIN");
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));

        DefenseScoreBoardResponse board = service.getScoreBoard(assignment.getPublicId());

        assertThat(board.isScoreHidden()).isFalse();
        assertThat(board.getAdvisor().getScore()).isEqualByComparingTo("8.0");
        assertThat(board.getAdvisor().getMine()).isNull();
        assertThat(board.getCouncilScore()).isEqualByComparingTo("7.5");
        assertThat(board.getFinalScore()).isEqualByComparingTo("7.8");
        assertThat(board.getResult()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(board.getVersion()).isZero();
        verifyNoInteractions(memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getScoreBoard", type = Type.NORMAL,
            precondition = "The viewer is the head of the major Kỹ thuật phần mềm, which the council belongs to, and is not a council member. "
                    + "The scores have been fully calculated (final score 7.8)",
            input = "defenseAssignmentPublicId = that student",
            returns = "The full board is shown with final score 7.8")
    void UTC005_getScoreBoard_headOfCouncilMajor_fullBoard() {
        loginWithRoles("HEAD_OF_MAJOR");
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(3L)));
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));

        DefenseScoreBoardResponse board = service.getScoreBoard(assignment.getPublicId());

        assertThat(board.isScoreHidden()).isFalse();
        assertThat(board.getFinalScore()).isEqualByComparingTo("7.8");
        verifyNoInteractions(memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = "The student is not assigned to any defense council",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC006_getScoreBoard_assignmentNotFound_throwAppException() {
        UUID unknown = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(unknown)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getScoreBoard(unknown))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verifyNoInteractions(scoreSnapshotService);
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = "The viewer is a lecturer who is head of another major (Hệ thống thông tin) and is not a member of the council",
            input = "defenseAssignmentPublicId = that student",
            exception = "Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này")
    void UTC007_getScoreBoard_notCouncilMember_throwForbidden() {
        loginWithRoles("HEAD_OF_MAJOR");
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(9L)));
        given(memberRepository.findMembership(1L, 5L, 7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getScoreBoard(assignment.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(scoreSnapshotService);
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = "The viewer is an account without a lecturer profile and is neither administrator nor head of major",
            input = "defenseAssignmentPublicId = that student",
            exception = "Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này")
    void UTC008_getScoreBoard_noTeacherProfileNoRole_throwForbidden() {
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getScoreBoard(assignment.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getScoreBoard", type = Type.NORMAL,
            precondition = "The viewer is an ordinary member of the council (not chairperson or secretary) and not a reviewer. "
                    + "The supervisor has submitted a score of 8.0, only 0/5 council sheets are submitted",
            input = "defenseAssignmentPublicId = that student",
            returns = "The supervision score and the totals are hidden, the board is marked as hidden")
    void UTC009_getScoreBoard_ordinaryMember_scoresHidden() {
        given(councilPermissionService.hasPermission(myMembership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .willReturn(false);
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));

        DefenseScoreBoardResponse board = service.getScoreBoard(assignment.getPublicId());

        assertThat(board.isScoreHidden()).isTrue();
        assertThat(board.getAdvisor().getScore()).isNull();
        assertThat(board.getFinalScore()).isNull();
    }

    // ===== getCouncilScoreBoards =====

    @Test
    @UnitTestCase(id = "UTC010", method = "getCouncilScoreBoards", type = Type.ABNORMAL,
            precondition = "The council does not exist",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC010_getCouncilScoreBoards_councilNotFound_throwAppException() {
        UUID unknown = UUID.randomUUID();
        given(councilRepository.findWithDetailsByPublicId(unknown)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCouncilScoreBoards(unknown))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.COUNCIL_NOT_FOUND);
        verifyNoInteractions(assignmentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "getCouncilScoreBoards", type = Type.BOUNDARY,
            precondition = "The viewer is the chairperson of council HD01. The only student of the council has an approved report "
                    + "but has not passed the review yet",
            input = "councilPublicId = council HD01",
            returns = "An empty list is returned")
    void UTC011_getCouncilScoreBoards_noStudentPassedReview_emptyList() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        DefenseAssignment notReady = councilStudent(201L, 1, ThesisStage.STAGE_4_REPORT_APPROVED, null, null);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(notReady));

        List<CouncilScoreSummaryItemResponse> result = service.getCouncilScoreBoards(council.getPublicId());

        assertThat(result).isEmpty();
        verifyNoInteractions(minutesRepository, revisionRepository, scoreSnapshotService);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "getCouncilScoreBoards", type = Type.NORMAL,
            precondition = "The viewer is the chairperson of council HD01. The council has 3 students: "
                    + "student 2251172001 Trần Minh Anh (class 64HTTT1, supervisor Đỗ Cường, defense slot 2, minutes finalized with revision required, revision submitted); "
                    + "student 2251172002 without account information and without supervisor (no slot order, no minutes, no revision); "
                    + "student 2251172003 who has defended already (slot 1, minutes still draft, no revision)",
            input = "councilPublicId = council HD01",
            returns = "3 rows sorted by defense slot (slot 1, slot 2, then the student without slot). "
                    + "Row of Trần Minh Anh shows supervisor \"Đỗ Cường\", minutes finalized, revision required, revision submitted and the full board with final score 7.8. "
                    + "The student without account information has an empty name and no supervisor, minutes or revision information")
    void UTC012_getCouncilScoreBoards_chairperson_sortedRowsWithFullBoards() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Student anh = Student.builder().id(11L).studentCode("2251172001").className("64HTTT1")
                .account(Account.builder().firstName("Trần Minh").lastName("Anh").build()).build();
        Student noAccount = Student.builder().id(12L).studentCode("2251172002").build();
        Student defended = Student.builder().id(13L).studentCode("2251172003")
                .account(Account.builder().firstName(null).lastName("Bình").build()).build();
        DefenseAssignment a1 = councilStudent(301L, 2, ThesisStage.STAGE_5_REVIEW_PASSED, anh, advisor);
        DefenseAssignment a2 = councilStudent(302L, null, ThesisStage.STAGE_5_REVIEW_PASSED, noAccount, null);
        DefenseAssignment a3 = councilStudent(303L, 1, ThesisStage.STAGE_6_DEFENSE_COMPLETED, defended,
                Teacher.builder().id(9L).account(Account.builder().firstName("Lê").lastName(null).build()).build());
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(a1, a2, a3));
        DefenseMinutes m1 = DefenseMinutes.builder().defenseAssignment(a1).status(DefenseMinutesStatus.FINALIZED)
                .revisionRequired(true).build();
        DefenseMinutes m3 = DefenseMinutes.builder().defenseAssignment(a3).status(DefenseMinutesStatus.DRAFT).build();
        DefenseRevision r1 = DefenseRevision.builder().defenseAssignment(a1).status(RevisionStatus.SUBMITTED).build();
        given(minutesRepository.findAllByDefenseAssignmentIdIn(List.of(303L, 301L, 302L))).willReturn(List.of(m1, m3));
        given(revisionRepository.findAllByDefenseAssignmentIdIn(List.of(303L, 301L, 302L))).willReturn(List.of(r1));
        given(scoreSnapshotService.load(any(DefenseAssignment.class)))
                .willAnswer(inv -> completedSnapshot(inv.getArgument(0)));

        List<CouncilScoreSummaryItemResponse> result = service.getCouncilScoreBoards(council.getPublicId());

        assertThat(result).extracting(CouncilScoreSummaryItemResponse::getStudentCode)
                .containsExactly("2251172003", "2251172001", "2251172002");
        CouncilScoreSummaryItemResponse rowAnh = result.get(1);
        assertThat(rowAnh.getStudentName()).isEqualTo("Trần Minh Anh");
        assertThat(rowAnh.getClassName()).isEqualTo("64HTTT1");
        assertThat(rowAnh.getSupervisorName()).isEqualTo("Đỗ Cường");
        assertThat(rowAnh.getMinutesStatus()).isEqualTo(DefenseMinutesStatus.FINALIZED);
        assertThat(rowAnh.getRevisionRequired()).isTrue();
        assertThat(rowAnh.getRevisionPublicId()).isEqualTo(r1.getPublicId());
        assertThat(rowAnh.getRevisionStatus()).isEqualTo(RevisionStatus.SUBMITTED);
        assertThat(rowAnh.getBoard().isScoreHidden()).isFalse();
        assertThat(rowAnh.getBoard().getFinalScore()).isEqualByComparingTo("7.8");
        CouncilScoreSummaryItemResponse rowNoAccount = result.get(2);
        assertThat(rowNoAccount.getStudentName()).isEmpty();
        assertThat(rowNoAccount.getSupervisorName()).isNull();
        assertThat(rowNoAccount.getMinutesStatus()).isNull();
        assertThat(rowNoAccount.getRevisionRequired()).isNull();
        assertThat(rowNoAccount.getRevisionPublicId()).isNull();
        assertThat(rowNoAccount.getRevisionStatus()).isNull();
        CouncilScoreSummaryItemResponse rowDefended = result.get(0);
        assertThat(rowDefended.getStudentName()).isEqualTo("Bình");
        assertThat(rowDefended.getSupervisorName()).isEqualTo("Lê");
        assertThat(rowDefended.getMinutesStatus()).isEqualTo(DefenseMinutesStatus.DRAFT);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "getCouncilScoreBoards", type = Type.NORMAL,
            precondition = "The viewer is an ordinary member of council HD01 (not chairperson or secretary). "
                    + "The council has 1 student 2251172001 who passed the review, scores fully calculated, 0/5 council sheets submitted",
            input = "councilPublicId = council HD01",
            returns = "1 row is returned; the supervision score and totals in the board are hidden")
    void UTC013_getCouncilScoreBoards_ordinaryMember_boardHidden() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(councilPermissionService.hasPermission(myMembership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .willReturn(false);
        Student anh = Student.builder().id(11L).studentCode("2251172001").build();
        DefenseAssignment a1 = councilStudent(301L, 1, ThesisStage.STAGE_5_REVIEW_PASSED, anh, advisor);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(a1));
        given(minutesRepository.findAllByDefenseAssignmentIdIn(List.of(301L))).willReturn(List.of());
        given(revisionRepository.findAllByDefenseAssignmentIdIn(List.of(301L))).willReturn(List.of());
        given(scoreSnapshotService.load(a1)).willReturn(completedSnapshot(a1));

        List<CouncilScoreSummaryItemResponse> result = service.getCouncilScoreBoards(council.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getBoard().isScoreHidden()).isTrue();
        assertThat(result.get(0).getBoard().getFinalScore()).isNull();
        assertThat(result.get(0).getBoard().getAdvisor().getScore()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "getCouncilScoreBoards", type = Type.NORMAL,
            precondition = "The viewer is an administrator without a lecturer profile. "
                    + "Council HD01 has 1 student 2251172001 who passed the review, scores fully calculated (final score 7.8)",
            input = "councilPublicId = council HD01",
            returns = "1 row is returned with the full board (final score 7.8), no sheet is marked as the viewer's own")
    void UTC014_getCouncilScoreBoards_adminWithoutTeacherProfile_fullBoard() {
        loginWithRoles("ADMIN");
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Student anh = Student.builder().id(11L).studentCode("2251172001").build();
        DefenseAssignment a1 = councilStudent(301L, 1, ThesisStage.STAGE_5_REVIEW_PASSED, anh, advisor);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(List.of(a1));
        given(minutesRepository.findAllByDefenseAssignmentIdIn(List.of(301L))).willReturn(List.of());
        given(revisionRepository.findAllByDefenseAssignmentIdIn(List.of(301L))).willReturn(List.of());
        given(scoreSnapshotService.load(a1)).willReturn(completedSnapshot(a1));

        List<CouncilScoreSummaryItemResponse> result = service.getCouncilScoreBoards(council.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getBoard().isScoreHidden()).isFalse();
        assertThat(result.get(0).getBoard().getFinalScore()).isEqualByComparingTo("7.8");
        assertThat(result.get(0).getBoard().getAdvisor().getMine()).isNull();
        verifyNoInteractions(memberRepository);
    }

    // ===== resolveAccess =====

    @Test
    @UnitTestCase(id = "UTC015", method = "resolveAccess", type = Type.NORMAL,
            precondition = "The viewer is an ordinary member of the council (not chairperson or secretary)",
            input = "defenseAssignmentPublicId = that student",
            returns = "Only limited access")
    void UTC015_resolveAccess_ordinaryMember_limited() {
        given(councilPermissionService.hasPermission(myMembership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .willReturn(false);

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.LIMITED);
        verifyNoInteractions(scoreSnapshotService);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "resolveAccess", type = Type.NORMAL,
            precondition = "The viewer is an administrator without a lecturer profile",
            input = "defenseAssignmentPublicId = that student",
            returns = "Full access")
    void UTC016_resolveAccess_adminWithoutTeacherProfile_full() {
        loginWithRoles("ADMIN");
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.FULL);
        verifyNoInteractions(scoreSnapshotService);
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "resolveAccess", type = Type.NORMAL,
            precondition = "The viewer is the chairperson of the council and is not a reviewer of the student",
            input = "defenseAssignmentPublicId = that student",
            returns = "Full access")
    void UTC017_resolveAccess_chairpersonNotReviewer_full() {
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));

        assertThat(service.resolveAccess(assignment.getPublicId())).isEqualTo(ScoreBoardAccess.FULL);
    }

    // ===== broadcastByTopicId =====

    @Test
    @UnitTestCase(id = "UTC018", method = "broadcastByTopicId", type = Type.BOUNDARY,
            precondition = "The topic has not been assigned to any defense council",
            input = "topicId = topic without defense assignment",
            returns = "Nothing is sent to the live score board")
    void UTC018_broadcastByTopicId_noAssignment_nothingSent() {
        given(assignmentRepository.findByThesisTopicId(500L)).willReturn(Optional.empty());

        service.broadcastByTopicId(500L);

        verifyNoInteractions(scoreSnapshotService, messagingTemplate, simpUserRegistry);
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "broadcastByTopicId", type = Type.NORMAL,
            precondition = "The topic of the student is assigned to council HD01, scores fully calculated (final score 7.8). "
                    + "Lecturer gv01 is watching the full private board of this student; lecturer gv02 is watching another student's private board; "
                    + "another subscription has no destination",
            input = "topicId = topic of that student",
            returns = "The public board (scores hidden, version 1) is sent to everyone watching the student; "
                    + "the full board (final score 7.8, version 1) is sent only to gv01; "
                    + "opening the board afterwards shows version 1")
    void UTC019_broadcastByTopicId_withFullViewer_sendPublicAndPrivate() {
        given(assignmentRepository.findByThesisTopicId(500L)).willReturn(Optional.of(assignment));
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));
        String queue = DefenseScoreBoardServiceImpl.USER_QUEUE_PREFIX + assignment.getPublicId();
        SimpSubscription watching = subscription("gv01", queue);
        SimpSubscription other = subscription("gv02", DefenseScoreBoardServiceImpl.USER_QUEUE_PREFIX + UUID.randomUUID());
        SimpSubscription noDestination = subscription("gv03", null);
        given(simpUserRegistry.findSubscriptions(any(SimpSubscriptionMatcher.class))).willAnswer(inv -> {
            SimpSubscriptionMatcher matcher = inv.getArgument(0);
            return java.util.stream.Stream.of(watching, other, noDestination)
                    .filter(matcher::match).collect(java.util.stream.Collectors.toSet());
        });

        service.broadcastByTopicId(500L);

        ArgumentCaptor<DefenseScoreBoardResponse> publicBoard = ArgumentCaptor.forClass(DefenseScoreBoardResponse.class);
        verify(messagingTemplate).convertAndSend(eq(DefenseScoreBoardServiceImpl.TOPIC_PREFIX + assignment.getPublicId()),
                publicBoard.capture());
        assertThat(publicBoard.getValue().isScoreHidden()).isTrue();
        assertThat(publicBoard.getValue().getVersion()).isEqualTo(1L);
        ArgumentCaptor<DefenseScoreBoardResponse> fullBoard = ArgumentCaptor.forClass(DefenseScoreBoardResponse.class);
        verify(messagingTemplate).convertAndSendToUser(eq("gv01"), eq(queue), fullBoard.capture());
        verify(messagingTemplate, never()).convertAndSendToUser(eq("gv02"), anyString(), any(Object.class));
        verify(messagingTemplate, never()).convertAndSendToUser(eq("gv03"), anyString(), any(Object.class));
        assertThat(fullBoard.getValue().isScoreHidden()).isFalse();
        assertThat(fullBoard.getValue().getFinalScore()).isEqualByComparingTo("7.8");
        assertThat(fullBoard.getValue().getVersion()).isEqualTo(1L);

        loginWithRoles("ADMIN");
        assertThat(service.getScoreBoard(assignment.getPublicId()).getVersion()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "broadcastByTopicId", type = Type.NORMAL,
            precondition = "The topic of the student is assigned to council HD01. Nobody is watching the full private board of this student",
            input = "topicId = topic of that student",
            returns = "Only the public board (scores hidden) is sent; no private board is sent")
    void UTC020_broadcastByTopicId_noFullViewer_onlyPublicBoard() {
        given(assignmentRepository.findByThesisTopicId(500L)).willReturn(Optional.of(assignment));
        given(scoreSnapshotService.load(assignment)).willReturn(completedSnapshot(assignment));
        given(simpUserRegistry.findSubscriptions(any(SimpSubscriptionMatcher.class))).willReturn(Set.of());

        service.broadcastByTopicId(500L);

        ArgumentCaptor<DefenseScoreBoardResponse> publicBoard = ArgumentCaptor.forClass(DefenseScoreBoardResponse.class);
        verify(messagingTemplate).convertAndSend(eq(DefenseScoreBoardServiceImpl.TOPIC_PREFIX + assignment.getPublicId()),
                publicBoard.capture());
        assertThat(publicBoard.getValue().isScoreHidden()).isTrue();
        verify(messagingTemplate, never()).convertAndSendToUser(anyString(), anyString(), any(Object.class));
    }

    private SimpSubscription subscription(String userName, String destination) {
        SimpUser user = mock(SimpUser.class);
        lenient().when(user.getName()).thenReturn(userName);
        SimpSession session = mock(SimpSession.class);
        lenient().when(session.getUser()).thenReturn(user);
        SimpSubscription subscription = mock(SimpSubscription.class);
        lenient().when(subscription.getSession()).thenReturn(session);
        lenient().when(subscription.getDestination()).thenReturn(destination);
        return subscription;
    }
}
