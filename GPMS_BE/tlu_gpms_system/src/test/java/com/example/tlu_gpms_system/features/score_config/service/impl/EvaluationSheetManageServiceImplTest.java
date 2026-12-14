package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.event.EvaluationSheetChangedEvent;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class EvaluationSheetManageServiceImplTest {

    private static final Long TOPIC_ID = 100L;
    private static final Long EVALUATOR_ID = 20L;
    private static final Long SHEET_ID = 500L;
    private static final String TEMPLATE_NOT_CONFIGURED_MESSAGE = "Học kỳ chưa được cấu hình Rubric phiếu phản biện";
    private static final String CRITERIA_INVALID_MESSAGE = "Tiêu chí chấm không thuộc Rubric của phiếu hoặc bị trùng";
    private static final String SCORE_INVALID_MESSAGE = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân";

    @Mock
    EvaluationSheetRepository sheetRepository;
    @Mock
    EvaluationDetailRepository detailRepository;
    @Mock
    EvaluationCriteriaRepository criteriaRepository;
    @Mock
    ThesisScoreRepository thesisScoreRepository;
    @Mock
    ApplicationEventPublisher eventPublisher;

    @Mock
    ThesisScoreService thesisScoreService;
    @InjectMocks
    EvaluationSheetManageServiceImpl service;

    @Captor
    ArgumentCaptor<List<EvaluationDetail>> detailsCaptor;
    @Captor
    ArgumentCaptor<List<EvaluationSheet>> sheetsCaptor;

    // ===== Helper dựng dữ liệu =====

    private ThesisTopic topic() {
        return ThesisTopic.builder().id(TOPIC_ID).name("Hệ thống quản lý đồ án tốt nghiệp").build();
    }

    private Teacher evaluator() {
        return Teacher.builder().id(EVALUATOR_ID).build();
    }

    private EvaluationTemplate template(Long id, String name, EvaluationType type) {
        return EvaluationTemplate.builder().id(id).name(name).type(type).build();
    }

    private EvaluationCriteriaGroup group(Long id, String name, int order) {
        return EvaluationCriteriaGroup.builder().id(id).name(name).displayOrder(order).build();
    }

    private EvaluationCriteria criteria(Long id, EvaluationCriteriaGroup group, int order, String name, String weight) {
        return EvaluationCriteria.builder().id(id).criteriaGroup(group).displayOrder(order).name(name)
                .weight(new BigDecimal(weight)).build();
    }

    private EvaluationSheet sheet(EvaluationTemplate template, EvaluationSheetStatus status) {
        return EvaluationSheet.builder().id(SHEET_ID).template(template).type(template.getType()).status(status).build();
    }

    private EvaluationDetail detail(EvaluationCriteria criteria, String score) {
        return EvaluationDetail.builder().criteria(criteria).score(new BigDecimal(score)).build();
    }

    private CriteriaScoreRequest score(EvaluationCriteria criteria, String score) {
        return CriteriaScoreRequest.builder().criteriaPublicId(criteria.getPublicId())
                .score(score == null ? null : new BigDecimal(score)).build();
    }

    // Rubric phản biện mặc định: 2 tiêu chí 40% và 60%
    private final EvaluationTemplate examinerTemplate = template(1L, "Rubric phản biện 2026", EvaluationType.EXAMINER);
    private final EvaluationCriteriaGroup contentGroup = group(10L, "Nội dung đồ án", 1);
    private final EvaluationCriteria contentCriteria = criteria(11L, contentGroup, 1, "Thực hiện đúng đề cương", "40.00");
    private final EvaluationCriteria resultCriteria = criteria(12L, contentGroup, 2, "Kết quả đạt được", "60.00");

    private void noSheetYet(EvaluationType type) {
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, type))
                .willReturn(Optional.empty());
    }

    private void rubricHas(Long templateId, EvaluationCriteria... list) {
        given(criteriaRepository.findByTemplateId(templateId)).willReturn(Arrays.asList(list));
    }

    // Lưu phiếu thì giả lập DB cấp id cho phiếu mới
    private void saveSheetAssignsId() {
        given(sheetRepository.save(any(EvaluationSheet.class))).willAnswer(inv -> {
            EvaluationSheet s = inv.getArgument(0);
            s.setId(SHEET_ID);
            return s;
        });
    }

    private EvaluationSheet capturedSheet() {
        ArgumentCaptor<EvaluationSheet> captor = ArgumentCaptor.forClass(EvaluationSheet.class);
        verify(sheetRepository).save(captor.capture());
        return captor.getValue();
    }

    private List<EvaluationDetail> capturedSavedDetails() {
        verify(detailRepository).saveAll(detailsCaptor.capture());
        return detailsCaptor.getValue();
    }

    private ThesisScore capturedThesisScore() {
        ArgumentCaptor<ThesisScore> captor = ArgumentCaptor.forClass(ThesisScore.class);
        verify(thesisScoreRepository).save(captor.capture());
        return captor.getValue();
    }

    private void assertAppException(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }

    // ===== findSheet =====

    // findSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC001", method = "findSheet", type = Type.NORMAL,
            precondition = "The examiner has a review sheet for topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "The examiner's review sheet of that topic")
    void UTC001_findSheet_exists_returnSheet() {
        EvaluationSheet sheet = sheet(examinerTemplate, EvaluationSheetStatus.DRAFT);
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(sheet));

        Optional<EvaluationSheet> result = service.findSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER);

        assertThat(result).containsSame(sheet);
    }

    // findSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC002", method = "findSheet", type = Type.ABNORMAL,
            precondition = "The supervisor has not created a guidance sheet for the topic yet",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the supervisor\n" +
                    "type = ADVISOR",
            returns = "No sheet is found (empty result)")
    void UTC002_findSheet_notExists_returnEmpty() {
        noSheetYet(EvaluationType.ADVISOR);

        assertThat(service.findSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.ADVISOR)).isEmpty();
    }

    // ===== findSheetsByTopicIds =====

    // findSheetsByTopicIds(Collection<Long> topicIds, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC003", method = "findSheetsByTopicIds", type = Type.NORMAL,
            precondition = "Topics 100 and 101 each have 1 review sheet",
            input = "topicIds = [100, 101]\n" +
                    "type = EXAMINER",
            returns = "The 2 review sheets of the 2 topics")
    void UTC003_findSheetsByTopicIds_topics_returnSheets() {
        List<Long> topicIds = List.of(100L, 101L);
        List<EvaluationSheet> sheets = List.of(sheet(examinerTemplate, EvaluationSheetStatus.DRAFT),
                sheet(examinerTemplate, EvaluationSheetStatus.SUBMITTED));
        given(sheetRepository.findByThesisTopicIdInAndType(topicIds, EvaluationType.EXAMINER)).willReturn(sheets);

        List<EvaluationSheet> result = service.findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER);

        verify(sheetRepository).findByThesisTopicIdInAndType(eq(topicIds), eq(EvaluationType.EXAMINER));
        assertThat(result).hasSize(2).isEqualTo(sheets);
    }

    // findSheetsByTopicIds(Collection<Long> topicIds, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC004", method = "findSheetsByTopicIds", type = Type.BOUNDARY,
            input = "topicIds = [] (empty list)\n" +
                    "type = EXAMINER",
            returns = "An empty list; the database is not queried")
    void UTC004_findSheetsByTopicIds_emptyList_returnEmptyWithoutQuery() {
        assertThat(service.findSheetsByTopicIds(List.of(), EvaluationType.EXAMINER)).isEmpty();
        verifyNoInteractions(sheetRepository);
    }

    // findSheetsByTopicIds(Collection<Long> topicIds, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC005", method = "findSheetsByTopicIds", type = Type.BOUNDARY,
            input = "topicIds = null\n" +
                    "type = COUNCIL",
            returns = "An empty list; the database is not queried")
    void UTC005_findSheetsByTopicIds_null_returnEmptyWithoutQuery() {
        assertThat(service.findSheetsByTopicIds(null, EvaluationType.COUNCIL)).isEmpty();
        verifyNoInteractions(sheetRepository);
    }

    // ===== findSubmittedSheets =====

    // findSubmittedSheets(Long topicId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC006", method = "findSubmittedSheets", type = Type.NORMAL,
            precondition = "The topic has 2 council sheets already submitted",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "type = COUNCIL",
            returns = "Only council sheets with status Đã nộp are searched; the 2 submitted sheets are returned")
    void UTC006_findSubmittedSheets_returnOnlySubmitted() {
        EvaluationTemplate councilTemplate = template(3L, "Rubric hội đồng 2026", EvaluationType.COUNCIL);
        List<EvaluationSheet> sheets = List.of(sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED),
                sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED));
        given(sheetRepository.findAllByThesisTopicIdAndTypeAndStatus(TOPIC_ID, EvaluationType.COUNCIL,
                EvaluationSheetStatus.SUBMITTED)).willReturn(sheets);

        List<EvaluationSheet> result = service.findSubmittedSheets(TOPIC_ID, EvaluationType.COUNCIL);

        verify(sheetRepository).findAllByThesisTopicIdAndTypeAndStatus(eq(TOPIC_ID), eq(EvaluationType.COUNCIL),
                eq(EvaluationSheetStatus.SUBMITTED));
        assertThat(result).hasSize(2);
    }

    // ===== hasSubmittedSheet =====

    // hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC007", method = "hasSubmittedSheet", type = Type.NORMAL,
            precondition = "The examiner's review sheet of the topic has status Đã nộp",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "true")
    void UTC007_hasSubmittedSheet_submitted_returnTrue() {
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(sheet(examinerTemplate, EvaluationSheetStatus.SUBMITTED)));

        assertThat(service.hasSubmittedSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER)).isTrue();
    }

    // hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC008", method = "hasSubmittedSheet", type = Type.ABNORMAL,
            precondition = "The examiner's review sheet of the topic has status Lưu tạm",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "false")
    void UTC008_hasSubmittedSheet_draft_returnFalse() {
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(sheet(examinerTemplate, EvaluationSheetStatus.DRAFT)));

        assertThat(service.hasSubmittedSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER)).isFalse();
    }

    // hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC009", method = "hasSubmittedSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "false")
    void UTC009_hasSubmittedSheet_noSheet_returnFalse() {
        noSheetYet(EvaluationType.EXAMINER);

        assertThat(service.hasSubmittedSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER)).isFalse();
    }

    // ===== getSheetDetail =====

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC010", method = "getSheetDetail", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phản biện 2026\" has group \"Nội dung đồ án\" (2 criteria) and group \"Trình bày\" (1 criterion); the lecturer has not saved a sheet yet",
            input = "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "sheet = null (no sheet yet)",
            returns = "An empty sheet built from Rubric \"Rubric phản biện 2026\": 2 groups in order \"Nội dung đồ án\" (2 criteria), \"Trình bày\" (1 criterion), every criterion has no score; sheet identifier, status, general comment, total score and submit time are empty")
    void UTC010_getSheetDetail_noSheet_returnEmptyRubric() {
        EvaluationCriteriaGroup presentGroup = group(20L, "Trình bày", 2);
        EvaluationCriteria presentCriteria = criteria(21L, presentGroup, 1, "Trình bày báo cáo", "20.00");
        rubricHas(1L, contentCriteria, resultCriteria, presentCriteria);

        EvaluationSheetDetailResponse result = service.getSheetDetail(examinerTemplate, null);

        assertThat(result.getTemplateName()).isEqualTo("Rubric phản biện 2026");
        assertThat(result.getType()).isEqualTo(EvaluationType.EXAMINER);
        assertThat(result.getSheetPublicId()).isNull();
        assertThat(result.getStatus()).isNull();
        assertThat(result.getGeneralComment()).isNull();
        assertThat(result.getTotalScore()).isNull();
        assertThat(result.getRoundedTotalScore()).isNull();
        assertThat(result.getSubmittedAt()).isNull();
        assertThat(result.getGroups()).extracting(EvaluationSheetDetailResponse.CriteriaGroupDto::getName)
                .containsExactly("Nội dung đồ án", "Trình bày");
        assertThat(result.getGroups().get(0).getCriteria()).hasSize(2);
        assertThat(result.getGroups().get(1).getCriteria()).hasSize(1);
        assertThat(result.getGroups()).flatExtracting(EvaluationSheetDetailResponse.CriteriaGroupDto::getCriteria)
                .extracting(EvaluationSheetDetailResponse.CriteriaDto::getScore)
                .containsOnlyNulls();
        verifyNoInteractions(detailRepository);
    }

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC011", method = "getSheetDetail", type = Type.NORMAL,
            precondition = "The sheet was created with Rubric \"Rubric phản biện 2025\" and has been submitted: criterion \"Thực hiện đúng đề cương\" 7.0, \"Kết quả đạt được\" 7.5, total 7.25, comment \"Đạt yêu cầu\"; the semester now uses Rubric \"Rubric phản biện 2026\"",
            input = "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "sheet = submitted sheet created with Rubric \"Rubric phản biện 2025\"",
            returns = "The sheet is shown with the Rubric it was created with (\"Rubric phản biện 2025\"), status Đã nộp, comment \"Đạt yêu cầu\", total 7.25, rounded total 7.3, criterion scores 7.0 and 7.5")
    void UTC011_getSheetDetail_submittedSheet_useSheetRubricAndRound() {
        EvaluationTemplate oldTemplate = template(5L, "Rubric phản biện 2025", EvaluationType.EXAMINER);
        EvaluationTemplate newTemplate = template(6L, "Rubric phản biện 2026", EvaluationType.EXAMINER);
        EvaluationSheet sheet = sheet(oldTemplate, EvaluationSheetStatus.SUBMITTED);
        sheet.setGeneralComment("Đạt yêu cầu");
        sheet.setTotalScore(new BigDecimal("7.25000"));
        sheet.setSubmittedAt(LocalDateTime.of(2026, 11, 20, 9, 0));
        rubricHas(5L, contentCriteria, resultCriteria);
        given(detailRepository.findBySheetId(SHEET_ID))
                .willReturn(List.of(detail(contentCriteria, "7.0"), detail(resultCriteria, "7.5")));

        EvaluationSheetDetailResponse result = service.getSheetDetail(newTemplate, sheet);

        verify(criteriaRepository).findByTemplateId(eq(5L));
        verify(criteriaRepository, never()).findByTemplateId(eq(6L));
        assertThat(result.getTemplateName()).isEqualTo("Rubric phản biện 2025");
        assertThat(result.getSheetPublicId()).isEqualTo(sheet.getPublicId());
        assertThat(result.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(result.getGeneralComment()).isEqualTo("Đạt yêu cầu");
        assertThat(result.getTotalScore()).isEqualByComparingTo("7.25");
        assertThat(result.getRoundedTotalScore()).isEqualTo(new BigDecimal("7.3"));
        assertThat(result.getSubmittedAt()).isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 0));
        assertThat(result.getGroups().get(0).getCriteria())
                .extracting(EvaluationSheetDetailResponse.CriteriaDto::getScore)
                .containsExactly(new BigDecimal("7.0"), new BigDecimal("7.5"));
    }

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC012", method = "getSheetDetail", type = Type.BOUNDARY,
            precondition = "The draft sheet has only criterion \"Thực hiện đúng đề cương\" scored 8.0; criterion \"Kết quả đạt được\" is not scored yet",
            input = "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "sheet = draft sheet scored partly",
            returns = "Status Lưu tạm; criterion \"Thực hiện đúng đề cương\" shows 8.0, criterion \"Kết quả đạt được\" shows no score; total and rounded total are empty")
    void UTC012_getSheetDetail_draftPartial_missingScoreNull() {
        EvaluationSheet sheet = sheet(examinerTemplate, EvaluationSheetStatus.DRAFT);
        rubricHas(1L, contentCriteria, resultCriteria);
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of(detail(contentCriteria, "8.0")));

        EvaluationSheetDetailResponse result = service.getSheetDetail(examinerTemplate, sheet);

        assertThat(result.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(result.getGroups().get(0).getCriteria())
                .extracting(EvaluationSheetDetailResponse.CriteriaDto::getScore)
                .containsExactly(new BigDecimal("8.0"), null);
        assertThat(result.getTotalScore()).isNull();
        assertThat(result.getRoundedTotalScore()).isNull();
    }

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC013", method = "getSheetDetail", type = Type.BOUNDARY,
            precondition = "The submitted sheet has total score 7.24999",
            input = "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "sheet = submitted sheet with total 7.24999",
            returns = "Total 7.24999, rounded total 7.2 (rounded to 1 decimal, half up)")
    void UTC013_getSheetDetail_total724999_roundTo72() {
        EvaluationSheet sheet = sheet(examinerTemplate, EvaluationSheetStatus.SUBMITTED);
        sheet.setTotalScore(new BigDecimal("7.24999"));
        rubricHas(1L, contentCriteria);
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of(detail(contentCriteria, "7.2")));

        EvaluationSheetDetailResponse result = service.getSheetDetail(examinerTemplate, sheet);

        assertThat(result.getTotalScore()).isEqualTo(new BigDecimal("7.24999"));
        assertThat(result.getRoundedTotalScore()).isEqualTo(new BigDecimal("7.2"));
    }

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC014", method = "getSheetDetail", type = Type.BOUNDARY,
            precondition = "Rubric \"Rubric phản biện 2026\" has no criteria",
            input = "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "sheet = null (no sheet yet)",
            returns = "Sheet of Rubric \"Rubric phản biện 2026\" with an empty group list")
    void UTC014_getSheetDetail_rubricNoCriteria_emptyGroups() {
        rubricHas(1L);

        EvaluationSheetDetailResponse result = service.getSheetDetail(examinerTemplate, null);

        assertThat(result.getTemplateName()).isEqualTo("Rubric phản biện 2026");
        assertThat(result.getGroups()).isEmpty();
    }

    // getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet)
    @Test
    @UnitTestCase(id = "UTC015", method = "getSheetDetail", type = Type.ABNORMAL,
            precondition = "The semester has no Rubric configured and the lecturer has no sheet",
            input = "template = null\n" +
                    "sheet = null",
            exception = TEMPLATE_NOT_CONFIGURED_MESSAGE)
    void UTC015_getSheetDetail_noRubricNoSheet_throwAppException() {
        assertAppException(() -> service.getSheetDetail(null, null), ErrorCode.EXAMINER_TEMPLATE_NOT_CONFIGURED);
        verifyNoInteractions(criteriaRepository, detailRepository);
    }

    // ===== saveSheet =====

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC016", method = "saveSheet", type = Type.NORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria (40% and 60%)",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8, \"Kết quả đạt được\": no score]\n" +
                    "generalComment = \"  Tốt  \"\n" +
                    "submit = false (save draft)",
            returns = "A new review sheet is created with status Lưu tạm, comment \"Tốt\", no total score and no submit time; 1 score line 8.0 is saved for \"Thực hiện đúng đề cương\"; a sheet-changed notice is sent for the topic and type Phiếu phản biện")
    void UTC016_saveSheet_newDraftPartial_createDraft() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "8"), score(resultCriteria, null)), "  Tốt  ", false);

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(saved.getGeneralComment()).isEqualTo("Tốt");
        assertThat(saved.getTotalScore()).isNull();
        assertThat(saved.getSubmittedAt()).isNull();
        assertThat(saved.getTemplate()).isSameAs(examinerTemplate);
        assertThat(saved.getType()).isEqualTo(EvaluationType.EXAMINER);
        assertThat(saved.getThesisTopic().getId()).isEqualTo(TOPIC_ID);
        assertThat(saved.getEvaluator().getId()).isEqualTo(EVALUATOR_ID);
        List<EvaluationDetail> details = capturedSavedDetails();
        assertThat(details).hasSize(1);
        assertThat(details.get(0).getCriteria()).isSameAs(contentCriteria);
        assertThat(details.get(0).getScore()).isEqualTo(new BigDecimal("8.0"));
        verify(eventPublisher).publishEvent(eq(new EvaluationSheetChangedEvent(TOPIC_ID, EvaluationType.EXAMINER)));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC017", method = "saveSheet", type = Type.NORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria (40% and 60%)",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8, \"Kết quả đạt được\": 9]\n" +
                    "generalComment = \"Đạt yêu cầu\"\n" +
                    "submit = true (submit officially)",
            returns = "The sheet is submitted: status Đã nộp, total score 8.60000 (8 x 40% + 9 x 60%), submit time recorded; 2 score lines 8.0 and 9.0 are saved")
    void UTC017_saveSheet_newSubmitFull_calculateTotal() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "8"), score(resultCriteria, "9")), "Đạt yêu cầu", true);

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(saved.getTotalScore()).isEqualTo(new BigDecimal("8.60000"));
        assertThat(saved.getSubmittedAt()).isNotNull();
        assertThat(capturedSavedDetails()).extracting(EvaluationDetail::getScore)
                .containsExactly(new BigDecimal("8.0"), new BigDecimal("9.0"));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC018", method = "saveSheet", type = Type.NORMAL,
            precondition = "The examiner already has a draft sheet created with Rubric \"Rubric phản biện 2025\" (3 criteria): \"Thực hiện đúng đề cương\" 6.0, \"Kết quả đạt được\" 7.0, \"Trình bày báo cáo\" not scored; the semester now uses Rubric \"Rubric phản biện 2026\"",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 9, \"Kết quả đạt được\": no score, \"Trình bày báo cáo\": 8]\n" +
                    "generalComment = \"Cần bổ sung\"\n" +
                    "submit = false (save draft)",
            returns = "The existing sheet keeps Rubric \"Rubric phản biện 2025\"; \"Thực hiện đúng đề cương\" is updated to 9.0, a new score line 8.0 is added for \"Trình bày báo cáo\", and the score line of \"Kết quả đạt được\" (now left empty) is removed")
    void UTC018_saveSheet_existingDraft_syncDetails() {
        EvaluationTemplate oldTemplate = template(5L, "Rubric phản biện 2025", EvaluationType.EXAMINER);
        EvaluationTemplate newTemplate = template(6L, "Rubric phản biện 2026", EvaluationType.EXAMINER);
        EvaluationCriteria presentCriteria = criteria(13L, contentGroup, 3, "Trình bày báo cáo", "20.00");
        EvaluationSheet existing = sheet(oldTemplate, EvaluationSheetStatus.DRAFT);
        EvaluationDetail contentDetail = detail(contentCriteria, "6.0");
        EvaluationDetail resultDetail = detail(resultCriteria, "7.0");
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(existing));
        rubricHas(5L, contentCriteria, resultCriteria, presentCriteria);
        given(sheetRepository.save(existing)).willReturn(existing);
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of(contentDetail, resultDetail));

        service.saveSheet(topic(), evaluator(), newTemplate,
                List.of(score(contentCriteria, "9"), score(resultCriteria, null), score(presentCriteria, "8")),
                "Cần bổ sung", false);

        verify(criteriaRepository, never()).findByTemplateId(eq(6L));
        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getTemplate()).isSameAs(oldTemplate);
        assertThat(saved.getGeneralComment()).isEqualTo("Cần bổ sung");
        verify(detailRepository).deleteAll(detailsCaptor.capture());
        assertThat(detailsCaptor.getValue()).containsExactly(resultDetail);
        List<EvaluationDetail> savedDetails = capturedSavedDetails();
        assertThat(savedDetails).hasSize(2);
        assertThat(savedDetails.get(0)).isSameAs(contentDetail);
        assertThat(savedDetails.get(0).getScore()).isEqualTo(new BigDecimal("9.0"));
        assertThat(savedDetails.get(1).getCriteria()).isSameAs(presentCriteria);
        assertThat(savedDetails.get(1).getScore()).isEqualTo(new BigDecimal("8.0"));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC019", method = "saveSheet", type = Type.BOUNDARY,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria (40% and 60%)",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 0, \"Kết quả đạt được\": 10]\n" +
                    "generalComment = null\n" +
                    "submit = true (submit officially)",
            returns = "Scores 0 and 10 are accepted; the sheet is submitted with total score 6.00000; score lines 0.0 and 10.0 are saved")
    void UTC019_saveSheet_scoreZeroAndTen_accepted() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "0"), score(resultCriteria, "10")), null, true);

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(saved.getTotalScore()).isEqualTo(new BigDecimal("6.00000"));
        assertThat(capturedSavedDetails()).extracting(EvaluationDetail::getScore)
                .containsExactly(new BigDecimal("0.0"), new BigDecimal("10.0"));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC020", method = "saveSheet", type = Type.BOUNDARY,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8.50]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            returns = "Score 8.50 is accepted (trailing zero is not counted as a decimal digit) and saved as 8.5")
    void UTC020_saveSheet_trailingZeroScore_savedOneDecimal() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate, List.of(score(contentCriteria, "8.50")), null, false);

        List<EvaluationDetail> details = capturedSavedDetails();
        assertThat(details).hasSize(1);
        assertThat(details.get(0).getScore()).isEqualTo(new BigDecimal("8.5"));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC021", method = "saveSheet", type = Type.BOUNDARY,
            precondition = "The examiner has no review sheet for the topic yet; Rubric has 3 criteria with weights 33.33%, 33.33% and 33.34%",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [criterion 1: 7, criterion 2: 8, criterion 3: 9]\n" +
                    "generalComment = null\n" +
                    "submit = true (submit officially)",
            returns = "Total score is kept with 5 decimals: 8.00010 (7 x 33.33% + 8 x 33.33% + 9 x 33.34%)")
    void UTC021_saveSheet_oddWeights_totalFiveDecimals() {
        EvaluationCriteria c1 = criteria(31L, contentGroup, 1, "Tiêu chí 1", "33.33");
        EvaluationCriteria c2 = criteria(32L, contentGroup, 2, "Tiêu chí 2", "33.33");
        EvaluationCriteria c3 = criteria(33L, contentGroup, 3, "Tiêu chí 3", "33.34");
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, c1, c2, c3);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(c1, "7"), score(c2, "8"), score(c3, "9")), null, true);

        assertThat(capturedSheet().getTotalScore()).isEqualTo(new BigDecimal("8.00010"));
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC022", method = "saveSheet", type = Type.BOUNDARY,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = null (no scores sent)\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            returns = "An empty draft sheet is created: status Lưu tạm, no comment, no total score; no score line is saved and none is removed")
    void UTC022_saveSheet_nullScoresDraft_createEmptyDraft() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        saveSheetAssignsId();
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(List.of());

        service.saveSheet(topic(), evaluator(), examinerTemplate, null, null, false);

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(saved.getGeneralComment()).isNull();
        assertThat(saved.getTotalScore()).isNull();
        assertThat(capturedSavedDetails()).isEmpty();
        verify(detailRepository, never()).deleteAll(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC023", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The semester has no Rubric configured",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = null\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = TEMPLATE_NOT_CONFIGURED_MESSAGE)
    void UTC023_saveSheet_noRubric_throwAppException() {
        assertAppException(() -> service.saveSheet(topic(), evaluator(), null,
                List.of(score(contentCriteria, "8")), null, false), ErrorCode.EXAMINER_TEMPLATE_NOT_CONFIGURED);
        verifyNoInteractions(sheetRepository, criteriaRepository, detailRepository, eventPublisher);
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC024", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [criterion not belonging to this Rubric: 8]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = CRITERIA_INVALID_MESSAGE)
    void UTC024_saveSheet_criteriaNotInRubric_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);
        EvaluationCriteria outside = criteria(99L, contentGroup, 9, "Tiêu chí của Rubric khác", "10.00");

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(outside, "8")), null, false), ErrorCode.EVALUATION_CRITERIA_INVALID);
        verify(sheetRepository, never()).save(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC025", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8, \"Thực hiện đúng đề cương\": 9] (same criterion sent twice)\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = CRITERIA_INVALID_MESSAGE)
    void UTC025_saveSheet_duplicateCriteria_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "8"), score(contentCriteria, "9")), null, false),
                ErrorCode.EVALUATION_CRITERIA_INVALID);
        verify(sheetRepository, never()).save(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC026", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": -0.1]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = SCORE_INVALID_MESSAGE)
    void UTC026_saveSheet_negativeScore_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "-0.1")), null, false), ErrorCode.EVALUATION_SCORE_INVALID);
        verify(sheetRepository, never()).save(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC027", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 10.1]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = SCORE_INVALID_MESSAGE)
    void UTC027_saveSheet_scoreAboveTen_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "10.1")), null, false), ErrorCode.EVALUATION_SCORE_INVALID);
        verify(sheetRepository, never()).save(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC028", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8.55]\n" +
                    "generalComment = null\n" +
                    "submit = false (save draft)",
            exception = SCORE_INVALID_MESSAGE)
    void UTC028_saveSheet_twoDecimals_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "8.55")), null, false), ErrorCode.EVALUATION_SCORE_INVALID);
        verify(sheetRepository, never()).save(any());
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC029", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic yet; Rubric \"Rubric phản biện 2026\" has 2 criteria",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 8, \"Kết quả đạt được\": no score]\n" +
                    "generalComment = null\n" +
                    "submit = true (submit officially)",
            exception = "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu")
    void UTC029_saveSheet_submitIncomplete_throwAppException() {
        noSheetYet(EvaluationType.EXAMINER);
        rubricHas(1L, contentCriteria, resultCriteria);

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "8"), score(resultCriteria, null)), null, true),
                ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        verify(sheetRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    // saveSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, List<CriteriaScoreRequest> scores, String generalComment, boolean submit)
    @Test
    @UnitTestCase(id = "UTC030", method = "saveSheet", type = Type.ABNORMAL,
            precondition = "The examiner's review sheet of the topic has already been submitted (status Đã nộp, total 8.6); a submitted sheet is locked permanently",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluator = the examiner\n" +
                    "template = Rubric \"Rubric phản biện 2026\"\n" +
                    "scores = [\"Thực hiện đúng đề cương\": 5, \"Kết quả đạt được\": 6]\n" +
                    "generalComment = \"Sửa lại\"\n" +
                    "submit = false (save draft)",
            exception = "Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu")
    void UTC030_saveSheet_submittedSheetSaveDraft_throwAppException() {
        EvaluationSheet submitted = sheet(examinerTemplate, EvaluationSheetStatus.SUBMITTED);
        submitted.setTotalScore(new BigDecimal("8.60000"));
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(submitted));
        lenient().when(criteriaRepository.findByTemplateId(anyLong())).thenReturn(List.of(contentCriteria, resultCriteria));
        lenient().when(sheetRepository.save(any(EvaluationSheet.class))).thenAnswer(inv -> inv.getArgument(0));

        assertAppException(() -> service.saveSheet(topic(), evaluator(), examinerTemplate,
                List.of(score(contentCriteria, "5"), score(resultCriteria, "6")), "Sửa lại", false),
                ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED);
        verify(sheetRepository, never()).save(any());
    }

    // ===== deleteDraftSheet =====

    // deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC031", method = "deleteDraftSheet", type = Type.NORMAL,
            precondition = "The examiner has a draft review sheet with 2 score lines",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "The 2 score lines and the draft sheet are deleted")
    void UTC031_deleteDraftSheet_draft_deleteDetailsAndSheet() {
        EvaluationSheet draft = sheet(examinerTemplate, EvaluationSheetStatus.DRAFT);
        List<EvaluationDetail> details = List.of(detail(contentCriteria, "8.0"), detail(resultCriteria, "7.0"));
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(draft));
        given(detailRepository.findBySheetId(SHEET_ID)).willReturn(details);

        service.deleteDraftSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER);

        verify(detailRepository).deleteAll(eq(details));
        verify(sheetRepository).delete(draft);
    }

    // deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC032", method = "deleteDraftSheet", type = Type.ABNORMAL,
            precondition = "The examiner's review sheet has already been submitted",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "Nothing is deleted; the submitted sheet and its score lines are kept")
    void UTC032_deleteDraftSheet_submitted_keepSheet() {
        given(sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER))
                .willReturn(Optional.of(sheet(examinerTemplate, EvaluationSheetStatus.SUBMITTED)));

        service.deleteDraftSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER);

        verify(sheetRepository, never()).delete(any());
        verifyNoInteractions(detailRepository);
    }

    // deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC033", method = "deleteDraftSheet", type = Type.ABNORMAL,
            precondition = "The examiner has no review sheet for the topic",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "evaluatorId = the examiner\n" +
                    "type = EXAMINER",
            returns = "Nothing is deleted")
    void UTC033_deleteDraftSheet_noSheet_doNothing() {
        noSheetYet(EvaluationType.EXAMINER);

        service.deleteDraftSheet(TOPIC_ID, EVALUATOR_ID, EvaluationType.EXAMINER);

        verify(sheetRepository, never()).delete(any());
        verifyNoInteractions(detailRepository);
    }

    // ===== findThesisScore / findThesisScores =====

    // findThesisScore(Long topicId)
    @Test
    @UnitTestCase(id = "UTC034", method = "findThesisScore", type = Type.NORMAL,
            precondition = "The topic has a summary score record with advisor score 8.0",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "The summary score record of the topic (advisor score 8.0)")
    void UTC034_findThesisScore_exists_returnScore() {
        ThesisScore score = ThesisScore.builder().id(1L).advisorScore(new BigDecimal("8.0")).build();
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.of(score));

        assertThat(service.findThesisScore(TOPIC_ID)).containsSame(score);
    }

    // findThesisScores(Collection<Long> topicIds)
    @Test
    @UnitTestCase(id = "UTC035", method = "findThesisScores", type = Type.NORMAL,
            precondition = "Topics 100 and 101 each have a summary score record",
            input = "topicIds = [100, 101]",
            returns = "The 2 summary score records")
    void UTC035_findThesisScores_topics_returnScores() {
        List<Long> topicIds = List.of(100L, 101L);
        List<ThesisScore> scores = List.of(ThesisScore.builder().id(1L).build(), ThesisScore.builder().id(2L).build());
        given(thesisScoreRepository.findAllByThesisTopicIdIn(topicIds)).willReturn(scores);

        assertThat(service.findThesisScores(topicIds)).hasSize(2).isEqualTo(scores);
        verify(thesisScoreRepository).findAllByThesisTopicIdIn(eq(topicIds));
    }

    // findThesisScores(Collection<Long> topicIds)
    @Test
    @UnitTestCase(id = "UTC036", method = "findThesisScores", type = Type.BOUNDARY,
            input = "topicIds = [] (empty list)",
            returns = "An empty list; the database is not queried")
    void UTC036_findThesisScores_emptyList_returnEmptyWithoutQuery() {
        assertThat(service.findThesisScores(List.of())).isEmpty();
        verifyNoInteractions(thesisScoreRepository);
    }

    // ===== updateExaminerResult =====

    // updateExaminerResult(ThesisTopic topic, BigDecimal examinerScore, Boolean examinerPassed)
    @Test
    @UnitTestCase(id = "UTC037", method = "updateExaminerResult", type = Type.NORMAL,
            precondition = "The topic already has a summary score record with advisor score 8.0",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "examinerScore = 7.5\n" +
                    "examinerPassed = true",
            returns = "The existing record is updated: review score 7.5, review passed = yes; advisor score 8.0 is kept")
    void UTC037_updateExaminerResult_existing_updateScore() {
        ThesisScore existing = ThesisScore.builder().id(1L).advisorScore(new BigDecimal("8.0")).build();
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.of(existing));
        given(thesisScoreRepository.save(existing)).willReturn(existing);

        ThesisScore result = service.updateExaminerResult(topic(), new BigDecimal("7.5"), true);

        ThesisScore saved = capturedThesisScore();
        assertThat(saved).isSameAs(existing);
        assertThat(saved.getExaminerScore()).isEqualTo(new BigDecimal("7.5"));
        assertThat(saved.getExaminerPassed()).isTrue();
        assertThat(saved.getAdvisorScore()).isEqualTo(new BigDecimal("8.0"));
        assertThat(result).isSameAs(existing);
    }

    // updateExaminerResult(ThesisTopic topic, BigDecimal examinerScore, Boolean examinerPassed)
    @Test
    @UnitTestCase(id = "UTC038", method = "updateExaminerResult", type = Type.NORMAL,
            precondition = "The topic has no summary score record yet",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "examinerScore = 4.5\n" +
                    "examinerPassed = false",
            returns = "A new summary score record is created for the topic with review score 4.5, review passed = no")
    void UTC038_updateExaminerResult_noRecord_createNew() {
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.empty());
        given(thesisScoreRepository.save(any(ThesisScore.class))).willAnswer(inv -> inv.getArgument(0));

        service.updateExaminerResult(topic(), new BigDecimal("4.5"), false);

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getId()).isNull();
        assertThat(saved.getPublicId()).isNotNull();
        assertThat(saved.getThesisTopic().getId()).isEqualTo(TOPIC_ID);
        assertThat(saved.getExaminerScore()).isEqualTo(new BigDecimal("4.5"));
        assertThat(saved.getExaminerPassed()).isFalse();
    }

    // updateExaminerResult(ThesisTopic topic, BigDecimal examinerScore, Boolean examinerPassed)
    @Test
    @UnitTestCase(id = "UTC039", method = "updateExaminerResult", type = Type.BOUNDARY,
            precondition = "The topic's summary score record has review score 7.5, review passed = yes",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "examinerScore = null\n" +
                    "examinerPassed = null",
            returns = "The review result is cleared: review score and review passed become empty")
    void UTC039_updateExaminerResult_nullValues_clearResult() {
        ThesisScore existing = ThesisScore.builder().id(1L).examinerScore(new BigDecimal("7.5")).examinerPassed(true).build();
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.of(existing));
        given(thesisScoreRepository.save(existing)).willReturn(existing);

        service.updateExaminerResult(topic(), null, null);

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getExaminerScore()).isNull();
        assertThat(saved.getExaminerPassed()).isNull();
    }

    // ===== updateAdvisorScore =====

    // updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore)
    @Test
    @UnitTestCase(id = "UTC040", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "The topic's summary score record has review score 7.5",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "advisorScore = 8.5",
            returns = "Advisor score is updated to 8.5; review score 7.5 is kept")
    void UTC040_updateAdvisorScore_existing_updateScore() {
        ThesisScore existing = ThesisScore.builder().id(1L).examinerScore(new BigDecimal("7.5")).build();
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.of(existing));
        given(thesisScoreRepository.save(existing)).willReturn(existing);

        service.updateAdvisorScore(topic(), new BigDecimal("8.5"));

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getAdvisorScore()).isEqualTo(new BigDecimal("8.5"));
        assertThat(saved.getExaminerScore()).isEqualTo(new BigDecimal("7.5"));
    }

    // updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore)
    @Test
    @UnitTestCase(id = "UTC041", method = "updateAdvisorScore", type = Type.NORMAL,
            precondition = "The topic has no summary score record yet",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "advisorScore = 9.0",
            returns = "A new summary score record is created for the topic with advisor score 9.0")
    void UTC041_updateAdvisorScore_noRecord_createNew() {
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.empty());
        given(thesisScoreRepository.save(any(ThesisScore.class))).willAnswer(inv -> inv.getArgument(0));

        service.updateAdvisorScore(topic(), new BigDecimal("9.0"));

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getId()).isNull();
        assertThat(saved.getThesisTopic().getId()).isEqualTo(TOPIC_ID);
        assertThat(saved.getAdvisorScore()).isEqualTo(new BigDecimal("9.0"));
    }

    // ===== updateDefenseResult =====

    // updateDefenseResult(ThesisTopic topic, BigDecimal councilScore, BigDecimal finalScore)
    @Test
    @UnitTestCase(id = "UTC042", method = "updateDefenseResult", type = Type.NORMAL,
            precondition = "The topic's summary score record has advisor score 8.0 and review score 7.5",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "councilScore = 8.2\n" +
                    "finalScore = 7.9",
            returns = "Council score 8.2 and final score 7.9 are saved; advisor score 8.0 and review score 7.5 are kept")
    void UTC042_updateDefenseResult_existing_updateScores() {
        ThesisScore existing = ThesisScore.builder().id(1L).advisorScore(new BigDecimal("8.0"))
                .examinerScore(new BigDecimal("7.5")).build();
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.of(existing));
        given(thesisScoreRepository.save(existing)).willReturn(existing);

        service.updateDefenseResult(topic(), new BigDecimal("8.2"), new BigDecimal("7.9"));

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getCouncilScore()).isEqualTo(new BigDecimal("8.2"));
        assertThat(saved.getFinalScore()).isEqualTo(new BigDecimal("7.9"));
        assertThat(saved.getAdvisorScore()).isEqualTo(new BigDecimal("8.0"));
        assertThat(saved.getExaminerScore()).isEqualTo(new BigDecimal("7.5"));
    }

    // updateDefenseResult(ThesisTopic topic, BigDecimal councilScore, BigDecimal finalScore)
    @Test
    @UnitTestCase(id = "UTC043", method = "updateDefenseResult", type = Type.NORMAL,
            precondition = "The topic has no summary score record yet",
            input = "topic = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "councilScore = 8.2\n" +
                    "finalScore = null (no final score yet)",
            returns = "A new summary score record is created for the topic with council score 8.2 and no final score")
    void UTC043_updateDefenseResult_noRecord_createNew() {
        given(thesisScoreRepository.findByThesisTopicId(TOPIC_ID)).willReturn(Optional.empty());
        given(thesisScoreRepository.save(any(ThesisScore.class))).willAnswer(inv -> inv.getArgument(0));

        service.updateDefenseResult(topic(), new BigDecimal("8.2"), null);

        ThesisScore saved = capturedThesisScore();
        assertThat(saved.getId()).isNull();
        assertThat(saved.getThesisTopic().getId()).isEqualTo(TOPIC_ID);
        assertThat(saved.getCouncilScore()).isEqualTo(new BigDecimal("8.2"));
        assertThat(saved.getFinalScore()).isNull();
    }

    // ===== updateSheetValidity =====

    // updateSheetValidity(Long sheetId, Boolean validForFinal, BigDecimal deviation)
    @Test
    @UnitTestCase(id = "UTC044", method = "updateSheetValidity", type = Type.NORMAL,
            precondition = "Council sheet 700 exists",
            input = "sheetId = 700\n" +
                    "validForFinal = true\n" +
                    "deviation = 0.123456",
            returns = "The sheet is marked valid for the final score; deviation is saved rounded to 5 decimals: 0.12346")
    void UTC044_updateSheetValidity_valid_saveRoundedDeviation() {
        EvaluationSheet sheet = sheet(template(3L, "Rubric hội đồng 2026", EvaluationType.COUNCIL), EvaluationSheetStatus.SUBMITTED);
        given(sheetRepository.findById(700L)).willReturn(Optional.of(sheet));

        service.updateSheetValidity(700L, true, new BigDecimal("0.123456"));

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getValidForFinal()).isTrue();
        assertThat(saved.getDeviation()).isEqualTo(new BigDecimal("0.12346"));
    }

    // updateSheetValidity(Long sheetId, Boolean validForFinal, BigDecimal deviation)
    @Test
    @UnitTestCase(id = "UTC045", method = "updateSheetValidity", type = Type.BOUNDARY,
            precondition = "Council sheet 700 exists with deviation 0.5",
            input = "sheetId = 700\n" +
                    "validForFinal = false\n" +
                    "deviation = null",
            returns = "The sheet is marked not valid for the final score; deviation becomes empty")
    void UTC045_updateSheetValidity_nullDeviation_saveNull() {
        EvaluationSheet sheet = sheet(template(3L, "Rubric hội đồng 2026", EvaluationType.COUNCIL), EvaluationSheetStatus.SUBMITTED);
        sheet.setDeviation(new BigDecimal("0.50000"));
        given(sheetRepository.findById(700L)).willReturn(Optional.of(sheet));

        service.updateSheetValidity(700L, false, null);

        EvaluationSheet saved = capturedSheet();
        assertThat(saved.getValidForFinal()).isFalse();
        assertThat(saved.getDeviation()).isNull();
    }

    // updateSheetValidity(Long sheetId, Boolean validForFinal, BigDecimal deviation)
    @Test
    @UnitTestCase(id = "UTC046", method = "updateSheetValidity", type = Type.ABNORMAL,
            precondition = "Sheet 999 does not exist",
            input = "sheetId = 999\n" +
                    "validForFinal = true\n" +
                    "deviation = 0.1",
            exception = "Thông tin không có sẵn")
    void UTC046_updateSheetValidity_notFound_throwAppException() {
        given(sheetRepository.findById(999L)).willReturn(Optional.empty());

        assertAppException(() -> service.updateSheetValidity(999L, true, new BigDecimal("0.1")),
                ErrorCode.RESOURCE_NOT_FOUND);
        verify(sheetRepository, never()).save(any());
    }

    // ===== clearSheetValidity =====

    // clearSheetValidity(Long topicId)
    @Test
    @UnitTestCase(id = "UTC047", method = "clearSheetValidity", type = Type.NORMAL,
            precondition = "The topic has 3 council sheets: sheet A (valid, deviation 0.5), sheet B (no validity data), sheet C (deviation 0.2 only)",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "Only sheets A and C are saved, with validity and deviation cleared; sheet B is not saved")
    void UTC047_clearSheetValidity_mixed_saveOnlyChanged() {
        EvaluationTemplate councilTemplate = template(3L, "Rubric hội đồng 2026", EvaluationType.COUNCIL);
        EvaluationSheet a = sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED);
        a.setValidForFinal(true);
        a.setDeviation(new BigDecimal("0.50000"));
        EvaluationSheet b = sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED);
        EvaluationSheet c = sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED);
        c.setDeviation(new BigDecimal("0.20000"));
        given(sheetRepository.findAllByThesisTopicId(TOPIC_ID)).willReturn(new ArrayList<>(List.of(a, b, c)));

        service.clearSheetValidity(TOPIC_ID);

        verify(sheetRepository).saveAll(sheetsCaptor.capture());
        assertThat(sheetsCaptor.getValue()).containsExactly(a, c);
        assertThat(a.getValidForFinal()).isNull();
        assertThat(a.getDeviation()).isNull();
        assertThat(c.getDeviation()).isNull();
    }

    // clearSheetValidity(Long topicId)
    @Test
    @UnitTestCase(id = "UTC048", method = "clearSheetValidity", type = Type.BOUNDARY,
            precondition = "The topic has 2 council sheets, none has validity or deviation data",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "Nothing is saved")
    void UTC048_clearSheetValidity_nothingToClear_noSave() {
        EvaluationTemplate councilTemplate = template(3L, "Rubric hội đồng 2026", EvaluationType.COUNCIL);
        given(sheetRepository.findAllByThesisTopicId(TOPIC_ID)).willReturn(List.of(
                sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED), sheet(councilTemplate, EvaluationSheetStatus.SUBMITTED)));

        service.clearSheetValidity(TOPIC_ID);

        verify(sheetRepository, never()).saveAll(any());
    }

    // clearSheetValidity(Long topicId)
    @Test
    @UnitTestCase(id = "UTC049", method = "clearSheetValidity", type = Type.BOUNDARY,
            precondition = "The topic has no evaluation sheets",
            input = "topicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "Nothing is saved")
    void UTC049_clearSheetValidity_noSheets_noSave() {
        given(sheetRepository.findAllByThesisTopicId(TOPIC_ID)).willReturn(List.of());

        service.clearSheetValidity(TOPIC_ID);

        verify(sheetRepository, never()).saveAll(any());
    }
}
