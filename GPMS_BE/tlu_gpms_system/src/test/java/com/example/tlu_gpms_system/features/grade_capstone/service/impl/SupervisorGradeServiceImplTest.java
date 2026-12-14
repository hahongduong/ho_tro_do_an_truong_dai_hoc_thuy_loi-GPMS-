package com.example.tlu_gpms_system.features.grade_capstone.service.impl;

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
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationDetailRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.grade_capstone.enums.SheetDisplayStatus;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.event.EvaluationSheetChangedEvent;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SupervisorGradeServiceImplTest {

    private static final UUID SEMESTER_ID = UUID.fromString("01900000-0000-7000-8000-000000000001");
    private static final UUID TOPIC_ID = UUID.fromString("01900000-0000-7000-8000-000000000101");
    private static final UUID SHEET_ID = UUID.fromString("01900000-0000-7000-8000-000000000501");
    private static final UUID C1_ID = UUID.fromString("01900000-0000-7000-8000-000000000201");
    private static final UUID C2_ID = UUID.fromString("01900000-0000-7000-8000-000000000202");
    private static final UUID FOREIGN_CRITERIA_ID = UUID.fromString("01900000-0000-7000-8000-000000000299");

    private static final Long SEMESTER_DB_ID = 1L;
    private static final Long TOPIC_DB_ID = 1L;
    private static final Long SHEET_DB_ID = 501L;
    private static final Long TEMPLATE_DB_ID = 100L;

    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án tốt nghiệp";
    private static final String COMMENT = "Sinh viên hoàn thành tốt đề tài";

    @Mock EvaluationSheetRepository evaluationSheetRepository;
    @Mock EvaluationDetailRepository evaluationDetailRepository;
    @Mock ThesisScoreService thesisScoreService;
    @Mock EvaluationSheetCommandService evaluationSheetCommandService;
    @Mock ThesisTopicService thesisTopicService;
    @Mock SemesterService semesterService;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock EvaluationTemplateService evaluationTemplateService;
    @Mock AuthenticationService authenticationService;
    @Mock AccountQueryService accountQueryService;
    @Mock DefenseEvaluationService defenseEvaluationService;
    @Mock ApplicationEventPublisher eventPublisher;

    @Mock
    DefenseLockService defenseLockService;
    @InjectMocks SupervisorGradeServiceImpl supervisorGradeService;

    // Dữ liệu dùng chung: GVHD chính, GV đồng hướng dẫn, GV khác, rubric hướng dẫn 2 tiêu chí (60% + 40%)
    private final Teacher teacher = teacher(10L, "GV001", account(100L, "Lê Trung", "Đức"));
    private final Teacher coTeacher = teacher(11L, "GV002", account(110L, "Phạm Thị", "Hoa"));
    private final Teacher otherTeacher = teacher(12L, "GV003", account(120L, "Trần Văn", "Nam"));
    private final EvaluationTemplate template = EvaluationTemplate.builder()
            .id(TEMPLATE_DB_ID).name("Rubric hướng dẫn 2026").type(EvaluationType.ADVISOR).build();
    private final EvaluationCriteriaGroup group = EvaluationCriteriaGroup.builder()
            .id(300L).name("Quá trình thực hiện").displayOrder(1).build();
    private final EvaluationCriteria c1 = criteria(201L, C1_ID, "Thái độ làm việc", "60");
    private final EvaluationCriteria c2 = criteria(202L, C2_ID, "Chất lượng báo cáo", "40");
    private final Semester semester = semester(template);

    // Mặc định: mọi đề tài đều đã có sinh viên nộp báo cáo final (đủ điều kiện để GVHD chấm).
    // Test cần đề tài chưa nộp báo cáo thì stub lại bằng stubFinalReportSubmitted(...)
    @BeforeEach
    void stubAllFinalReportsSubmitted() {
        lenient().when(evaluationSheetRepository.findTopicIdsWithSubmittedFinalReport(anyCollection()))
                .thenAnswer(inv -> new ArrayList<Long>(inv.<Collection<Long>>getArgument(0)));
    }

    // ===== Helper =====

    // Chỉ các đề tài có id trong reportedTopicIds đã nộp báo cáo final
    private void stubFinalReportSubmitted(Long... reportedTopicIds) {
        List<Long> reported = List.of(reportedTopicIds);
        given(evaluationSheetRepository.findTopicIdsWithSubmittedFinalReport(anyCollection()))
                .willAnswer(inv -> inv.<Collection<Long>>getArgument(0).stream().filter(reported::contains).toList());
    }

    private static Account account(Long id, String firstName, String lastName) {
        return Account.builder().id(id).firstName(firstName).lastName(lastName).build();
    }

    private static Teacher teacher(Long id, String code, Account account) {
        return Teacher.builder().id(id).teacherCode(code).account(account).build();
    }

    private EvaluationCriteria criteria(Long id, UUID publicId, String name, String weight) {
        return EvaluationCriteria.builder()
                .id(id).publicId(publicId).criteriaGroup(group)
                .displayOrder(id.intValue()).name(name).weight(new BigDecimal(weight))
                .build();
    }

    private static Semester semester(EvaluationTemplate advisorTemplate) {
        return Semester.builder()
                .id(SEMESTER_DB_ID).publicId(SEMESTER_ID).name("Học kỳ 1 năm 2026-2027")
                .advisorTemplate(advisorTemplate)
                .build();
    }

    private static Student student(String code, Account account) {
        return Student.builder().studentCode(code).className("64KTPM1").account(account).build();
    }

    private ThesisTopic topic(Long id, UUID publicId, Student student, Teacher lecturer, Teacher coLecturer,
                              ThesisStage stage, TopicStatus status, Semester topicSemester) {
        return ThesisTopic.builder()
                .id(id).publicId(publicId).name(TOPIC_NAME)
                .student(student).lecturer(lecturer).coLecturer(coLecturer)
                .semester(topicSemester).currentStage(stage).status(status)
                .build();
    }

    // Đề tài đủ điều kiện chấm: đang thực hiện, báo cáo đã được duyệt, GVHD chính là teacher
    private ThesisTopic eligibleTopic() {
        return topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
    }

    private ThesisTopic listTopic(Long id, String studentCode, ThesisStage stage, TopicStatus status) {
        Student st = studentCode == null ? null : student(studentCode, account(200L + id, "Nguyễn Văn", "An"));
        return topic(id, UUID.fromString("01900000-0000-7000-8000-00000000010" + id),
                st, teacher, null, stage, status, semester);
    }

    private EvaluationSheet sheet(Long id, ThesisTopic topic, Teacher evaluator,
                                  EvaluationSheetStatus status, String totalScore) {
        return EvaluationSheet.builder()
                .id(id).publicId(SHEET_ID).thesisTopic(topic).evaluator(evaluator)
                .template(template).type(EvaluationType.ADVISOR).status(status)
                .totalScore(totalScore != null ? new BigDecimal(totalScore) : null)
                .createdAt(LocalDateTime.of(2026, 11, 1, 8, 0))
                .build();
    }

    private static EvaluationDetail detail(Long id, EvaluationSheet sheet, EvaluationCriteria criteria, String score) {
        return EvaluationDetail.builder().id(id).evaluationSheet(sheet).criteria(criteria)
                .score(new BigDecimal(score)).build();
    }

    private static SemesterDeadline deadline(LocalDateTime endDate) {
        return SemesterDeadline.builder().id(900L).startDate(endDate.minusDays(7)).endDate(endDate).build();
    }

    private static EvaluationDetailRequest score(UUID criteriaId, String score) {
        return EvaluationDetailRequest.builder()
                .criteriaId(criteriaId)
                .score(score != null ? new BigDecimal(score) : null)
                .build();
    }

    private static EvaluationSheetRequest request(String comment, EvaluationDetailRequest... details) {
        return EvaluationSheetRequest.builder()
                .generalComment(comment)
                .details(Arrays.asList(details))
                .build();
    }

    private void loginAs(Teacher current) {
        given(authenticationService.getAccountInfo()).willReturn(current.getAccount());
        given(accountQueryService.findTeacherByAccountId(eq(current.getAccount().getId())))
                .willReturn(Optional.of(current));
    }

    private void loginAsNonTeacher() {
        Account acc = account(999L, "Hoàng Minh", "Quân");
        given(authenticationService.getAccountInfo()).willReturn(acc);
        given(accountQueryService.findTeacherByAccountId(eq(999L))).willReturn(Optional.empty());
    }

    private void stubNoDeadline() {
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(eq(SEMESTER_DB_ID))).willReturn(Optional.empty());
    }

    private void stubDeadline(LocalDateTime endDate) {
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(eq(SEMESTER_DB_ID)))
                .willReturn(Optional.of(deadline(endDate)));
    }

    private void stubCriteria() {
        given(evaluationTemplateService.getCriteriaOfTemplate(eq(TEMPLATE_DB_ID))).willReturn(List.of(c1, c2));
    }

    private void stubSaveAllReturnsInput() {
        given(evaluationDetailRepository.saveAll(ArgumentMatchers.<EvaluationDetail>anyList()))
                .willAnswer(inv -> inv.getArgument(0));
    }

    @SuppressWarnings("unchecked")
    private List<EvaluationDetail> capturedSaveAll() {
        ArgumentCaptor<List<EvaluationDetail>> captor = ArgumentCaptor.forClass(List.class);
        verify(evaluationDetailRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private static void assertAppException(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }

    private static AdvisorGradeTopicResponse itemOf(AdvisorGradeTopicListResponse response, UUID topicId) {
        return response.getItems().stream()
                .filter(i -> i.getTopicPublicId().equals(topicId))
                .findFirst().orElseThrow();
    }

    // ===== getTopics =====

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getTopics", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the main advisor of 3 topics in semester \"Học kỳ 1 năm 2026-2027\". " +
                    "The semester uses the advisor rubric \"Rubric hướng dẫn 2026\" with 2 criteria and has no council deadline. " +
                    "Topic of student 2251061001 has no sheet yet, topic of 2251061002 has a draft sheet with 1 graded criteria, " +
                    "topic of 2251061003 has a submitted sheet with total score 8.25",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "Summary: 1 not started, 1 draft, 1 submitted. Items are ordered draft (2251061002) -> not started (2251061001) -> submitted (2251061003). " +
                    "Each item shows 2 total criteria; the draft shows 1 graded criteria, the submitted one shows 2 graded criteria and advisor score 8.3, " +
                    "the not-started one has no sheet and can be graded")
    void UTC001_getTopics_mixedSheetStatuses_returnSummaryAndSortedItems() {
        loginAs(teacher);
        ThesisTopic notStarted = listTopic(1L, "2251061001", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic draft = listTopic(2L, "2251061002", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic submitted = listTopic(3L, "2251061003", ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        EvaluationSheet draftSheet = sheet(501L, draft, teacher, EvaluationSheetStatus.DRAFT, null);
        EvaluationSheet submittedSheet = sheet(502L, submitted, teacher, EvaluationSheetStatus.SUBMITTED, "8.25");

        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID)))
                .willReturn(List.of(submitted, notStarted, draft));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(3L, 1L, 2L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(draftSheet, submittedSheet));
        given(evaluationDetailRepository.countBySheetIds(anyCollection()))
                .willReturn(List.of(new Object[]{501L, 1L}, new Object[]{502L, 2L}));
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        assertThat(response.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(response.getSummary().getNotStarted()).isEqualTo(1);
        assertThat(response.getSummary().getDraft()).isEqualTo(1);
        assertThat(response.getSummary().getSubmitted()).isEqualTo(1);
        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getStudentCode)
                .containsExactly("2251061002", "2251061001", "2251061003");

        AdvisorGradeTopicResponse draftItem = response.getItems().get(0);
        assertThat(draftItem.getSheetStatus()).isEqualTo(SheetDisplayStatus.DRAFT);
        assertThat(draftItem.getSheetPublicId()).isEqualTo(SHEET_ID);
        assertThat(draftItem.getGradedCount()).isEqualTo(1);
        assertThat(draftItem.getTotalCriteria()).isEqualTo(2);
        assertThat(draftItem.getAdvisorScore()).isNull();
        assertThat(draftItem.getCanGrade()).isTrue();

        AdvisorGradeTopicResponse notStartedItem = response.getItems().get(1);
        assertThat(notStartedItem.getSheetStatus()).isEqualTo(SheetDisplayStatus.NOT_STARTED);
        assertThat(notStartedItem.getSheetPublicId()).isNull();
        assertThat(notStartedItem.getGradedCount()).isZero();
        assertThat(notStartedItem.getTotalCriteria()).isEqualTo(2);
        assertThat(notStartedItem.getStudentName()).isEqualTo("Nguyễn Văn An");
        assertThat(notStartedItem.getCanGrade()).isTrue();
        assertThat(notStartedItem.getReadonlyReason()).isNull();

        AdvisorGradeTopicResponse submittedItem = response.getItems().get(2);
        assertThat(submittedItem.getSheetStatus()).isEqualTo(SheetDisplayStatus.SUBMITTED);
        assertThat(submittedItem.getGradedCount()).isEqualTo(2);
        assertThat(submittedItem.getAdvisorScore()).isEqualByComparingTo("8.3");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> sheetIds = ArgumentCaptor.forClass(Collection.class);
        verify(evaluationDetailRepository).countBySheetIds(sheetIds.capture());
        assertThat(sheetIds.getValue()).containsExactlyInAnyOrder(501L, 502L);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getTopics", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the main advisor of 1 topic (student 2251061001) without a sheet. " +
                    "The current semester is \"Học kỳ 1 năm 2026-2027\" with the advisor rubric of 2 criteria",
            input = "semesterPublicId = null",
            returns = "The list is built from the current semester: 1 not-started item with 2 total criteria. " +
                    "No semester is looked up by id and no graded-count query is run")
    void UTC002_getTopics_semesterIdNull_useCurrentSemester() {
        loginAs(teacher);
        ThesisTopic t = listTopic(1L, "2251061001", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(semester));
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(t));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(null);

        assertThat(response.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(response.getSummary().getNotStarted()).isEqualTo(1);
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getTotalCriteria()).isEqualTo(2);
        verify(semesterService, never()).getSemesterEntity(any());
        verify(evaluationDetailRepository, never()).countBySheetIds(anyCollection());
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getTopics", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is signed in. There is no current semester",
            input = "semesterPublicId = null",
            exception = "Vui lòng chọn học kỳ")
    void UTC003_getTopics_noCurrentSemester_throwSemesterRequired() {
        loginAs(teacher);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.getTopics(null), ErrorCode.SEMESTER_REQUIRED);
        verifyNoInteractions(thesisTopicService);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getTopics", type = Type.ABNORMAL,
            precondition = "The signed-in account Hoàng Minh Quân has no lecturer profile",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC004_getTopics_accountNotTeacher_throwForbidden() {
        loginAsNonTeacher();

        assertAppException(() -> supervisorGradeService.getTopics(SEMESTER_ID), ErrorCode.FORBIDDEN);
        verifyNoInteractions(semesterService, thesisTopicService);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getTopics", type = Type.BOUNDARY,
            precondition = "Lecturer Lê Trung Đức (GV001) advises no topic in semester \"Học kỳ 1 năm 2026-2027\"",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "Empty item list with summary 0 not started, 0 draft, 0 submitted. " +
                    "The council deadline, sheets and rubric are not queried")
    void UTC005_getTopics_noTopics_returnEmptyList() {
        loginAs(teacher);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of());

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        assertThat(response.getItems()).isEmpty();
        assertThat(response.getSummary().getNotStarted()).isZero();
        assertThat(response.getSummary().getDraft()).isZero();
        assertThat(response.getSummary().getSubmitted()).isZero();
        verifyNoInteractions(deadlineCheckService, evaluationSheetRepository, evaluationDetailRepository, evaluationTemplateService);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getTopics", type = Type.NORMAL,
            precondition = "Topic of student 2251061001 has main advisor Lê Trung Đức (GV001) and co-advisor Phạm Thị Hoa (GV002). " +
                    "Only Phạm Thị Hoa has a draft advisor sheet. Lê Trung Đức is signed in",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "The co-advisor's sheet is ignored: the item is not started, has no sheet id and 0 graded criteria. " +
                    "No graded-count query is run")
    void UTC006_getTopics_sheetOfOtherAdvisor_ignored() {
        loginAs(teacher);
        ThesisTopic t = topic(1L, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, coTeacher, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet coSheet = sheet(601L, t, coTeacher, EvaluationSheetStatus.DRAFT, null);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(t));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(coSheet));
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getSheetStatus()).isEqualTo(SheetDisplayStatus.NOT_STARTED);
        assertThat(item.getSheetPublicId()).isNull();
        assertThat(item.getGradedCount()).isZero();
        assertThat(response.getSummary().getDraft()).isZero();
        verify(evaluationDetailRepository, never()).countBySheetIds(anyCollection());
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getTopics", type = Type.NORMAL,
            precondition = "Semester \"Học kỳ 1 năm 2026-2027\" has no advisor rubric. " +
                    "Lecturer Lê Trung Đức (GV001) advises 1 eligible topic (student 2251061001) without a sheet",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "The item has no total criteria, cannot be graded and the read-only reason is TEMPLATE_NOT_ASSIGNED. " +
                    "The rubric criteria count is not queried")
    void UTC007_getTopics_semesterWithoutTemplate_templateNotAssigned() {
        loginAs(teacher);
        Semester noTemplate = semester(null);
        ThesisTopic t = topic(1L, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, noTemplate);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(noTemplate);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(t));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getTotalCriteria()).isNull();
        assertThat(item.getCanGrade()).isFalse();
        assertThat(item.getReadonlyReason()).isEqualTo(GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED);
        verifyNoInteractions(evaluationTemplateService);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getTopics", type = Type.NORMAL,
            precondition = "The council deadline of semester \"Học kỳ 1 năm 2026-2027\" ended 1 day ago. " +
                    "Lecturer Lê Trung Đức (GV001) advises 1 eligible topic (student 2251061001) without a sheet",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "The item cannot be graded, the read-only reason is GRADING_LOCKED and the lock time equals the deadline end date")
    void UTC008_getTopics_deadlinePassed_gradingLocked() {
        loginAs(teacher);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.SECONDS);
        ThesisTopic t = listTopic(1L, "2251061001", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(t));
        stubDeadline(endDate);
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getCanGrade()).isFalse();
        assertThat(item.getReadonlyReason()).isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
        assertThat(item.getLockAt()).isEqualTo(endDate);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getTopics", type = Type.NORMAL,
            precondition = "The topic service returns 2 topics: student 2251061001 advised by Lê Trung Đức (GV001) " +
                    "and student 2251061009 advised by Trần Văn Nam (GV003). Lê Trung Đức is signed in",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "Only the topic of student 2251061001 is listed; sheets are looked up only for that topic")
    void UTC009_getTopics_topicNotAdvisedByTeacher_filteredOut() {
        loginAs(teacher);
        ThesisTopic mine = listTopic(1L, "2251061001", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic others = topic(9L, UUID.fromString("01900000-0000-7000-8000-000000000109"),
                student("2251061009", account(209L, "Đỗ Thị", "Lan")), otherTeacher, null,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(mine, others));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getStudentCode)
                .containsExactly("2251061001");
        assertThat(response.getSummary().getNotStarted()).isEqualTo(1);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getTopics", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises 3 topics without sheets: " +
                    "student 2251061001 at stage STAGE_3_OUTLINE_APPROVED who has not submitted the final report (not ready), " +
                    "a topic with no student yet (eligible) and student 2251061005 (eligible)",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "Order: 2251061005 (gradable) -> topic without student (gradable, empty code last) -> 2251061001 (not gradable, TOPIC_NOT_READY). " +
                    "The topic without student has no student name")
    void UTC010_getTopics_notStartedItems_sortGradableFirstAndNullCodeLast() {
        loginAs(teacher);
        ThesisTopic notReady = listTopic(1L, "2251061001", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic noStudent = listTopic(2L, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic gradable = listTopic(5L, "2251061005", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID)))
                .willReturn(List.of(notReady, noStudent, gradable));
        stubNoDeadline();
        stubFinalReportSubmitted(2L, 5L);
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L, 2L, 5L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        assertThat(response.getItems()).extracting(AdvisorGradeTopicResponse::getTopicPublicId)
                .containsExactly(gradable.getPublicId(), noStudent.getPublicId(), notReady.getPublicId());
        assertThat(itemOf(response, noStudent.getPublicId()).getStudentName()).isNull();
        AdvisorGradeTopicResponse last = itemOf(response, notReady.getPublicId());
        assertThat(last.getCanGrade()).isFalse();
        assertThat(last.getReadonlyReason()).isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    // getTopics(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getTopics", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises 1 topic (student 2251061001) that has been disqualified, without a sheet",
            input = "semesterPublicId = 01900000-0000-7000-8000-000000000001",
            returns = "The item shows topic status DISQUALIFIED, cannot be graded and the read-only reason is TOPIC_DISQUALIFIED")
    void UTC011_getTopics_topicDisqualified_readonlyTopicDisqualified() {
        loginAs(teacher);
        ThesisTopic t = listTopic(1L, "2251061001", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.DISQUALIFIED);
        given(semesterService.getSemesterEntity(eq(SEMESTER_ID))).willReturn(semester);
        given(thesisTopicService.getTopicsForSupervisorInSemester(eq(10L), eq(SEMESTER_ID))).willReturn(List.of(t));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(1L)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of());
        given(evaluationTemplateService.countCriteriaByTemplateIds(eq(Set.of(TEMPLATE_DB_ID))))
                .willReturn(Map.of(TEMPLATE_DB_ID, 2));

        AdvisorGradeTopicListResponse response = supervisorGradeService.getTopics(SEMESTER_ID);

        AdvisorGradeTopicResponse item = response.getItems().get(0);
        assertThat(item.getTopicStatus()).isEqualTo("DISQUALIFIED");
        assertThat(item.getCanGrade()).isFalse();
        assertThat(item.getReadonlyReason()).isEqualTo(GradingReadonlyReason.TOPIC_DISQUALIFIED);
    }

    // ===== openSheet =====

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "openSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the main advisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\" (eligible). " +
                    "His draft advisor sheet already exists with criteria \"Thái độ làm việc\" scored 8.5. No council deadline",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            returns = "The existing draft sheet is returned with 1 graded out of 2 criteria, editable, without total score. " +
                    "No new sheet is created")
    void UTC012_openSheet_existingSheet_returnExistingSheet() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.of(s));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of(detail(1L, s, c1, "8.5")));
        stubCriteria();
        stubNoDeadline();

        EvaluationSheetResponse response = supervisorGradeService.openSheet(TOPIC_ID);

        assertThat(response.getSheetPublicId()).isEqualTo(SHEET_ID);
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getGradedCount()).isEqualTo(1);
        assertThat(response.getTotalCriteria()).isEqualTo(2);
        assertThat(response.getTotalScore()).isNull();
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getEvaluator().getTeacherCode()).isEqualTo("GV001");
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
        verify(evaluationSheetRepository, never()).findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(any(), any(), any());
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "openSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) already has a draft advisor sheet for topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "The council deadline ended 1 day ago",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            returns = "The existing sheet is still returned in read-only mode: not editable, read-only reason GRADING_LOCKED, deadline marked as locked")
    void UTC013_openSheet_existingSheetAfterDeadline_returnReadonlySheet() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.SECONDS);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.of(s));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());
        stubCriteria();
        stubDeadline(endDate);

        EvaluationSheetResponse response = supervisorGradeService.openSheet(TOPIC_ID);

        assertThat(response.getSheetPublicId()).isEqualTo(SHEET_ID);
        assertThat(response.getCanEdit()).isFalse();
        assertThat(response.getReadonlyReason()).isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
        assertThat(response.getDeadline().getEndDate()).isEqualTo(endDate);
        assertThat(response.getDeadline().getLocked()).isTrue();
        verify(evaluationSheetCommandService, never()).createSheet(any(), any(), any(), any());
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "openSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the main advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "and has no advisor sheet yet. The semester uses \"Rubric hướng dẫn 2026\". No council deadline",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            returns = "A new advisor sheet is created for this lecturer with rubric \"Rubric hướng dẫn 2026\", re-read with a lock " +
                    "and returned as a draft with 0 graded out of 2 criteria, editable")
    void UTC014_openSheet_noSheet_createAndReturnNewSheet() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet created = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubNoDeadline();
        given(evaluationSheetCommandService.createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR)))
                .willReturn(SHEET_DB_ID);
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.of(created));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());
        stubCriteria();

        EvaluationSheetResponse response = supervisorGradeService.openSheet(TOPIC_ID);

        assertThat(response.getSheetPublicId()).isEqualTo(SHEET_ID);
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getGradedCount()).isZero();
        assertThat(response.getTotalCriteria()).isEqualTo(2);
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getTemplate().getName()).isEqualTo("Rubric hướng dẫn 2026");
        verify(evaluationSheetCommandService).createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR));
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "openSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) has no advisor sheet when opening eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "Another request of the same lecturer creates the sheet first, so creating it again violates the unique constraint",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            returns = "The duplicate error is ignored; the sheet created by the other request is re-read and returned as a draft")
    void UTC015_openSheet_concurrentCreate_reuseExistingSheet() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet createdByOther = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubNoDeadline();
        given(evaluationSheetCommandService.createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR)))
                .willThrow(new DataIntegrityViolationException("Duplicate entry for sheet"));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.of(createdByOther));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());
        stubCriteria();

        EvaluationSheetResponse response = supervisorGradeService.openSheet(TOPIC_ID);

        assertThat(response.getSheetPublicId()).isEqualTo(SHEET_ID);
        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" has main advisor Lê Trung Đức (GV001) and co-advisor Phạm Thị Hoa (GV002). " +
                    "Phạm Thị Hoa is signed in",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC016_openSheet_coLecturer_throwForbidden() {
        loginAs(coTeacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, coTeacher, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.FORBIDDEN);
        verifyNoInteractions(evaluationSheetCommandService);
        verify(evaluationSheetRepository, never()).findByThesisTopicIdAndTypeAndEvaluatorId(any(), any(), any());
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is signed in. No topic has the given id",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC017_openSheet_topicNotFound_throwThesisTopicNotFound() {
        loginAs(teacher);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verifyNoInteractions(evaluationSheetRepository, evaluationSheetCommandService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" is advised by Trần Văn Nam (GV003) only. " +
                    "Lê Trung Đức (GV001) is signed in",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC018_openSheet_notAdvisor_throwForbidden() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, otherTeacher, null,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.FORBIDDEN);
        verifyNoInteractions(evaluationSheetRepository, evaluationSheetCommandService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC019", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises topic \"Hệ thống quản lý đồ án tốt nghiệp\" at stage STAGE_3_OUTLINE_APPROVED " +
                    "whose student has not submitted the final report, and has no advisor sheet yet",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm")
    void UTC019_openSheet_noSheetTopicNotEligible_throwGradingTopicNotEligible() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, teacher, null,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, semester);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubFinalReportSubmitted();

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        verifyNoInteractions(evaluationSheetCommandService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC020", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" without an advisor sheet. " +
                    "The council deadline ended 1 day ago",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn")
    void UTC020_openSheet_noSheetAfterDeadline_throwAdvisorGradingLocked() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubDeadline(LocalDateTime.now().minusDays(1));

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.ADVISOR_GRADING_LOCKED);
        verifyNoInteractions(evaluationSheetCommandService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC021", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" without an advisor sheet. " +
                    "The semester has no advisor rubric. No council deadline",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn")
    void UTC021_openSheet_semesterWithoutTemplate_throwTemplateNotAssigned() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, teacher, null,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester(null));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubNoDeadline();

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED);
        verifyNoInteractions(evaluationSheetCommandService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) advises eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" without an advisor sheet. " +
                    "Creating the sheet succeeds but re-reading it finds nothing",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Không tìm thấy phiếu chấm")
    void UTC022_openSheet_sheetMissingAfterCreate_throwEvaluationSheetNotFound() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubNoDeadline();
        given(evaluationSheetCommandService.createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR)))
                .willReturn(SHEET_DB_ID);
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.EVALUATION_SHEET_NOT_FOUND);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "openSheet", type = Type.ABNORMAL,
            precondition = "The signed-in account Hoàng Minh Quân has no lecturer profile",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC023_openSheet_accountNotTeacher_throwForbidden() {
        loginAsNonTeacher();

        assertAppException(() -> supervisorGradeService.openSheet(TOPIC_ID), ErrorCode.FORBIDDEN);
        verifyNoInteractions(thesisTopicService, evaluationSheetRepository);
    }

    // ===== getSheet =====

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a submitted advisor sheet of topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "with total score 8.25, comment \"Sinh viên hoàn thành tốt đề tài\" and both criteria graded (8.5 and 7.875). No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            returns = "Sheet detail: status SUBMITTED, total score 8.25, advisor score 8.3, 2 graded out of 2 criteria, " +
                    "comment \"Sinh viên hoàn thành tốt đề tài\", student Nguyễn Văn An (2251061001), editable")
    void UTC024_getSheet_ownSubmittedSheet_returnSheetDetail() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.SUBMITTED, "8.25");
        s.setGeneralComment(COMMENT);
        s.setSubmittedAt(LocalDateTime.of(2026, 11, 20, 9, 30));
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID)))
                .willReturn(List.of(detail(1L, s, c1, "8.5"), detail(2L, s, c2, "7.875")));
        stubCriteria();
        stubNoDeadline();

        EvaluationSheetResponse response = supervisorGradeService.getSheet(SHEET_ID);

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getTotalScore()).isEqualByComparingTo("8.25");
        assertThat(response.getAdvisorScore()).isEqualByComparingTo("8.3");
        assertThat(response.getGradedCount()).isEqualTo(2);
        assertThat(response.getTotalCriteria()).isEqualTo(2);
        assertThat(response.getGeneralComment()).isEqualTo(COMMENT);
        assertThat(response.getSubmittedAt()).isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 30));
        assertThat(response.getStudent().getStudentCode()).isEqualTo("2251061001");
        assertThat(response.getStudent().getFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(response.getCanEdit()).isTrue();
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is signed in. No sheet has the given id",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            exception = "Không tìm thấy phiếu chấm")
    void UTC025_getSheet_sheetNotFound_throwEvaluationSheetNotFound() {
        loginAs(teacher);
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.getSheet(SHEET_ID), ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        verifyNoInteractions(thesisTopicService);
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC026", method = "getSheet", type = Type.ABNORMAL,
            precondition = "The given id belongs to an examiner (EXAMINER) sheet of Lê Trung Đức (GV001), not an advisor sheet",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            exception = "Không tìm thấy phiếu chấm")
    void UTC026_getSheet_sheetNotAdvisorType_throwEvaluationSheetNotFound() {
        loginAs(teacher);
        EvaluationSheet s = sheet(SHEET_DB_ID, eligibleTopic(), teacher, EvaluationSheetStatus.DRAFT, null);
        s.setType(EvaluationType.EXAMINER);
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.of(s));

        assertAppException(() -> supervisorGradeService.getSheet(SHEET_ID), ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        verifyNoInteractions(thesisTopicService);
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC027", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns the advisor sheet, but its topic \"Hệ thống quản lý đồ án tốt nghiệp\" can no longer be found",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC027_getSheet_topicNotFound_throwThesisTopicNotFound() {
        loginAs(teacher);
        EvaluationSheet s = sheet(SHEET_DB_ID, eligibleTopic(), teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.getSheet(SHEET_ID), ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getSheet", type = Type.ABNORMAL,
            precondition = "The advisor sheet was graded by Lê Trung Đức (GV001), but topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "is now advised by Trần Văn Nam (GV003) only. Lê Trung Đức is signed in",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC028_getSheet_teacherNoLongerAdvisor_throwForbidden() {
        loginAs(teacher);
        ThesisTopic reassigned = topic(TOPIC_DB_ID, TOPIC_ID, null, otherTeacher, null,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet s = sheet(SHEET_DB_ID, reassigned, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(reassigned));

        assertAppException(() -> supervisorGradeService.getSheet(SHEET_ID), ErrorCode.FORBIDDEN);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getSheet", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" has main advisor Lê Trung Đức (GV001) and co-advisor Phạm Thị Hoa (GV002). " +
                    "The requested sheet belongs to Phạm Thị Hoa. Lê Trung Đức is signed in",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC029_getSheet_sheetOfOtherAdvisor_throwForbidden() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, teacher, coTeacher,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet coSheet = sheet(SHEET_DB_ID, t, coTeacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findDetailByPublicId(eq(SHEET_ID))).willReturn(Optional.of(coSheet));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.getSheet(SHEET_ID), ErrorCode.FORBIDDEN);
        verify(evaluationDetailRepository, never()).findBySheetId(any());
    }

    // ===== saveDraft =====

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "saveDraft", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "with no scores yet. The rubric has criteria \"Thái độ làm việc\" (60%) and \"Chất lượng báo cáo\" (40%). No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"  Sinh viên làm việc chăm chỉ  \"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: null}]",
            returns = "One new score 8.5 is inserted for \"Thái độ làm việc\"; the criteria with an empty score is skipped. " +
                    "The comment is saved trimmed as \"Sinh viên làm việc chăm chỉ\", the update time is set and the sheet stays a draft. Nothing is deleted")
    void UTC030_saveDraft_newScores_insertDetailsAndTrimComment() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());

        supervisorGradeService.saveDraft(SHEET_ID,
                request("  Sinh viên làm việc chăm chỉ  ", score(C1_ID, "8.5"), score(C2_ID, null)));

        List<EvaluationDetail> inserted = capturedSaveAll();
        assertThat(inserted).hasSize(1);
        assertThat(inserted.get(0).getCriteria()).isSameAs(c1);
        assertThat(inserted.get(0).getScore()).isEqualByComparingTo("8.5");
        assertThat(inserted.get(0).getEvaluationSheet()).isSameAs(s);
        assertThat(s.getGeneralComment()).isEqualTo("Sinh viên làm việc chăm chỉ");
        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(s.getUpdatedAt()).isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
        verify(evaluationDetailRepository, never()).deleteAll(any());
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "saveDraft", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "that already has scores \"Thái độ làm việc\" = 6.0 and \"Chất lượng báo cáo\" = 7.0. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 9.0}, {criteriaId: \"Chất lượng báo cáo\", score: null}]",
            returns = "The existing score of \"Thái độ làm việc\" is updated in place to 9.0, the score of \"Chất lượng báo cáo\" is deleted, " +
                    "and no new score is inserted")
    void UTC031_saveDraft_existingScores_updateAndDeleteDetails() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        EvaluationDetail d1 = detail(1L, s, c1, "6.0");
        EvaluationDetail d2 = detail(2L, s, c2, "7.0");
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of(d1, d2));

        supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "9.0"), score(C2_ID, null)));

        assertThat(d1.getScore()).isEqualByComparingTo("9.0");
        verify(evaluationDetailRepository).deleteAll(eq(List.of(d2)));
        verify(evaluationDetailRepository, never()).saveAll(any());
        assertThat(s.getGeneralComment()).isEqualTo(COMMENT);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "saveDraft", type = Type.BOUNDARY,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "with comment \"Nhận xét cũ\" and no scores. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"   \"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}]",
            returns = "The comment containing only spaces is saved as empty (null); the score 8.0 is inserted")
    void UTC032_saveDraft_blankComment_saveNullComment() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        s.setGeneralComment("Nhận xét cũ");
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());

        supervisorGradeService.saveDraft(SHEET_ID, request("   ", score(C1_ID, "8.0")));

        assertThat(s.getGeneralComment()).isNull();
        assertThat(capturedSaveAll()).extracting(EvaluationDetail::getScore)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("8.0"));
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is signed in. No sheet has the given id",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}]",
            exception = "Không tìm thấy phiếu chấm")
    void UTC033_saveDraft_sheetNotFound_throwEvaluationSheetNotFound() {
        loginAs(teacher);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.empty());

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "8.0"))),
                ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        verifyNoInteractions(thesisTopicService, evaluationDetailRepository);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns an advisor sheet of topic \"Hệ thống quản lý đồ án tốt nghiệp\" that is already submitted",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}]",
            exception = "Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu")
    void UTC034_saveDraft_sheetAlreadySubmitted_throwAlreadySubmitted() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.SUBMITTED, "8.25");
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "8.0"))),
                ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED);
        verifyNoInteractions(evaluationTemplateService, evaluationDetailRepository);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}, {criteriaId: \"Thái độ làm việc\", score: 9.0}]",
            exception = "Một tiêu chí bị gửi lên nhiều lần")
    void UTC035_saveDraft_duplicatedCriteria_throwCriteriaDuplicated() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID,
                        request(COMMENT, score(C1_ID, "8.0"), score(C1_ID, "9.0"))),
                ErrorCode.EVALUATION_CRITERIA_DUPLICATED);
        verifyNoInteractions(evaluationDetailRepository);
        assertThat(s.getGeneralComment()).isNull();
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "Criteria 01900000-0000-7000-8000-000000000299 does not belong to the sheet's rubric. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: 01900000-0000-7000-8000-000000000299, score: 8.0}]",
            exception = "Tiêu chí không thuộc rubric của phiếu chấm")
    void UTC036_saveDraft_criteriaNotInTemplate_throwCriteriaNotInTemplate() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID,
                        request(COMMENT, score(FOREIGN_CRITERIA_ID, "8.0"))),
                ErrorCode.EVALUATION_CRITERIA_NOT_IN_TEMPLATE);
        verifyNoInteractions(evaluationDetailRepository);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "The council deadline ended 1 day ago",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}]",
            exception = "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn")
    void UTC037_saveDraft_afterDeadline_throwAdvisorGradingLocked() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubDeadline(LocalDateTime.now().minusDays(1));

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "8.0"))),
                ErrorCode.ADVISOR_GRADING_LOCKED);
        verifyNoInteractions(evaluationTemplateService, evaluationDetailRepository);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of topic \"Hệ thống quản lý đồ án tốt nghiệp\", " +
                    "at stage STAGE_3_OUTLINE_APPROVED, but the student has no submitted final report",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.0}]",
            exception = "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm")
    void UTC038_saveDraft_topicNotEligible_throwGradingTopicNotEligible() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, teacher, null,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubFinalReportSubmitted();

        assertAppException(() -> supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "8.0"))),
                ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        verifyNoInteractions(evaluationTemplateService, evaluationDetailRepository);
    }

    // ===== submit =====

    // Dựng phiếu nháp chưa có điểm của teacher cho đề tài t và stub các bước đọc dùng chung khi nộp
    private EvaluationSheet stubSubmittableSheet(ThesisTopic t, EvaluationSheetStatus status, String total,
                                                 List<EvaluationDetail> existingDetails) {
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, status, total);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(existingDetails);
        return s;
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "of student Nguyễn Văn An and owns a draft sheet without scores. Rubric: \"Thái độ làm việc\" (60%), \"Chất lượng báo cáo\" (40%). No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "The sheet is submitted with total score 7.9 (8.5 x 60% + 7.0 x 40%) and a submission time. " +
                    "The topic's advisor score is updated to 7.9, the defense result is recalculated, a sheet-changed event is published " +
                    "and the student is notified: \"Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \\\"Hệ thống quản lý đồ án tốt nghiệp\\\" của bạn.\"")
    void UTC039_submit_firstSubmit_submitAndUpdateAdvisorScore() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        stubNoDeadline();
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));

        EvaluationSheetResponse response = supervisorGradeService.submit(SHEET_ID,
                request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(s.getTotalScore()).isEqualByComparingTo("7.9");
        assertThat(s.getSubmittedAt()).isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
        assertThat(s.getGeneralComment()).isEqualTo(COMMENT);
        assertThat(capturedSaveAll()).hasSize(2);

        ArgumentCaptor<BigDecimal> advisorScore = ArgumentCaptor.forClass(BigDecimal.class);
        verify(thesisScoreService).updateAdvisorScore(eq(t), advisorScore.capture());
        assertThat(advisorScore.getValue()).isEqualByComparingTo("7.9");
        verify(defenseEvaluationService).recalculateByTopicId(eq(TOPIC_DB_ID));
        verify(eventPublisher).publishEvent(eq(new EvaluationSheetChangedEvent(TOPIC_DB_ID, EvaluationType.ADVISOR)));
        verify(evaluationSheetCommandService).sendNotification(
                eq("Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn."),
                eq(t.getStudent().getAccount()));

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getTotalScore()).isEqualByComparingTo("7.9");
        assertThat(response.getAdvisorScore()).isEqualByComparingTo("7.9");
        assertThat(response.getPassScore()).isEqualByComparingTo("5.5");
        assertThat(response.getGradedCount()).isEqualTo(2);
        assertThat(t.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicService, never()).save(any());
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "and has already submitted his sheet with total score 6.0 (both criteria scored 6.0). No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "The sheet is resubmitted: existing scores are updated in place, total score becomes 7.9, no new score is inserted. " +
                    "The student is notified: \"Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \\\"Hệ thống quản lý đồ án tốt nghiệp\\\" của bạn.\"")
    void UTC040_submit_resubmit_updateScoresAndNotifyUpdate() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.SUBMITTED, "6.0");
        EvaluationDetail d1 = detail(1L, s, c1, "6.0");
        EvaluationDetail d2 = detail(2L, s, c2, "6.0");
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of(d1, d2));
        stubNoDeadline();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));

        supervisorGradeService.submit(SHEET_ID, request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(d1.getScore()).isEqualByComparingTo("8.5");
        assertThat(d2.getScore()).isEqualByComparingTo("7.0");
        assertThat(s.getTotalScore()).isEqualByComparingTo("7.9");
        verify(evaluationDetailRepository, never()).saveAll(any());
        verify(evaluationSheetCommandService).sendNotification(
                eq("Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn."),
                eq(t.getStudent().getAccount()));
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "submit", type = Type.NORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" has main advisor Lê Trung Đức (GV001) and co-advisor Phạm Thị Hoa (GV002). " +
                    "An old draft sheet of Phạm Thị Hoa still exists. Lê Trung Đức submits his draft sheet. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "Lê Trung Đức's sheet is submitted with total score 7.9 and the topic's advisor score is 7.9: " +
                    "only the main advisor's sheet counts, the co-advisor's sheet is ignored")
    void UTC041_submit_coLecturerSheetIgnored_advisorScoreFromMainAdvisor() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, coTeacher, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        EvaluationSheet coSheet = sheet(601L, t, coTeacher, EvaluationSheetStatus.DRAFT, null);
        stubNoDeadline();
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s, coSheet));

        supervisorGradeService.submit(SHEET_ID, request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(s.getTotalScore()).isEqualByComparingTo("7.9");
        ArgumentCaptor<BigDecimal> advisorScore = ArgumentCaptor.forClass(BigDecimal.class);
        verify(thesisScoreService).updateAdvisorScore(eq(t), advisorScore.capture());
        assertThat(advisorScore.getValue()).isEqualByComparingTo("7.9");
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC042", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "Student 2251061001 of the topic has no account. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "The sheet is submitted and the advisor score is updated to 7.9, but no notification is sent")
    void UTC042_submit_studentWithoutAccount_noNotification() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", null),
                teacher, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        stubNoDeadline();
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));

        EvaluationSheetResponse response = supervisorGradeService.submit(SHEET_ID,
                request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        ArgumentCaptor<BigDecimal> advisorScore = ArgumentCaptor.forClass(BigDecimal.class);
        verify(thesisScoreService).updateAdvisorScore(eq(t), advisorScore.capture());
        assertThat(advisorScore.getValue()).isEqualByComparingTo("7.9");
        verify(evaluationSheetCommandService, never()).sendNotification(anyString(), any());
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "of student Nguyễn Văn An. Sending the notification fails with \"Mất kết nối SSE\". No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "The notification error is ignored; the submitted sheet with total score 7.9 is still returned")
    void UTC043_submit_notificationFails_stillReturnSubmittedSheet() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        stubNoDeadline();
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));
        willThrow(new RuntimeException("Mất kết nối SSE"))
                .given(evaluationSheetCommandService).sendNotification(anyString(), any());

        EvaluationSheetResponse response = supervisorGradeService.submit(SHEET_ID,
                request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getTotalScore()).isEqualByComparingTo("7.9");
        verify(evaluationSheetCommandService).sendNotification(anyString(), eq(t.getStudent().getAccount()));
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "The rubric has 2 criteria. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}]",
            exception = "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu")
    void UTC044_submit_missingCriteria_throwSheetIncomplete() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();

        assertAppException(() -> supervisorGradeService.submit(SHEET_ID, request(COMMENT, score(C1_ID, "8.5"))),
                ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        verifyNoInteractions(evaluationDetailRepository, thesisScoreService, eventPublisher);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"   \"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            exception = "Vui lòng nhập nhận xét trước khi nộp phiếu")
    void UTC045_submit_blankComment_throwGeneralCommentRequired() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();

        assertAppException(() -> supervisorGradeService.submit(SHEET_ID,
                        request("   ", score(C1_ID, "8.5"), score(C2_ID, "7.0"))),
                ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        verifyNoInteractions(evaluationDetailRepository, thesisScoreService, eventPublisher);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC046", method = "submit", type = Type.BOUNDARY,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" and owns a draft sheet. " +
                    "The council deadline ends 1 minute from now",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            returns = "Grading is not locked yet: the sheet is submitted with total score 7.9, stays editable and the deadline is marked as not locked")
    void UTC046_submit_justBeforeDeadline_submitSuccessfully() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        stubDeadline(LocalDateTime.now().plusMinutes(1));
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));

        EvaluationSheetResponse response = supervisorGradeService.submit(SHEET_ID,
                request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0")));

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(response.getTotalScore()).isEqualByComparingTo("7.9");
        assertThat(response.getCanEdit()).isTrue();
        assertThat(response.getDeadline().getLocked()).isFalse();
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\". " +
                    "The council deadline ended 1 minute ago",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            exception = "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn")
    void UTC047_submit_justAfterDeadline_throwAdvisorGradingLocked() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubDeadline(LocalDateTime.now().minusMinutes(1));

        assertAppException(() -> supervisorGradeService.submit(SHEET_ID,
                        request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0"))),
                ErrorCode.ADVISOR_GRADING_LOCKED);
        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        verifyNoInteractions(evaluationTemplateService, thesisScoreService, eventPublisher);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC048", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of topic \"Hệ thống quản lý đồ án tốt nghiệp\", " +
                    "but the topic has been cancelled",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            exception = "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm")
    void UTC048_submit_topicCancelled_throwGradingTopicNotEligible() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, null, teacher, null,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.CANCELLED, semester);
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.submit(SHEET_ID,
                        request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0"))),
                ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        verifyNoInteractions(evaluationTemplateService, thesisScoreService, eventPublisher, deadlineCheckService);
    }

    // ===== Nghiệp vụ mới: chấm sau khi nộp báo cáo final, nộp điểm < 5.5 thì đề tài bị loại =====

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC049", method = "openSheet", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the main advisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\" at stage STAGE_3_OUTLINE_APPROVED. " +
                    "The student has submitted the final report but it was sent back for changes (not approved yet). " +
                    "No advisor sheet exists. No council deadline",
            input = "topicPublicId = 01900000-0000-7000-8000-000000000101",
            returns = "A new draft sheet is created and returned, editable: the advisor can grade right after the first final report submission")
    void UTC049_openSheet_finalReportSubmittedNotApproved_createSheet() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, semester);
        EvaluationSheet created = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.empty());
        stubNoDeadline();
        given(evaluationSheetCommandService.createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR)))
                .willReturn(SHEET_DB_ID);
        given(evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(eq(TOPIC_DB_ID), eq(EvaluationType.ADVISOR), eq(10L)))
                .willReturn(Optional.of(created));
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());
        stubCriteria();

        EvaluationSheetResponse response = supervisorGradeService.openSheet(TOPIC_ID);

        assertThat(response.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(response.getCanEdit()).isTrue();
        verify(evaluationSheetCommandService).createSheet(eq(t), eq(teacher), eq(template), eq(EvaluationType.ADVISOR));
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC050", method = "saveDraft", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) owns a draft advisor sheet of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "with no scores yet. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 4.0}, {criteriaId: \"Chất lượng báo cáo\", score: 5.0}]",
            returns = "The draft is saved with the low scores and stays a draft. The topic is NOT disqualified " +
                    "(only submitting a score below 5.5 disqualifies the topic), so the advisor can still change the scores")
    void UTC050_saveDraft_scoreBelowPass_topicNotDisqualified() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.DRAFT, null);
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));
        stubNoDeadline();
        stubCriteria();
        given(evaluationDetailRepository.findBySheetId(eq(SHEET_DB_ID))).willReturn(List.of());

        supervisorGradeService.saveDraft(SHEET_ID, request(COMMENT, score(C1_ID, "4.0"), score(C2_ID, "5.0")));

        assertThat(capturedSaveAll()).hasSize(2);
        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(t.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicService, never()).save(any());
        verifyNoInteractions(thesisScoreService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC051", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) is the only advisor of eligible topic \"Hệ thống quản lý đồ án tốt nghiệp\" " +
                    "of student Nguyễn Văn An and owns a draft sheet without scores. No council deadline",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 5.0}, {criteriaId: \"Chất lượng báo cáo\", score: 5.5}]",
            returns = "The sheet is submitted with total score 5.2 (below 5.5). The topic is disqualified with reason " +
                    "\"Điểm hướng dẫn dưới 5.5, không đủ điều kiện tham gia phản biện\" and saved. The student is notified that " +
                    "the project cannot go to the review stage")
    void UTC051_submit_scoreBelowPass_disqualifyTopic() {
        loginAs(teacher);
        ThesisTopic t = eligibleTopic();
        EvaluationSheet s = stubSubmittableSheet(t, EvaluationSheetStatus.DRAFT, null, List.of());
        stubNoDeadline();
        stubSaveAllReturnsInput();
        given(evaluationSheetRepository.findByThesisTopicIdInAndType(eq(List.of(TOPIC_DB_ID)), eq(EvaluationType.ADVISOR)))
                .willReturn(List.of(s));

        supervisorGradeService.submit(SHEET_ID, request(COMMENT, score(C1_ID, "5.0"), score(C2_ID, "5.5")));

        assertThat(s.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(s.getTotalScore()).isEqualByComparingTo("5.2");
        assertThat(t.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(t.getDisqualificationReason())
                .isEqualTo("Điểm hướng dẫn dưới 5.5, không đủ điều kiện tham gia phản biện");
        verify(thesisTopicService).save(eq(t));
        verify(evaluationSheetCommandService).sendNotification(
                eq("Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn. " +
                        "Điểm hướng dẫn chưa đạt 5.5 nên đồ án không đủ điều kiện tham gia phản biện."),
                eq(t.getStudent().getAccount()));
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC052", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Trung Đức (GV001) submitted a score below 5.5 for topic \"Hệ thống quản lý đồ án tốt nghiệp\", " +
                    "so the topic was disqualified. He tries to submit the sheet again with higher scores",
            input = "sheetPublicId = 01900000-0000-7000-8000-000000000501\n" +
                    "request.generalComment = \"Sinh viên hoàn thành tốt đề tài\"\n" +
                    "request.details = [{criteriaId: \"Thái độ làm việc\", score: 8.5}, {criteriaId: \"Chất lượng báo cáo\", score: 7.0}]",
            exception = "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm")
    void UTC052_submit_topicDisqualifiedByLowScore_throwGradingTopicNotEligible() {
        loginAs(teacher);
        ThesisTopic t = topic(TOPIC_DB_ID, TOPIC_ID, student("2251061001", account(200L, "Nguyễn Văn", "An")),
                teacher, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.DISQUALIFIED, semester);
        EvaluationSheet s = sheet(SHEET_DB_ID, t, teacher, EvaluationSheetStatus.SUBMITTED, "5.2");
        given(evaluationSheetRepository.findByPublicIdForUpdate(eq(SHEET_ID))).willReturn(Optional.of(s));
        given(thesisTopicService.getTopicByPublicId(eq(TOPIC_ID))).willReturn(Optional.of(t));

        assertAppException(() -> supervisorGradeService.submit(SHEET_ID,
                        request(COMMENT, score(C1_ID, "8.5"), score(C2_ID, "7.0"))),
                ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        assertThat(s.getTotalScore()).isEqualByComparingTo("5.2");
        verifyNoInteractions(thesisScoreService, eventPublisher);
    }
}
