package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.defense.service.RubricSheetFileService;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchAssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerReviewViewResponse;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilExaminerBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilStudentExaminerResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyExaminerAssignmentResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewBatchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ExaminerReviewServiceImplTest {

    private static final String FOLDER = "gpms/examiner-review";
    private static final String CODE = "HD01";
    private static final String MSG_GRADING_NOT_CONFIGURED =
            "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' cho học kỳ của Hội đồng";
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock ExaminerAssignmentRepository examinerAssignmentRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AccountRoleService accountRoleService;
    @Mock AuthenticationService authenticationService;
    @Mock SemesterService semesterService;
    @Mock ThesisTopicService thesisTopicService;
    @Mock EvaluationSheetManageService evaluationSheetService;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock NotificationService notificationService;
    @Mock CloudinaryFunction cloudinaryFunction;
    @Mock DefenseCouncilMapping defenseCouncilMapping;
    @Mock DefenseScoreSnapshotService scoreSnapshotService;
    @Mock
    DefenseLockService defenseLockService;
    @Mock
    RubricSheetFileService rubricSheetFileService;
    @Mock com.example.tlu_gpms_system.features.report.service.ThesisReportService thesisReportService;
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks ExaminerReviewServiceImpl service;

    private LocalDateTime now;
    private Account myAccount;
    private Teacher me;
    private Semester semester;
    private EvaluationTemplate template;
    private DefenseCouncil council;
    private DefenseCouncilMember chairMember;
    private Account accountA;
    private Teacher teacherA;
    private DefenseCouncilMember memberA;
    private Account accountB;
    private Teacher teacherB;
    private DefenseCouncilMember memberB;
    private Teacher supervisor;
    private DefenseCouncilMember memberSupervisor;
    private Account studentAccount;
    private ThesisTopic topic;
    private DefenseAssignment assignment;
    private ExaminerAssignment myEa;
    private ExaminerAssignment otherEa;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now();
        myAccount = Account.builder().id(70L).firstName("Nguyễn Văn").lastName("Hùng").build();
        me = Teacher.builder().id(7L).teacherCode("GV007").account(myAccount).build();

        template = EvaluationTemplate.builder().build();
        semester = Semester.builder().id(5L).name("Học kỳ 1 năm học 2026-2027").examinerTemplate(template).build();
        council = DefenseCouncil.builder().id(1L).code(CODE).name("Hội đồng 01").location("Phòng 301")
                .status(CouncilStatus.PUBLISHED).semester(semester)
                .major(Major.builder().code("KTPM").name("Kỹ thuật phần mềm").build()).build();
        chairMember = DefenseCouncilMember.builder().id(10L).council(council).teacher(me)
                .role(CouncilMemberRole.CHAIRPERSON).build();

        accountA = Account.builder().id(71L).firstName("Phạm").lastName("An").build();
        teacherA = Teacher.builder().id(8L).teacherCode("GV008").account(accountA).build();
        memberA = DefenseCouncilMember.builder().id(11L).council(council).teacher(teacherA)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        accountB = Account.builder().id(72L).firstName("Vũ").lastName("Bình").build();
        teacherB = Teacher.builder().id(9L).teacherCode("GV009").account(accountB).build();
        memberB = DefenseCouncilMember.builder().id(12L).council(council).teacher(teacherB)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        supervisor = Teacher.builder().id(20L).teacherCode("GV020")
                .account(Account.builder().id(90L).firstName("Đỗ").lastName("Cường").build()).build();
        memberSupervisor = DefenseCouncilMember.builder().id(13L).council(council).teacher(supervisor)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();

        studentAccount = Account.builder().id(80L).firstName("Lê Trung").lastName("Đức").build();
        Student student = Student.builder().studentCode("2251172489").className("64KTPM1").account(studentAccount).build();
        topic = ThesisTopic.builder().id(200L).name("Hệ thống quản lý thư viện").student(student)
                .lecturer(supervisor).currentStage(ThesisStage.STAGE_4_REPORT_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();
        assignment = DefenseAssignment.builder().id(100L).council(council).thesisTopic(topic)
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();

        // Suất phản biện của giảng viên đang đăng nhập (me) và suất còn lại (giảng viên A)
        myEa = ExaminerAssignment.builder().id(300L).defenseAssignment(assignment).councilMember(chairMember)
                .examinerOrder(1).build();
        otherEa = ExaminerAssignment.builder().id(301L).defenseAssignment(assignment).councilMember(memberA)
                .examinerOrder(2).build();
    }

    // ===== Dữ liệu và stub dùng chung =====

    private void stubCurrentTeacher() {
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.of(me));
    }

    private void stubMyEa() {
        given(examinerAssignmentRepository.findByPublicIdWithDetails(myEa.getPublicId())).willReturn(Optional.of(myEa));
        stubCurrentTeacher();
    }

    private SemesterDeadline deadline(LocalDateTime start, LocalDateTime end) {
        return SemesterDeadline.builder().startDate(start).endDate(end).build();
    }

    /** Mốc chấm phản biện của học kỳ. */
    private void stubWindow(LocalDateTime gvpbStart, LocalDateTime gvpbEnd) {
        given(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).willReturn(Optional.of(deadline(gvpbStart, gvpbEnd)));
    }

    /** Đang trong khung chấm: bắt đầu 10 ngày trước, hết hạn 10 ngày nữa. */
    private void stubWindowOpen() {
        stubWindow(now.minusDays(10), now.plusDays(10));
    }

    /** Phiếu trả về sau khi nộp: quyết định được xác định theo tổng điểm của phiếu này. */
    private void stubSavedSheet(String totalScore) {
        given(evaluationSheetService.saveSheet(any(), any(), any(), any(), any(), eq(true)))
                .willReturn(submittedSheet(me, totalScore));
    }

    private EvaluationSheet submittedSheet(Teacher evaluator, String score) {
        return EvaluationSheet.builder().thesisTopic(topic).evaluator(evaluator)
                .status(EvaluationSheetStatus.SUBMITTED).totalScore(new BigDecimal(score)).build();
    }

    private ExaminerEvaluationRequest evalRequest(String comment, String q1, String q2,
                                                  ExaminerDecision decision, boolean submit) {
        return ExaminerEvaluationRequest.builder().generalComment(comment).question1(q1).question2(q2)
                .decision(decision).submit(submit).build();
    }

    private AssignExaminersRequest assignRequest(DefenseCouncilMember m1, DefenseCouncilMember m2) {
        return AssignExaminersRequest.builder()
                .councilMemberPublicId1(m1.getPublicId()).councilMemberPublicId2(m2.getPublicId()).build();
    }

    private ScheduleExaminerReviewRequest scheduleRequest(LocalDate date, LocalTime start, LocalTime end,
                                                          String location, String note) {
        return ScheduleExaminerReviewRequest.builder().reviewDate(date).reviewStartTime(start)
                .reviewEndTime(end).reviewLocation(location).reviewNote(note).build();
    }

    /** Dựng phần chung của phân công GVPB: Chủ tịch đăng nhập, 2 thành viên tồn tại, chưa có GVPB nào. */
    private void stubAssignBase(List<ExaminerAssignment> existing) {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.of(chairMember));
    }

    private void stubMembers(DefenseCouncilMember... members) {
        for (DefenseCouncilMember m : members) {
            given(memberRepository.findByPublicId(m.getPublicId())).willReturn(Optional.of(m));
        }
    }

    private void assertAppError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOf(AppException.class).extracting("errorCode").isEqualTo(expected);
    }

    private void assertAppError(ThrowingCallable call, ErrorCode expected, String message) {
        assertThatThrownBy(call).isInstanceOf(AppException.class).hasMessage(message)
                .extracting("errorCode").isEqualTo(expected);
    }

    /** Dựng toàn bộ dữ liệu để xét lại kết quả phản biện (2 GVPB, các phiếu đã nộp). */
    private void stubEvaluate(List<EvaluationSheet> submitted) {
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L))
                .willReturn(List.of(myEa, otherEa));
        given(evaluationSheetService.findSubmittedSheets(200L, EvaluationType.EXAMINER)).willReturn(submitted);
    }

    // ===== getMyCouncils =====

    // getMyCouncils(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getMyCouncils", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is the chairperson of the published council HD01 (Kỹ thuật phần mềm, 3 students) and also a member of the cancelled council HD02",
            input = "semesterId = null",
            returns = "Only council HD01 is listed with the role Chủ tịch and 3 students; the cancelled council HD02 is not listed")
    void UTC001_getMyCouncils_noSemesterFilter_listActiveCouncils() {
        DefenseCouncil cancelled = DefenseCouncil.builder().id(2L).code("HD02").name("Hội đồng 02")
                .status(CouncilStatus.CANCELLED).semester(semester).major(council.getMajor()).build();
        DefenseCouncilMember cancelledMember = DefenseCouncilMember.builder().council(cancelled).teacher(me)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        stubCurrentTeacher();
        given(memberRepository.findAllByTeacherIdWithCouncil(7L)).willReturn(List.of(chairMember, cancelledMember));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(3);

        List<MyCouncilResponse> result = service.getMyCouncils(null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCode()).isEqualTo(CODE);
        assertThat(result.get(0).getMyRole()).isEqualTo(CouncilMemberRole.CHAIRPERSON);
        assertThat(result.get(0).getStudentCount()).isEqualTo(3);
        assertThat(result.get(0).getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        verify(semesterService, never()).resolveSemesterEntity(any());
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getMyCouncils", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is a member of council HD01 in Học kỳ 1 năm học 2026-2027 and of council HD09 in another semester",
            input = "semesterId = Học kỳ 1 năm học 2026-2027",
            returns = "Only council HD01 of the selected semester is listed")
    void UTC002_getMyCouncils_withSemesterFilter_listOnlyThatSemester() {
        Semester otherSemester = Semester.builder().id(9L).name("Học kỳ 2 năm học 2025-2026").build();
        DefenseCouncil otherCouncil = DefenseCouncil.builder().id(9L).code("HD09").name("Hội đồng 09")
                .status(CouncilStatus.PUBLISHED).semester(otherSemester).major(council.getMajor()).build();
        DefenseCouncilMember otherMember = DefenseCouncilMember.builder().council(otherCouncil).teacher(me)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        stubCurrentTeacher();
        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(memberRepository.findAllByTeacherIdWithCouncil(7L)).willReturn(List.of(chairMember, otherMember));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);

        List<MyCouncilResponse> result = service.getMyCouncils("sem-1");

        assertThat(result).extracting(MyCouncilResponse::getCode).containsExactly(CODE);
        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
        verify(assignmentRepository, never()).countByCouncilId(9L);
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getMyCouncils", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is a member of the published council HD01",
            input = "semesterId = \"   \"",
            returns = "A semester containing only spaces is treated as no filter: council HD01 is listed")
    void UTC003_getMyCouncils_blankSemester_noFilter() {
        stubCurrentTeacher();
        given(memberRepository.findAllByTeacherIdWithCouncil(7L)).willReturn(List.of(chairMember));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);

        List<MyCouncilResponse> result = service.getMyCouncils("   ");

        assertThat(result).extracting(MyCouncilResponse::getCode).containsExactly(CODE);
        verify(semesterService, never()).resolveSemesterEntity(any());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getMyCouncils", type = Type.ABNORMAL,
            precondition = "The logged-in account has no lecturer profile",
            input = "semesterId = null",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC004_getMyCouncils_teacherNotFound_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertAppError(() -> service.getMyCouncils(null), ErrorCode.TEACHER_NOT_FOUND);
    }

    // ===== getCouncilExaminerBoard =====

    private void stubBoard(List<DefenseAssignment> assignments, List<DefenseCouncilMember> members) {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.of(chairMember));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        given(assignmentRepository.findAllByCouncilIdWithTopicDetails(1L)).willReturn(assignments);
    }

    // getCouncilExaminerBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getCouncilExaminerBoard", type = Type.NORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng is its chairperson. Student Lê Trung Đức (2251172489) is waiting for examiners; his supervisor Đỗ Cường is also a council member; Giảng viên Phạm An is already his examiner and has submitted a review sheet of 8.0; his review score is 8.0 (passed)",
            input = "councilPublicId = council HD01",
            returns = "The board shows council HD01 of Kỹ thuật phần mềm with 3 members and the viewer's role Chủ tịch. Student Lê Trung Đức can be assigned examiners, supervisor Đỗ Cường is marked as not eligible, examiner Phạm An is listed with the sheet score 8.0 and the review score 8.0 is shown as passed")
    void UTC005_getCouncilExaminerBoard_chairperson_returnBoard() {
        EvaluationSheet sheet = submittedSheet(teacherA, "8.0");
        ThesisScore score = ThesisScore.builder().thesisTopic(topic)
                .examinerScore(new BigDecimal("8.0")).examinerPassed(true).build();
        stubBoard(List.of(assignment), List.of(chairMember, memberA, memberSupervisor));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(otherEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER))
                .willReturn(List.of(sheet));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of(score));

        CouncilExaminerBoardResponse result = service.getCouncilExaminerBoard(council.getPublicId());

        assertThat(result.getCode()).isEqualTo(CODE);
        assertThat(result.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.CHAIRPERSON);
        assertThat(result.isCanAssignExaminers()).isTrue();
        assertThat(result.getMembers()).hasSize(3);
        verify(defenseCouncilMapping, times(3)).toMemberDetailDto(any());
        CouncilStudentExaminerResponse student = result.getStudents().get(0);
        assertThat(student.getStudentName()).isEqualTo("Lê Trung Đức");
        assertThat(student.isCanAssignExaminers()).isTrue();
        assertThat(student.getIneligibleMemberPublicIds()).containsExactly(memberSupervisor.getPublicId());
        assertThat(student.getExaminers()).hasSize(1);
        assertThat(student.getExaminers().get(0).getFullName()).isEqualTo("Phạm An");
        assertThat(student.getExaminers().get(0).getSheetScore()).isEqualByComparingTo("8.0");
        assertThat(student.getExaminerScore()).isEqualByComparingTo("8.0");
        assertThat(student.getExaminerPassed()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getCouncilExaminerBoard", type = Type.NORMAL,
            precondition = "Council HD01 is published. Giảng viên Nguyễn Văn Hùng is an ordinary member (Ủy viên). Student Lê Trung Đức is waiting for examiners",
            input = "councilPublicId = council HD01",
            returns = "The board is shown but neither the council nor student Lê Trung Đức can be assigned examiners")
    void UTC006_getCouncilExaminerBoard_ordinaryMember_cannotAssign() {
        chairMember.setRole(CouncilMemberRole.COUNCIL_MEMBER);
        stubBoard(List.of(assignment), List.of(chairMember, memberA));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L))).willReturn(List.of());
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilExaminerBoardResponse result = service.getCouncilExaminerBoard(council.getPublicId());

        assertThat(result.getMyRole()).isEqualTo(CouncilMemberRole.COUNCIL_MEMBER);
        assertThat(result.isCanAssignExaminers()).isFalse();
        assertThat(result.getStudents().get(0).isCanAssignExaminers()).isFalse();
        assertThat(result.getStudents().get(0).getExaminers()).isEmpty();
        assertThat(result.getStudents().get(0).getExaminerScore()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getCouncilExaminerBoard", type = Type.NORMAL,
            precondition = "Council HD01 is still a draft. Giảng viên Nguyễn Văn Hùng is its chairperson. Student Lê Trung Đức is waiting for examiners",
            input = "councilPublicId = council HD01",
            returns = "The board is shown but examiners cannot be assigned yet because the council is not published")
    void UTC007_getCouncilExaminerBoard_councilDraft_cannotAssign() {
        council.setStatus(CouncilStatus.DRAFT);
        stubBoard(List.of(assignment), List.of(chairMember));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L))).willReturn(List.of());
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());

        CouncilExaminerBoardResponse result = service.getCouncilExaminerBoard(council.getPublicId());

        assertThat(result.getStatus()).isEqualTo(CouncilStatus.DRAFT);
        assertThat(result.isCanAssignExaminers()).isFalse();
        assertThat(result.getStudents().get(0).isCanAssignExaminers()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getCouncilExaminerBoard", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng is its chairperson. No student has been assigned to the council",
            input = "councilPublicId = council HD01",
            returns = "The board is shown with an empty student list and examiners can be assigned at council level")
    void UTC008_getCouncilExaminerBoard_noStudents_emptyStudentList() {
        stubBoard(List.of(), List.of(chairMember));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of())).willReturn(List.of());

        CouncilExaminerBoardResponse result = service.getCouncilExaminerBoard(council.getPublicId());

        assertThat(result.getStudents()).isEmpty();
        assertThat(result.isCanAssignExaminers()).isTrue();
        verify(examinerAssignmentRepository, never()).findAllByDefenseAssignmentIdInWithTeacher(any());
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            precondition = "No council matches the given identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC009_getCouncilExaminerBoard_councilNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(councilRepository.findWithDetailsByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilExaminerBoard(missing), ErrorCode.COUNCIL_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            precondition = "Council HD01 exists. The logged-in account has no lecturer profile",
            input = "councilPublicId = council HD01",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC010_getCouncilExaminerBoard_teacherNotFound_throwAppException() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(myAccount);
        given(accountQueryService.findTeacherByAccountId(70L)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilExaminerBoard(council.getPublicId()), ErrorCode.TEACHER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            precondition = "Council HD01 exists. Giảng viên Nguyễn Văn Hùng is not a member of this council",
            input = "councilPublicId = council HD01",
            exception = "Bạn không phải là thành viên của Hội đồng này")
    void UTC011_getCouncilExaminerBoard_notMember_throwAppException() {
        given(councilRepository.findWithDetailsByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.empty());

        assertAppError(() -> service.getCouncilExaminerBoard(council.getPublicId()), ErrorCode.NOT_COUNCIL_MEMBER);
    }

    // ===== assignExaminers =====

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest req)
    @Test
    @UnitTestCase(id = "UTC012", method = "assignExaminers", type = Type.NORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng is its chairperson. Student Lê Trung Đức (2251172489, supervisor Đỗ Cường) is waiting for examiners and has none yet. Phạm An and Vũ Bình are members of the council",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            returns = "Two review slots are created: Phạm An as examiner 1 and Vũ Bình as examiner 2, both with decision \"Chưa quyết định\", assigned by Nguyễn Văn Hùng. Both lecturers receive the role Giáo viên phản biện",
            log = "Each examiner: \"Bạn được phân công phản biện đồ án của sinh viên Lê Trung Đức (2251172489) - Hội đồng HD01.\"; student: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01).\"")
    void UTC012_assignExaminers_newPair_createSlotsAndNotify() {
        stubAssignBase(List.of());
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of());

        service.assignExaminers(assignment.getPublicId(), assignRequest(memberA, memberB));

        ArgumentCaptor<ExaminerAssignment> captor = ArgumentCaptor.forClass(ExaminerAssignment.class);
        verify(examinerAssignmentRepository, times(2)).save(captor.capture());
        List<ExaminerAssignment> saved = captor.getAllValues();
        assertThat(saved.get(0).getCouncilMember()).isSameAs(memberA);
        assertThat(saved.get(0).getExaminerOrder()).isEqualTo(1);
        assertThat(saved.get(1).getCouncilMember()).isSameAs(memberB);
        assertThat(saved.get(1).getExaminerOrder()).isEqualTo(2);
        assertThat(saved).allSatisfy(ea -> {
            assertThat(ea.getDefenseAssignment()).isSameAs(assignment);
            assertThat(ea.currentDecision()).isEqualTo(ExaminerDecision.PENDING);
            assertThat(ea.getAssignedBy()).isSameAs(me);
        });
        verify(accountRoleService).grantRole(71L, Role.EXAMINER);
        verify(accountRoleService).grantRole(72L, Role.EXAMINER);
        String examinerMsg = "Bạn được phân công phản biện đồ án của sinh viên Lê Trung Đức (2251172489) - Hội đồng HD01.";
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountA));
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountB));
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01)."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    private ExaminerAssignment replaceableSlot(Teacher teacher, DefenseCouncilMember member, int order) {
        return ExaminerAssignment.builder().id(310L + order).defenseAssignment(assignment)
                .councilMember(member).examinerOrder(order).build();
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "assignExaminers", type = Type.NORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is waiting for examiners. Phạm An is already examiner 1; Giảng viên Hoàng Dũng is examiner 2 but has not decided or submitted any sheet and has no other review slot",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            returns = "Hoàng Dũng is replaced by Vũ Bình who becomes examiner 2; Phạm An keeps slot 1. Hoàng Dũng's draft sheet is deleted and his role Giáo viên phản biện is revoked; Vũ Bình receives the role",
            log = "Vũ Bình: \"Bạn được phân công phản biện đồ án của sinh viên Lê Trung Đức (2251172489) - Hội đồng HD01.\"; student: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01).\"")
    void UTC013_assignExaminers_replaceOneExaminer_deleteOldAndRevokeRole() {
        Account accountX = Account.builder().id(91L).firstName("Hoàng").lastName("Dũng").build();
        Teacher teacherX = Teacher.builder().id(30L).account(accountX).build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(teacherX)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaX = replaceableSlot(teacherX, memberX, 2);
        stubAssignBase(List.of(eaA, eaX));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaX));
        given(evaluationSheetService.hasSubmittedSheet(200L, 30L, EvaluationType.EXAMINER)).willReturn(false);
        given(examinerAssignmentRepository.existsActiveByTeacherId(30L, LocalDate.now())).willReturn(false);

        service.assignExaminers(assignment.getPublicId(), assignRequest(memberA, memberB));

        verify(evaluationSheetService).deleteDraftSheet(200L, 30L, EvaluationType.EXAMINER);
        verify(examinerAssignmentRepository).deleteAll(List.of(eaX));
        verify(examinerAssignmentRepository).flush();
        verify(accountRoleService).revokeRole(91L, Role.EXAMINER);
        ArgumentCaptor<ExaminerAssignment> captor = ArgumentCaptor.forClass(ExaminerAssignment.class);
        verify(examinerAssignmentRepository).save(captor.capture());
        assertThat(captor.getValue().getCouncilMember()).isSameAs(memberB);
        assertThat(captor.getValue().getExaminerOrder()).isEqualTo(2);
        verify(accountRoleService).grantRole(71L, Role.EXAMINER);
        verify(accountRoleService).grantRole(72L, Role.EXAMINER);
        verify(notificationService).pushNotification(eq(
                "Bạn được phân công phản biện đồ án của sinh viên Lê Trung Đức (2251172489) - Hội đồng HD01."),
                eq(accountB));
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01)."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "assignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Phạm An (examiner 1) and Vũ Bình (examiner 2) are already the examiners of student Lê Trung Đức",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            returns = "Nothing changes: no new slot is created, no one is replaced and no notification is sent")
    void UTC014_assignExaminers_samePairAgain_changeNothing() {
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaB = replaceableSlot(teacherB, memberB, 2);
        stubAssignBase(List.of(eaA, eaB));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaB));

        service.assignExaminers(assignment.getPublicId(), assignRequest(memberA, memberB));

        verify(examinerAssignmentRepository, never()).save(any());
        verify(examinerAssignmentRepository, never()).deleteAll(any());
        verify(accountRoleService, never()).revokeRole(any(), any());
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "assignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Phạm An is examiner 1; Giảng viên Hoàng Dũng is examiner 2 (no decision, no submitted sheet) but still has another review slot in a semester that has not ended",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            returns = "Hoàng Dũng is replaced by Vũ Bình but keeps his role Giáo viên phản biện because he still has another review slot")
    void UTC015_assignExaminers_replacedStillHasOtherSlot_keepRole() {
        Account accountX = Account.builder().id(91L).firstName("Hoàng").lastName("Dũng").build();
        Teacher teacherX = Teacher.builder().id(30L).account(accountX).build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(teacherX)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaX = replaceableSlot(teacherX, memberX, 2);
        stubAssignBase(List.of(eaA, eaX));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaX));
        given(evaluationSheetService.hasSubmittedSheet(200L, 30L, EvaluationType.EXAMINER)).willReturn(false);
        given(examinerAssignmentRepository.existsActiveByTeacherId(30L, LocalDate.now())).willReturn(true);

        service.assignExaminers(assignment.getPublicId(), assignRequest(memberA, memberB));

        verify(examinerAssignmentRepository).deleteAll(List.of(eaX));
        verify(accountRoleService, never()).revokeRole(any(), any());
        verify(examinerAssignmentRepository).save(any(ExaminerAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "assignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Phạm An is already examiner 1 of student Lê Trung Đức; Vũ Bình is not an examiner yet",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Vũ Bình, councilMemberPublicId2: Phạm An}",
            returns = "Phạm An keeps slot 1 and Vũ Bình, listed first in the request, becomes examiner 2 because slot 1 is already taken",
            log = "Student: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Vũ Bình, Phạm An (Hội đồng HD01).\"")
    void UTC016_assignExaminers_preferredOrderTaken_useOtherOrder() {
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        stubAssignBase(List.of(eaA));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA));

        service.assignExaminers(assignment.getPublicId(), assignRequest(memberB, memberA));

        ArgumentCaptor<ExaminerAssignment> captor = ArgumentCaptor.forClass(ExaminerAssignment.class);
        verify(examinerAssignmentRepository).save(captor.capture());
        assertThat(captor.getValue().getCouncilMember()).isSameAs(memberB);
        assertThat(captor.getValue().getExaminerOrder()).isEqualTo(2);
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: Vũ Bình, Phạm An (Hội đồng HD01)."),
                eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "No student assignment matches the given identifier",
            input = "defenseAssignmentPublicId = non-existent student assignment identifier\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC017_assignExaminers_assignmentNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        given(assignmentRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.assignExaminers(missing, req), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is only an ordinary member (Ủy viên) of council HD01",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này")
    void UTC018_assignExaminers_ordinaryMember_throwAppException() {
        chairMember.setRole(CouncilMemberRole.COUNCIL_MEMBER);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.COUNCIL_ROLE_FORBIDDEN);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is not a member of council HD01",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này")
    void UTC019_assignExaminers_notMember_throwAppException() {
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.empty());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.COUNCIL_ROLE_FORBIDDEN);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is still a draft (not published) and the viewer is its chairperson",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Hội đồng chưa được công bố")
    void UTC020_assignExaminers_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.COUNCIL_NOT_PUBLISHED);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức has already passed the review (\"Đủ điều kiện bảo vệ\")",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Chỉ được phân công Giảng viên phản biện khi sinh viên đang ở trạng thái Đã gán vào hội đồng")
    void UTC021_assignExaminers_statusNotAssignedToCouncil_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req),
                ErrorCode.EXAMINER_ASSIGNMENT_STATUS_INVALID);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is assigned to the council but his thesis is not at the stage \"Đã duyệt báo cáo\" yet (stage \"Đạt phản biện\")",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ")
    void UTC022_assignExaminers_reportNotApproved_throwAppException() {
        topic.setCurrentStage(ThesisStage.STAGE_5_REVIEW_PASSED);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req),
                ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. The thesis of student Lê Trung Đức has been suspended (\"Bị đình chỉ / Không đủ điều kiện đi tiếp\")",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ")
    void UTC023_assignExaminers_topicDisqualified_throwAppException() {
        topic.setStatus(TopicStatus.DISQUALIFIED);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req),
                ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. The first selected council member does not exist",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: non-existent council member, councilMemberPublicId2: Vũ Bình}",
            exception = "Không tìm thấy thành viên Hội đồng")
    void UTC024_assignExaminers_memberNotFound_throwAppException() {
        UUID missingMember = UUID.randomUUID();
        AssignExaminersRequest req = AssignExaminersRequest.builder()
                .councilMemberPublicId1(missingMember).councilMemberPublicId2(memberB.getPublicId()).build();
        stubAssignBase(List.of());
        given(memberRepository.findByPublicId(missingMember)).willReturn(Optional.empty());

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.COUNCIL_MEMBER_NOT_FOUND);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. The second selected lecturer is a member of another council (HD02)",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: a member of council HD02}",
            exception = "Giảng viên phản biện phải là thành viên của Hội đồng được phân công")
    void UTC025_assignExaminers_memberOfOtherCouncil_throwAppException() {
        DefenseCouncil otherCouncil = DefenseCouncil.builder().id(2L).code("HD02").build();
        DefenseCouncilMember outsider = DefenseCouncilMember.builder().id(50L).council(otherCouncil).teacher(teacherB)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        AssignExaminersRequest req = assignRequest(memberA, outsider);
        stubAssignBase(List.of());
        stubMembers(memberA, outsider);

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_NOT_IN_COUNCIL);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Phạm An}",
            exception = "Hai Giảng viên phản biện phải là hai người khác nhau")
    void UTC026_assignExaminers_sameLecturerTwice_throwAppException() {
        DefenseCouncilMember sameTeacherAgain = DefenseCouncilMember.builder().id(15L).council(council)
                .teacher(teacherA).role(CouncilMemberRole.COUNCIL_MEMBER).build();
        AssignExaminersRequest req = assignRequest(memberA, sameTeacherAgain);
        stubAssignBase(List.of());
        stubMembers(memberA, sameTeacherAgain);

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_DUPLICATE);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức is supervised by Đỗ Cường, who is also a council member",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Đỗ Cường, councilMemberPublicId2: Vũ Bình}",
            exception = "Giảng viên phản biện không được là Giảng viên hướng dẫn (chính hoặc đồng hướng dẫn) của đề tài")
    void UTC027_assignExaminers_examinerIsSupervisor_throwAppException() {
        AssignExaminersRequest req = assignRequest(memberSupervisor, memberB);
        stubAssignBase(List.of());
        stubMembers(memberSupervisor, memberB);

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_IS_SUPERVISOR);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Vũ Bình is the co-supervisor of student Lê Trung Đức",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Giảng viên phản biện không được là Giảng viên hướng dẫn (chính hoặc đồng hướng dẫn) của đề tài")
    void UTC028_assignExaminers_examinerIsCoSupervisor_throwAppException() {
        topic.setCoLecturer(teacherB);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of());
        stubMembers(memberA, memberB);

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_IS_SUPERVISOR);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Giảng viên Hoàng Dũng is examiner 2 and has already decided \"Đồng ý cho bảo vệ\"",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định")
    void UTC029_assignExaminers_replaceExaminerWhoDecided_throwAppException() {
        Teacher teacherX = Teacher.builder().id(30L).account(Account.builder().id(91L).build()).build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(teacherX)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaX = replaceableSlot(teacherX, memberX, 2);
        eaX.setReviewDecision(ExaminerDecision.APPROVED);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of(eaA, eaX));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaX));

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_CANNOT_BE_REPLACED);
        verify(examinerAssignmentRepository, never()).deleteAll(any());
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Giảng viên Hoàng Dũng is examiner 2, has not decided yet but has already submitted his review sheet",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định")
    void UTC030_assignExaminers_replaceExaminerWhoSubmitted_throwAppException() {
        Teacher teacherX = Teacher.builder().id(30L).account(Account.builder().id(91L).build()).build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(teacherX)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaX = replaceableSlot(teacherX, memberX, 2);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of(eaA, eaX));
        stubMembers(memberA, memberB);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaX));
        given(evaluationSheetService.hasSubmittedSheet(200L, 30L, EvaluationType.EXAMINER)).willReturn(true);

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_CANNOT_BE_REPLACED);
        verify(evaluationSheetService, never()).deleteDraftSheet(any(), any(), any());
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC118", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Both examiners Phạm An and Hoàng Dũng have decided \"Đồng ý cho bảo vệ\", so student Lê Trung Đức is already \"Đủ điều kiện bảo vệ\"",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01\n" +
                    "req = {councilMemberPublicId1: Phạm An, councilMemberPublicId2: Vũ Bình}",
            exception = "Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định")
    void UTC118_assignExaminers_replaceDecidedExaminerAfterBothDecided_throwCannotBeReplaced() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        Teacher teacherX = Teacher.builder().id(30L).account(Account.builder().id(91L).build()).build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(teacherX)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaA = replaceableSlot(teacherA, memberA, 1);
        ExaminerAssignment eaX = replaceableSlot(teacherX, memberX, 2);
        eaA.setReviewDecision(ExaminerDecision.APPROVED);
        eaX.setReviewDecision(ExaminerDecision.APPROVED);
        AssignExaminersRequest req = assignRequest(memberA, memberB);
        stubAssignBase(List.of(eaA, eaX));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaA, eaX));

        assertAppError(() -> service.assignExaminers(assignment.getPublicId(), req), ErrorCode.EXAMINER_CANNOT_BE_REPLACED);
        verify(examinerAssignmentRepository, never()).deleteAll(any());
        verify(examinerAssignmentRepository, never()).save(any());
    }

    // ===== getMyExaminerAssignments =====

    // getMyExaminerAssignments(String semesterId)
    @Test
    @UnitTestCase(id = "UTC031", method = "getMyExaminerAssignments", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức (council HD01, \"Đã gán vào hội đồng\"); Giảng viên Phạm An is the other examiner and has submitted a sheet of 8.0. The review marking period is open now",
            input = "semesterId = null",
            returns = "One review slot is listed for student Lê Trung Đức as examiner 1; the other examiner Phạm An is shown as submitted but without the sheet score, because the viewer has not submitted their own sheet yet; scheduling and grading are open and the slot can be edited")
    void UTC031_getMyExaminerAssignments_oneSlot_returnWithCoExaminer() {
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of(myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa, otherEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER))
                .willReturn(List.of(submittedSheet(teacherA, "8.0")));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());
        stubWindowOpen();

        List<MyExaminerAssignmentResponse> result = service.getMyExaminerAssignments(null);

        assertThat(result).hasSize(1);
        MyExaminerAssignmentResponse r = result.get(0);
        assertThat(r.getStudentName()).isEqualTo("Lê Trung Đức");
        assertThat(r.getExaminerOrder()).isEqualTo(1);
        assertThat(r.getCouncilCode()).isEqualTo(CODE);
        assertThat(r.getCoExaminer().getFullName()).isEqualTo("Phạm An");
        assertThat(r.getCoExaminer().getSheetStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(r.getCoExaminer().getSheetScore()).isNull();
        assertThat(r.getCoExaminer().isRestricted()).isTrue();
        assertThat(r.getSheetStatus()).isNull();
        assertThat(r.isScheduleOpen()).isTrue();
        assertThat(r.isGradingOpen()).isTrue();
        assertThat(r.isEditable()).isTrue();
        verify(semesterService, never()).resolveSemesterEntity(any());
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "getMyExaminerAssignments", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức, supervised by Đỗ Cường. The viewer has submitted their review sheet. The supervision score is 8.5 and the supervisor recorded a duplication rate of 12.5% on the final report",
            input = "semesterId = null",
            returns = "The review slot shows the supervisor Đỗ Cường without a co-supervisor, the supervision score 8.5, the duplication rate 12.5% and the viewer's organization Trường Đại học FPT")
    void UTC081_getMyExaminerAssignments_supervisorInfoFromTopic() {
        stubCurrentTeacher();
        me.setOrganization("Trường Đại học FPT");
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of(myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa, otherEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER))
                .willReturn(List.of(submittedSheet(me, "7.0")));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of(
                ThesisScore.builder().thesisTopic(topic).advisorScore(new BigDecimal("8.5")).build()));
        given(thesisReportService.findPlagiarismRates(List.of(200L))).willReturn(Map.of(200L, 12.5));
        stubWindowOpen();

        MyExaminerAssignmentResponse r = service.getMyExaminerAssignments(null).get(0);

        assertThat(r.getSupervisorName()).isEqualTo("Đỗ Cường");
        assertThat(r.getCoSupervisorName()).isNull();
        assertThat(r.getAdvisorScore()).isEqualByComparingTo("8.5");
        assertThat(r.getPlagiarismRate()).isEqualTo(12.5);
        assertThat(r.getExaminerOrganization()).isEqualTo("Trường Đại học FPT");
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "getMyExaminerAssignments", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng has no review slot",
            input = "semesterId = null",
            returns = "An empty list is returned")
    void UTC032_getMyExaminerAssignments_noSlots_returnEmptyList() {
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of());

        assertThat(service.getMyExaminerAssignments(null)).isEmpty();
        verify(examinerAssignmentRepository, never()).findAllByDefenseAssignmentIdInWithTeacher(any());
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "getMyExaminerAssignments", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review marking period has not started yet (starts in 5 days)",
            input = "semesterId = null",
            returns = "The slot is listed but scheduling and grading are not open yet")
    void UTC033_getMyExaminerAssignments_periodNotStarted_notOpen() {
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of(myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());
        stubWindow(now.plusDays(5), now.plusDays(10));

        List<MyExaminerAssignmentResponse> result = service.getMyExaminerAssignments(null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isScheduleOpen()).isFalse();
        assertThat(result.get(0).isGradingOpen()).isFalse();
        assertThat(result.get(0).getCoExaminer()).isNull();
    }

    // ===== scheduleExaminerReviewBatch: 1 sinh viên =====

    private void stubScheduleDeadline() {
        given(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).willReturn(Optional.of(
                deadline(LocalDateTime.of(2099, 12, 1, 0, 0), LocalDateTime.of(2099, 12, 20, 23, 59))));
    }

    /** Xếp lịch chung của Hội đồng HD01 cho đúng 1 suất phản biện (cách xếp lịch duy nhất còn lại) */
    private void scheduleOne(UUID examinerAssignmentPublicId, ScheduleExaminerReviewRequest req) {
        service.scheduleExaminerReviewBatch(council.getPublicId(), ScheduleExaminerReviewBatchRequest.builder()
                .examinerAssignmentPublicIds(List.of(examinerAssignmentPublicId))
                .reviewDate(req.getReviewDate())
                .reviewStartTime(req.getReviewStartTime())
                .reviewEndTime(req.getReviewEndTime())
                .reviewLocation(req.getReviewLocation())
                .reviewNote(req.getReviewNote())
                .build());
    }

    // scheduleExaminerReviewBatch với 1 sinh viên (không còn API xếp lịch riêng): kiểm tra giờ, mốc, quyền
    @Test
    @UnitTestCase(id = "UTC034", method = "scheduleExaminerReviewBatch", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức (\"Đã gán vào hội đồng\"). The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"  Phòng 302 \", reviewNote: \"  Mang theo bản in  \"}",
            returns = "The review schedule is saved: 05/12/2099 from 08:00 to 09:00 in Phòng 302 with the note \"Mang theo bản in\" (extra spaces removed)",
            log = "Student: \"Lịch phản biện 1 với GVPB Nguyễn Văn Hùng: ngày 05/12/2099, 08:00 - 09:00, tại Phòng 302.\"")
    void UTC034_scheduleExaminerReviewBatch_validRequest_saveScheduleAndNotify() {
        stubMyEa();
        stubScheduleDeadline();

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0), LocalTime.of(9, 0),
                        "  Phòng 302 ", "  Mang theo bản in  "));

        verify(deadlineCheckService).checkGvpbNopNhanXet(eq(5L));
        verify(examinerAssignmentRepository).save(myEa);
        assertThat(myEa.getReviewDate()).isEqualTo(LocalDate.of(2099, 12, 5));
        assertThat(myEa.getReviewStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(myEa.getReviewEndTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(myEa.getReviewLocation()).isEqualTo("Phòng 302");
        assertThat(myEa.getReviewNote()).isEqualTo("Mang theo bản in");
        assertThat(myEa.getScheduledAt()).isNotNull();
        verify(notificationService).pushNotification(eq(
                "Lịch phản biện 1 với GVPB Nguyễn Văn Hùng: ngày 05/12/2099, 08:00 - 09:00, tại Phòng 302."),
                eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "scheduleExaminerReviewBatch", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            returns = "The schedule is saved without a note")
    void UTC035_scheduleExaminerReviewBatch_noteNull_saveWithoutNote() {
        myEa.setReviewNote("Ghi chú cũ");
        stubMyEa();
        stubScheduleDeadline();

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302", null));

        verify(examinerAssignmentRepository).save(myEa);
        assertThat(myEa.getReviewNote()).isNull();
        assertThat(myEa.getReviewLocation()).isEqualTo("Phòng 302");
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 01/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            returns = "The schedule on the first day of the milestone is accepted and saved")
    void UTC036_scheduleExaminerReviewBatch_dateEqualsMilestoneStart_accepted() {
        stubMyEa();
        stubScheduleDeadline();

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2099, 12, 1), LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302", null));

        verify(examinerAssignmentRepository).save(myEa);
        assertThat(myEa.getReviewDate()).isEqualTo(LocalDate.of(2099, 12, 1));
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 20/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            returns = "The schedule on the last day of the milestone is accepted and saved")
    void UTC037_scheduleExaminerReviewBatch_dateEqualsMilestoneEnd_accepted() {
        stubMyEa();
        stubScheduleDeadline();

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2099, 12, 20), LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302", null));

        verify(examinerAssignmentRepository).save(myEa);
        assertThat(myEa.getReviewDate()).isEqualTo(LocalDate.of(2099, 12, 20));
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 09:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Giờ bắt đầu phản biện phải trước giờ kết thúc")
    void UTC038_scheduleExaminerReviewBatch_startEqualsEnd_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(9, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        stubMyEa();
        stubScheduleDeadline();

        assertAppError(() -> scheduleOne(myEa.getPublicId(), req),
                ErrorCode.EXAMINER_REVIEW_TIME_INVALID);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 30/11/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Ngày phản biện phải nằm trong khoảng 01/12/2099 - 20/12/2099")
    void UTC039_scheduleExaminerReviewBatch_dateBeforeMilestone_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 11, 30), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        stubMyEa();
        stubScheduleDeadline();

        assertAppError(() -> scheduleOne(myEa.getPublicId(), req),
                ErrorCode.EXAMINER_REVIEW_DATE_OUT_OF_RANGE, "Ngày phản biện phải nằm trong khoảng 01/12/2099 - 20/12/2099");
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 21/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Ngày phản biện phải nằm trong khoảng 01/12/2099 - 20/12/2099")
    void UTC040_scheduleExaminerReviewBatch_dateAfterMilestone_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 12, 21), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        stubMyEa();
        stubScheduleDeadline();

        assertAppError(() -> scheduleOne(myEa.getPublicId(), req),
                ErrorCode.EXAMINER_REVIEW_DATE_OUT_OF_RANGE, "Ngày phản biện phải nằm trong khoảng 01/12/2099 - 20/12/2099");
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The semester has not set the review milestone",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Mốc thời hạn chưa được thiết lập cho học kỳ này")
    void UTC041_scheduleExaminerReviewBatch_deadlineNotConfigured_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        stubMyEa();
        given(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).willReturn(Optional.empty());

        assertAppError(() -> scheduleOne(myEa.getPublicId(), req), ErrorCode.DEADLINE_NOT_CONFIGURED);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "The review slot belongs to Giảng viên Phạm An, not to the logged-in Giảng viên Nguyễn Văn Hùng",
            input = "examinerAssignmentPublicId = review slot of Phạm An for student Lê Trung Đức\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này")
    void UTC043_scheduleExaminerReviewBatch_notMySlot_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        given(examinerAssignmentRepository.findByPublicIdWithDetails(otherEa.getPublicId())).willReturn(Optional.of(otherEa));
        stubCurrentTeacher();

        assertAppError(() -> scheduleOne(otherEa.getPublicId(), req), ErrorCode.NOT_ASSIGNED_EXAMINER);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "No review slot matches the given identifier",
            input = "examinerAssignmentPublicId = non-existent review slot identifier\n" +
                    "req = {reviewDate: 05/12/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Không tìm thấy phân công phản biện")
    void UTC044_scheduleExaminerReviewBatch_slotNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        given(examinerAssignmentRepository.findByPublicIdWithDetails(missing)).willReturn(Optional.empty());

        assertAppError(() -> scheduleOne(missing, req), ErrorCode.EXAMINER_ASSIGNMENT_NOT_FOUND);
    }

    // ===== getMyEvaluation =====

    // getMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC045", method = "getMyEvaluation", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức (\"Đã gán vào hội đồng\"), has decided \"Đồng ý cho bảo vệ\", saved questions \"Câu hỏi 1\" and \"Câu hỏi 2\" and a review sheet. The review score is 7.5 (passed). The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức",
            returns = "The evaluation shows the decision \"Đồng ý cho bảo vệ\", both questions, the review score 7.5 as passed and the sheet details; grading is open and the sheet can be edited, but it is not in defense editing mode")
    void UTC045_getMyEvaluation_reviewPeriod_returnEvaluation() {
        myEa.setReviewDecision(ExaminerDecision.APPROVED);
        myEa.setQuestion1("Câu hỏi 1");
        myEa.setQuestion2("Câu hỏi 2");
        EvaluationSheet sheet = submittedSheet(me, "7.0");
        ThesisScore score = ThesisScore.builder().thesisTopic(topic)
                .examinerScore(new BigDecimal("7.5")).examinerPassed(true).build();
        EvaluationSheetDetailResponse detail = EvaluationSheetDetailResponse.builder().build();
        stubMyEa();
        given(evaluationSheetService.findSheet(200L, 7L, EvaluationType.EXAMINER)).willReturn(Optional.of(sheet));
        given(evaluationSheetService.findThesisScore(200L)).willReturn(Optional.of(score));
        stubWindowOpen();
        given(evaluationSheetService.getSheetDetail(template, sheet)).willReturn(detail);

        ExaminerEvaluationResponse result = service.getMyEvaluation(myEa.getPublicId());

        assertThat(result.getDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(result.getQuestion1()).isEqualTo("Câu hỏi 1");
        assertThat(result.getQuestion2()).isEqualTo("Câu hỏi 2");
        assertThat(result.getExaminerScore()).isEqualByComparingTo("7.5");
        assertThat(result.getExaminerPassed()).isTrue();
        assertThat(result.getSheet()).isSameAs(detail);
        assertThat(result.isGradingOpen()).isTrue();
        assertThat(result.isEditable()).isTrue();
        assertThat(result.isDefenseEditing()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "getMyEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open; Giảng viên Nguyễn Văn Hùng is his examiner 1. The review marking period has already closed",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức",
            returns = "The evaluation is in defense editing mode: grading is open and the sheet can be edited again although the review marking period has closed")
    void UTC046_getMyEvaluation_duringDefense_defenseEditing() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        stubMyEa();
        given(evaluationSheetService.findSheet(200L, 7L, EvaluationType.EXAMINER)).willReturn(Optional.empty());
        given(evaluationSheetService.findThesisScore(200L)).willReturn(Optional.empty());
        stubWindow(now.minusDays(30), now.minusDays(20));
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);

        ExaminerEvaluationResponse result = service.getMyEvaluation(myEa.getPublicId());

        assertThat(result.isDefenseEditing()).isTrue();
        assertThat(result.isGradingOpen()).isTrue();
        assertThat(result.isEditable()).isTrue();
        assertThat(result.getExaminerScore()).isNull();
        assertThat(result.getExaminerPassed()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "getMyEvaluation", type = Type.ABNORMAL,
            precondition = "The review slot belongs to Giảng viên Phạm An, not to the logged-in Giảng viên Nguyễn Văn Hùng",
            input = "examinerAssignmentPublicId = review slot of Phạm An for student Lê Trung Đức",
            exception = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này")
    void UTC047_getMyEvaluation_notMySlot_throwAppException() {
        given(examinerAssignmentRepository.findByPublicIdWithDetails(otherEa.getPublicId())).willReturn(Optional.of(otherEa));
        stubCurrentTeacher();

        assertAppError(() -> service.getMyEvaluation(otherEa.getPublicId()), ErrorCode.NOT_ASSIGNED_EXAMINER);
    }

    // ===== saveEvaluation =====

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest req)
    @Test
    @UnitTestCase(id = "UTC048", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đồ án đạt yêu cầu\", question1: \" Câu hỏi 1 \", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The review sheet is submitted with the comment \"Đồ án đạt yêu cầu\"; questions are saved without extra spaces and the decision \"Đồng ý cho bảo vệ\" is recorded from the sheet score 8.0. The student's result is not changed yet because the second examiner is missing")
    void UTC048_saveEvaluation_submitWithOneExaminer_saveSheetAndDecision() {
        ExaminerEvaluationRequest req = evalRequest("Đồ án đạt yêu cầu", " Câu hỏi 1 ", "Câu hỏi 2",
                ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("8.0");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).saveSheet(eq(topic), eq(me), eq(template), eq(req.getCriteriaScores()),
                eq("Đồ án đạt yêu cầu"), eq(true));
        assertThat(myEa.getQuestion1()).isEqualTo("Câu hỏi 1");
        assertThat(myEa.getQuestion2()).isEqualTo("Câu hỏi 2");
        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(myEa.getDecidedAt()).isNotNull();
        verify(examinerAssignmentRepository).save(myEa);
        verify(evaluationSheetService, never()).updateExaminerResult(any(), any(), any());
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: null, question1: null, question2: \"  \", decision: null, submit: false}",
            returns = "The sheet is saved as a draft; empty questions are stored as empty and the decision stays \"Chưa quyết định\"")
    void UTC049_saveEvaluation_draft_saveWithoutDecision() {
        ExaminerEvaluationRequest req = evalRequest(null, null, "  ", null, false);
        stubMyEa();
        stubWindowOpen();
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).saveSheet(eq(topic), eq(me), eq(template), eq(req.getCriteriaScores()),
                isNull(), eq(false));
        assertThat(myEa.getQuestion1()).isNull();
        assertThat(myEa.getQuestion2()).isNull();
        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.PENDING);
        assertThat(myEa.getDecidedAt()).isNull();
        verify(examinerAssignmentRepository).save(myEa);
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 examiners. Phạm An already approved and submitted a sheet of 8.0; Giảng viên Nguyễn Văn Hùng submits a sheet of 7.0. The marking period is open. Nguyễn Văn Hùng is also the chairperson of council HD01",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The review score is 7.5 and the student passes the review: status \"Đủ điều kiện bảo vệ\" and stage \"Đạt phản biện\"",
            log = "Student: \"Chúc mừng! Bạn đã đạt phản biện (điểm phản biện 7.5) và đủ điều kiện bảo vệ trước Hội đồng HD01.\"; chairperson: \"Sinh viên Lê Trung Đức (2251172489) đã đạt phản biện, cần xếp ca bảo vệ.\"")
    void UTC050_saveEvaluation_bothApprovedAndPass_readyForDefense() {
        otherEa.setReviewDecision(ExaminerDecision.APPROVED);
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("7.0");
        stubEvaluate(List.of(submittedSheet(me, "7.0"), submittedSheet(teacherA, "8.0")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(chairMember, memberA));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).updateExaminerResult(eq(topic), eq(new BigDecimal("7.5")), eq(true));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.READY_FOR_DEFENSE);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_5_REVIEW_PASSED);
        verify(assignmentRepository).save(assignment);
        verify(thesisTopicService).save(topic);
        verify(notificationService).pushNotification(eq(
                "Chúc mừng! Bạn đã đạt phản biện (điểm phản biện 7.5) và đủ điều kiện bảo vệ trước Hội đồng HD01."),
                eq(studentAccount));
        verify(notificationService).pushNotification(eq(
                "Sinh viên Lê Trung Đức (2251172489) đã đạt phản biện, cần xếp ca bảo vệ."), eq(myAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 examiners who both approved. Phạm An submitted a sheet of 5.0; Giảng viên Nguyễn Văn Hùng submits a sheet of 5.5. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Tạm\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The review score is 5.3 (below the pass mark 5.5) so the student does not pass: status \"Không đạt phản biện\" and the stage stays \"Đã duyệt báo cáo\"",
            log = "Student: \"Đồ án của bạn hiện chưa đạt yêu cầu phản biện. Vui lòng liên hệ Giảng viên phản biện / GVHD.\"")
    void UTC051_saveEvaluation_averageBelowPass_failedReview() {
        otherEa.setReviewDecision(ExaminerDecision.APPROVED);
        ExaminerEvaluationRequest req = evalRequest("Tạm", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("5.5");
        stubEvaluate(List.of(submittedSheet(me, "5.5"), submittedSheet(teacherA, "5.0")));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).updateExaminerResult(eq(topic), eq(new BigDecimal("5.3")), eq(false));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.FAILED_REVIEW);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        verify(thesisTopicService, never()).save(any());
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn hiện chưa đạt yêu cầu phản biện. Vui lòng liên hệ Giảng viên phản biện / GVHD."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has 2 examiners who both approved. Phạm An submitted a sheet of 5.0; Giảng viên Nguyễn Văn Hùng submits a sheet of 6.0 (average exactly 5.5). The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The review score is 5.5, exactly the pass mark, so the student passes: status \"Đủ điều kiện bảo vệ\"")
    void UTC052_saveEvaluation_averageEqualsPassScore_readyForDefense() {
        otherEa.setReviewDecision(ExaminerDecision.APPROVED);
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("6.0");
        stubEvaluate(List.of(submittedSheet(me, "6.0"), submittedSheet(teacherA, "5.0")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).updateExaminerResult(eq(topic), eq(new BigDecimal("5.5")), eq(true));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.READY_FOR_DEFENSE);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_5_REVIEW_PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC053", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 examiners; Phạm An approved. No sheet has been submitted yet. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Chưa đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: REJECTED, submit: true}",
            returns = "The sheet score 5.0 is below 5.5, so the examiner disagrees and the student fails the review right away (status \"Không đạt phản biện\") even though the review score is not available yet")
    void UTC053_saveEvaluation_oneRejected_failedReview() {
        otherEa.setReviewDecision(ExaminerDecision.APPROVED);
        ExaminerEvaluationRequest req = evalRequest("Chưa đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.REJECTED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("5.0");
        stubEvaluate(List.of());

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).updateExaminerResult(eq(topic), isNull(), eq(false));
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.FAILED_REVIEW);
        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.REJECTED);
        verify(notificationService).pushNotification(anyString(), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 examiners; Phạm An has not decided and has not submitted a sheet. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The result is still pending: the status stays \"Đã gán vào hội đồng\", there is no review score and no notification is sent")
    void UTC054_saveEvaluation_otherExaminerNotDone_resultStillPending() {
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("7.0");
        stubEvaluate(List.of(submittedSheet(me, "7.0")));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).updateExaminerResult(eq(topic), isNull(), isNull());
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        verify(thesisTopicService, never()).save(any());
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức had passed the review (\"Đủ điều kiện bảo vệ\", stage \"Đạt phản biện\"). Phạm An has not decided and no sheet is submitted now. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Cập nhật\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "The result goes back to pending: status \"Đã gán vào hội đồng\" and stage \"Đã duyệt báo cáo\"",
            log = "Student: \"Kết quả phản biện đồ án của bạn đã được Giảng viên phản biện điều chỉnh, đang chờ xét lại.\"")
    void UTC055_saveEvaluation_passedThenChanged_backToPending() {
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        topic.setCurrentStage(ThesisStage.STAGE_5_REVIEW_PASSED);
        ExaminerEvaluationRequest req = evalRequest("Cập nhật", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("7.0");
        stubEvaluate(List.of());

        service.saveEvaluation(myEa.getPublicId(), req);

        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        verify(thesisTopicService).save(topic);
        verify(notificationService).pushNotification(eq(
                "Kết quả phản biện đồ án của bạn đã được Giảng viên phản biện điều chỉnh, đang chờ xét lại."),
                eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open. Both examiners submitted sheets: Phạm An 8.0 and Giảng viên Nguyễn Văn Hùng 7.0 (resubmitting)",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Sửa điểm\", question1: null, question2: null, decision: null, submit: true}",
            returns = "The sheet is submitted again and the review score is updated to 7.5 (passed); the defense score is recalculated and the student stays \"Đã xếp ca bảo vệ\"")
    void UTC056_saveEvaluation_duringDefense_updateScoreAndRecalculate() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        ExaminerEvaluationRequest req = evalRequest("Sửa điểm", null, null, null, true);
        stubMyEa();
        stubSavedSheet("7.0");
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);
        stubEvaluate(List.of(submittedSheet(me, "7.0"), submittedSheet(teacherA, "8.0")));

        service.saveEvaluation(myEa.getPublicId(), req);

        verify(evaluationSheetService).saveSheet(eq(topic), eq(me), eq(template), eq(req.getCriteriaScores()),
                eq("Sửa điểm"), eq(true));
        verify(evaluationSheetService).updateExaminerResult(eq(topic), eq(new BigDecimal("7.5")), eq(true));
        verify(scoreSnapshotService).recalculate(assignment);
        assertThat(assignment.getDefenseStatus()).isEqualTo(DefenseStatus.SCHEDULED);
        verify(assignmentRepository, never()).save(any());
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Sửa điểm\", question1: null, question2: null, decision: null, submit: false}",
            exception = "Trong buổi bảo vệ, Giảng viên phản biện chỉ được sửa điểm và nộp lại phiếu, không đổi quyết định phản biện")
    void UTC057_saveEvaluation_duringDefenseDraft_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        ExaminerEvaluationRequest req = evalRequest("Sửa điểm", null, null, null, false);
        stubMyEa();
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EXAMINER_DEFENSE_EDIT_INVALID);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open. Giảng viên Nguyễn Văn Hùng has not decided yet",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Sửa điểm\", question1: null, question2: null, decision: REJECTED, submit: true}",
            exception = "Trong buổi bảo vệ, Giảng viên phản biện chỉ được sửa điểm và nộp lại phiếu, không đổi quyết định phản biện")
    void UTC058_saveEvaluation_duringDefenseChangeDecision_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        ExaminerEvaluationRequest req = evalRequest("Sửa điểm", null, null, ExaminerDecision.REJECTED, true);
        stubMyEa();
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EXAMINER_DEFENSE_EDIT_INVALID);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC060", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"   \", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            exception = "Vui lòng nhập nhận xét trước khi nộp phiếu")
    void UTC060_saveEvaluation_submitWithoutComment_throwAppException() {
        ExaminerEvaluationRequest req = evalRequest("   ", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"  \", decision: APPROVED, submit: true}",
            exception = "Vui lòng nhập đủ Câu hỏi 1 và Câu hỏi 2 trước khi nộp phiếu phản biện")
    void UTC061_saveEvaluation_submitMissingQuestion_throwAppException() {
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "  ", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindowOpen();

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EXAMINER_QUESTIONS_REQUIRED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The marking period has not started yet (starts in 5 days)",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            exception = "Chỉ được chấm / quyết định phản biện từ <start of the marking period> đến <end of the marking period>")
    void UTC062_saveEvaluation_gradingClosed_throwAppException() {
        LocalDateTime gvpbStart = now.plusDays(5);
        LocalDateTime gvpbEnd = now.plusDays(10);
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        stubWindow(gvpbStart, gvpbEnd);
        String expected = "Chỉ được chấm / quyết định phản biện từ " + gvpbStart.format(DT) + " đến "
                + gvpbEnd.format(DT);

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EXAMINER_GRADING_CLOSED, expected);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC063", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The semester has not set the review milestone",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            exception = "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' cho học kỳ của Hội đồng")
    void UTC063_saveEvaluation_deadlinesNotConfigured_throwAppException() {
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();
        given(deadlineCheckService.getGvpbNopNhanXetDeadline(5L)).willReturn(Optional.empty());

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req),
                ErrorCode.DEADLINE_NOT_CONFIGURED, MSG_GRADING_NOT_CONFIGURED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC064", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "The defense of student Lê Trung Đức has already been completed (\"Đã hoàn tất bảo vệ\")",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            exception = "Sinh viên đã được xếp ca bảo vệ, đã hoàn tất hoặc không còn thực hiện đồ án, không thể thay đổi phản biện")
    void UTC064_saveEvaluation_defenseCompleted_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        stubMyEa();

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req), ErrorCode.EXAMINER_REVIEW_LOCKED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "The review slot belongs to Giảng viên Phạm An, not to the logged-in Giảng viên Nguyễn Văn Hùng",
            input = "examinerAssignmentPublicId = review slot of Phạm An for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"Đạt\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            exception = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này")
    void UTC065_saveEvaluation_notMySlot_throwAppException() {
        ExaminerEvaluationRequest req = evalRequest("Đạt", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true);
        given(examinerAssignmentRepository.findByPublicIdWithDetails(otherEa.getPublicId())).willReturn(Optional.of(otherEa));
        stubCurrentTeacher();

        assertAppError(() -> service.saveEvaluation(otherEa.getPublicId(), req), ErrorCode.NOT_ASSIGNED_EXAMINER);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "submit with decision: REJECTED, sheet score 8.0",
            returns = "The decision sent by the client is ignored: the score 8.0 gives \"Đồng ý cho bảo vệ\"")
    void UTC059_saveEvaluation_clientDecisionIgnored_followScore() {
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("8.0");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Nhận xét", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.REJECTED, true));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(myEa.getDecidedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC066", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "submit, sheet score 5.5",
            returns = "Exactly 5.5 is eligible: \"Đồng ý cho bảo vệ\"")
    void UTC066_saveEvaluation_scoreEqualsPass_approved() {
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("5.5");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Nhận xét", "Câu hỏi 1", "Câu hỏi 2", null, true));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(myEa.getDecidedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "submit with decision: APPROVED, sheet score 5.44 (shown as 5.4)",
            returns = "5.4 is not eligible: \"Không đồng ý cho bảo vệ\"")
    void UTC067_saveEvaluation_scoreBelowPass_rejected() {
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("5.44");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Nhận xét", "Câu hỏi 1", "Câu hỏi 2", ExaminerDecision.APPROVED, true));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.REJECTED);
        assertThat(myEa.getDecidedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC068", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The marking period is open",
            input = "submit, sheet score 5.45 (shown as 5.5)",
            returns = "The score is rounded like on screen, so 5.45 counts as 5.5 and is eligible")
    void UTC068_saveEvaluation_scoreRoundsUpToPass_approved() {
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("5.45");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Nhận xét", "Câu hỏi 1", "Câu hỏi 2", null, true));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(myEa.getDecidedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC069", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the only examiner assigned so far to student Lê Trung Đức. The examiner had approved with a higher score. The marking period is open",
            input = "resubmit, sheet score 4.0",
            returns = "The decision changes to \"Không đồng ý cho bảo vệ\"")
    void UTC069_saveEvaluation_resubmitLowerScore_decisionChanges() {
        myEa.setReviewDecision(ExaminerDecision.APPROVED);
        stubMyEa();
        stubWindowOpen();
        stubSavedSheet("4.0");
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Nhận xét", "Câu hỏi 1", "Câu hỏi 2", null, true));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.REJECTED);
        assertThat(myEa.getDecidedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC089", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng has an old decision \"Đồng ý cho bảo vệ\" chosen before any sheet was submitted. The marking period is open",
            input = "save a draft",
            returns = "A draft has no score, so the decision goes back to \"Chưa quyết định\" without a decision time")
    void UTC089_saveEvaluation_draft_clearOldDecision() {
        myEa.setReviewDecision(ExaminerDecision.APPROVED);
        myEa.setDecidedAt(now.minusDays(1));
        stubMyEa();
        stubWindowOpen();
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(myEa));

        service.saveEvaluation(myEa.getPublicId(), evalRequest(null, null, null, null, false));

        assertThat(myEa.currentDecision()).isEqualTo(ExaminerDecision.PENDING);
        assertThat(myEa.getDecidedAt()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC090", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open. The new sheet score of Nguyễn Văn Hùng is 5.0 while the other examiner has 7.0 (average 6.0)",
            input = "resubmit the review sheet during the defense",
            exception = "The own score 5.0 is below 5.5, so it cannot be saved even though the average passes")
    void UTC090_saveEvaluation_duringDefenseOwnScoreBelowPass_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        stubMyEa();
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);
        stubSavedSheet("5.0");

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Sửa điểm", null, null, null, true)), ErrorCode.EXAMINER_SCORE_BELOW_PASS_IN_DEFENSE);

        verify(evaluationSheetService, never()).updateExaminerResult(any(), any(), any());
        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC091", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open. The new sheet score is 5.5 but the other examiner has an old score of 5.0 (average 5.3)",
            input = "resubmit the review sheet during the defense",
            exception = "The average review score would fall below the pass mark")
    void UTC091_saveEvaluation_duringDefenseAverageBelowPass_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        stubMyEa();
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);
        stubSavedSheet("5.5");
        stubEvaluate(List.of(submittedSheet(me, "5.5"), submittedSheet(teacherA, "5.0")));

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(),
                evalRequest("Sửa điểm", null, null, null, true)), ErrorCode.EXAMINER_SCORE_BELOW_PASS_IN_DEFENSE);

        verify(evaluationSheetService, never()).updateExaminerResult(any(), any(), any());
        verify(scoreSnapshotService, never()).recalculate(any());
    }

    @Test
    @UnitTestCase(id = "UTC092", method = "getMyExaminerAssignments", type = Type.BOUNDARY,
            precondition = "The supervision score of student Lê Trung Đức is 8.5. The viewer only has a draft review sheet",
            input = "semesterId = null",
            returns = "The supervision score is not returned before the viewer submits; the supervisor's name is still shown")
    void UTC092_getMyExaminerAssignments_notSubmitted_hideAdvisorScore() {
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of(myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa, otherEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of(
                EvaluationSheet.builder().thesisTopic(topic).evaluator(me).status(EvaluationSheetStatus.DRAFT).build()));
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of(
                ThesisScore.builder().thesisTopic(topic).advisorScore(new BigDecimal("8.5")).build()));
        stubWindowOpen();

        MyExaminerAssignmentResponse r = service.getMyExaminerAssignments(null).get(0);

        assertThat(r.getAdvisorScore()).isNull();
        assertThat(r.getSupervisorName()).isEqualTo("Đỗ Cường");
    }

    @Test
    @UnitTestCase(id = "UTC093", method = "getMyExaminerAssignmentsOfCouncil", type = Type.NORMAL,
            precondition = "The viewer reviews student Lê Trung Đức in the council",
            input = "councilPublicId = that council",
            returns = "Only the viewer's review slots of that council are loaded; the list of all semesters is not queried")
    void UTC093_getMyExaminerAssignmentsOfCouncil_returnSlotsOfCouncil() {
        UUID councilId = UUID.randomUUID();
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdAndCouncilPublicIdWithDetails(7L, councilId))
                .willReturn(List.of(myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa, otherEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());
        stubWindowOpen();

        List<MyExaminerAssignmentResponse> result = service.getMyExaminerAssignmentsOfCouncil(councilId);

        assertThat(result).extracting(MyExaminerAssignmentResponse::getExaminerAssignmentPublicId)
                .containsExactly(myEa.getPublicId());
        verify(examinerAssignmentRepository, never()).findAllByTeacherIdWithDetails(any());
    }

    @Test
    @UnitTestCase(id = "UTC094", method = "getMyExaminerAssignmentsOfCouncil", type = Type.BOUNDARY,
            precondition = "The viewer reviews no student in the council",
            input = "councilPublicId = that council",
            returns = "An empty list is returned without further queries")
    void UTC094_getMyExaminerAssignmentsOfCouncil_noSlot_returnEmpty() {
        UUID councilId = UUID.randomUUID();
        stubCurrentTeacher();
        given(examinerAssignmentRepository.findAllByTeacherIdAndCouncilPublicIdWithDetails(7L, councilId))
                .willReturn(List.of());

        assertThat(service.getMyExaminerAssignmentsOfCouncil(councilId)).isEmpty();

        verify(evaluationSheetService, never()).findThesisScores(any());
    }

    // ===== uploadReviewFile =====

    private MockMultipartFile pdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", new byte[]{1, 2, 3});
    }

    // uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC070", method = "uploadReviewFile", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức and has not uploaded any file. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"nhanxet.pdf\" (3 bytes)",
            returns = "The file is uploaded and the review slot keeps its link and the original name \"nhanxet.pdf\"")
    void UTC070_uploadReviewFile_validPdf_saveFileInfo() {
        MockMultipartFile file = pdf("nhanxet.pdf");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/nhanxet.pdf", FOLDER + "/abc", 3L));

        service.uploadReviewFile(myEa.getPublicId(), file);

        assertThat(myEa.getReviewFileUrl()).isEqualTo("https://cdn.test/nhanxet.pdf");
        assertThat(myEa.getReviewFilePublicId()).isEqualTo(FOLDER + "/abc");
        assertThat(myEa.getReviewFileName()).isEqualTo("nhanxet.pdf");
        verify(examinerAssignmentRepository).saveAndFlush(myEa);
        verify(cloudinaryFunction, never()).deleteFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC071", method = "uploadReviewFile", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng has already uploaded the file \"cu.pdf\". The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"moi.pdf\" (3 bytes)",
            returns = "The new file replaces the old one and the old file is deleted from the storage")
    void UTC071_uploadReviewFile_replaceOldFile_deleteOldFile() {
        myEa.setReviewFilePublicId("gpms/examiner-review/old");
        myEa.setReviewFileName("cu.pdf");
        MockMultipartFile file = pdf("moi.pdf");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/moi.pdf", FOLDER + "/new", 3L));

        service.uploadReviewFile(myEa.getPublicId(), file);

        assertThat(myEa.getReviewFileName()).isEqualTo("moi.pdf");
        assertThat(myEa.getReviewFilePublicId()).isEqualTo(FOLDER + "/new");
        verify(examinerAssignmentRepository).saveAndFlush(myEa);
        verify(cloudinaryFunction).deleteFile(eq("gpms/examiner-review/old"));
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "uploadReviewFile", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng has already uploaded the file \"cu.pdf\" but the storage cannot delete it now. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"moi.pdf\" (3 bytes)",
            returns = "The upload still succeeds with the new file even though the old file could not be deleted")
    void UTC072_uploadReviewFile_deleteOldFails_stillSucceed() {
        myEa.setReviewFilePublicId("gpms/examiner-review/old");
        MockMultipartFile file = pdf("moi.pdf");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/moi.pdf", FOLDER + "/new", 3L));
        given(cloudinaryFunction.deleteFile("gpms/examiner-review/old")).willThrow(new RuntimeException("storage error"));

        assertThatCode(() -> service.uploadReviewFile(myEa.getPublicId(), file)).doesNotThrowAnyException();
        assertThat(myEa.getReviewFileName()).isEqualTo("moi.pdf");
        verify(examinerAssignmentRepository).saveAndFlush(myEa);
    }

    @Test
    @UnitTestCase(id = "UTC073", method = "uploadReviewFile", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The marking period is open",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = file \"NHANXET.PDF\" with the extension in capital letters (3 bytes)",
            returns = "The file is accepted regardless of capital letters in the extension and saved with the name \"NHANXET.PDF\"")
    void UTC073_uploadReviewFile_uppercaseExtension_accepted() {
        MockMultipartFile file = pdf("NHANXET.PDF");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/x", FOLDER + "/x", 3L));

        service.uploadReviewFile(myEa.getPublicId(), file);

        assertThat(myEa.getReviewFileName()).isEqualTo("NHANXET.PDF");
        verify(examinerAssignmentRepository).saveAndFlush(myEa);
    }

    @Test
    @UnitTestCase(id = "UTC074", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The marking period is open but the database fails when saving the file information",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"nhanxet.pdf\" (3 bytes)",
            exception = "db error")
    void UTC074_uploadReviewFile_saveFails_deleteUploadedFileAndRethrow() {
        MockMultipartFile file = pdf("nhanxet.pdf");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/nhanxet.pdf", FOLDER + "/abc", 3L));
        given(examinerAssignmentRepository.saveAndFlush(myEa)).willThrow(new RuntimeException("db error"));

        assertThatThrownBy(() -> service.uploadReviewFile(myEa.getPublicId(), file))
                .isInstanceOf(RuntimeException.class).hasMessage("db error");
        verify(cloudinaryFunction).deleteFile(eq(FOLDER + "/abc"));
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "No file is attached",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = null",
            exception = "File nhận xét phản biện không được để trống")
    void UTC075_uploadReviewFile_fileNull_throwAppException() {
        assertAppError(() -> service.uploadReviewFile(myEa.getPublicId(), null), ErrorCode.REVIEW_FILE_EMPTY);
        verifyNoInteractions(cloudinaryFunction);
    }

    @Test
    @UnitTestCase(id = "UTC076", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "An empty file is attached",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"nhanxet.pdf\" with 0 bytes",
            exception = "File nhận xét phản biện không được để trống")
    void UTC076_uploadReviewFile_fileEmpty_throwAppException() {
        MockMultipartFile empty = new MockMultipartFile("file", "nhanxet.pdf", "application/pdf", new byte[0]);

        assertAppError(() -> service.uploadReviewFile(myEa.getPublicId(), empty), ErrorCode.REVIEW_FILE_EMPTY);
        verifyNoInteractions(cloudinaryFunction);
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "A text file is attached",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = text file \"nhanxet.txt\" (3 bytes)",
            exception = "File nhận xét phản biện chỉ chấp nhận định dạng PDF, DOC, DOCX")
    void UTC077_uploadReviewFile_invalidExtension_throwAppException() {
        MockMultipartFile txt = new MockMultipartFile("file", "nhanxet.txt", "text/plain", new byte[]{1, 2, 3});

        assertAppError(() -> service.uploadReviewFile(myEa.getPublicId(), txt), ErrorCode.REVIEW_FILE_INVALID_FORMAT);
        verifyNoInteractions(cloudinaryFunction);
    }

    @Test
    @UnitTestCase(id = "UTC078", method = "uploadReviewFile", type = Type.BOUNDARY,
            precondition = "A file without any extension is attached",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = file \"nhanxet\" without extension (3 bytes)",
            exception = "File nhận xét phản biện chỉ chấp nhận định dạng PDF, DOC, DOCX")
    void UTC078_uploadReviewFile_noExtension_throwAppException() {
        MockMultipartFile noExt = new MockMultipartFile("file", "nhanxet", "application/pdf", new byte[]{1, 2, 3});

        assertAppError(() -> service.uploadReviewFile(myEa.getPublicId(), noExt), ErrorCode.REVIEW_FILE_INVALID_FORMAT);
        verifyNoInteractions(cloudinaryFunction);
    }

    // ===== revokeExpiredExaminerRoles =====

    // revokeExpiredExaminerRoles()
    @Test
    @UnitTestCase(id = "UTC079", method = "revokeExpiredExaminerRoles", type = Type.NORMAL,
            precondition = "Two lecturers (Phạm An and Vũ Bình) still hold the role Giáo viên phản biện although all their review slots belong to semesters that have ended",
            input = "N/A",
            returns = "The role Giáo viên phản biện is revoked from both lecturers and the number 2 is returned")
    void UTC079_revokeExpiredExaminerRoles_twoAccounts_revokeBoth() {
        given(examinerAssignmentRepository.findAccountIdsToRevokeExaminerRole(LocalDate.now())).willReturn(List.of(71L, 72L));

        int result = service.revokeExpiredExaminerRoles();

        assertThat(result).isEqualTo(2);
        verify(accountRoleService).revokeRole(71L, Role.EXAMINER);
        verify(accountRoleService).revokeRole(72L, Role.EXAMINER);
    }

    @Test
    @UnitTestCase(id = "UTC080", method = "revokeExpiredExaminerRoles", type = Type.BOUNDARY,
            precondition = "No lecturer needs to lose the role Giáo viên phản biện",
            input = "N/A",
            returns = "No role is revoked and the number 0 is returned")
    void UTC080_revokeExpiredExaminerRoles_noAccount_returnZero() {
        given(examinerAssignmentRepository.findAccountIdsToRevokeExaminerRole(LocalDate.now())).willReturn(List.of());

        assertThat(service.revokeExpiredExaminerRoles()).isZero();
        verify(accountRoleService, never()).revokeRole(any(), any());
    }

    private static boolean anyBoolean() {
        return org.mockito.ArgumentMatchers.anyBoolean();
    }

    // ===== scheduleExaminerReviewBatch (lịch phản biện chung) =====

    // Sinh viên thứ 2 mà giảng viên đang đăng nhập cũng phản biện (vị trí PB 1), cùng Hội đồng
    private ExaminerAssignment secondSlot() {
        Account account = Account.builder().id(81L).firstName("Trần Thị").lastName("Mai").build();
        Student student = Student.builder().studentCode("2251172490").account(account).build();
        ThesisTopic secondTopic = ThesisTopic.builder().id(201L).name("Quản lý bán hàng").student(student)
                .lecturer(supervisor).status(TopicStatus.IN_PROGRESS).build();
        DefenseAssignment secondAssignment = DefenseAssignment.builder().id(101L).council(council)
                .thesisTopic(secondTopic).defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();
        return ExaminerAssignment.builder().id(302L).defenseAssignment(secondAssignment).councilMember(chairMember)
                .examinerOrder(1).build();
    }

    private void stubMySlot(ExaminerAssignment ea) {
        given(examinerAssignmentRepository.findByPublicIdWithDetails(ea.getPublicId())).willReturn(Optional.of(ea));
    }

    private void stubOverlaps(ExaminerAssignment ea, ExaminerAssignment... others) {
        given(examinerAssignmentRepository.findOverlappingReviews(eq(ea.getId()), any(), any(), any(), eq(7L),
                eq(ea.getDefenseAssignment().getId()))).willReturn(List.of(others));
    }

    private void setSchedule(ExaminerAssignment ea, LocalTime start, LocalTime end, String location) {
        ea.setReviewDate(LocalDate.of(2099, 12, 5));
        ea.setReviewStartTime(start);
        ea.setReviewEndTime(end);
        ea.setReviewLocation(location);
    }

    private ScheduleExaminerReviewBatchRequest batchRequest(ExaminerAssignment... slots) {
        return ScheduleExaminerReviewBatchRequest.builder()
                .examinerAssignmentPublicIds(java.util.Arrays.stream(slots).map(ExaminerAssignment::getPublicId).toList())
                .reviewDate(LocalDate.of(2099, 12, 5))
                .reviewStartTime(LocalTime.of(8, 0))
                .reviewEndTime(LocalTime.of(9, 0))
                .reviewLocation("Phòng 302")
                .build();
    }

    @Test
    @UnitTestCase(id = "UTC082", method = "scheduleExaminerReviewBatch", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "Both students get the same schedule and are notified; the other examiner's slot is not changed")
    void UTC082_scheduleExaminerReviewBatch_twoStudents_saveBoth() {
        ExaminerAssignment second = secondSlot();
        stubMyEa();
        stubMySlot(second);
        stubScheduleDeadline();

        int count = service.scheduleExaminerReviewBatch(council.getPublicId(), batchRequest(myEa, second));

        assertThat(count).isEqualTo(2);
        assertThat(List.of(myEa, second)).allSatisfy(ea -> {
            assertThat(ea.getReviewStartTime()).isEqualTo(LocalTime.of(8, 0));
            assertThat(ea.getReviewLocation()).isEqualTo("Phòng 302");
        });
        assertThat(otherEa.getReviewDate()).isNull();
        verify(defenseLockService).lockExaminerSchedule(myEa.getPublicId());
        verify(examinerAssignmentRepository, times(2)).save(any());
        verify(notificationService, times(2)).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC083", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. Both already share the slot 08:30 - 09:30, which overlaps the new time",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "The whole group is moved because the old schedules being replaced are not counted as conflicts")
    void UTC083_scheduleExaminerReviewBatch_moveWholeGroup_ignoreReplacedSchedules() {
        ExaminerAssignment second = secondSlot();
        setSchedule(myEa, LocalTime.of(8, 30), LocalTime.of(9, 30), "Phòng 302");
        setSchedule(second, LocalTime.of(8, 30), LocalTime.of(9, 30), "Phòng 302");
        stubMyEa();
        stubMySlot(second);
        stubScheduleDeadline();
        stubOverlaps(myEa, second);
        stubOverlaps(second, myEa);

        service.scheduleExaminerReviewBatch(council.getPublicId(), batchRequest(myEa, second));

        assertThat(myEa.getReviewStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(second.getReviewStartTime()).isEqualTo(LocalTime.of(8, 0));
    }

    @Test
    @UnitTestCase(id = "UTC084", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. Trần Thị Mai already has a review with the other examiner at an overlapping time",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "Error naming student Trần Thị Mai; no schedule is saved for anyone")
    void UTC084_scheduleExaminerReviewBatch_studentConflict_saveNothing() {
        ExaminerAssignment second = secondSlot();
        ExaminerAssignment coSlot = ExaminerAssignment.builder().id(303L).defenseAssignment(second.getDefenseAssignment())
                .councilMember(memberA).examinerOrder(2).build();
        // Trùng đúng giờ và phòng vẫn phải chặn vì cùng một sinh viên, khác giảng viên
        setSchedule(coSlot, LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302");
        stubMyEa();
        stubMySlot(second);
        stubScheduleDeadline();
        stubOverlaps(myEa);
        stubOverlaps(second, coSlot);

        assertThatThrownBy(() -> service.scheduleExaminerReviewBatch(council.getPublicId(), batchRequest(myEa, second)))
                .isInstanceOf(AppException.class)
                .hasMessageStartingWith("Sinh viên Trần Thị Mai (2251172490): ")
                .extracting("errorCode").isEqualTo(ErrorCode.EXAMINER_REVIEW_STUDENT_CONFLICT);

        assertThat(myEa.getReviewDate()).isNull();
        verify(examinerAssignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC085", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. A student not selected keeps the slot 08:30 - 09:30",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "Teacher conflict because the times only partly overlap; nothing is saved")
    void UTC085_scheduleExaminerReviewBatch_partialOverlap_blocked() {
        ExaminerAssignment unselected = secondSlot();
        setSchedule(unselected, LocalTime.of(8, 30), LocalTime.of(9, 30), "Phòng 302");
        stubMyEa();
        stubScheduleDeadline();
        stubOverlaps(myEa, unselected);

        assertThatThrownBy(() -> service.scheduleExaminerReviewBatch(council.getPublicId(), batchRequest(myEa)))
                .extracting("errorCode").isEqualTo(ErrorCode.EXAMINER_REVIEW_TEACHER_CONFLICT);

        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC086", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. The request names another council",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "Error: the review slot does not belong to the council; nothing is saved")
    void UTC086_scheduleExaminerReviewBatch_otherCouncil_blocked() {
        stubMyEa();

        assertThatThrownBy(() -> service.scheduleExaminerReviewBatch(java.util.UUID.randomUUID(), batchRequest(myEa)))
                .extracting("errorCode").isEqualTo(ErrorCode.EXAMINER_REVIEW_NOT_IN_COUNCIL);

        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC087", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. Trần Thị Mai already has a defense slot",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "Error: the review is locked for that student; nothing is saved")
    void UTC087_scheduleExaminerReviewBatch_lockedStudent_saveNothing() {
        ExaminerAssignment second = secondSlot();
        second.getDefenseAssignment().setDefenseStatus(DefenseStatus.SCHEDULED);
        stubMyEa();
        stubMySlot(second);
        stubScheduleDeadline();

        assertThatThrownBy(() -> service.scheduleExaminerReviewBatch(council.getPublicId(), batchRequest(myEa, second)))
                .hasMessageStartingWith("Sinh viên Trần Thị Mai")
                .extracting("errorCode").isEqualTo(ErrorCode.EXAMINER_REVIEW_LOCKED);

        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC088", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of students Lê Trung Đức and Trần Thị Mai in council HD01. The review milestone runs from 01/12/2099 to 20/12/2099 and is open. Trần Thị Mai already has exactly this date, time and room (room typed in lower case)",
            input = "schedule = 05/12/2099 08:00 - 09:00 in Phòng 302",
            returns = "The schedule of 1 student is accepted because it joins the common slot")
    void UTC088_scheduleExaminerReviewBatch_joinCommonSlot_allowed() {
        ExaminerAssignment second = secondSlot();
        setSchedule(second, LocalTime.of(8, 0), LocalTime.of(9, 0), " phòng 302 ");
        stubMyEa();
        stubScheduleDeadline();
        stubOverlaps(myEa, second);

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2099, 12, 5), LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302", null));

        verify(examinerAssignmentRepository).save(myEa);
    }

    // ===== getExaminerReviews =====

    private void stubReviewViewer(DefenseCouncilMember viewer) {
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.of(viewer));
    }

    // getExaminerReviews(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC095", method = "getExaminerReviews", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is the chairperson of council HD01. Student Lê Trung Đức (2251172489, topic \"Hệ thống quản lý thư viện\") has two examiners: Nguyễn Văn Hùng (examiner 1) decided \"Đồng ý cho bảo vệ\", wrote the questions \"Câu hỏi 1\", \"Câu hỏi 2\", uploaded \"nhanxet.pdf\" and submitted his sheet; TS. Phạm An (examiner 2) only has a draft sheet",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            returns = "The student information and two reviews ordered by examiner order are returned: examiner 1 Nguyễn Văn Hùng with the decision, both questions, the file \"nhanxet.pdf\" and the submitted sheet details; examiner 2 TS. Phạm An with status draft and no sheet details")
    void UTC095_getExaminerReviews_chairperson_returnReviewsInOrder() {
        AcademicTitle doctor = AcademicTitle.builder().code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").build();
        teacherA.setAcademicTitle(doctor);
        myEa.setReviewDecision(ExaminerDecision.APPROVED);
        myEa.setQuestion1("Câu hỏi 1");
        myEa.setQuestion2("Câu hỏi 2");
        myEa.setReviewFileUrl("https://cdn.test/nhanxet.pdf");
        myEa.setReviewFileName("nhanxet.pdf");
        EvaluationSheet mySheet = submittedSheet(me, "8.0");
        EvaluationSheet draft = EvaluationSheet.builder().thesisTopic(topic).evaluator(teacherA)
                .status(EvaluationSheetStatus.DRAFT).build();
        EvaluationSheetDetailResponse detail = EvaluationSheetDetailResponse.builder().build();
        stubReviewViewer(chairMember);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(otherEa, myEa));
        given(evaluationSheetService.findSheet(200L, 7L, EvaluationType.EXAMINER)).willReturn(Optional.of(mySheet));
        given(evaluationSheetService.findSheet(200L, 8L, EvaluationType.EXAMINER)).willReturn(Optional.of(draft));
        given(evaluationSheetService.getSheetDetail(template, mySheet)).willReturn(detail);

        ExaminerReviewViewResponse result = service.getExaminerReviews(assignment.getPublicId());

        assertThat(result.getDefenseAssignmentPublicId()).isEqualTo(assignment.getPublicId());
        assertThat(result.getStudentCode()).isEqualTo("2251172489");
        assertThat(result.getStudentName()).isEqualTo("Lê Trung Đức");
        assertThat(result.getTopicName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(result.getReviews()).hasSize(2);
        ExaminerReviewViewResponse.ExaminerReviewItem first = result.getReviews().get(0);
        assertThat(first.getExaminerOrder()).isEqualTo(1);
        assertThat(first.getTeacherCode()).isEqualTo("GV007");
        assertThat(first.getFullName()).isEqualTo("Nguyễn Văn Hùng");
        assertThat(first.getAcademicTitle()).isNull();
        assertThat(first.getDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(first.getQuestion1()).isEqualTo("Câu hỏi 1");
        assertThat(first.getQuestion2()).isEqualTo("Câu hỏi 2");
        assertThat(first.getReviewFileName()).isEqualTo("nhanxet.pdf");
        assertThat(first.getSheetStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(first.getSheet()).isSameAs(detail);
        ExaminerReviewViewResponse.ExaminerReviewItem second = result.getReviews().get(1);
        assertThat(second.getExaminerOrder()).isEqualTo(2);
        assertThat(second.getFullName()).isEqualTo("Phạm An");
        assertThat(second.getAcademicTitle()).isEqualTo("TS.");
        assertThat(second.getDecision()).isEqualTo(ExaminerDecision.PENDING);
        assertThat(second.getSheetStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(second.getSheet()).isNull();
        verify(evaluationSheetService, never()).getSheetDetail(template, draft);
    }

    @Test
    @UnitTestCase(id = "UTC096", method = "getExaminerReviews", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is the secretary of council HD01. Student Lê Trung Đức has one examiner, lecturer GV030 whose account information is missing, and no review sheet has been created yet",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            returns = "One review is returned for lecturer GV030 with an empty name, decision \"Chưa quyết định\", no sheet status and no sheet details")
    void UTC096_getExaminerReviews_secretaryNoSheetYet_returnEmptyReview() {
        DefenseCouncilMember secretary = DefenseCouncilMember.builder().id(10L).council(council).teacher(me)
                .role(CouncilMemberRole.SECRETARY).build();
        Teacher noAccount = Teacher.builder().id(30L).teacherCode("GV030").build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(noAccount)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        ExaminerAssignment eaX = ExaminerAssignment.builder().id(305L).defenseAssignment(assignment)
                .councilMember(memberX).examinerOrder(1).build();
        stubReviewViewer(secretary);
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(100L)).willReturn(List.of(eaX));
        given(evaluationSheetService.findSheet(200L, 30L, EvaluationType.EXAMINER)).willReturn(Optional.empty());

        ExaminerReviewViewResponse result = service.getExaminerReviews(assignment.getPublicId());

        assertThat(result.getReviews()).hasSize(1);
        ExaminerReviewViewResponse.ExaminerReviewItem item = result.getReviews().get(0);
        assertThat(item.getTeacherCode()).isEqualTo("GV030");
        assertThat(item.getFullName()).isEmpty();
        assertThat(item.getDecision()).isEqualTo(ExaminerDecision.PENDING);
        assertThat(item.getSheetStatus()).isNull();
        assertThat(item.getSheet()).isNull();
        verify(evaluationSheetService, never()).getSheetDetail(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC097", method = "getExaminerReviews", type = Type.ABNORMAL,
            precondition = "No student assignment matches the given identifier",
            input = "defenseAssignmentPublicId = non-existent student assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC097_getExaminerReviews_assignmentNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(assignmentRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.getExaminerReviews(missing), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verifyNoInteractions(examinerAssignmentRepository, evaluationSheetService);
    }

    @Test
    @UnitTestCase(id = "UTC098", method = "getExaminerReviews", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is only an ordinary member (Ủy viên) of council HD01",
            input = "defenseAssignmentPublicId = student Lê Trung Đức in council HD01",
            exception = "Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này")
    void UTC098_getExaminerReviews_ordinaryMember_throwAppException() {
        DefenseCouncilMember ordinary = DefenseCouncilMember.builder().id(10L).council(council).teacher(me)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        stubReviewViewer(ordinary);

        assertAppError(() -> service.getExaminerReviews(assignment.getPublicId()), ErrorCode.COUNCIL_ROLE_FORBIDDEN);
        verifyNoInteractions(examinerAssignmentRepository, evaluationSheetService);
    }

    // ===== batchAssignExaminers =====

    private DefenseAssignment secondStudent() {
        Account account2 = Account.builder().id(81L).firstName("Trần Minh").lastName("Châu").build();
        Student student2 = Student.builder().studentCode("2251172490").className("64KTPM1").account(account2).build();
        ThesisTopic topic2 = ThesisTopic.builder().id(201L).name("Ứng dụng đặt lịch khám bệnh").student(student2)
                .lecturer(supervisor).currentStage(ThesisStage.STAGE_4_REPORT_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();
        return DefenseAssignment.builder().id(101L).council(council).thesisTopic(topic2)
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();
    }

    private BatchAssignExaminersRequest.Item batchItem(DefenseAssignment a, DefenseCouncilMember m1, DefenseCouncilMember m2) {
        return BatchAssignExaminersRequest.Item.builder().defenseAssignmentPublicId(a.getPublicId())
                .councilMemberPublicId1(m1.getPublicId()).councilMemberPublicId2(m2.getPublicId()).build();
    }

    private BatchAssignExaminersRequest batchAssign(BatchAssignExaminersRequest.Item... items) {
        return BatchAssignExaminersRequest.builder().items(List.of(items)).build();
    }

    /** Chủ tịch đăng nhập, Hội đồng HD01 tồn tại. */
    private void stubBatchBase() {
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubCurrentTeacher();
        given(memberRepository.findByCouncilIdAndTeacherId(1L, 7L)).willReturn(Optional.of(chairMember));
    }

    private void stubStudent(DefenseAssignment a, List<ExaminerAssignment> existing) {
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(a.getId())).willReturn(existing);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest req)
    @Test
    @UnitTestCase(id = "UTC099", method = "batchAssignExaminers", type = Type.NORMAL,
            precondition = "Council HD01 is published and Giảng viên Nguyễn Văn Hùng is its chairperson. Students Lê Trung Đức (2251172489) and Trần Minh Châu (2251172490) are waiting for examiners and have none yet. Phạm An and Vũ Bình are members of the council",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Vũ Bình}, {student Trần Minh Châu, Phạm An, Vũ Bình}]}",
            returns = "2 (both students changed). Four review slots are created: Phạm An is examiner 1 and Vũ Bình examiner 2 for each student; both lecturers receive the role Giáo viên phản biện",
            log = "Phạm An and Vũ Bình each receive one message: \"Bạn được phân công phản biện 2 đồ án - Hội đồng HD01: Lê Trung Đức (2251172489), Trần Minh Châu (2251172490).\"; each student: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01).\"")
    void UTC099_batchAssignExaminers_twoNewStudents_saveAllAndNotifyOnce() {
        DefenseAssignment second = secondStudent();
        stubBatchBase();
        stubStudent(assignment, List.of());
        stubStudent(second, List.of());
        stubMembers(memberA, memberB);

        int changed = service.batchAssignExaminers(council.getPublicId(),
                batchAssign(batchItem(assignment, memberA, memberB), batchItem(second, memberA, memberB)));

        assertThat(changed).isEqualTo(2);
        verify(defenseLockService).lockCouncilWithAssignments(council.getPublicId());
        ArgumentCaptor<ExaminerAssignment> captor = ArgumentCaptor.forClass(ExaminerAssignment.class);
        verify(examinerAssignmentRepository, times(4)).save(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(ea -> ea.getDefenseAssignment().getId() + "-" + ea.getCouncilMember().getId() + "-" + ea.getExaminerOrder())
                .containsExactly("100-11-1", "100-12-2", "101-11-1", "101-12-2");
        verify(accountRoleService, times(2)).grantRole(71L, Role.EXAMINER);
        verify(accountRoleService, times(2)).grantRole(72L, Role.EXAMINER);
        String examinerMsg = "Bạn được phân công phản biện 2 đồ án - Hội đồng HD01: Lê Trung Đức (2251172489), Trần Minh Châu (2251172490).";
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountA));
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountB));
        String studentMsg = "Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01).";
        verify(notificationService).pushNotification(eq(studentMsg), eq(studentAccount));
        verify(notificationService).pushNotification(eq(studentMsg), eq(second.getThesisTopic().getStudent().getAccount()));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC100", method = "batchAssignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức already has Phạm An (examiner 1) and Vũ Bình (examiner 2); student Trần Minh Châu (2251172490) has no examiner yet",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Vũ Bình}, {student Trần Minh Châu, Phạm An, Vũ Bình}]}",
            returns = "1: student Lê Trung Đức is unchanged and skipped; only Trần Minh Châu receives two new review slots",
            log = "Phạm An and Vũ Bình: \"Bạn được phân công phản biện 1 đồ án - Hội đồng HD01: Trần Minh Châu (2251172490).\"; student Trần Minh Châu: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01).\"")
    void UTC100_batchAssignExaminers_oneStudentUnchanged_skipIt() {
        DefenseAssignment second = secondStudent();
        stubBatchBase();
        stubStudent(assignment, List.of(replaceableSlot(teacherA, memberA, 1), replaceableSlot(teacherB, memberB, 2)));
        stubStudent(second, List.of());
        stubMembers(memberA, memberB);

        int changed = service.batchAssignExaminers(council.getPublicId(),
                batchAssign(batchItem(assignment, memberA, memberB), batchItem(second, memberA, memberB)));

        assertThat(changed).isEqualTo(1);
        verify(examinerAssignmentRepository, times(2)).save(any(ExaminerAssignment.class));
        String examinerMsg = "Bạn được phân công phản biện 1 đồ án - Hội đồng HD01: Trần Minh Châu (2251172490).";
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountA));
        verify(notificationService).pushNotification(eq(examinerMsg), eq(accountB));
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An, Vũ Bình (Hội đồng HD01)."),
                eq(second.getThesisTopic().getStudent().getAccount()));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC101", method = "batchAssignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức has no examiner yet. Lecturer GV030 is a member of the council but his account information is missing",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, lecturer GV030}]}",
            returns = "1: two review slots are created; only Phạm An receives the role Giáo viên phản biện and a notification because GV030 has no account",
            log = "Phạm An: \"Bạn được phân công phản biện 1 đồ án - Hội đồng HD01: Lê Trung Đức (2251172489).\"; student: \"Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An,  (Hội đồng HD01).\"")
    void UTC101_batchAssignExaminers_examinerWithoutAccount_skipRoleAndNotice() {
        Teacher noAccount = Teacher.builder().id(30L).teacherCode("GV030").build();
        DefenseCouncilMember memberX = DefenseCouncilMember.builder().id(14L).council(council).teacher(noAccount)
                .role(CouncilMemberRole.COUNCIL_MEMBER).build();
        stubBatchBase();
        stubStudent(assignment, List.of());
        stubMembers(memberA, memberX);

        int changed = service.batchAssignExaminers(council.getPublicId(), batchAssign(batchItem(assignment, memberA, memberX)));

        assertThat(changed).isEqualTo(1);
        verify(examinerAssignmentRepository, times(2)).save(any(ExaminerAssignment.class));
        verify(accountRoleService).grantRole(71L, Role.EXAMINER);
        verifyNoMoreInteractions(accountRoleService);
        verify(notificationService).pushNotification(eq(
                "Bạn được phân công phản biện 1 đồ án - Hội đồng HD01: Lê Trung Đức (2251172489)."), eq(accountA));
        verify(notificationService).pushNotification(eq(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: Phạm An,  (Hội đồng HD01)."), eq(studentAccount));
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC102", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "No council matches the given identifier",
            input = "councilPublicId = non-existent council identifier\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Vũ Bình}]}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC102_batchAssignExaminers_councilNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        BatchAssignExaminersRequest req = batchAssign(batchItem(assignment, memberA, memberB));
        given(councilRepository.findByPublicId(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.batchAssignExaminers(missing, req), ErrorCode.COUNCIL_NOT_FOUND);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC103", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 has not been published yet (\"Nháp\") and the viewer is its chairperson",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Vũ Bình}]}",
            exception = "Hội đồng chưa được công bố")
    void UTC103_batchAssignExaminers_councilNotPublished_throwAppException() {
        council.setStatus(CouncilStatus.DRAFT);
        BatchAssignExaminersRequest req = batchAssign(batchItem(assignment, memberA, memberB));
        stubBatchBase();

        assertAppError(() -> service.batchAssignExaminers(council.getPublicId(), req), ErrorCode.COUNCIL_NOT_PUBLISHED);
        verify(assignmentRepository, never()).findByPublicId(any());
    }

    @Test
    @UnitTestCase(id = "UTC104", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Vũ Bình}, {student Lê Trung Đức, Phạm An, Vũ Bình}]}",
            exception = "Một sinh viên xuất hiện nhiều lần trong danh sách phân công phản biện")
    void UTC104_batchAssignExaminers_duplicateStudent_throwAppException() {
        BatchAssignExaminersRequest req = batchAssign(batchItem(assignment, memberA, memberB),
                batchItem(assignment, memberA, memberB));
        stubBatchBase();

        assertAppError(() -> service.batchAssignExaminers(council.getPublicId(), req),
                ErrorCode.EXAMINER_BATCH_DUPLICATE_STUDENT);
        verify(assignmentRepository, never()).findByPublicId(any());
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC105", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. No student assignment matches the identifier in the list",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{non-existent student assignment, Phạm An, Vũ Bình}]}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC105_batchAssignExaminers_assignmentNotFound_throwAppException() {
        DefenseAssignment ghost = DefenseAssignment.builder().id(999L).build();
        BatchAssignExaminersRequest req = batchAssign(batchItem(ghost, memberA, memberB));
        stubBatchBase();
        given(assignmentRepository.findByPublicId(ghost.getPublicId())).willReturn(Optional.empty());

        assertAppError(() -> service.batchAssignExaminers(council.getPublicId(), req),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC106", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Trần Minh Châu belongs to another council HD02",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Trần Minh Châu of council HD02, Phạm An, Vũ Bình}]}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC106_batchAssignExaminers_studentOfOtherCouncil_throwAppException() {
        DefenseCouncil otherCouncil = DefenseCouncil.builder().id(2L).code("HD02").status(CouncilStatus.PUBLISHED)
                .semester(semester).build();
        DefenseAssignment second = secondStudent();
        second.setCouncil(otherCouncil);
        BatchAssignExaminersRequest req = batchAssign(batchItem(second, memberA, memberB));
        stubBatchBase();
        given(assignmentRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        assertAppError(() -> service.batchAssignExaminers(council.getPublicId(), req),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
        verify(examinerAssignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC107", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published and the viewer is its chairperson. Student Lê Trung Đức (2251172489) is waiting for examiners",
            input = "councilPublicId = council HD01\n" +
                    "req = {items: [{student Lê Trung Đức, Phạm An, Phạm An}]}",
            exception = "Sinh viên Lê Trung Đức (2251172489): Hai Giảng viên phản biện phải là hai người khác nhau")
    void UTC107_batchAssignExaminers_sameExaminerTwice_throwWithStudentName() {
        BatchAssignExaminersRequest req = batchAssign(batchItem(assignment, memberA, memberA));
        stubBatchBase();
        given(assignmentRepository.findByPublicId(assignment.getPublicId())).willReturn(Optional.of(assignment));
        stubMembers(memberA);

        assertAppError(() -> service.batchAssignExaminers(council.getPublicId(), req), ErrorCode.EXAMINER_DUPLICATE,
                "Sinh viên Lê Trung Đức (2251172489): Hai Giảng viên phản biện phải là hai người khác nhau");
        verify(examinerAssignmentRepository, never()).save(any());
        verifyNoInteractions(notificationService);
    }

    // ===== exportMyEvaluation =====

    // exportMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC108", method = "exportMyEvaluation", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức, wrote the questions \"Câu hỏi 1\", \"Câu hỏi 2\" and has a review sheet",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức",
            returns = "The rubric summary file \"PhieuChamPhanBien.docx\" is generated from the semester examiner template, his sheet and both questions")
    void UTC108_exportMyEvaluation_withSheet_renderFile() {
        myEa.setQuestion1("Câu hỏi 1");
        myEa.setQuestion2("Câu hỏi 2");
        EvaluationSheet sheet = submittedSheet(me, "8.0");
        RubricSheetFile file = new RubricSheetFile("PhieuChamPhanBien.docx", new byte[]{1, 2});
        stubMyEa();
        given(evaluationSheetService.findSheet(200L, 7L, EvaluationType.EXAMINER)).willReturn(Optional.of(sheet));
        given(rubricSheetFileService.render(template, sheet, me, topic, "Câu hỏi 1", "Câu hỏi 2")).willReturn(file);

        RubricSheetFile result = service.exportMyEvaluation(myEa.getPublicId());

        assertThat(result).isSameAs(file);
        verify(rubricSheetFileService).render(eq(template), eq(sheet), eq(me), eq(topic), eq("Câu hỏi 1"), eq("Câu hỏi 2"));
    }

    @Test
    @UnitTestCase(id = "UTC109", method = "exportMyEvaluation", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức but has not created a review sheet or written any question",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức",
            returns = "A blank rubric summary file \"PhieuChamPhanBien.docx\" is generated without a sheet and without questions")
    void UTC109_exportMyEvaluation_noSheet_renderBlankFile() {
        RubricSheetFile file = new RubricSheetFile("PhieuChamPhanBien.docx", new byte[]{1});
        stubMyEa();
        given(evaluationSheetService.findSheet(200L, 7L, EvaluationType.EXAMINER)).willReturn(Optional.empty());
        given(rubricSheetFileService.render(template, null, me, topic, null, null)).willReturn(file);

        RubricSheetFile result = service.exportMyEvaluation(myEa.getPublicId());

        assertThat(result).isSameAs(file);
        verify(rubricSheetFileService).render(eq(template), isNull(), eq(me), eq(topic), isNull(), isNull());
    }

    @Test
    @UnitTestCase(id = "UTC110", method = "exportMyEvaluation", type = Type.ABNORMAL,
            precondition = "The review slot belongs to Giảng viên Phạm An, not to the logged-in Giảng viên Nguyễn Văn Hùng",
            input = "examinerAssignmentPublicId = review slot of Phạm An for student Lê Trung Đức",
            exception = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này")
    void UTC110_exportMyEvaluation_notMySlot_throwAppException() {
        given(examinerAssignmentRepository.findByPublicIdWithDetails(otherEa.getPublicId())).willReturn(Optional.of(otherEa));
        stubCurrentTeacher();

        assertAppError(() -> service.exportMyEvaluation(otherEa.getPublicId()), ErrorCode.NOT_ASSIGNED_EXAMINER);
        verifyNoInteractions(rubricSheetFileService);
    }

    @Test
    @UnitTestCase(id = "UTC111", method = "exportMyEvaluation", type = Type.ABNORMAL,
            precondition = "No review slot matches the given identifier",
            input = "examinerAssignmentPublicId = non-existent review slot identifier",
            exception = "Không tìm thấy phân công phản biện")
    void UTC111_exportMyEvaluation_slotNotFound_throwAppException() {
        UUID missing = UUID.randomUUID();
        given(examinerAssignmentRepository.findByPublicIdWithDetails(missing)).willReturn(Optional.empty());

        assertAppError(() -> service.exportMyEvaluation(missing), ErrorCode.EXAMINER_ASSIGNMENT_NOT_FOUND);
        verifyNoInteractions(rubricSheetFileService);
    }

    // ===== uploadReviewFile trong giao dịch đang mở =====

    private void uploadInTransaction(int completionStatus) {
        myEa.setReviewFilePublicId("gpms/examiner-review/old");
        MockMultipartFile file = pdf("moi.pdf");
        stubMyEa();
        stubWindowOpen();
        given(cloudinaryFunction.uploadFile(file, FOLDER))
                .willReturn(new CloudinaryUploadResult("https://cdn.test/moi.pdf", FOLDER + "/new", 3L));
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.uploadReviewFile(myEa.getPublicId(), file);
            verify(cloudinaryFunction, never()).deleteFile(any());
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(completionStatus));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @UnitTestCase(id = "UTC112", method = "uploadReviewFile", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng has already uploaded an old review file. The marking period is open and the upload runs inside a transaction that is then committed",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"moi.pdf\" (3 bytes)",
            returns = "The new file is saved; the old file is deleted from the storage only after the transaction is committed")
    void UTC112_uploadReviewFile_transactionCommitted_deleteOldFileAfterCommit() {
        uploadInTransaction(TransactionSynchronization.STATUS_COMMITTED);

        assertThat(myEa.getReviewFilePublicId()).isEqualTo(FOLDER + "/new");
        verify(cloudinaryFunction).deleteFile(eq("gpms/examiner-review/old"));
        verify(cloudinaryFunction, never()).deleteFile(eq(FOLDER + "/new"));
    }

    @Test
    @UnitTestCase(id = "UTC113", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng has already uploaded an old review file. The marking period is open but the transaction of the upload is rolled back",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "file = PDF file \"moi.pdf\" (3 bytes)",
            returns = "The newly uploaded file is deleted from the storage and the old file is kept")
    void UTC113_uploadReviewFile_transactionRolledBack_deleteNewFile() {
        uploadInTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(cloudinaryFunction).deleteFile(eq(FOLDER + "/new"));
        verify(cloudinaryFunction, never()).deleteFile(eq("gpms/examiner-review/old"));
    }

    // ===== Các nhánh còn thiếu =====

    @Test
    @UnitTestCase(id = "UTC114", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has a defense slot (\"Đã xếp ca bảo vệ\") and the defense organization milestone is open. Giảng viên Nguyễn Văn Hùng decided \"Đồng ý cho bảo vệ\"",
            input = "examinerAssignmentPublicId = review slot of Nguyễn Văn Hùng for student Lê Trung Đức\n" +
                    "req = {criteriaScores: [], generalComment: \"   \", question1: null, question2: null, decision: APPROVED, submit: true}",
            exception = "Vui lòng nhập nhận xét trước khi nộp phiếu")
    void UTC114_saveEvaluation_duringDefenseWithoutComment_throwAppException() {
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        myEa.setReviewDecision(ExaminerDecision.APPROVED);
        ExaminerEvaluationRequest req = evalRequest("   ", null, null, ExaminerDecision.APPROVED, true);
        stubMyEa();
        given(deadlineCheckService.isToChucHoiDongBaoVeOpen(5L)).willReturn(true);

        assertAppError(() -> service.saveEvaluation(myEa.getPublicId(), req),
                ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        verify(evaluationSheetService, never()).saveSheet(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    @UnitTestCase(id = "UTC115", method = "getMyExaminerAssignments", type = Type.NORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức in council HD01 (Học kỳ 1 năm học 2026-2027) and also an examiner in council HD09 of Học kỳ 2 năm học 2025-2026. The review marking period is open",
            input = "semesterId = Học kỳ 1 năm học 2026-2027",
            returns = "Only the review slot of student Lê Trung Đức in the selected semester is listed")
    void UTC115_getMyExaminerAssignments_withSemesterFilter_listOnlyThatSemester() {
        Semester otherSemester = Semester.builder().id(9L).name("Học kỳ 2 năm học 2025-2026").build();
        DefenseCouncil otherCouncil = DefenseCouncil.builder().id(9L).code("HD09").semester(otherSemester).build();
        DefenseAssignment otherAssignment = DefenseAssignment.builder().id(109L).council(otherCouncil)
                .thesisTopic(topic).build();
        ExaminerAssignment oldSlot = ExaminerAssignment.builder().id(309L).defenseAssignment(otherAssignment)
                .councilMember(chairMember).examinerOrder(1).build();
        stubCurrentTeacher();
        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(examinerAssignmentRepository.findAllByTeacherIdWithDetails(7L)).willReturn(List.of(oldSlot, myEa));
        given(examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(List.of(100L)))
                .willReturn(List.of(myEa));
        given(evaluationSheetService.findSheetsByTopicIds(List.of(200L), EvaluationType.EXAMINER)).willReturn(List.of());
        given(evaluationSheetService.findThesisScores(List.of(200L))).willReturn(List.of());
        stubWindowOpen();

        List<MyExaminerAssignmentResponse> result = service.getMyExaminerAssignments("sem-1");

        assertThat(result).extracting(MyExaminerAssignmentResponse::getExaminerAssignmentPublicId)
                .containsExactly(myEa.getPublicId());
        assertThat(result.get(0).getCoExaminer()).isNull();
        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
    }

    @Test
    @UnitTestCase(id = "UTC116", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone starts on 01/12/2099 and has no end date yet",
            input = "councilPublicId = council HD01\n" +
                    "req = {examinerAssignmentPublicIds: [review slot of Nguyễn Văn Hùng for student Lê Trung Đức], reviewDate: 15/01/2100, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            returns = "1: a future date after the milestone start is accepted because the milestone has no end date; the schedule is saved")
    void UTC116_scheduleExaminerReviewBatch_milestoneWithoutEnd_acceptLateDate() {
        stubMyEa();
        stubWindow(LocalDateTime.of(2099, 12, 1, 0, 0), null);

        scheduleOne(myEa.getPublicId(),
                scheduleRequest(LocalDate.of(2100, 1, 15), LocalTime.of(8, 0), LocalTime.of(9, 0), "Phòng 302", null));

        verify(examinerAssignmentRepository).save(myEa);
        assertThat(myEa.getReviewDate()).isEqualTo(LocalDate.of(2100, 1, 15));
    }

    @Test
    @UnitTestCase(id = "UTC117", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "Giảng viên Nguyễn Văn Hùng is examiner 1 of student Lê Trung Đức. The review milestone starts on 01/12/2099 and has no end date yet",
            input = "councilPublicId = council HD01\n" +
                    "req = {examinerAssignmentPublicIds: [review slot of Nguyễn Văn Hùng for student Lê Trung Đức], reviewDate: 30/11/2099, reviewStartTime: 08:00, reviewEndTime: 09:00, reviewLocation: \"Phòng 302\", reviewNote: null}",
            exception = "Ngày phản biện phải nằm trong khoảng 01/12/2099 - chưa đặt hạn cuối")
    void UTC117_scheduleExaminerReviewBatch_beforeStartWithoutEnd_throwAppException() {
        ScheduleExaminerReviewRequest req = scheduleRequest(LocalDate.of(2099, 11, 30), LocalTime.of(8, 0),
                LocalTime.of(9, 0), "Phòng 302", null);
        stubMyEa();
        stubWindow(LocalDateTime.of(2099, 12, 1, 0, 0), null);

        assertAppError(() -> scheduleOne(myEa.getPublicId(), req), ErrorCode.EXAMINER_REVIEW_DATE_OUT_OF_RANGE,
                "Ngày phản biện phải nằm trong khoảng 01/12/2099 - chưa đặt hạn cuối");
        verify(examinerAssignmentRepository, never()).save(any());
    }
}
