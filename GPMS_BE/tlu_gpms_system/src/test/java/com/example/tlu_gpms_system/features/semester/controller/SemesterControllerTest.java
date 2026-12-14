package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterEvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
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
class SemesterControllerTest {

    // Học kỳ 1 năm học 2026-2027
    private static final UUID SEMESTER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-333333333333");
    private static final String SEMESTER_NAME = "Học kỳ 1 năm học 2026-2027";
    private static final String TEMPLATE_NAME = "Rubric phiếu hướng dẫn 2026";

    private static final String MSG_UPDATE_CONFIG = "Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng";
    private static final String MSG_UPDATE = "Cập nhật thời gian học kỳ thành công";
    private static final String MSG_SYNC = "Đồng bộ học kỳ thành công";

    private static final String FULL_CONFIG_BODY = "{\"term1StartMonth\": 9, \"term1StartDay\": 1, \"term1EndMonth\": 1, \"term1EndDay\": 15, "
            + "\"term2StartMonth\": 2, \"term2StartDay\": 1, \"term2EndMonth\": 6, \"term2EndDay\": 30}";

    private static final String FULL_UPDATE_BODY = "{\"name\": \"Học kỳ 1 năm học 2026-2027\", \"academicYear\": \"2026-2027\", "
            + "\"term\": \"Học kỳ 1\", \"startDate\": \"2026-09-01\", \"endDate\": \"2027-01-15\", \"applyToFutureSemesters\": true}";

    @Mock
    SemesterService semesterService;

