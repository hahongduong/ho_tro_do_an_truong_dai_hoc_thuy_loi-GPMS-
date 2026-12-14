package com.example.tlu_gpms_system.features.grade_capstone.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationDetailRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.GradingEvaluatorInfoResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.GradingStudentInfoResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.GradingTemplateInfoResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.GradingTopicInfoResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.SheetStatusSummaryResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.SheetDisplayStatus;
import com.example.tlu_gpms_system.features.grade_capstone.service.SupervisorGradeService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SupervisorGradeControllerTest {

    private static final UUID SEMESTER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID TOPIC_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_TOPIC_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
    private static final UUID SHEET_PUBLIC_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID UNKNOWN_SHEET_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID TEMPLATE_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID CRITERIA_1_ID = UUID.fromString("55555555-5555-5555-5555-555555555551");
    private static final UUID CRITERIA_2_ID = UUID.fromString("55555555-5555-5555-5555-555555555552");

    private static final String STUDENT_CODE = "2251061001";
    private static final String STUDENT_NAME = "Nguyễn Văn An";
    private static final String SUPERVISOR_NAME = "Lê Trung Đức";
    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án tốt nghiệp";
    private static final String DRAFT_COMMENT = "Đang chấm dở";
    private static final String SUBMIT_COMMENT = "Sinh viên hoàn thành tốt đề tài";
    private static final String BOUNDARY_COMMENT = "Đánh giá điểm biên";

    @Mock
    SupervisorGradeService supervisorGradeService;

    @InjectMocks
    SupervisorGradeController supervisorGradeController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(supervisorGradeController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private AdvisorGradeTopicListResponse topicListWithOneItem() {
        AdvisorGradeTopicResponse item = AdvisorGradeTopicResponse.builder()
                .topicPublicId(TOPIC_PUBLIC_ID)
                .topicName(TOPIC_NAME)
                .studentCode(STUDENT_CODE)
                .studentName(STUDENT_NAME)
                .className("64KTPM1")
                .topicStatus("IN_PROGRESS")
                .currentStage("STAGE_4_REPORT_APPROVED")
                .sheetPublicId(SHEET_PUBLIC_ID)
                .sheetStatus(SheetDisplayStatus.DRAFT)
                .gradedCount(1)
                .totalCriteria(2)
                .canGrade(true)
                .build();
        return AdvisorGradeTopicListResponse.builder()
                .semesterId(SEMESTER_ID)
                .summary(SheetStatusSummaryResponse.builder()
                        .notStarted(0)
                        .draft(1)
                        .submitted(0)
                        .build())
                .items(List.of(item))
                .build();
    }

    private AdvisorGradeTopicListResponse emptyTopicList() {
        return AdvisorGradeTopicListResponse.builder()
                .semesterId(SEMESTER_ID)
                .summary(SheetStatusSummaryResponse.builder()
                        .notStarted(0)
                        .draft(0)
                        .submitted(0)
                        .build())
                .items(Collections.emptyList())
                .build();
    }

    private EvaluationSheetResponse sheetResponse(EvaluationSheetStatus status, String comment,
                                                  Integer gradedCount, BigDecimal totalScore,
                                                  BigDecimal advisorScore) {
        return EvaluationSheetResponse.builder()
                .sheetPublicId(SHEET_PUBLIC_ID)
                .status(status)
                .topic(GradingTopicInfoResponse.builder()
                        .publicId(TOPIC_PUBLIC_ID)
                        .name(TOPIC_NAME)
                        .status("IN_PROGRESS")
                        .currentStage("STAGE_4_REPORT_APPROVED")
                        .build())
                .student(GradingStudentInfoResponse.builder()
                        .studentCode(STUDENT_CODE)
                        .fullName(STUDENT_NAME)
                        .className("64KTPM1")
                        .majorName("Kỹ thuật phần mềm")
                        .build())
                .evaluator(GradingEvaluatorInfoResponse.builder()
                        .teacherCode("GV001")
                        .fullName(SUPERVISOR_NAME)
                        .organization("Trường Đại học Thủy lợi")
                        .build())
                .template(GradingTemplateInfoResponse.builder()
                        .publicId(TEMPLATE_PUBLIC_ID)
                        .name("Rubric hướng dẫn 2026")
                        .build())
                .groups(Collections.emptyList())
                .generalComment(comment)
                .gradedCount(gradedCount)
                .totalCriteria(2)
                .totalScore(totalScore)
                .advisorScore(advisorScore)
                .canEdit(true)
                .build();
    }

    private EvaluationDetailRequest detail(UUID criteriaId, String score) {
        return EvaluationDetailRequest.builder()
                .criteriaId(criteriaId)
                .score(score != null ? new BigDecimal(score) : null)
                .build();
    }

    private EvaluationSheetRequest sheetRequest(String comment, List<EvaluationDetailRequest> details) {
        return EvaluationSheetRequest.builder()
                .generalComment(comment)
                .details(details)
                .build();
    }

    // ===== getTopics =====

    // getTopics(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getTopics", type = Type.NORMAL,
            precondition = "Supervisor Lê Trung Đức advises 1 thesis topic of student Nguyễn Văn An in Học kỳ 1 năm học 2026-2027",
            input = "semesterId = Học kỳ 1 năm học 2026-2027",
            returns = "HTTP 200, code 1000, returns 1 topic of student \"Nguyễn Văn An\"")
    void UTC001_getTopics_validSemester_returnTopicList() throws Exception {
        given(supervisorGradeService.getTopics(SEMESTER_ID))
                .willReturn(topicListWithOneItem());

        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterId").value(SEMESTER_ID.toString()))
                .andExpect(jsonPath("$.data.summary.draft").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.items[0].topicName").value(TOPIC_NAME));

        verify(supervisorGradeService).getTopics(eq(SEMESTER_ID));
    }

    // getTopics(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getTopics", type = Type.BOUNDARY,
            precondition = "Supervisor Lê Trung Đức advises no thesis topics in the ongoing semester",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns an empty topic list")
    void UTC002_getTopics_nullSemester_returnEmptyTopicList() throws Exception {
        given(supervisorGradeService.getTopics(null))
                .willReturn(emptyTopicList());

        mockMvc.perform(get("/advisor-grade/topic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items.length()").value(0));

        verify(supervisorGradeService).getTopics(isNull());
    }

    // getTopics(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getTopics", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_getTopics_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // getTopics(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getTopics", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC004_getTopics_semesterNotFound_returnNotFound() throws Exception {
        given(supervisorGradeService.getTopics(UNKNOWN_SEMESTER_ID))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(supervisorGradeService).getTopics(eq(UNKNOWN_SEMESTER_ID));
    }

    // getTopics(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getTopics", type = Type.ABNORMAL,
            precondition = "No semester is currently ongoing in the system",
            input = "semesterId = null",
            exception = "Vui lòng chọn học kỳ")
    void UTC005_getTopics_noCurrentSemester_returnBadRequest() throws Exception {
        given(supervisorGradeService.getTopics(null))
                .willThrow(new AppException(ErrorCode.SEMESTER_REQUIRED));

        mockMvc.perform(get("/advisor-grade/topic"))
                .andExpect(status().is(ErrorCode.SEMESTER_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_REQUIRED.getMessage()));

        verify(supervisorGradeService).getTopics(isNull());
    }

    // ===== openSheet =====

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "openSheet", type = Type.NORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Nguyễn Văn An is eligible for advisor grading",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "HTTP 200, code 1000, returns draft grading sheet of student \"Nguyễn Văn An\"")
    void UTC006_openSheet_validTopic_returnDraftSheet() throws Exception {
        given(supervisorGradeService.openSheet(TOPIC_PUBLIC_ID))
                .willReturn(sheetResponse(EvaluationSheetStatus.DRAFT, null, 0, null, null));

        mockMvc.perform(post("/advisor-grade/topic/{topicPublicId}/sheet", TOPIC_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.sheetPublicId").value(SHEET_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.student.fullName").value(STUDENT_NAME));

        verify(supervisorGradeService).openSheet(eq(TOPIC_PUBLIC_ID));
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "openSheet", type = Type.ABNORMAL,
            input = "topicPublicId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC007_openSheet_invalidTopicUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/advisor-grade/topic/{topicPublicId}/sheet", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "openSheet", type = Type.ABNORMAL,
            precondition = "The specified thesis topic does not exist in the system",
            input = "topicPublicId = non-existent topic identifier",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC008_openSheet_topicNotFound_returnNotFound() throws Exception {
        given(supervisorGradeService.openSheet(UNKNOWN_TOPIC_ID))
                .willThrow(new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));

        mockMvc.perform(post("/advisor-grade/topic/{topicPublicId}/sheet", UNKNOWN_TOPIC_ID))
                .andExpect(status().is(ErrorCode.THESIS_TOPIC_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_TOPIC_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_TOPIC_NOT_FOUND.getMessage()));

        verify(supervisorGradeService).openSheet(eq(UNKNOWN_TOPIC_ID));
    }

    // openSheet(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "openSheet", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" is not eligible for advisor grading",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            exception = "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm")
    void UTC009_openSheet_topicNotEligible_returnConflict() throws Exception {
        given(supervisorGradeService.openSheet(TOPIC_PUBLIC_ID))
                .willThrow(new AppException(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE));

        mockMvc.perform(post("/advisor-grade/topic/{topicPublicId}/sheet", TOPIC_PUBLIC_ID))
                .andExpect(status().is(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE.getMessage()));

        verify(supervisorGradeService).openSheet(eq(TOPIC_PUBLIC_ID));
    }

    // ===== getSheet =====

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getSheet", type = Type.NORMAL,
            precondition = "Advisor grading sheet of student Nguyễn Văn An exists in the system",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns grading sheet of student \"Nguyễn Văn An\"")
    void UTC010_getSheet_validSheetId_returnSheetDetail() throws Exception {
        given(supervisorGradeService.getSheet(SHEET_PUBLIC_ID))
                .willReturn(sheetResponse(EvaluationSheetStatus.DRAFT, DRAFT_COMMENT, 1, null, null));

        mockMvc.perform(get("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.sheetPublicId").value(SHEET_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.student.fullName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.generalComment").value(DRAFT_COMMENT));

        verify(supervisorGradeService).getSheet(eq(SHEET_PUBLIC_ID));
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getSheet", type = Type.ABNORMAL,
            input = "sheetPublicId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC011_getSheet_invalidSheetUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/advisor-grade/sheet/{sheetPublicId}", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // getSheet(UUID sheetPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "getSheet", type = Type.ABNORMAL,
            precondition = "The specified grading sheet does not exist in the system",
            input = "sheetPublicId = non-existent sheet identifier",
            exception = "Không tìm thấy phiếu chấm")
    void UTC012_getSheet_sheetNotFound_returnNotFound() throws Exception {
        given(supervisorGradeService.getSheet(UNKNOWN_SHEET_ID))
                .willThrow(new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND));

        mockMvc.perform(get("/advisor-grade/sheet/{sheetPublicId}", UNKNOWN_SHEET_ID))
                .andExpect(status().is(ErrorCode.EVALUATION_SHEET_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SHEET_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SHEET_NOT_FOUND.getMessage()));

        verify(supervisorGradeService).getSheet(eq(UNKNOWN_SHEET_ID));
    }

    // ===== saveDraft =====

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "saveDraft", type = Type.NORMAL,
            precondition = "Draft grading sheet of student Nguyễn Văn An is open for editing",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}, {criteriaId: criteria \"Chất lượng báo cáo\", score: null}]}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp thành công\"")
    void UTC013_saveDraft_validRequest_returnSuccess() throws Exception {
        EvaluationSheetRequest request = sheetRequest(
                DRAFT_COMMENT,
                List.of(detail(CRITERIA_1_ID, "8.5"), detail(CRITERIA_2_ID, null))
        );

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lưu nháp thành công"));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).saveDraft(eq(SHEET_PUBLIC_ID), captor.capture());
        EvaluationSheetRequest captured = captor.getValue();
        assertThat(captured.getGeneralComment()).isEqualTo(DRAFT_COMMENT);
        assertThat(captured.getDetails()).hasSize(2);
        assertThat(captured.getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captured.getDetails().get(0).getScore()).isEqualByComparingTo("8.5");
        assertThat(captured.getDetails().get(1).getCriteriaId()).isEqualTo(CRITERIA_2_ID);
        assertThat(captured.getDetails().get(1).getScore()).isNull();
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "saveDraft", type = Type.BOUNDARY,
            precondition = "Draft grading sheet of student Nguyễn Văn An is open for editing",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: null, details: [{criteriaId: criteria \"Thái độ làm việc\", score: 0.0}, {criteriaId: criteria \"Chất lượng báo cáo\", score: 10.0}]}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp thành công\"")
    void UTC014_saveDraft_boundaryScoresZeroAndTen_returnSuccess() throws Exception {
        EvaluationSheetRequest request = sheetRequest(
                null,
                List.of(detail(CRITERIA_1_ID, "0.0"), detail(CRITERIA_2_ID, "10.0"))
        );

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lưu nháp thành công"));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).saveDraft(eq(SHEET_PUBLIC_ID), captor.capture());
        EvaluationSheetRequest captured = captor.getValue();
        assertThat(captured.getGeneralComment()).isNull();
        assertThat(captured.getDetails()).hasSize(2);
        assertThat(captured.getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captured.getDetails().get(0).getScore()).isEqualByComparingTo("0.0");
        assertThat(captured.getDetails().get(1).getCriteriaId()).isEqualTo(CRITERIA_2_ID);
        assertThat(captured.getDetails().get(1).getScore()).isEqualByComparingTo("10.0");
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "saveDraft", type = Type.BOUNDARY,
            precondition = "Draft grading sheet of student Nguyễn Văn An is open for editing",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: null, details: []}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp thành công\"")
    void UTC015_saveDraft_emptyDetailsList_returnSuccess() throws Exception {
        EvaluationSheetRequest request = sheetRequest(null, Collections.emptyList());

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lưu nháp thành công"));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).saveDraft(eq(SHEET_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getGeneralComment()).isNull();
        assertThat(captor.getValue().getDetails()).isEmpty();
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: null}",
            exception = "Danh sách điểm tiêu chí không được để trống")
    void UTC016_saveDraft_nullDetails_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, null);

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_DETAILS_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_DETAILS_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_DETAILS_REQUIRED.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: null, score: 8.5}]}",
            exception = "Mã tiêu chí không được để trống")
    void UTC017_saveDraft_nullCriteriaId_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(null, "8.5")));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: -0.1}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC018_saveDraft_negativeScore_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(CRITERIA_1_ID, "-0.1")));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 10.1}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC019_saveDraft_scoreExceedsTen_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(CRITERIA_1_ID, "10.1")));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.55}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC020_saveDraft_scoreHasTwoDecimalPlaces_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.55")));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = \"invalid-uuid\"\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC021_saveDraft_invalidPathUuid_returnInvalidRequest() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.5")));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "saveDraft", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = malformed JSON body",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_saveDraft_malformedJson_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // saveDraft(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "saveDraft", type = Type.ABNORMAL,
            precondition = "Grading sheet of student Nguyễn Văn An has already been submitted",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đang chấm dở\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}]}",
            exception = "Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu")
    void UTC023_saveDraft_alreadySubmitted_returnConflict() throws Exception {
        EvaluationSheetRequest request = sheetRequest(DRAFT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.5")));
        willThrow(new AppException(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED))
                .given(supervisorGradeService).saveDraft(eq(SHEET_PUBLIC_ID), any(EvaluationSheetRequest.class));

        mockMvc.perform(put("/advisor-grade/sheet/{sheetPublicId}", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED.getMessage()));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).saveDraft(eq(SHEET_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getGeneralComment()).isEqualTo(DRAFT_COMMENT);
        assertThat(captor.getValue().getDetails()).hasSize(1);
        assertThat(captor.getValue().getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captor.getValue().getDetails().get(0).getScore()).isEqualByComparingTo("8.5");
    }

    // ===== submit =====

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "submit", type = Type.NORMAL,
            precondition = "Draft grading sheet of student Nguyễn Văn An is ready to be submitted",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}, {criteriaId: criteria \"Chất lượng báo cáo\", score: 9.0}]}",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu thành công\", returns submitted sheet of student \"Nguyễn Văn An\"")
    void UTC024_submit_validRequest_returnSubmittedSheet() throws Exception {
        EvaluationSheetRequest request = sheetRequest(
                SUBMIT_COMMENT,
                List.of(detail(CRITERIA_1_ID, "8.5"), detail(CRITERIA_2_ID, "9.0"))
        );
        given(supervisorGradeService.submit(eq(SHEET_PUBLIC_ID), any(EvaluationSheetRequest.class)))
                .willReturn(sheetResponse(EvaluationSheetStatus.SUBMITTED, SUBMIT_COMMENT, 2,
                        new BigDecimal("8.70000"), new BigDecimal("8.7")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu thành công"))
                .andExpect(jsonPath("$.data.sheetPublicId").value(SHEET_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.student.fullName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.advisorScore").value(8.7));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).submit(eq(SHEET_PUBLIC_ID), captor.capture());
        EvaluationSheetRequest captured = captor.getValue();
        assertThat(captured.getGeneralComment()).isEqualTo(SUBMIT_COMMENT);
        assertThat(captured.getDetails()).hasSize(2);
        assertThat(captured.getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captured.getDetails().get(0).getScore()).isEqualByComparingTo("8.5");
        assertThat(captured.getDetails().get(1).getCriteriaId()).isEqualTo(CRITERIA_2_ID);
        assertThat(captured.getDetails().get(1).getScore()).isEqualByComparingTo("9.0");
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "submit", type = Type.BOUNDARY,
            precondition = "Draft grading sheet of student Nguyễn Văn An is ready to be submitted",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đánh giá điểm biên\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 0.0}, {criteriaId: criteria \"Chất lượng báo cáo\", score: 10.0}]}",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu thành công\", returns submitted sheet of student \"Nguyễn Văn An\"")
    void UTC025_submit_boundaryScoresZeroAndTen_returnSubmittedSheet() throws Exception {
        EvaluationSheetRequest request = sheetRequest(
                BOUNDARY_COMMENT,
                List.of(detail(CRITERIA_1_ID, "0.0"), detail(CRITERIA_2_ID, "10.0"))
        );
        given(supervisorGradeService.submit(eq(SHEET_PUBLIC_ID), any(EvaluationSheetRequest.class)))
                .willReturn(sheetResponse(EvaluationSheetStatus.SUBMITTED, BOUNDARY_COMMENT, 2,
                        new BigDecimal("4.00000"), new BigDecimal("4.0")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu thành công"))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.student.fullName").value(STUDENT_NAME));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).submit(eq(SHEET_PUBLIC_ID), captor.capture());
        EvaluationSheetRequest captured = captor.getValue();
        assertThat(captured.getGeneralComment()).isEqualTo(BOUNDARY_COMMENT);
        assertThat(captured.getDetails()).hasSize(2);
        assertThat(captured.getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captured.getDetails().get(0).getScore()).isEqualByComparingTo("0.0");
        assertThat(captured.getDetails().get(1).getCriteriaId()).isEqualTo(CRITERIA_2_ID);
        assertThat(captured.getDetails().get(1).getScore()).isEqualByComparingTo("10.0");
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: null}",
            exception = "Danh sách điểm tiêu chí không được để trống")
    void UTC026_submit_nullDetails_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, null);

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_DETAILS_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_DETAILS_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_DETAILS_REQUIRED.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: null, score: 8.5}]}",
            exception = "Mã tiêu chí không được để trống")
    void UTC027_submit_nullCriteriaId_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(null, "8.5")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_CRITERIA_ID_REQUIRED.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: -0.1}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC028_submit_negativeScore_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(CRITERIA_1_ID, "-0.1")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 10.1}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC029_submit_scoreExceedsTen_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(CRITERIA_1_ID, "10.1")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.55}]}",
            exception = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân")
    void UTC030_submit_scoreHasTwoDecimalPlaces_returnValidationError() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.55")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SCORE_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SCORE_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SCORE_INVALID.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = \"invalid-uuid\"\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC031_submit_invalidPathUuid_returnInvalidRequest() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.5")));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "submit", type = Type.ABNORMAL,
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = missing request body",
            exception = "Yêu cầu không hợp lệ")
    void UTC032_submit_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(supervisorGradeService);
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "submit", type = Type.ABNORMAL,
            precondition = "Grading sheet of student Nguyễn Văn An does not have all rubric criteria scored",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}]}",
            exception = "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu")
    void UTC033_submit_incompleteCriteria_returnBadRequest() throws Exception {
        EvaluationSheetRequest request = sheetRequest(SUBMIT_COMMENT, List.of(detail(CRITERIA_1_ID, "8.5")));
        given(supervisorGradeService.submit(eq(SHEET_PUBLIC_ID), any(EvaluationSheetRequest.class)))
                .willThrow(new AppException(ErrorCode.EVALUATION_SHEET_INCOMPLETE));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.EVALUATION_SHEET_INCOMPLETE.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.EVALUATION_SHEET_INCOMPLETE.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.EVALUATION_SHEET_INCOMPLETE.getMessage()));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).submit(eq(SHEET_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getGeneralComment()).isEqualTo(SUBMIT_COMMENT);
        assertThat(captor.getValue().getDetails()).hasSize(1);
        assertThat(captor.getValue().getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captor.getValue().getDetails().get(0).getScore()).isEqualByComparingTo("8.5");
    }

    // submit(UUID sheetPublicId, EvaluationSheetRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "submit", type = Type.ABNORMAL,
            precondition = "The council defense deadline has ended and advisor grading is locked",
            input = "sheetPublicId = grading sheet of student Nguyễn Văn An\n" +
                    "request = {generalComment: \"Sinh viên hoàn thành tốt đề tài\", details: [{criteriaId: criteria \"Thái độ làm việc\", score: 8.5}, {criteriaId: criteria \"Chất lượng báo cáo\", score: 9.0}]}",
            exception = "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn")
    void UTC034_submit_gradingLocked_returnForbidden() throws Exception {
        EvaluationSheetRequest request = sheetRequest(
                SUBMIT_COMMENT,
                List.of(detail(CRITERIA_1_ID, "8.5"), detail(CRITERIA_2_ID, "9.0"))
        );
        given(supervisorGradeService.submit(eq(SHEET_PUBLIC_ID), any(EvaluationSheetRequest.class)))
                .willThrow(new AppException(ErrorCode.ADVISOR_GRADING_LOCKED));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetPublicId}/submit", SHEET_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_GRADING_LOCKED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_GRADING_LOCKED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_GRADING_LOCKED.getMessage()));

        ArgumentCaptor<EvaluationSheetRequest> captor = ArgumentCaptor.forClass(EvaluationSheetRequest.class);
        verify(supervisorGradeService).submit(eq(SHEET_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getGeneralComment()).isEqualTo(SUBMIT_COMMENT);
        assertThat(captor.getValue().getDetails()).hasSize(2);
        assertThat(captor.getValue().getDetails().get(0).getCriteriaId()).isEqualTo(CRITERIA_1_ID);
        assertThat(captor.getValue().getDetails().get(0).getScore()).isEqualByComparingTo("8.5");
        assertThat(captor.getValue().getDetails().get(1).getCriteriaId()).isEqualTo(CRITERIA_2_ID);
        assertThat(captor.getValue().getDetails().get(1).getScore()).isEqualByComparingTo("9.0");
    }
}
