package com.example.tlu_gpms_system.features.score_config.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.TemplateSemesterResponse;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class EvaluationTemplateControllerTest {

    // Rubric phiếu hướng dẫn 2025, học kỳ 1 và học kỳ 2 năm học 2025-2026
    private static final UUID TEMPLATE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_TEMPLATE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID HK1_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID HK2_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    private static final String TEMPLATE_NAME = "Rubric phiếu hướng dẫn 2025";
    private static final String HK1_NAME = "Học kỳ 1 năm học 2025-2026";
    private static final String HK2_NAME = "Học kỳ 2 năm học 2025-2026";
    private static final String GROUP_NAME = "Nội dung đồ án";

    @Mock
    EvaluationTemplateService evaluationTemplateService;

    @InjectMocks
    EvaluationTemplateController evaluationTemplateController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(evaluationTemplateController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private void expectError(ResultActions actions, ErrorCode error) throws Exception {
        expectError(actions, error, error.getMessage());
    }

    private void expectError(ResultActions actions, ErrorCode error, String message) throws Exception {
        actions.andExpect(status().is(error.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(error.getCode()))
                .andExpect(jsonPath("$.message").value(message));
    }

    private String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    private TemplateSemesterResponse semester(UUID id, String name) {
        return TemplateSemesterResponse.builder().publicId(id).name(name).build();
    }

    private EvaluationTemplateSummaryResponse summary(String name) {
        return EvaluationTemplateSummaryResponse.builder()
                .publicId(UUID.randomUUID()).name(name).type(EvaluationType.EXAMINER)
                .displayStatus(TemplateDisplayStatus.DRAFT).displayStatusName("Nháp")
                .build();
    }

    private EvaluationCriteriaRequest criteria(String name, String weight) {
        return EvaluationCriteriaRequest.builder()
                .name(name).weight(weight == null ? null : new BigDecimal(weight))
                .build();
    }

    // Body lưu rubric: 1 nhóm "Nội dung đồ án" gồm các tiêu chí truyền vào
    private EvaluationTemplateUpdateRequest updateRequest(Long version, String groupName,
                                                          EvaluationCriteriaRequest... criteria) {
        return EvaluationTemplateUpdateRequest.builder()
                .name(TEMPLATE_NAME).version(version)
                .groups(List.of(EvaluationCriteriaGroupRequest.builder()
                        .name(groupName).criteria(List.of(criteria)).build()))
                .build();
    }

    private EvaluationTemplateUpdateRequest validUpdateRequest() {
        return updateRequest(1L, GROUP_NAME, criteria("Chất lượng báo cáo", "60"),
                criteria("Kết quả sản phẩm", "40"));
    }

    private EvaluationTemplateSemesterRangeRequest rangeRequest(UUID from, UUID to) {
        return EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(from).toSemesterId(to).build();
    }

    // ===== getAll =====

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "The system has 2 examiner rubrics",
            input = "type = EXAMINER",
            returns = "HTTP 200, code 1000, returns 2 examiner rubrics")
    void UTC001_getAll_examinerType_returnTemplates() throws Exception {
        given(evaluationTemplateService.getAll(EvaluationType.EXAMINER))
                .willReturn(List.of(summary("Rubric phiếu phản biện 2025"), summary("Rubric phiếu phản biện 2024")));

        mockMvc.perform(get("/evaluation-template").param("type", "EXAMINER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Rubric phiếu phản biện 2025"))
                .andExpect(jsonPath("$.data[0].type").value("EXAMINER"));

        verify(evaluationTemplateService).getAll(eq(EvaluationType.EXAMINER));
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has 1 advisor rubric",
            input = "type = not provided (defaults to ADVISOR)",
            returns = "HTTP 200, code 1000, returns the advisor rubric list")
    void UTC002_getAll_noType_useDefaultAdvisor() throws Exception {
        given(evaluationTemplateService.getAll(EvaluationType.ADVISOR)).willReturn(List.of(summary(TEMPLATE_NAME)));

        mockMvc.perform(get("/evaluation-template"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value(TEMPLATE_NAME));

        verify(evaluationTemplateService).getAll(eq(EvaluationType.ADVISOR));
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has no council rubric",
            input = "type = COUNCIL",
            returns = "HTTP 200, code 1000, empty rubric list")
    void UTC003_getAll_noCouncilTemplate_returnEmptyList() throws Exception {
        given(evaluationTemplateService.getAll(EvaluationType.COUNCIL)).willReturn(List.of());

        mockMvc.perform(get("/evaluation-template").param("type", "COUNCIL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(evaluationTemplateService).getAll(eq(EvaluationType.COUNCIL));
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.ABNORMAL,
            input = "type = \"abc\"",
            returns = "HTTP 400, code 1006, the rubric list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getAll_typeInvalid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/evaluation-template").param("type", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(evaluationTemplateService);
    }

    // ===== getDetail =====

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getDetail", type = Type.NORMAL,
            precondition = "Draft rubric \"Rubric phiếu hướng dẫn 2025\" has group \"Nội dung đồ án\" with 1 criterion",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 200, code 1000, returns the rubric with its groups, criteria and version")
    void UTC005_getDetail_existingTemplate_returnDetail() throws Exception {
        EvaluationCriteriaResponse criteriaResponse = EvaluationCriteriaResponse.builder()
                .displayOrder(1).name("Chất lượng báo cáo").weight(new BigDecimal("60.00")).build();
        given(evaluationTemplateService.getDetail(TEMPLATE_ID)).willReturn(EvaluationTemplateResponse.builder()
                .publicId(TEMPLATE_ID).name(TEMPLATE_NAME).type(EvaluationType.ADVISOR)
                .displayStatus(TemplateDisplayStatus.DRAFT).displayStatusName("Nháp").version(1L)
                .canEdit(true).canDelete(true)
                .groups(List.of(EvaluationCriteriaGroupResponse.builder()
                        .displayOrder(1).name(GROUP_NAME).criteria(List.of(criteriaResponse)).build()))
                .build());

        mockMvc.perform(get("/evaluation-template/{publicId}", TEMPLATE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(TEMPLATE_NAME))
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.groups[0].name").value(GROUP_NAME))
                .andExpect(jsonPath("$.data.groups[0].criteria[0].name").value("Chất lượng báo cáo"));

        verify(evaluationTemplateService).getDetail(eq(TEMPLATE_ID));
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getDetail", type = Type.ABNORMAL,
            precondition = "The requested rubric does not exist",
            input = "publicId = non-existent rubric identifier",
            returns = "HTTP 404, code 3101",
            exception = "Không tìm thấy rubric chấm điểm")
    void UTC006_getDetail_templateNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND))
                .given(evaluationTemplateService).getDetail(NEW_TEMPLATE_ID);

        expectError(mockMvc.perform(get("/evaluation-template/{publicId}", NEW_TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND);

        verify(evaluationTemplateService).getDetail(eq(NEW_TEMPLATE_ID));
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getDetail", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            returns = "HTTP 400, code 1006, the rubric is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC007_getDetail_publicIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/evaluation-template/{publicId}", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(evaluationTemplateService);
    }

    // ===== create =====

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "create", type = Type.NORMAL,
            input = "request = {type: ADVISOR, name: \"Rubric phiếu hướng dẫn 2025\"}",
            returns = "HTTP 200, code 1000, message \"Thêm mới thành công\", returns the new rubric identifier")
    void UTC008_create_validRequest_returnNewId() throws Exception {
        given(evaluationTemplateService.create(any(EvaluationTemplateCreationRequest.class))).willReturn(NEW_TEMPLATE_ID);

        mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new EvaluationTemplateCreationRequest(EvaluationType.ADVISOR, TEMPLATE_NAME))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới thành công"))
                .andExpect(jsonPath("$.data").value(NEW_TEMPLATE_ID.toString()));

        ArgumentCaptor<EvaluationTemplateCreationRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateCreationRequest.class);
        verify(evaluationTemplateService).create(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(captor.getValue().getName()).isEqualTo(TEMPLATE_NAME);
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "create", type = Type.ABNORMAL,
            input = "request = {type: null, name: \"Rubric phiếu hướng dẫn 2025\"}",
            returns = "HTTP 400, code 4000, no rubric is created",
            exception = "Vui lòng chọn loại phiếu chấm")
    void UTC009_create_typeNull_returnTypeNull() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new EvaluationTemplateCreationRequest(null, TEMPLATE_NAME)))),
                ErrorCode.EVALUATION_TYPE_NULL);

        verifyNoInteractions(evaluationTemplateService);
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "create", type = Type.ABNORMAL,
            input = "request = {type: ADVISOR, name: \"\"}",
            returns = "HTTP 400, code 4000, no rubric is created",
            exception = "Tên rubric không được để trống")
    void UTC010_create_nameEmpty_returnNameEmpty() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new EvaluationTemplateCreationRequest(EvaluationType.ADVISOR, "")))),
                ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY);

        verifyNoInteractions(evaluationTemplateService);
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "create", type = Type.BOUNDARY,
            input = "request = {type: ADVISOR, name: a name of exactly 255 characters}",
            returns = "HTTP 200, code 1000, message \"Thêm mới thành công\"")
    void UTC011_create_name255Chars_returnNewId() throws Exception {
        String name = "a".repeat(255);
        given(evaluationTemplateService.create(any(EvaluationTemplateCreationRequest.class))).willReturn(NEW_TEMPLATE_ID);

        mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new EvaluationTemplateCreationRequest(EvaluationType.ADVISOR, name))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới thành công"));

        ArgumentCaptor<EvaluationTemplateCreationRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateCreationRequest.class);
        verify(evaluationTemplateService).create(captor.capture());
        assertThat(captor.getValue().getName()).hasSize(255);
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "create", type = Type.BOUNDARY,
            input = "request = {type: ADVISOR, name: a name of 256 characters}",
            returns = "HTTP 400, code 4000, no rubric is created",
            exception = "Tên rubric tối đa 255 ký tự")
    void UTC012_create_name256Chars_returnNameTooLong() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new EvaluationTemplateCreationRequest(EvaluationType.ADVISOR, "a".repeat(256))))),
                ErrorCode.EVALUATION_TEMPLATE_NAME_TOO_LONG);

        verifyNoInteractions(evaluationTemplateService);
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "create", type = Type.ABNORMAL,
            input = "request = {type: \"ABC\", name: \"Rubric phiếu hướng dẫn 2025\"}",
            returns = "HTTP 400, code 1006, no rubric is created",
            exception = "Yêu cầu không hợp lệ")
    void UTC013_create_typeUnknown_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"ABC\", \"name\": \"" + TEMPLATE_NAME + "\"}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(evaluationTemplateService);
    }

    // ===== clone =====

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "clone", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" exists",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 200, code 1000, message \"Nhân bản thành công\", returns the copy's identifier")
    void UTC014_clone_existingTemplate_returnNewId() throws Exception {
        given(evaluationTemplateService.clone(TEMPLATE_ID)).willReturn(NEW_TEMPLATE_ID);

        mockMvc.perform(post("/evaluation-template/{publicId}/clone", TEMPLATE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nhân bản thành công"))
                .andExpect(jsonPath("$.data").value(NEW_TEMPLATE_ID.toString()));

        verify(evaluationTemplateService).clone(eq(TEMPLATE_ID));
    }

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "clone", type = Type.ABNORMAL,
            precondition = "The rubric to be cloned does not exist",
            input = "publicId = non-existent rubric identifier",
            returns = "HTTP 404, code 3101",
            exception = "Không tìm thấy rubric chấm điểm")
    void UTC015_clone_templateNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND))
                .given(evaluationTemplateService).clone(NEW_TEMPLATE_ID);

        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/clone", NEW_TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND);

        verify(evaluationTemplateService).clone(eq(NEW_TEMPLATE_ID));
    }

    // ===== update =====

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "update", type = Type.NORMAL,
            precondition = "Draft rubric \"Rubric phiếu hướng dẫn 2025\" is at version 1",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {name: \"Rubric phiếu hướng dẫn 2025\", version: 1, groups: [\"Nội dung đồ án\": " +
                    "\"Chất lượng báo cáo\" 60%, \"Kết quả sản phẩm\" 40%]}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thành công\"")
    void UTC016_update_validTree_returnUpdated() throws Exception {
        mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(validUpdateRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        ArgumentCaptor<EvaluationTemplateUpdateRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateUpdateRequest.class);
        verify(evaluationTemplateService).update(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo(TEMPLATE_NAME);
        assertThat(captor.getValue().getVersion()).isEqualTo(1L);
        assertThat(captor.getValue().getGroups()).hasSize(1);
        assertThat(captor.getValue().getGroups().get(0).getName()).isEqualTo(GROUP_NAME);
        assertThat(captor.getValue().getGroups().get(0).getCriteria())
                .extracting(EvaluationCriteriaRequest::getWeight)
                .containsExactly(new BigDecimal("60"), new BigDecimal("40"));
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "update", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {name: \"Rubric phiếu hướng dẫn 2025\", version: null, groups: valid}",
            returns = "HTTP 400, code 4000, the rubric is not saved",
            exception = "Thiếu phiên bản rubric, vui lòng tải lại trang")
    void UTC017_update_versionNull_returnVersionNull() throws Exception {
        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(null, GROUP_NAME, criteria("Chất lượng báo cáo", "100"))))),
                ErrorCode.EVALUATION_TEMPLATE_VERSION_NULL);

        verifyNoInteractions(evaluationTemplateService);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "update", type = Type.BOUNDARY,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {version: 1, groups: [\"Nội dung đồ án\": \"Chất lượng báo cáo\" 0%]}",
            returns = "HTTP 400, code 4000, the rubric is not saved",
            exception = "Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân")
    void UTC018_update_weightZero_returnWeightInvalid() throws Exception {
        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(1L, GROUP_NAME, criteria("Chất lượng báo cáo", "0"))))),
                ErrorCode.EVALUATION_CRITERIA_WEIGHT_INVALID);

        verifyNoInteractions(evaluationTemplateService);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.BOUNDARY,
            precondition = "Draft rubric \"Rubric phiếu hướng dẫn 2025\" is at version 1",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {version: 1, groups: [\"Nội dung đồ án\": \"Chất lượng báo cáo\" 100%]}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thành công\"")
    void UTC019_update_weight100_returnUpdated() throws Exception {
        mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(1L, GROUP_NAME, criteria("Chất lượng báo cáo", "100")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        ArgumentCaptor<EvaluationTemplateUpdateRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateUpdateRequest.class);
        verify(evaluationTemplateService).update(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getGroups().get(0).getCriteria().get(0).getWeight())
                .isEqualByComparingTo("100");
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {version: 1, groups: [\"Nội dung đồ án\": \"Chất lượng báo cáo\" 10.555%]}",
            returns = "HTTP 400, code 4000, the rubric is not saved",
            exception = "Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân")
    void UTC020_update_weightThreeDecimals_returnWeightInvalid() throws Exception {
        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(1L, GROUP_NAME, criteria("Chất lượng báo cáo", "10.555"))))),
                ErrorCode.EVALUATION_CRITERIA_WEIGHT_INVALID);

        verifyNoInteractions(evaluationTemplateService);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {version: 1, groups: [\"\": \"Chất lượng báo cáo\" 100%]}",
            returns = "HTTP 400, code 4000, the rubric is not saved",
            exception = "Tên nhóm tiêu chí không được để trống")
    void UTC021_update_groupNameEmpty_returnGroupNameEmpty() throws Exception {
        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(1L, "", criteria("Chất lượng báo cáo", "100"))))),
                ErrorCode.EVALUATION_GROUP_NAME_EMPTY);

        verifyNoInteractions(evaluationTemplateService);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            precondition = "Another user has already saved the rubric, it is now at version 2",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {name: \"Rubric phiếu hướng dẫn 2025\", version: 1, groups: valid}",
            returns = "HTTP 409, code 3109",
            exception = "Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu")
    void UTC022_update_staleVersion_returnVersionConflict() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT))
                .given(evaluationTemplateService).update(eq(TEMPLATE_ID), any(EvaluationTemplateUpdateRequest.class));

        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(validUpdateRequest()))),
                ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);

        ArgumentCaptor<EvaluationTemplateUpdateRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateUpdateRequest.class);
        verify(evaluationTemplateService).update(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getVersion()).isEqualTo(1L);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is active and already used by evaluation sheets",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {name: \"Rubric phiếu hướng dẫn 2025\", version: 1, groups: valid}",
            returns = "HTTP 409, code 3102",
            exception = "Chỉ được sửa nội dung rubric Nháp, hoặc rubric đã áp dụng (chưa hết áp dụng) mà chưa có " +
                    "phiếu chấm. Muốn thay đổi, hãy nhân bản để tạo rubric mới")
    void UTC023_update_templateHasSheets_returnNotEditable() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE))
                .given(evaluationTemplateService).update(eq(TEMPLATE_ID), any(EvaluationTemplateUpdateRequest.class));

        expectError(mockMvc.perform(put("/evaluation-template/{publicId}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(validUpdateRequest()))),
                ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE);

        ArgumentCaptor<EvaluationTemplateUpdateRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateUpdateRequest.class);
        verify(evaluationTemplateService).update(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo(TEMPLATE_NAME);
    }

    // ===== delete =====

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "delete", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is a draft not used by any semester",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 200, code 1000, message \"Xóa thành công\"")
    void UTC024_delete_unusedDraft_returnDeleted() throws Exception {
        mockMvc.perform(delete("/evaluation-template/{publicId}", TEMPLATE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa thành công"));

        verify(evaluationTemplateService).delete(eq(TEMPLATE_ID));
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "delete", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is active (not a draft)",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 409, code 3107",
            exception = "Chỉ được xóa hoặc áp dụng rubric Nháp")
    void UTC025_delete_notDraft_returnNotDraft() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT))
                .given(evaluationTemplateService).delete(TEMPLATE_ID);

        expectError(mockMvc.perform(delete("/evaluation-template/{publicId}", TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);

        verify(evaluationTemplateService).delete(eq(TEMPLATE_ID));
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC026", method = "delete", type = Type.ABNORMAL,
            precondition = "Draft rubric \"Rubric phiếu hướng dẫn 2025\" is still referenced by a semester",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 409, code 3108",
            exception = "Rubric đang được học kỳ hoặc phiếu chấm sử dụng, không thể xóa")
    void UTC026_delete_templateInUse_returnInUse() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_IN_USE))
                .given(evaluationTemplateService).delete(TEMPLATE_ID);

        expectError(mockMvc.perform(delete("/evaluation-template/{publicId}", TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_IN_USE);

        verify(evaluationTemplateService).delete(eq(TEMPLATE_ID));
    }

    // ===== previewApply =====

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC027", method = "previewApply", type = Type.NORMAL,
            precondition = "Draft rubric is ready; both semesters of 2025-2026 have no advisor rubric yet",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "fromSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "toSemesterId = Học kỳ 2 năm học 2025-2026",
            returns = "HTTP 200, code 1000, both semesters will be assigned this rubric")
    void UTC027_previewApply_fromAndTo_returnAssignedSemesters() throws Exception {
        given(evaluationTemplateService.previewApply(TEMPLATE_ID, HK1_ID, HK2_ID))
                .willReturn(EvaluationTemplateApplyPreviewResponse.builder()
                        .fromSemester(semester(HK1_ID, HK1_NAME)).toSemester(semester(HK2_ID, HK2_NAME))
                        .assignedSemesters(List.of(semester(HK1_ID, HK1_NAME), semester(HK2_ID, HK2_NAME)))
                        .build());

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", TEMPLATE_ID)
                        .param("fromSemesterId", HK1_ID.toString())
                        .param("toSemesterId", HK2_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.fromSemester.name").value(HK1_NAME))
                .andExpect(jsonPath("$.data.assignedSemesters.length()").value(2))
                .andExpect(jsonPath("$.data.assignedSemesters[1].name").value(HK2_NAME))
                .andExpect(jsonPath("$.data.releasedSemesters.length()").value(0));

        verify(evaluationTemplateService).previewApply(eq(TEMPLATE_ID), eq(HK1_ID), eq(HK2_ID));
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC028", method = "previewApply", type = Type.BOUNDARY,
            precondition = "Draft rubric is ready to apply",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "fromSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "toSemesterId = null (end semester not decided)",
            returns = "HTTP 200, code 1000, preview has no end semester")
    void UTC028_previewApply_noToSemester_returnOpenEndedPreview() throws Exception {
        given(evaluationTemplateService.previewApply(TEMPLATE_ID, HK1_ID, null))
                .willReturn(EvaluationTemplateApplyPreviewResponse.builder()
                        .fromSemester(semester(HK1_ID, HK1_NAME))
                        .assignedSemesters(List.of(semester(HK1_ID, HK1_NAME)))
                        .build());

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", TEMPLATE_ID)
                        .param("fromSemesterId", HK1_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.fromSemester.name").value(HK1_NAME))
                .andExpect(jsonPath("$.data.toSemester").doesNotExist());

        verify(evaluationTemplateService).previewApply(eq(TEMPLATE_ID), eq(HK1_ID), isNull());
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC029", method = "previewApply", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "fromSemesterId = null\n" +
                    "toSemesterId = null",
            returns = "HTTP 400, code 4000",
            exception = "Vui lòng chọn \"Từ kỳ\"")
    void UTC029_previewApply_noFromSemester_returnFromSemesterNull() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_FROM_SEMESTER_NULL))
                .given(evaluationTemplateService).previewApply(TEMPLATE_ID, null, null);

        expectError(mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", TEMPLATE_ID)),
                ErrorCode.EVALUATION_FROM_SEMESTER_NULL);

        verify(evaluationTemplateService).previewApply(eq(TEMPLATE_ID), isNull(), isNull());
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC030", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2024\" already covers Học kỳ 1 năm học 2025-2026 onwards",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "fromSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "toSemesterId = Học kỳ 2 năm học 2025-2026",
            returns = "HTTP 409, code 3125, message names the overlapping rubric",
            exception = "Khoảng học kỳ bị trùng với rubric \"Rubric phiếu hướng dẫn 2024\" (Học kỳ 1 năm học 2025-2026 " +
                    "→ chưa xác định). Hãy sửa \"Đến kỳ\" của rubric đó trước")
    void UTC030_previewApply_overlapOtherTemplate_returnOverlap() throws Exception {
        String message = "Khoảng học kỳ bị trùng với rubric \"Rubric phiếu hướng dẫn 2024\" (Học kỳ 1 năm học 2025-2026 "
                + "→ chưa xác định). Hãy sửa \"Đến kỳ\" của rubric đó trước";
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_OVERLAP, message))
                .given(evaluationTemplateService).previewApply(TEMPLATE_ID, HK1_ID, HK2_ID);

        expectError(mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", TEMPLATE_ID)
                        .param("fromSemesterId", HK1_ID.toString())
                        .param("toSemesterId", HK2_ID.toString())),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_OVERLAP, message);

        verify(evaluationTemplateService).previewApply(eq(TEMPLATE_ID), eq(HK1_ID), eq(HK2_ID));
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC031", method = "previewApply", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "fromSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "toSemesterId = \"abc\"",
            returns = "HTTP 400, code 1006, no preview is returned",
            exception = "Yêu cầu không hợp lệ")
    void UTC031_previewApply_toSemesterIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", TEMPLATE_ID)
                        .param("fromSemesterId", HK1_ID.toString())
                        .param("toSemesterId", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(evaluationTemplateService);
    }

    // ===== previewCancelApply =====

    // previewCancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "previewCancelApply", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is scheduled for both semesters of 2025-2026",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 200, code 1000, both semesters will no longer have a rubric")
    void UTC032_previewCancelApply_scheduledTemplate_returnReleasedSemesters() throws Exception {
        given(evaluationTemplateService.previewCancelApply(TEMPLATE_ID))
                .willReturn(EvaluationTemplateApplyPreviewResponse.builder()
                        .releasedSemesters(List.of(semester(HK1_ID, HK1_NAME), semester(HK2_ID, HK2_NAME)))
                        .build());

        mockMvc.perform(get("/evaluation-template/{publicId}/cancel-apply-preview", TEMPLATE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.releasedSemesters.length()").value(2))
                .andExpect(jsonPath("$.data.releasedSemesters[0].name").value(HK1_NAME))
                .andExpect(jsonPath("$.data.fromSemester").doesNotExist());

        verify(evaluationTemplateService).previewCancelApply(eq(TEMPLATE_ID));
    }

    // previewCancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "previewCancelApply", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is still a draft",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 409, code 3127",
            exception = "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng")
    void UTC033_previewCancelApply_draftTemplate_returnNotAppliedStatus() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS))
                .given(evaluationTemplateService).previewCancelApply(TEMPLATE_ID);

        expectError(mockMvc.perform(get("/evaluation-template/{publicId}/cancel-apply-preview", TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);

        verify(evaluationTemplateService).previewCancelApply(eq(TEMPLATE_ID));
    }

    // ===== apply =====

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "apply", type = Type.NORMAL,
            precondition = "Draft rubric totals 100% and every group has criteria",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 1 năm học 2025-2026, toSemesterId: Học kỳ 2 năm học 2025-2026}",
            returns = "HTTP 200, code 1000, message \"Áp dụng thành công\"")
    void UTC034_apply_readyDraft_returnApplied() throws Exception {
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK1_ID, HK2_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Áp dụng thành công"));

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).apply(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK1_ID);
        assertThat(captor.getValue().getToSemesterId()).isEqualTo(HK2_ID);
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "apply", type = Type.ABNORMAL,
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: null, toSemesterId: Học kỳ 2 năm học 2025-2026}",
            returns = "HTTP 400, code 4000, the rubric is not applied",
            exception = "Vui lòng chọn \"Từ kỳ\"")
    void UTC035_apply_fromSemesterMissing_returnFromSemesterNull() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/apply", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(null, HK2_ID)))),
                ErrorCode.EVALUATION_FROM_SEMESTER_NULL);

        verifyNoInteractions(evaluationTemplateService);
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "apply", type = Type.ABNORMAL,
            precondition = "Draft rubric criteria only total 90%",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 1 năm học 2025-2026, toSemesterId: Học kỳ 2 năm học 2025-2026}",
            returns = "HTTP 400, code 3103",
            exception = "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí")
    void UTC036_apply_weightNot100_returnNotReadyToApply() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY))
                .given(evaluationTemplateService)
                .apply(eq(TEMPLATE_ID), any(EvaluationTemplateSemesterRangeRequest.class));

        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/apply", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK1_ID, HK2_ID)))),
                ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).apply(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK1_ID);
        assertThat(captor.getValue().getToSemesterId()).isEqualTo(HK2_ID);
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "apply", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has already ended",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 1 năm học 2025-2026, toSemesterId: null}",
            returns = "HTTP 400, code 3123",
            exception = "\"Từ kỳ\" phải là học kỳ chưa kết thúc")
    void UTC037_apply_fromSemesterEnded_returnFromSemesterEnded() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED))
                .given(evaluationTemplateService)
                .apply(eq(TEMPLATE_ID), any(EvaluationTemplateSemesterRangeRequest.class));

        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/apply", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK1_ID, null)))),
                ErrorCode.EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED);

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).apply(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK1_ID);
        assertThat(captor.getValue().getToSemesterId()).isNull();
    }

    // ===== changeSemesterRange =====

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "changeSemesterRange", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is scheduled and has no evaluation sheets",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 1 năm học 2025-2026, toSemesterId: null}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thành công\"")
    void UTC038_changeSemesterRange_openEnded_returnUpdated() throws Exception {
        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK1_ID, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).changeSemesterRange(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK1_ID);
        assertThat(captor.getValue().getToSemesterId()).isNull();
    }

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "changeSemesterRange", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 starts before Học kỳ 2 năm học 2025-2026",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 2 năm học 2025-2026, toSemesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "HTTP 400, code 3124",
            exception = "\"Đến kỳ\" không được bắt đầu trước \"Từ kỳ\"")
    void UTC039_changeSemesterRange_toBeforeFrom_returnRangeInvalid() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID))
                .given(evaluationTemplateService)
                .changeSemesterRange(eq(TEMPLATE_ID), any(EvaluationTemplateSemesterRangeRequest.class));

        expectError(mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK2_ID, HK1_ID)))),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID);

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).changeSemesterRange(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK2_ID);
        assertThat(captor.getValue().getToSemesterId()).isEqualTo(HK1_ID);
    }

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "changeSemesterRange", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 already has evaluation sheets using this rubric",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"\n" +
                    "request = {fromSemesterId: Học kỳ 2 năm học 2025-2026, toSemesterId: null}",
            returns = "HTTP 409, code 3126, message names the excluded semester",
            exception = "Không thể bỏ học kỳ đã có phiếu chấm ra khỏi khoảng áp dụng của rubric: " +
                    "Học kỳ 1 năm học 2025-2026")
    void UTC040_changeSemesterRange_excludeSemesterWithSheets_returnHasSheetsExcluded() throws Exception {
        String message = ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED.getMessage() + ": " + HK1_NAME;
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED, message))
                .given(evaluationTemplateService)
                .changeSemesterRange(eq(TEMPLATE_ID), any(EvaluationTemplateSemesterRangeRequest.class));

        expectError(mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(rangeRequest(HK2_ID, null)))),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED, message);

        ArgumentCaptor<EvaluationTemplateSemesterRangeRequest> captor =
                ArgumentCaptor.forClass(EvaluationTemplateSemesterRangeRequest.class);
        verify(evaluationTemplateService).changeSemesterRange(eq(TEMPLATE_ID), captor.capture());
        assertThat(captor.getValue().getFromSemesterId()).isEqualTo(HK2_ID);
        assertThat(captor.getValue().getToSemesterId()).isNull();
    }

    // ===== cancelApply =====

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC041", method = "cancelApply", type = Type.NORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is active and has no evaluation sheets",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 200, code 1000, message \"Hủy áp dụng thành công\"")
    void UTC041_cancelApply_activeWithoutSheets_returnCancelled() throws Exception {
        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", TEMPLATE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Hủy áp dụng thành công"));

        verify(evaluationTemplateService).cancelApply(eq(TEMPLATE_ID));
    }

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC042", method = "cancelApply", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is active and already used by evaluation sheets",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 409, code 3106",
            exception = "Rubric đã có phiếu chấm sử dụng, không thể thay đổi")
    void UTC042_cancelApply_hasSheets_returnHasSheets() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS))
                .given(evaluationTemplateService).cancelApply(TEMPLATE_ID);

        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS);

        verify(evaluationTemplateService).cancelApply(eq(TEMPLATE_ID));
    }

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC043", method = "cancelApply", type = Type.ABNORMAL,
            precondition = "Rubric \"Rubric phiếu hướng dẫn 2025\" is still a draft",
            input = "publicId = rubric \"Rubric phiếu hướng dẫn 2025\"",
            returns = "HTTP 409, code 3127",
            exception = "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng")
    void UTC043_cancelApply_draftTemplate_returnNotAppliedStatus() throws Exception {
        willThrow(new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS))
                .given(evaluationTemplateService).cancelApply(TEMPLATE_ID);

        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", TEMPLATE_ID)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);

        verify(evaluationTemplateService).cancelApply(eq(TEMPLATE_ID));
    }

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC044", method = "cancelApply", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            returns = "HTTP 400, code 1006, the rubric is not changed",
            exception = "Yêu cầu không hợp lệ")
    void UTC044_cancelApply_publicIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(evaluationTemplateService);
    }
}
