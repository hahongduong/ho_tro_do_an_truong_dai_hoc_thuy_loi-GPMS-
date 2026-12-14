package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorControllerTest {

    // Học kỳ 1 năm học 2025-2026 và một học kỳ khác (dùng cho case ưu tiên nguồn học kỳ)
    private static final String SEMESTER_ID = "0190a1b2-c3d4-7e5f-8a9b-111111111111";
    private static final String OTHER_SEMESTER_ID = "0190a1b2-c3d4-7e5f-8a9b-333333333333";
    private static final String MAJOR_ID = "0190a1b2-c3d4-7e5f-8a9b-222222222222";
    private static final String ADVISOR_ID = "0190a1b2-c3d4-7e5f-8a9b-444444444444";

    private static final String TEACHER_ID = "15";
    private static final String TEACHER_NAME = "Trần Quốc Bảo";
    private static final String XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final String MSG_LIST = "Lấy danh sách giáo viên hướng dẫn trong kỳ thành công";
    private static final String MSG_ASSIGN = "Cấu hình danh sách giáo viên hướng dẫn thành công";
    private static final String MSG_FINALIZE = "Chốt danh sách giảng viên hướng dẫn thành công";
    private static final String MSG_IMPORT = "Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất";
    private static final String MSG_GET_QUOTAS = "Lấy thiết lập hạn mức theo chức danh thành công";
    private static final String MSG_SAVE_QUOTAS = "Lưu thiết lập hạn mức theo chức danh thành công";
    private static final String MSG_UPDATE_QUOTA = "Cập nhật hạn mức hướng dẫn cho giáo viên thành công";
    private static final String MSG_REMOVE = "Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công";

    @Mock
    AdvisorService advisorService;

    @Mock
    AdvisorAssignmentService advisorAssignmentService;

    @InjectMocks
    AdvisorController advisorController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(advisorController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private SemesterAdvisorResponse advisor(int maxStudents) {
        return SemesterAdvisorResponse.builder()
                .teacherId(15L)
                .teacherCode("GV001")
                .name(TEACHER_NAME)
                .academicTitle("TS.")
                .fullNameWithTitle("TS. " + TEACHER_NAME)
                .maxStudents(maxStudents)
                .currentStudents(0)
                .build();
    }

    private List<AdvisorTitleQuotaDTO> fourTitleQuotas() {
        return List.of(
                AdvisorTitleQuotaDTO.builder().academicTitleId(1L).titleCode("MASTER").academicTitle("ThS.").internalQuota(5).externalQuota(3).build(),
                AdvisorTitleQuotaDTO.builder().academicTitleId(2L).titleCode("DOCTOR").academicTitle("TS.").internalQuota(7).externalQuota(4).build(),
                AdvisorTitleQuotaDTO.builder().academicTitleId(3L).titleCode("ASSOCIATE_PROFESSOR").academicTitle("PGS.TS.").internalQuota(8).externalQuota(5).build(),
                AdvisorTitleQuotaDTO.builder().academicTitleId(4L).titleCode("PROFESSOR").academicTitle("GS.TS.").internalQuota(10).externalQuota(5).build());
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private AssignAdvisorsRequest capturedAssignRequest(String expectedSemesterId) {
        ArgumentCaptor<AssignAdvisorsRequest> captor = ArgumentCaptor.forClass(AssignAdvisorsRequest.class);
        verify(advisorService).assignAdvisors(eq(expectedSemesterId), captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<AdvisorTitleQuotaDTO> capturedSavedQuotas(String expectedSemesterId, String expectedMajorId) {
        ArgumentCaptor<List<AdvisorTitleQuotaDTO>> captor = ArgumentCaptor.forClass(List.class);
        verify(advisorService).saveAdvisorTitleQuotas(eq(expectedSemesterId), eq(expectedMajorId), captor.capture());
        return captor.getValue();
    }

    // ===== getAssignedAdvisors =====

    // getAssignedAdvisors(String pathSemesterId, String paramSemesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "keyword = \"Bảo\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giáo viên hướng dẫn trong kỳ thành công\", returns 1 supervisor")
    void UTC001_getAssignedAdvisors_semesterInPath_returnList() throws Exception {
        given(advisorService.getAssignedAdvisors(SEMESTER_ID, "Bảo")).willReturn(List.of(advisor(5)));

        mockMvc.perform(get("/semesters/{semesterId}/advisors", SEMESTER_ID).param("keyword", "Bảo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_LIST))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value(TEACHER_NAME));

        verify(advisorService).getAssignedAdvisors(eq(SEMESTER_ID), eq("Bảo"));
    }

    // getAssignedAdvisors(String pathSemesterId, String paramSemesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns the supervisors of the semester given in the query")
    void UTC002_getAssignedAdvisors_semesterInQuery_returnList() throws Exception {
        given(advisorService.getAssignedAdvisors(SEMESTER_ID, null)).willReturn(List.of(advisor(5)));

        mockMvc.perform(get("/api/advisors").param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].name").value(TEACHER_NAME));

        verify(advisorService).getAssignedAdvisors(eq(SEMESTER_ID), isNull());
    }

    // getAssignedAdvisors(String pathSemesterId, String paramSemesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAssignedAdvisors", type = Type.BOUNDARY,
            precondition = "The current semester has no supervisors yet",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC003_getAssignedAdvisors_noParams_returnEmptyList() throws Exception {
        given(advisorService.getAssignedAdvisors(null, null)).willReturn(List.of());

        mockMvc.perform(get("/api/advisors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(advisorService).getAssignedAdvisors(isNull(), isNull());
    }

    // getAssignedAdvisors(String pathSemesterId, String paramSemesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAssignedAdvisors", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "pathSemesterId = non-existent semester identifier\n" +
                    "paramSemesterId = null\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC004_getAssignedAdvisors_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(advisorService).getAssignedAdvisors(SEMESTER_ID, null);

        expectError(mockMvc.perform(get("/semesters/{semesterId}/advisors", SEMESTER_ID)), ErrorCode.SEMESTER_NOT_FOUND);

        verify(advisorService).getAssignedAdvisors(eq(SEMESTER_ID), isNull());
    }

    // ===== getImportTemplate =====

    // getImportTemplate()
    @Test
    @UnitTestCase(id = "UTC005", method = "getImportTemplate", type = Type.NORMAL,
            input = "N/A",
            returns = "HTTP 200, the Excel template file mau_import_gvhd.xlsx is downloaded")
    void UTC005_getImportTemplate_apiUrl_returnXlsxFile() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/advisors/import/template"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, XLSX_TYPE))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment").contains("mau_import_gvhd.xlsx");
        byte[] body = result.getResponse().getContentAsByteArray();
        // File .xlsx là file zip, bắt đầu bằng 2 byte "PK"
        assertThat(new String(body, 0, 2)).isEqualTo("PK");
        verifyNoInteractions(advisorService);
    }

    // getImportTemplate()
    @Test
    @UnitTestCase(id = "UTC006", method = "getImportTemplate", type = Type.NORMAL,
            input = "N/A",
            returns = "HTTP 200, the same template file mau_import_gvhd.xlsx is downloaded from the semester screen")
    void UTC006_getImportTemplate_semesterUrl_returnXlsxFile() throws Exception {
        MvcResult result = mockMvc.perform(get("/semesters/{semesterId}/advisors/import/template", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, XLSX_TYPE))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment").contains("mau_import_gvhd.xlsx");
        assertThat(new String(result.getResponse().getContentAsByteArray(), 0, 2)).isEqualTo("PK");
        verifyNoInteractions(advisorService);
    }

    // ===== exportAdvisors =====

    // exportAdvisors(String pathSemesterId, String paramSemesterId, String keyword, String department, String unitType, String status)
    @Test
    @UnitTestCase(id = "UTC007", method = "exportAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has supervisors of Kỹ thuật phần mềm",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "keyword = \"Bảo\"\n" +
                    "department = \"Kỹ thuật phần mềm\"\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "status = \"ACTIVE\"",
            returns = "HTTP 200, the file danh_sach_gvhd_<semester>.xlsx is downloaded")
    void UTC007_exportAdvisors_allFilters_returnFile() throws Exception {
        byte[] file = "PK-danh-sach".getBytes();
        given(advisorService.exportSupervisors(SEMESTER_ID, "Bảo", "Kỹ thuật phần mềm", "INTERNAL", "ACTIVE")).willReturn(file);

        MvcResult result = mockMvc.perform(get("/semesters/{semesterId}/advisors/export", SEMESTER_ID)
                        .param("keyword", "Bảo")
                        .param("department", "Kỹ thuật phần mềm")
                        .param("unitType", "INTERNAL")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, XLSX_TYPE))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment").contains("danh_sach_gvhd_" + SEMESTER_ID + ".xlsx");
        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(file);
        verify(advisorService).exportSupervisors(eq(SEMESTER_ID), eq("Bảo"), eq("Kỹ thuật phần mềm"), eq("INTERNAL"), eq("ACTIVE"));
    }

    // exportAdvisors(String pathSemesterId, String paramSemesterId, String keyword, String department, String unitType, String status)
    @Test
    @UnitTestCase(id = "UTC008", method = "exportAdvisors", type = Type.BOUNDARY,
            precondition = "The current semester has supervisors",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "keyword = null\n" +
                    "department = null\n" +
                    "unitType = null\n" +
                    "status = null",
            returns = "HTTP 200, the file danh_sach_gvhd_hoc_ky.xlsx is downloaded with no filter applied")
    void UTC008_exportAdvisors_noParams_returnDefaultFileName() throws Exception {
        byte[] file = "PK-danh-sach".getBytes();
        given(advisorService.exportSupervisors(null, null, null, null, null)).willReturn(file);

        MvcResult result = mockMvc.perform(get("/api/advisors/export"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .contains("danh_sach_gvhd_hoc_ky.xlsx");
        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(file);
        verify(advisorService).exportSupervisors(isNull(), isNull(), isNull(), isNull(), isNull());
    }

    // exportAdvisors(String pathSemesterId, String paramSemesterId, String keyword, String department, String unitType, String status)
    @Test
    @UnitTestCase(id = "UTC009", method = "exportAdvisors", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = non-existent semester identifier\n" +
                    "keyword = null\n" +
                    "department = null\n" +
                    "unitType = null\n" +
                    "status = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC009_exportAdvisors_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(advisorService).exportSupervisors(SEMESTER_ID, null, null, null, null);

        expectError(mockMvc.perform(get("/api/advisors/export").param("semesterId", SEMESTER_ID)), ErrorCode.SEMESTER_NOT_FOUND);

        verify(advisorService).exportSupervisors(eq(SEMESTER_ID), isNull(), isNull(), isNull(), isNull());
    }

    // ===== assignAdvisors =====

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Lecturers with numbers 1 and 2 are active; Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: [1, 2], maxStudentsPerTeacher: 5}",
            returns = "HTTP 200, code 1000, message \"Cấu hình danh sách giáo viên hướng dẫn thành công\"")
    void UTC010_assignAdvisors_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1, 2], \"maxStudentsPerTeacher\": 5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ASSIGN));

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L, 2L);
        assertThat(request.getMaxStudentsPerTeacher()).isEqualTo(5);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Lecturers with numbers 1 and 2 are active; Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: [1, 2], semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "HTTP 200, code 1000, message \"Cấu hình danh sách giáo viên hướng dẫn thành công\", the semester in the request body is used")
    void UTC011_assignAdvisors_semesterOnlyInBody_useBodySemester() throws Exception {
        mockMvc.perform(post("/api/advisors/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1, 2], \"semesterId\": \"" + SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ASSIGN));

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L, 2L);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Lecturers with numbers 1 and 2 are active; Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "request = {teacherIds: [1, 2], semesterId: another semester}",
            returns = "HTTP 200, code 1000, the semester in the query takes priority over the one in the request body")
    void UTC012_assignAdvisors_semesterInQueryAndBody_preferQuery() throws Exception {
        mockMvc.perform(post("/api/advisors/assign")
                        .param("semesterId", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1, 2], \"semesterId\": \"" + OTHER_SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L, 2L);
        assertThat(request.getSemesterId()).isEqualTo(OTHER_SEMESTER_ID);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "assignAdvisors", type = Type.BOUNDARY,
            precondition = "Lecturer number 1 is active; Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: [1]}",
            returns = "HTTP 200, code 1000, message \"Cấu hình danh sách giáo viên hướng dẫn thành công\"")
    void UTC013_assignAdvisors_singleTeacher_returnSuccess() throws Exception {
        mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ASSIGN));

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "assignAdvisors", type = Type.ABNORMAL,
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: []}",
            exception = "Danh sách giáo viên không được để trống")
    void UTC014_assignAdvisors_emptyTeacherList_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": []}")),
                ErrorCode.TEACHER_LIST_EMPTY);

        verifyNoInteractions(advisorService);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "assignAdvisors", type = Type.ABNORMAL,
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: null, maxStudentsPerTeacher: 5}",
            exception = "Danh sách giáo viên không được để trống")
    void UTC015_assignAdvisors_teacherListMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudentsPerTeacher\": 5}")),
                ErrorCode.TEACHER_LIST_EMPTY);

        verifyNoInteractions(advisorService);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "The account of lecturer number 2 is locked",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: [1, 2]}",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC016_assignAdvisors_teacherInactive_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE))
                .given(advisorService).assignAdvisors(eq(SEMESTER_ID), any(AssignAdvisorsRequest.class));

        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1, 2]}")),
                ErrorCode.TEACHER_ACCOUNT_INACTIVE);

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L, 2L);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is no longer in progress",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = {teacherIds: [1, 2]}",
            exception = "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra")
    void UTC017_assignAdvisors_semesterNotEditable_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_EDITABLE))
                .given(advisorService).assignAdvisors(eq(SEMESTER_ID), any(AssignAdvisorsRequest.class));

        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherIds\": [1, 2]}")),
                ErrorCode.SEMESTER_NOT_EDITABLE);

        AssignAdvisorsRequest request = capturedAssignRequest(SEMESTER_ID);
        assertThat(request.getTeacherIds()).containsExactly(1L, 2L);
    }

    // assignAdvisors(String pathSemesterId, String paramSemesterId, AssignAdvisorsRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "assignAdvisors", type = Type.ABNORMAL,
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_assignAdvisors_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(advisorService);
    }

    // ===== finalizeAdvisors =====

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC019", method = "finalizeAdvisors", type = Type.NORMAL,
            precondition = "All students in Học kỳ 1 năm học 2025-2026 have a supervisor",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "payload = null",
            returns = "HTTP 200, code 1000, message \"Chốt danh sách giảng viên hướng dẫn thành công\"")
    void UTC019_finalizeAdvisors_semesterInPath_returnSuccess() throws Exception {
        mockMvc.perform(post("/semesters/{semesterId}/advisors/finalize", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_FINALIZE));

        verify(advisorAssignmentService).finalizeSupervisors(eq(SEMESTER_ID));
    }

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC020", method = "finalizeAdvisors", type = Type.NORMAL,
            precondition = "All students in Học kỳ 1 năm học 2025-2026 have a supervisor",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "payload = {semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "HTTP 200, code 1000, message \"Chốt danh sách giảng viên hướng dẫn thành công\", the semester in the request body is used")
    void UTC020_finalizeAdvisors_semesterInBody_useBodySemester() throws Exception {
        mockMvc.perform(post("/api/advisors/finalize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_FINALIZE));

        verify(advisorAssignmentService).finalizeSupervisors(eq(SEMESTER_ID));
    }

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC021", method = "finalizeAdvisors", type = Type.BOUNDARY,
            precondition = "All students in the current semester have a supervisor",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "payload = no request body sent",
            returns = "HTTP 200, code 1000, message \"Chốt danh sách giảng viên hướng dẫn thành công\" for the current semester")
    void UTC021_finalizeAdvisors_noSemester_useCurrentSemester() throws Exception {
        mockMvc.perform(post("/api/advisors/finalize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_FINALIZE));

        // Không chọn học kỳ -> chuyển null xuống để service dùng kỳ hiện tại
        verify(advisorAssignmentService).finalizeSupervisors(isNull());
    }

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC022", method = "finalizeAdvisors", type = Type.ABNORMAL,
            precondition = "Some students in Học kỳ 1 năm học 2025-2026 still have no supervisor",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "payload = null",
            exception = "Vẫn còn sinh viên chưa có giảng viên hướng dẫn, không thể chốt danh sách")
    void UTC022_finalizeAdvisors_unassignedStudents_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.UNASSIGNED_STUDENTS_REMAIN))
                .given(advisorAssignmentService).finalizeSupervisors(SEMESTER_ID);

        expectError(mockMvc.perform(post("/semesters/{semesterId}/advisors/finalize", SEMESTER_ID)),
                ErrorCode.UNASSIGNED_STUDENTS_REMAIN);

        verify(advisorAssignmentService).finalizeSupervisors(eq(SEMESTER_ID));
    }

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC023", method = "finalizeAdvisors", type = Type.BOUNDARY,
            precondition = "All students in the current semester have a supervisor",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "payload = {semesterId: null}",
            returns = "HTTP 200, code 1000, no semester is chosen so the current semester is finalized")
    void UTC023_finalizeAdvisors_bodySemesterNull_passNoSemester() throws Exception {
        mockMvc.perform(post("/api/advisors/finalize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        // Theo nghiệp vụ: semesterId null trong body nghĩa là không chọn học kỳ -> service phải nhận null
        verify(advisorAssignmentService).finalizeSupervisors(isNull());
    }

    // ===== importAdvisorsExcel =====

    // importAdvisorsExcel(String pathSemesterId, String paramSemesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC024", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "The uploaded file has 2 rows: row 2 lecturer baotq@tlu.edu.vn is valid; row 3 lecturer maitt@tlu.edu.vn has no academic title",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "file = .xlsx file \"ds_gvhd.xlsx\"",
            returns = "HTTP 200, code 1000, message \"Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất\", 1 row succeeded and 1 row failed",
            log = "Row 3: \"Học hàm, học vị không được để trống\"")
    void UTC024_importAdvisorsExcel_validXlsx_returnResult() throws Exception {
        TeacherImportResponse importResponse = TeacherImportResponse.builder()
                .totalRows(2).successCount(1).skippedCount(0).failedCount(1)
                .errors(List.of(TeacherImportRowResult.builder()
                        .rowNumber(3).email("maitt@tlu.edu.vn").reason("Học hàm, học vị không được để trống").build()))
                .build();
        given(advisorService.importAdvisorsExcel(eq(SEMESTER_ID), any(MultipartFile.class))).willReturn(importResponse);
        MockMultipartFile file = new MockMultipartFile("file", "ds_gvhd.xlsx", XLSX_TYPE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/semesters/{semesterId}/advisors/import-excel", SEMESTER_ID).file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_IMPORT))
                .andExpect(jsonPath("$.data.successCount").value(1))
                .andExpect(jsonPath("$.data.failedCount").value(1))
                .andExpect(jsonPath("$.data.errors[0].rowNumber").value(3))
                .andExpect(jsonPath("$.data.errors[0].reason").value("Học hàm, học vị không được để trống"));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(advisorService).importAdvisorsExcel(eq(SEMESTER_ID), captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("ds_gvhd.xlsx");
    }

    // importAdvisorsExcel(String pathSemesterId, String paramSemesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC025", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "The uploaded file has 1 valid lecturer row",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "file = .xlsx file \"ds_gvhd.xlsx\"",
            returns = "HTTP 200, code 1000, message \"Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất\" for the semester given in the query")
    void UTC025_importAdvisorsExcel_semesterInQuery_returnResult() throws Exception {
        given(advisorService.importAdvisorsExcel(eq(SEMESTER_ID), any(MultipartFile.class)))
                .willReturn(TeacherImportResponse.builder().totalRows(1).successCount(1).build());
        MockMultipartFile file = new MockMultipartFile("file", "ds_gvhd.xlsx", XLSX_TYPE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/advisors/import-excel").file(file).param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_IMPORT))
                .andExpect(jsonPath("$.data.successCount").value(1));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(advisorService).importAdvisorsExcel(eq(SEMESTER_ID), captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("ds_gvhd.xlsx");
    }

    // importAdvisorsExcel(String pathSemesterId, String paramSemesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC026", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "file = not sent",
            exception = "File import không được để trống")
    void UTC026_importAdvisorsExcel_fileMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/semesters/{semesterId}/advisors/import-excel", SEMESTER_ID)),
                ErrorCode.FILE_EMPTY);

        verifyNoInteractions(advisorService);
    }

    // importAdvisorsExcel(String pathSemesterId, String paramSemesterId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC027", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "file = .docx file \"ds_gvhd.docx\"",
            exception = "File import phải có định dạng .xlsx")
    void UTC027_importAdvisorsExcel_docxFile_returnInvalidFormat() throws Exception {
        willThrow(new AppException(ErrorCode.FILE_INVALID_FORMAT))
                .given(advisorService).importAdvisorsExcel(eq(SEMESTER_ID), any(MultipartFile.class));
        MockMultipartFile file = new MockMultipartFile("file", "ds_gvhd.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[]{1, 2, 3});

        expectError(mockMvc.perform(multipart("/semesters/{semesterId}/advisors/import-excel", SEMESTER_ID).file(file)),
                ErrorCode.FILE_INVALID_FORMAT);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(advisorService).importAdvisorsExcel(eq(SEMESTER_ID), captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("ds_gvhd.docx");
    }

    // ===== getAdvisorTitleQuotas =====

    // getAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has quotas for 4 academic titles of Kỹ thuật phần mềm",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "HTTP 200, code 1000, message \"Lấy thiết lập hạn mức theo chức danh thành công\", returns 4 academic titles")
    void UTC028_getAdvisorTitleQuotas_semesterAndMajor_returnQuotas() throws Exception {
        given(advisorService.getAdvisorTitleQuotas(SEMESTER_ID, MAJOR_ID)).willReturn(fourTitleQuotas());

        mockMvc.perform(get("/semesters/{semesterId}/advisor-quotas", SEMESTER_ID).param("majorId", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_GET_QUOTAS))
                .andExpect(jsonPath("$.data.length()").value(4));

        verify(advisorService).getAdvisorTitleQuotas(eq(SEMESTER_ID), eq(MAJOR_ID));
    }

    // getAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "The default quota settings have 4 academic titles",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "majorId = null",
            returns = "HTTP 200, code 1000, returns the default quota settings with no semester or major chosen")
    void UTC029_getAdvisorTitleQuotas_noParams_returnDefaultQuotas() throws Exception {
        given(advisorService.getAdvisorTitleQuotas(null, null)).willReturn(fourTitleQuotas());

        mockMvc.perform(get("/api/advisors/quotas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(4));

        verify(advisorService).getAdvisorTitleQuotas(isNull(), isNull());
    }

    // getAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC030", method = "getAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "Kỹ thuật phần mềm is not a major managed by the current Head of Major",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "majorId = Kỹ thuật phần mềm",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC030_getAdvisorTitleQuotas_majorNotInScope_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE))
                .given(advisorService).getAdvisorTitleQuotas(SEMESTER_ID, MAJOR_ID);

        expectError(mockMvc.perform(get("/semesters/{semesterId}/advisor-quotas", SEMESTER_ID).param("majorId", MAJOR_ID)),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(advisorService).getAdvisorTitleQuotas(eq(SEMESTER_ID), eq(MAJOR_ID));
    }

    // ===== saveAdvisorTitleQuotas =====

    // saveAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId, Object payload)
    @Test
    @UnitTestCase(id = "UTC031", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "payload = [{academicTitleId: 2, internalQuota: 5, externalQuota: 3}]",
            returns = "HTTP 200, code 1000, message \"Lưu thiết lập hạn mức theo chức danh thành công\", quota for TS. is 5 internal and 3 external students")
    void UTC031_saveAdvisorTitleQuotas_listPayload_returnSaved() throws Exception {
        List<AdvisorTitleQuotaDTO> saved = List.of(AdvisorTitleQuotaDTO.builder()
                .academicTitleId(2L).academicTitle("TS.").internalQuota(5).externalQuota(3).build());
        given(advisorService.saveAdvisorTitleQuotas(eq(SEMESTER_ID), eq(MAJOR_ID), anyList())).willReturn(saved);

        mockMvc.perform(put("/semesters/{semesterId}/advisor-quotas", SEMESTER_ID)
                        .param("majorId", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"academicTitleId\": 2, \"internalQuota\": 5, \"externalQuota\": 3}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SAVE_QUOTAS))
                .andExpect(jsonPath("$.data[0].internalQuota").value(5))
                .andExpect(jsonPath("$.data[0].externalQuota").value(3));

        List<AdvisorTitleQuotaDTO> quotas = capturedSavedQuotas(SEMESTER_ID, MAJOR_ID);
        assertThat(quotas).hasSize(1);
        assertThat(quotas.get(0).getAcademicTitleId()).isEqualTo(2L);
        assertThat(quotas.get(0).getInternalQuota()).isEqualTo(5);
        assertThat(quotas.get(0).getExternalQuota()).isEqualTo(3);
    }

    // saveAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId, Object payload)
    @Test
    @UnitTestCase(id = "UTC032", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = null\n" +
                    "payload = {quotas: [{academicTitleId: 2, internalQuota: 5, externalQuota: 3}]}",
            returns = "HTTP 200, code 1000, message \"Lưu thiết lập hạn mức theo chức danh thành công\", quota for TS. is 5 internal and 3 external students")
    void UTC032_saveAdvisorTitleQuotas_wrappedPayload_returnSaved() throws Exception {
        List<AdvisorTitleQuotaDTO> saved = List.of(AdvisorTitleQuotaDTO.builder()
                .academicTitleId(2L).academicTitle("TS.").internalQuota(5).externalQuota(3).build());
        given(advisorService.saveAdvisorTitleQuotas(eq(SEMESTER_ID), isNull(), anyList())).willReturn(saved);

        mockMvc.perform(put("/api/advisors/quotas")
                        .param("semesterId", SEMESTER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotas\": [{\"academicTitleId\": 2, \"internalQuota\": 5, \"externalQuota\": 3}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SAVE_QUOTAS))
                .andExpect(jsonPath("$.data[0].internalQuota").value(5));

        List<AdvisorTitleQuotaDTO> quotas = capturedSavedQuotas(SEMESTER_ID, null);
        assertThat(quotas).hasSize(1);
        assertThat(quotas.get(0).getAcademicTitleId()).isEqualTo(2L);
        assertThat(quotas.get(0).getInternalQuota()).isEqualTo(5);
        assertThat(quotas.get(0).getExternalQuota()).isEqualTo(3);
    }

    // saveAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId, Object payload)
    @Test
    @UnitTestCase(id = "UTC033", method = "saveAdvisorTitleQuotas", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is in progress",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "majorId = null\n" +
                    "payload = no request body sent",
            returns = "HTTP 200, code 1000, message \"Lưu thiết lập hạn mức theo chức danh thành công\", an empty quota list is sent for saving")
    void UTC033_saveAdvisorTitleQuotas_noBody_passEmptyList() throws Exception {
        given(advisorService.saveAdvisorTitleQuotas(eq(SEMESTER_ID), isNull(), anyList())).willReturn(List.of());

        mockMvc.perform(put("/semesters/{semesterId}/advisor-quotas", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SAVE_QUOTAS));

        assertThat(capturedSavedQuotas(SEMESTER_ID, null)).isEmpty();
    }

    // saveAdvisorTitleQuotas(String pathSemesterId, String paramSemesterId, String majorId, Object payload)
    @Test
    @UnitTestCase(id = "UTC034", method = "saveAdvisorTitleQuotas", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has ended",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "payload = [{academicTitleId: 2, internalQuota: 5, externalQuota: 3}]",
            exception = "Học kỳ đã kết thúc, không thể thay đổi hạn mức hướng dẫn")
    void UTC034_saveAdvisorTitleQuotas_semesterCompleted_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_COMPLETED_QUOTA_NOT_EDITABLE))
                .given(advisorService).saveAdvisorTitleQuotas(eq(SEMESTER_ID), eq(MAJOR_ID), anyList());

        expectError(mockMvc.perform(put("/semesters/{semesterId}/advisor-quotas", SEMESTER_ID)
                        .param("majorId", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"academicTitleId\": 2, \"internalQuota\": 5, \"externalQuota\": 3}]")),
                ErrorCode.SEMESTER_COMPLETED_QUOTA_NOT_EDITABLE);

        List<AdvisorTitleQuotaDTO> quotas = capturedSavedQuotas(SEMESTER_ID, MAJOR_ID);
        assertThat(quotas).hasSize(1);
        assertThat(quotas.get(0).getAcademicTitleId()).isEqualTo(2L);
        assertThat(quotas.get(0).getInternalQuota()).isEqualTo(5);
        assertThat(quotas.get(0).getExternalQuota()).isEqualTo(3);
    }

    // ===== updateAdvisorQuota =====

    // updateAdvisorQuota(String pathSemesterId, String paramSemesterId, String teacherId, Object payload)
    @Test
    @UnitTestCase(id = "UTC035", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is a supervisor in Học kỳ 1 năm học 2025-2026 with no students yet",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"\n" +
                    "payload = {maxStudents: 6}",
            returns = "HTTP 200, code 1000, message \"Cập nhật hạn mức hướng dẫn cho giáo viên thành công\", quota is 6 students")
    void UTC035_updateAdvisorQuota_validAmount_returnUpdated() throws Exception {
        given(advisorService.updateAdvisorQuota(SEMESTER_ID, TEACHER_ID, 6)).willReturn(advisor(6));

        mockMvc.perform(put("/semesters/{semesterId}/advisors/{teacherId}/quota", SEMESTER_ID, TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE_QUOTA))
                .andExpect(jsonPath("$.data.maxStudents").value(6));

        verify(advisorService).updateAdvisorQuota(eq(SEMESTER_ID), eq(TEACHER_ID), eq(6));
    }

    // updateAdvisorQuota(String pathSemesterId, String paramSemesterId, String teacherId, Object payload)
    @Test
    @UnitTestCase(id = "UTC036", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is a supervisor in the current semester",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"\n" +
                    "payload = 6",
            returns = "HTTP 200, code 1000, message \"Cập nhật hạn mức hướng dẫn cho giáo viên thành công\", quota is 6 students")
    void UTC036_updateAdvisorQuota_plainNumberPayload_returnUpdated() throws Exception {
        given(advisorService.updateAdvisorQuota(null, TEACHER_ID, 6)).willReturn(advisor(6));

        mockMvc.perform(put("/api/advisors/{teacherId}/quota", TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE_QUOTA))
                .andExpect(jsonPath("$.data.maxStudents").value(6));

        verify(advisorService).updateAdvisorQuota(isNull(), eq(TEACHER_ID), eq(6));
    }

    // updateAdvisorQuota(String pathSemesterId, String paramSemesterId, String teacherId, Object payload)
    @Test
    @UnitTestCase(id = "UTC037", method = "updateAdvisorQuota", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is a supervisor in Học kỳ 1 năm học 2025-2026 with no students yet",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"\n" +
                    "payload = {maxStudents: 0}",
            returns = "HTTP 200, code 1000, message \"Cập nhật hạn mức hướng dẫn cho giáo viên thành công\", quota is 0 students")
    void UTC037_updateAdvisorQuota_zeroAmount_returnUpdated() throws Exception {
        given(advisorService.updateAdvisorQuota(SEMESTER_ID, TEACHER_ID, 0)).willReturn(advisor(0));

        mockMvc.perform(put("/semesters/{semesterId}/advisors/{teacherId}/quota", SEMESTER_ID, TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE_QUOTA))
                .andExpect(jsonPath("$.data.maxStudents").value(0));

        verify(advisorService).updateAdvisorQuota(eq(SEMESTER_ID), eq(TEACHER_ID), eq(0));
    }

    // updateAdvisorQuota(String pathSemesterId, String paramSemesterId, String teacherId, Object payload)
    @Test
    @UnitTestCase(id = "UTC038", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) already supervises 4 students in Học kỳ 1 năm học 2025-2026",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"\n" +
                    "payload = {maxStudents: 3}",
            exception = "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ")
    void UTC038_updateAdvisorQuota_belowCurrentStudents_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED))
                .given(advisorService).updateAdvisorQuota(SEMESTER_ID, TEACHER_ID, 3);

        expectError(mockMvc.perform(put("/semesters/{semesterId}/advisors/{teacherId}/quota", SEMESTER_ID, TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 3}")),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED);

        verify(advisorService).updateAdvisorQuota(eq(SEMESTER_ID), eq(TEACHER_ID), eq(3));
    }

    // updateAdvisorQuota(String pathSemesterId, String paramSemesterId, String teacherId, Object payload)
    @Test
    @UnitTestCase(id = "UTC039", method = "updateAdvisorQuota", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is not a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"\n" +
                    "payload = {maxStudents: 6}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC039_updateAdvisorQuota_notAdvisor_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_NOT_FOUND))
                .given(advisorService).updateAdvisorQuota(SEMESTER_ID, TEACHER_ID, 6);

        expectError(mockMvc.perform(put("/semesters/{semesterId}/advisors/{teacherId}/quota", SEMESTER_ID, TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 6}")),
                ErrorCode.ADVISOR_NOT_FOUND);

        verify(advisorService).updateAdvisorQuota(eq(SEMESTER_ID), eq(TEACHER_ID), eq(6));
    }

    // ===== removeAdvisor =====

    // removeAdvisor(String pathSemesterId, String paramSemesterId, String teacherId)
    @Test
    @UnitTestCase(id = "UTC040", method = "removeAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is a supervisor in Học kỳ 1 năm học 2025-2026 with no students",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"",
            returns = "HTTP 200, code 1000, message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\"")
    void UTC040_removeAdvisor_semesterInPath_returnSuccess() throws Exception {
        mockMvc.perform(delete("/semesters/{semesterId}/advisors/{teacherId}", SEMESTER_ID, TEACHER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REMOVE));

        verify(advisorService).removeAdvisor(eq(SEMESTER_ID), eq(TEACHER_ID));
    }

    // removeAdvisor(String pathSemesterId, String paramSemesterId, String teacherId)
    @Test
    @UnitTestCase(id = "UTC041", method = "removeAdvisor", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is a supervisor in Học kỳ 1 năm học 2025-2026 with no students",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "teacherId = \"15\"",
            returns = "HTTP 200, code 1000, message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\" for the semester given in the query")
    void UTC041_removeAdvisor_semesterInQuery_returnSuccess() throws Exception {
        mockMvc.perform(delete("/api/advisors/{teacherId}", TEACHER_ID).param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REMOVE));

        verify(advisorService).removeAdvisor(eq(SEMESTER_ID), eq(TEACHER_ID));
    }

    // removeAdvisor(String pathSemesterId, String paramSemesterId, String teacherId)
    @Test
    @UnitTestCase(id = "UTC042", method = "removeAdvisor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) already has students registered in Học kỳ 1 năm học 2025-2026",
            input = "pathSemesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "paramSemesterId = null\n" +
                    "teacherId = \"15\"",
            exception = "Không thể loại bỏ giảng viên khỏi học kỳ vì đã có sinh viên đăng ký hoặc phân công hướng dẫn")
    void UTC042_removeAdvisor_hasStudents_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_HAS_STUDENTS))
                .given(advisorService).removeAdvisor(SEMESTER_ID, TEACHER_ID);

        expectError(mockMvc.perform(delete("/semesters/{semesterId}/advisors/{teacherId}", SEMESTER_ID, TEACHER_ID)),
                ErrorCode.ADVISOR_HAS_STUDENTS);

        verify(advisorService).removeAdvisor(eq(SEMESTER_ID), eq(TEACHER_ID));
    }

    // ===== removeAdvisorById =====

    // removeAdvisorById(String advisorId)
    @Test
    @UnitTestCase(id = "UTC043", method = "removeAdvisorById", type = Type.NORMAL,
            precondition = "The supervisor assignment of lecturer Trần Quốc Bảo has no students",
            input = "advisorId = supervisor assignment of lecturer Trần Quốc Bảo",
            returns = "HTTP 200, code 1000, message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\"")
    void UTC043_removeAdvisorById_apiUrl_returnSuccess() throws Exception {
        mockMvc.perform(delete("/api/advisors/by-id/{advisorId}", ADVISOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REMOVE));

        verify(advisorService).removeAdvisorById(eq(ADVISOR_ID));
    }

    // removeAdvisorById(String advisorId)
    @Test
    @UnitTestCase(id = "UTC044", method = "removeAdvisorById", type = Type.NORMAL,
            precondition = "The supervisor assignment of lecturer Trần Quốc Bảo has no students",
            input = "advisorId = supervisor assignment of lecturer Trần Quốc Bảo",
            returns = "HTTP 200, code 1000, message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\" via the semester screen address")
    void UTC044_removeAdvisorById_semesterUrl_returnSuccess() throws Exception {
        mockMvc.perform(delete("/semesters/advisors/{advisorId}", ADVISOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REMOVE));

        verify(advisorService).removeAdvisorById(eq(ADVISOR_ID));
    }

    // removeAdvisorById(String advisorId)
    @Test
    @UnitTestCase(id = "UTC045", method = "removeAdvisorById", type = Type.ABNORMAL,
            precondition = "No supervisor assignment has the requested identifier",
            input = "advisorId = non-existent supervisor assignment identifier",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC045_removeAdvisorById_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_NOT_FOUND)).given(advisorService).removeAdvisorById(ADVISOR_ID);

        expectError(mockMvc.perform(delete("/api/advisors/by-id/{advisorId}", ADVISOR_ID)), ErrorCode.ADVISOR_NOT_FOUND);

        verify(advisorService).removeAdvisorById(eq(ADVISOR_ID));
    }

    // ===== Bổ sung case để phủ đủ nhánh chọn học kỳ =====

    // finalizeAdvisors(String pathSemesterId, String paramSemesterId, Map<String, Object> payload)
    @Test
    @UnitTestCase(id = "UTC046", method = "finalizeAdvisors", type = Type.BOUNDARY,
            precondition = "All students in Học kỳ 1 năm học 2025-2026 have a supervisor",
            input = "pathSemesterId = null\n" +
                    "paramSemesterId = \"\"\n" +
                    "payload = {semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "HTTP 200, code 1000, message \"Chốt danh sách giảng viên hướng dẫn thành công\", the semester in the request body is used")
    void UTC046_finalizeAdvisors_blankQuerySemester_useBodySemester() throws Exception {
        mockMvc.perform(post("/api/advisors/finalize")
                        .param("semesterId", "")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_FINALIZE));

        verify(advisorAssignmentService).finalizeSupervisors(eq(SEMESTER_ID));
    }
}