    @InjectMocks
    SemesterController semesterController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(semesterController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private SemesterResponse semester() {
        return SemesterResponse.builder()
                .id(SEMESTER_ID).publicId(SEMESTER_ID).name(SEMESTER_NAME)
                .academicYear("2026-2027").term("Học kỳ 1")
                .startDate(LocalDate.of(2026, 9, 1)).endDate(LocalDate.of(2027, 1, 15))
                .status("Đang diễn ra").statusCode(SemesterStatus.ONGOING).build();
    }

    private PageResponse<SemesterResponse> semesterPage() {
        return PageResponse.<SemesterResponse>builder()
                .totalElements(1).totalPages(1).page(0).size(10).content(List.of(semester())).build();
    }

    private SemesterConfigResponse config() {
        return SemesterConfigResponse.builder()
                .term1StartMonth(9).term1StartDay(1).term1EndMonth(1).term1EndDay(15)
                .term2StartMonth(2).term2StartDay(1).term2EndMonth(6).term2EndDay(30)
                .build();
    }

    // Kiểm tra trang, số dòng, cột và chiều sắp xếp controller dựng ra
    private void assertPageable(Pageable pageable, int page, int size, String sortField, Sort.Direction direction) {
        assertThat(pageable.getPageNumber()).isEqualTo(page);
        assertThat(pageable.getPageSize()).isEqualTo(size);
        Sort.Order order = pageable.getSort().getOrderFor(sortField);
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(direction);
        assertThat(pageable.getSort().stream().count()).isEqualTo(1);
    }

    private Pageable capturedPageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(semesterService).getAll(isNull(), isNull(), captor.capture());
        return captor.getValue();
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions putJson(String url, String body) throws Exception {
        return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private SemesterConfigRequest capturedConfig() {
        ArgumentCaptor<SemesterConfigRequest> captor = ArgumentCaptor.forClass(SemesterConfigRequest.class);
        verify(semesterService).updateSemesterConfig(captor.capture());
        return captor.getValue();
    }

    private SemesterRequest capturedUpdate() {
        ArgumentCaptor<SemesterRequest> captor = ArgumentCaptor.forClass(SemesterRequest.class);
        verify(semesterService).update(eq(SEMESTER_ID), captor.capture());
        return captor.getValue();
    }

    // ===== getAll =====

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Học kỳ 1 năm học 2026-2027, which is in progress",
            input = "keyword = \"2026\"\n" +
                    "status = \"ONGOING\"\n" +
                    "page = 0\n" +
                    "size = 10\n" +
                    "sortBy = \"name\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, returns 1 semester on page 0 with 10 records per page, sorted by name in ascending order")
    void UTC001_getAll_allParams_returnPage() throws Exception {
        given(semesterService.getAll(eq("2026"), eq("ONGOING"), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester")
                        .param("keyword", "2026")
                        .param("status", "ONGOING")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "name")
                        .param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value(SEMESTER_NAME));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(semesterService).getAll(eq("2026"), eq("ONGOING"), captor.capture());
        assertPageable(captor.getValue(), 0, 10, "name", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, no filter applied, page 0 with 10 records per page, latest start date first")
    void UTC002_getAll_noParams_useDefaults() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        assertPageable(capturedPageable(), 0, 10, "startDate", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"endDate\"\n" +
                    "sortDir = \"asc\"",
            returns = "HTTP 200, code 1000, semesters sorted by end date in ascending order via /semesters")
    void UTC003_getAll_sortByEndDateAsc_returnPage() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semesters")
                        .param("sortBy", "endDate")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedPageable(), 0, 10, "endDate", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"password\"\n" +
                    "sortDir = \"xyz\"",
            returns = "HTTP 200, code 1000, an unsupported sort is ignored and the latest start date is shown first")
    void UTC004_getAll_unsupportedSort_fallBackToStartDateDesc() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester")
                        .param("sortBy", "password")
                        .param("sortDir", "xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedPageable(), 0, 10, "startDate", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAll", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = \"abc\"\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC005_getAll_pageNotNumber_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/semester").param("page", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterService);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAll", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = 0\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC006_getAll_sizeZero_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/semester").param("size", "0")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterService);
    }

    // ===== getCurrent =====

    // getCurrent()
    @Test
    @UnitTestCase(id = "UTC007", method = "getCurrent", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2026-2027 is in progress",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns \"Học kỳ 1 năm học 2026-2027\" marked as in progress")
    void UTC007_getCurrent_ongoing_returnSemester() throws Exception {
        given(semesterService.getCurrentSemester()).willReturn(semester());

        mockMvc.perform(get("/semester/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(SEMESTER_NAME))
                .andExpect(jsonPath("$.data.statusCode").value("ONGOING"))
                .andExpect(jsonPath("$.data.isOngoing").value(true));

        verify(semesterService).getCurrentSemester();
    }

    // getCurrent()
    @Test
    @UnitTestCase(id = "UTC008", method = "getCurrent", type = Type.ABNORMAL,
            precondition = "No semester is currently in progress",
            input = "N/A",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC008_getCurrent_noOngoing_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND)).given(semesterService).getCurrentSemester();

        expectError(mockMvc.perform(get("/semesters/current")), ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verify(semesterService).getCurrentSemester();
    }

    // ===== getConfig =====

    // getConfig()
    @Test
    @UnitTestCase(id = "UTC009", method = "getConfig", type = Type.NORMAL,
            precondition = "Term 1 runs from 1 September to 15 January and term 2 from 1 February to 30 June",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns the time frame of both terms")
    void UTC009_getConfig_returnConfig() throws Exception {
        given(semesterService.getSemesterConfig()).willReturn(config());

        mockMvc.perform(get("/semester/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.term1StartMonth").value(9))
                .andExpect(jsonPath("$.data.term2EndDay").value(30));

        verify(semesterService).getSemesterConfig();
    }

    // ===== updateConfig =====

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "updateConfig", type = Type.NORMAL,
            input = "request = {term1: 1/9 to 15/1, term2: 1/2 to 30/6}",
            returns = "HTTP 200, code 1000, message \"Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng\", returns the new time frame")
    void UTC010_updateConfig_validRequest_returnSuccess() throws Exception {
        given(semesterService.updateSemesterConfig(any(SemesterConfigRequest.class))).willReturn(config());

        putJson("/semester/config", FULL_CONFIG_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE_CONFIG))
                .andExpect(jsonPath("$.data.term1StartMonth").value(9));

        SemesterConfigRequest request = capturedConfig();
        assertThat(request.getTerm1StartMonth()).isEqualTo(9);
        assertThat(request.getTerm1StartDay()).isEqualTo(1);
        assertThat(request.getTerm1EndMonth()).isEqualTo(1);
        assertThat(request.getTerm1EndDay()).isEqualTo(15);
        assertThat(request.getTerm2StartMonth()).isEqualTo(2);
        assertThat(request.getTerm2StartDay()).isEqualTo(1);
        assertThat(request.getTerm2EndMonth()).isEqualTo(6);
        assertThat(request.getTerm2EndDay()).isEqualTo(30);
    }

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "updateConfig", type = Type.BOUNDARY,
            input = "request = {term1StartMonth: 12, term1EndMonth: 1, term2StartMonth: 1, term2EndMonth: 12, all days not sent}",
            returns = "HTTP 200, code 1000, message \"Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng\" with only the months sent")
    void UTC011_updateConfig_onlyMonthsAtLimits_returnSuccess() throws Exception {
        given(semesterService.updateSemesterConfig(any(SemesterConfigRequest.class))).willReturn(config());

        putJson("/semesters/config",
                "{\"term1StartMonth\": 12, \"term1EndMonth\": 1, \"term2StartMonth\": 1, \"term2EndMonth\": 12}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE_CONFIG));

        SemesterConfigRequest request = capturedConfig();
        assertThat(request.getTerm1StartMonth()).isEqualTo(12);
        assertThat(request.getTerm1EndMonth()).isEqualTo(1);
        assertThat(request.getTerm2StartMonth()).isEqualTo(1);
        assertThat(request.getTerm2EndMonth()).isEqualTo(12);
        assertThat(request.getTerm1StartDay()).isNull();
        assertThat(request.getTerm1EndDay()).isNull();
        assertThat(request.getTerm2StartDay()).isNull();
        assertThat(request.getTerm2EndDay()).isNull();
    }

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "updateConfig", type = Type.ABNORMAL,
            input = "request = {term1StartMonth: 13, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC012_updateConfig_monthAbove12_returnValidationError() throws Exception {
        expectError(putJson("/semester/config", FULL_CONFIG_BODY.replace("\"term1StartMonth\": 9", "\"term1StartMonth\": 13")),
                ErrorCode.SEMESTER_CONFIG_INVALID);

        verifyNoInteractions(semesterService);
    }

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "updateConfig", type = Type.ABNORMAL,
            input = "request = {term2EndMonth: null, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC013_updateConfig_monthMissing_returnValidationError() throws Exception {
        expectError(putJson("/semester/config", FULL_CONFIG_BODY.replace("\"term2EndMonth\": 6, ", "")),
                ErrorCode.SEMESTER_CONFIG_INVALID);

        verifyNoInteractions(semesterService);
    }

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "updateConfig", type = Type.ABNORMAL,
            input = "request = {term1StartDay: 0, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC014_updateConfig_dayZero_returnValidationError() throws Exception {
        expectError(putJson("/semester/config", FULL_CONFIG_BODY.replace("\"term1StartDay\": 1", "\"term1StartDay\": 0")),
                ErrorCode.SEMESTER_CONFIG_INVALID);

        verifyNoInteractions(semesterService);
    }

    // updateConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "updateConfig", type = Type.ABNORMAL,
            input = "request = {term2StartMonth: 2, term2StartDay: 31, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC015_updateConfig_dayNotInMonth_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_CONFIG_INVALID))
                .given(semesterService).updateSemesterConfig(any(SemesterConfigRequest.class));

        expectError(putJson("/semester/config", FULL_CONFIG_BODY.replace("\"term2StartDay\": 1", "\"term2StartDay\": 31")),
                ErrorCode.SEMESTER_CONFIG_INVALID);

        SemesterConfigRequest request = capturedConfig();
        assertThat(request.getTerm2StartMonth()).isEqualTo(2);
        assertThat(request.getTerm2StartDay()).isEqualTo(31);
    }

    // ===== getById =====

    // getById(UUID id)
    @Test
    @UnitTestCase(id = "UTC016", method = "getById", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2026-2027 exists",
            input = "id = Học kỳ 1 năm học 2026-2027",
            returns = "HTTP 200, code 1000, returns \"Học kỳ 1 năm học 2026-2027\" from 01-09-2026 to 15-01-2027")
    void UTC016_getById_existing_returnSemester() throws Exception {
        given(semesterService.getByPublicId(SEMESTER_ID)).willReturn(semester());

        mockMvc.perform(get("/semester/{id}", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(SEMESTER_NAME))
                .andExpect(jsonPath("$.data.startDate").value("01-09-2026"))
                .andExpect(jsonPath("$.data.endDate").value("15-01-2027"));

        verify(semesterService).getByPublicId(eq(SEMESTER_ID));
    }

    // getById(UUID id)
    @Test
    @UnitTestCase(id = "UTC017", method = "getById", type = Type.ABNORMAL,
            precondition = "No semester in the system has the requested identifier",
            input = "id = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC017_getById_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(semesterService).getByPublicId(SEMESTER_ID);

        expectError(mockMvc.perform(get("/semesters/{id}", SEMESTER_ID)), ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterService).getByPublicId(eq(SEMESTER_ID));
    }

    // getById(UUID id)
    @Test
    @UnitTestCase(id = "UTC018", method = "getById", type = Type.ABNORMAL,
            input = "id = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_getById_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/semester/abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterService);
    }

    // ===== update =====

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2026-2027 exists and the new period does not overlap another semester",
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {name: \"Học kỳ 1 năm học 2026-2027\", academicYear: \"2026-2027\", term: \"Học kỳ 1\", startDate: 2026-09-01, endDate: 2027-01-15, applyToFutureSemesters: true}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thời gian học kỳ thành công\"")
    void UTC019_update_validRequest_returnSuccess() throws Exception {
        putJson("/semester/" + SEMESTER_ID, FULL_UPDATE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        SemesterRequest request = capturedUpdate();
        assertThat(request.getName()).isEqualTo(SEMESTER_NAME);
        assertThat(request.getAcademicYear()).isEqualTo("2026-2027");
        assertThat(request.getTerm()).isEqualTo("Học kỳ 1");
        assertThat(request.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(request.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(request.getApplyToFutureSemesters()).isTrue();
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2026-2027 exists and the new period does not overlap another semester",
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {name: null, academicYear: null, term: null, startDate: 2026-09-01, endDate: 2027-01-15, applyToFutureSemesters: null}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thời gian học kỳ thành công\" with only the dates sent")
    void UTC020_update_onlyDates_returnSuccess() throws Exception {
        putJson("/semesters/" + SEMESTER_ID, "{\"startDate\": \"2026-09-01\", \"endDate\": \"2027-01-15\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        SemesterRequest request = capturedUpdate();
        assertThat(request.getName()).isNull();
        assertThat(request.getAcademicYear()).isNull();
        assertThat(request.getTerm()).isNull();
        assertThat(request.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(request.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(request.getApplyToFutureSemesters()).isNull();
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.ABNORMAL,
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {startDate: null, endDate: 2027-01-15}",
            exception = "Ngày bắt đầu không được để trống")
    void UTC021_update_startDateMissing_returnValidationError() throws Exception {
        expectError(putJson("/semester/" + SEMESTER_ID, "{\"endDate\": \"2027-01-15\"}"), ErrorCode.SEMESTER_START_DATE_NULL);

        verifyNoInteractions(semesterService);
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {startDate: 2026-09-01, endDate: null}",
            exception = "Ngày kết thúc không được để trống")
    void UTC022_update_endDateMissing_returnValidationError() throws Exception {
        expectError(putJson("/semester/" + SEMESTER_ID, "{\"startDate\": \"2026-09-01\"}"), ErrorCode.SEMESTER_END_DATE_NULL);

        verifyNoInteractions(semesterService);
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.ABNORMAL,
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {startDate: \"01/09/2026\", endDate: 2027-01-15}",
            exception = "Yêu cầu không hợp lệ")
    void UTC023_update_wrongDateFormat_returnInvalidRequest() throws Exception {
        expectError(putJson("/semester/" + SEMESTER_ID, "{\"startDate\": \"01/09/2026\", \"endDate\": \"2027-01-15\"}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterService);
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "update", type = Type.ABNORMAL,
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {startDate: 2027-01-15, endDate: 2026-09-01}",
            exception = "Ngày bắt đầu phải đứng trước ngày kết thúc")
    void UTC024_update_startAfterEnd_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.INVALID_SEMESTER_DATES))
                .given(semesterService).update(eq(SEMESTER_ID), any(SemesterRequest.class));

        expectError(putJson("/semester/" + SEMESTER_ID, "{\"startDate\": \"2027-01-15\", \"endDate\": \"2026-09-01\"}"),
                ErrorCode.INVALID_SEMESTER_DATES);

        SemesterRequest request = capturedUpdate();
        assertThat(request.getStartDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(request.getEndDate()).isEqualTo(LocalDate.of(2026, 9, 1));
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "update", type = Type.ABNORMAL,
            precondition = "The period 2026-09-01 to 2027-01-15 overlaps another semester",
            input = "id = Học kỳ 1 năm học 2026-2027\n" +
                    "request = {startDate: 2026-09-01, endDate: 2027-01-15, other fields valid}",
            exception = "Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác")
    void UTC025_update_overlap_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_DATE_OVERLAP))
                .given(semesterService).update(eq(SEMESTER_ID), any(SemesterRequest.class));

        expectError(putJson("/semester/" + SEMESTER_ID, FULL_UPDATE_BODY), ErrorCode.SEMESTER_DATE_OVERLAP);

        SemesterRequest request = capturedUpdate();
        assertThat(request.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(request.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 15));
    }

    // update(UUID id, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "update", type = Type.ABNORMAL,
            precondition = "No semester in the system has the requested identifier",
            input = "id = non-existent semester identifier\n" +
                    "request = {startDate: 2026-09-01, endDate: 2027-01-15, other fields valid}",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC026_update_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(semesterService).update(eq(SEMESTER_ID), any(SemesterRequest.class));

        expectError(putJson("/semester/" + SEMESTER_ID, FULL_UPDATE_BODY), ErrorCode.SEMESTER_NOT_FOUND);

        SemesterRequest request = capturedUpdate();
        assertThat(request.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(request.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 15));
    }

    // ===== getEvaluationTemplates =====

    // getEvaluationTemplates(UUID id)
    @Test
    @UnitTestCase(id = "UTC027", method = "getEvaluationTemplates", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2026-2027 uses \"Rubric phiếu hướng dẫn 2026\" for the advisor form",
            input = "id = Học kỳ 1 năm học 2026-2027",
            returns = "HTTP 200, code 1000, returns 1 rubric \"Rubric phiếu hướng dẫn 2026\" for the advisor form")
    void UTC027_getEvaluationTemplates_hasTemplate_returnList() throws Exception {
        given(semesterService.getEvaluationTemplates(SEMESTER_ID)).willReturn(List.of(
                SemesterEvaluationTemplateResponse.builder()
                        .evaluationType(EvaluationType.ADVISOR).templateName(TEMPLATE_NAME).build()));

        mockMvc.perform(get("/semester/{id}/evaluation-template", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].evaluationType").value("ADVISOR"))
                .andExpect(jsonPath("$.data[0].templateName").value(TEMPLATE_NAME));

        verify(semesterService).getEvaluationTemplates(eq(SEMESTER_ID));
    }

    // getEvaluationTemplates(UUID id)
    @Test
    @UnitTestCase(id = "UTC028", method = "getEvaluationTemplates", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2026-2027 has no rubric yet",
            input = "id = Học kỳ 1 năm học 2026-2027",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC028_getEvaluationTemplates_noTemplate_returnEmptyList() throws Exception {
        given(semesterService.getEvaluationTemplates(SEMESTER_ID)).willReturn(List.of());

        mockMvc.perform(get("/semester/{id}/evaluation-template", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(semesterService).getEvaluationTemplates(eq(SEMESTER_ID));
    }

    // getEvaluationTemplates(UUID id)
    @Test
    @UnitTestCase(id = "UTC029", method = "getEvaluationTemplates", type = Type.ABNORMAL,
            precondition = "No semester in the system has the requested identifier",
            input = "id = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC029_getEvaluationTemplates_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(semesterService).getEvaluationTemplates(SEMESTER_ID);

        expectError(mockMvc.perform(get("/semester/{id}/evaluation-template", SEMESTER_ID)), ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterService).getEvaluationTemplates(eq(SEMESTER_ID));
    }

    // ===== sync =====

    // sync()
    @Test
    @UnitTestCase(id = "UTC030", method = "sync", type = Type.NORMAL,
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Đồng bộ học kỳ thành công\"")
    void UTC030_sync_returnSuccess() throws Exception {
        mockMvc.perform(post("/semester/sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SYNC));

        verify(semesterService).autoSyncSemesters();
    }

    // sync()
    @Test
    @UnitTestCase(id = "UTC031", method = "sync", type = Type.BOUNDARY,
            input = "N/A (called via /semesters/sync)",
            returns = "HTTP 200, code 1000, message \"Đồng bộ học kỳ thành công\"")
    void UTC031_sync_pluralPath_returnSuccess() throws Exception {
        mockMvc.perform(post("/semesters/sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SYNC));

        verify(semesterService).autoSyncSemesters();
    }

    // ===== Bổ sung case để phủ đủ nhánh sắp xếp và phân trang =====

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC032", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"status\"\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, semesters sorted by status in descending order")
    void UTC032_getAll_sortByStatus_returnPage() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester").param("sortBy", "status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedPageable(), 0, 10, "status", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC033", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"createdAt\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, semesters sorted by creation time in ascending order")
    void UTC033_getAll_sortByCreatedAtAsc_returnPage() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester").param("sortBy", "createdAt").param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedPageable(), 0, 10, "createdAt", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC034", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Học kỳ 1 năm học 2026-2027",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"id\"\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, semesters sorted by identifier in descending order")
    void UTC034_getAll_sortById_returnPage() throws Exception {
        given(semesterService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(semesterPage());

        mockMvc.perform(get("/semester").param("sortBy", "id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedPageable(), 0, 10, "id", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC035", method = "getAll", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = -1\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC035_getAll_negativePage_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/semester").param("page", "-1")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterService);
    }
}
