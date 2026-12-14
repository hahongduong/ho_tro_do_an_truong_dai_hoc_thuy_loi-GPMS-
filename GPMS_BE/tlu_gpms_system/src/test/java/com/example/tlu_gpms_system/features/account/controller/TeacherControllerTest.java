package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TeacherControllerTest {

    private static final UUID TEACHER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-0c1d2e3f4a5b");
    private static final UUID SEMESTER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-111111111111");
    private static final UUID MAJOR_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-222222222222");

    private static final String TEACHER_NAME = "Trần Quốc Bảo";
    private static final String TEACHER_CODE = "GV001";
    private static final String TEACHER_EMAIL = "baotq@tlu.edu.vn";
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";
    private static final String XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Mock
    TeacherService teacherService;

    @Mock
    AdvisorService advisorService;

    @InjectMocks
    TeacherController teacherController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(teacherController)
                .setControllerAdvice(new GlobalException())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    // ===== Helper =====

    private TeacherResponse teacher() {
        return TeacherResponse.builder()
                .publicId(TEACHER_ID)
                .teacherCode(TEACHER_CODE)
                .name(TEACHER_NAME)
                .academicTitle("TS.")
                .fullNameWithTitle("TS. " + TEACHER_NAME)
                .email(TEACHER_EMAIL)
                .majorName(MAJOR_NAME)
                .unitType("INTERNAL")
                .isAssigned(false)
                .build();
    }

    // Body JSON tạo từ Map để giữ đúng field FE gửi lên (kể cả field null)
    private String json(Map<String, Object> body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    private Map<String, Object> creationBody(Object teacherCode) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("teacherCode", teacherCode);
        body.put("firstName", "Trần Quốc");
        body.put("lastName", "Bảo");
        body.put("email", TEACHER_EMAIL);
        body.put("phone", "0912345678");
        body.put("academicTitle", "TS.");
        body.put("majorPublicId", MAJOR_ID.toString());
        return body;
    }

    private Map<String, Object> updateBody(String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("teacherCode", TEACHER_CODE);
        body.put("firstName", "Trần Quốc");
        body.put("lastName", "Bảo");
        body.put("email", email);
        body.put("phone", "0912345678");
        return body;
    }

    private Map<String, Object> myInfoBody(String phone) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", "Trần Quốc");
        body.put("lastName", "Bảo");
        body.put("phone", phone);
        return body;
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    // ===== getAllTeachers =====

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllTeachers", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo of Kỹ thuật phần mềm works at the university and is not yet assigned as a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"Bảo\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "isAssigned = false\n" +
                    "pageable = page 0, size 15",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giảng viên thành công\", returns 1 lecturer named \"Trần Quốc Bảo\"")
    void UTC001_getAllTeachers_allFilters_returnPage() throws Exception {
        given(teacherService.getAllTeachers(eq(SEMESTER_ID), eq("Bảo"), eq(MAJOR_ID), eq("INTERNAL"), eq(false), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(teacher()), PageRequest.of(0, 15), 1));

        mockMvc.perform(get("/teacher")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("keyword", "Bảo")
                        .param("majorId", MAJOR_ID.toString())
                        .param("unitType", "INTERNAL")
                        .param("isAssigned", "false")
                        .param("page", "0")
                        .param("size", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách giảng viên thành công"))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value(TEACHER_NAME));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(teacherService).getAllTeachers(eq(SEMESTER_ID), eq("Bảo"), eq(MAJOR_ID), eq("INTERNAL"), eq(false), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllTeachers", type = Type.BOUNDARY,
            precondition = "The system has lecturer Trần Quốc Bảo",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null\n" +
                    "pageable = not sent",
            returns = "HTTP 200, code 1000, no filter applied, first page of 15 lecturers, most recently added first")
    void UTC002_getAllTeachers_noParams_useDefaultPageable() throws Exception {
        given(teacherService.getAllTeachers(isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(teacher()), PageRequest.of(0, 15), 1));

        mockMvc.perform(get("/teacher"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        // Không truyền page/size -> lấy giá trị @PageableDefault: trang 0, 15 dòng, id giảm dần
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(teacherService).getAllTeachers(isNull(), isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
        assertThat(captor.getValue().getSort().getOrderFor("id")).isNotNull();
        assertThat(captor.getValue().getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllTeachers", type = Type.NORMAL,
            precondition = "The system has lecturer Trần Quốc Bảo",
            input = "semesterId = null\n" +
                    "keyword = \"Bảo\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null\n" +
                    "pageable = page 0, size 15",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giảng viên thành công\" via the second address /api/teachers")
    void UTC003_getAllTeachers_apiPrefixUrl_returnPage() throws Exception {
        given(teacherService.getAllTeachers(isNull(), eq("Bảo"), isNull(), isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(teacher()), PageRequest.of(0, 15), 1));

        mockMvc.perform(get("/api/teachers")
                        .param("keyword", "Bảo")
                        .param("page", "0")
                        .param("size", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách giảng viên thành công"))
                .andExpect(jsonPath("$.data.content[0].name").value(TEACHER_NAME));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(teacherService).getAllTeachers(isNull(), eq("Bảo"), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllTeachers", type = Type.ABNORMAL,
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = \"abc\"\n" +
                    "unitType = null\n" +
                    "isAssigned = null\n" +
                    "pageable = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getAllTeachers_majorIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/teacher").param("majorId", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(teacherService);
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAllTeachers", type = Type.ABNORMAL,
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = \"maybe\"\n" +
                    "pageable = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC005_getAllTeachers_isAssignedNotBoolean_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/teacher").param("isAssigned", "maybe")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(teacherService);
    }

    // ===== getAllTeachersList =====

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo of Kỹ thuật phần mềm works at the university and is not yet assigned as a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"Bảo\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "isAssigned = false",
            returns = "HTTP 200, code 1000, message \"Lấy toàn bộ danh sách giảng viên thành công\", returns 1 lecturer")
    void UTC006_getAllTeachersList_allFilters_returnList() throws Exception {
        given(teacherService.getAllTeachersList(SEMESTER_ID, "Bảo", MAJOR_ID, "INTERNAL", false))
                .willReturn(List.of(teacher()));

        mockMvc.perform(get("/teacher/all")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("keyword", "Bảo")
                        .param("majorId", MAJOR_ID.toString())
                        .param("unitType", "INTERNAL")
                        .param("isAssigned", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy toàn bộ danh sách giảng viên thành công"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value(TEACHER_NAME));

        verify(teacherService).getAllTeachersList(eq(SEMESTER_ID), eq("Bảo"), eq(MAJOR_ID), eq("INTERNAL"), eq(false));
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC007", method = "getAllTeachersList", type = Type.BOUNDARY,
            precondition = "The system has no lecturers yet",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC007_getAllTeachersList_noParamsNoTeacher_returnEmptyList() throws Exception {
        given(teacherService.getAllTeachersList(null, null, null, null, null)).willReturn(List.of());

        mockMvc.perform(get("/teacher/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(teacherService).getAllTeachersList(isNull(), isNull(), isNull(), isNull(), isNull());
    }

    // ===== getTeacher =====

    // getTeacher(String publicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo exists in the system",
            input = "publicId = lecturer Trần Quốc Bảo",
            returns = "HTTP 200, code 1000, message \"Lấy thông tin chi tiết giáo viên thành công\", returns lecturer \"Trần Quốc Bảo\"")
    void UTC008_getTeacher_validUuid_returnTeacher() throws Exception {
        given(teacherService.getTeacher(TEACHER_ID)).willReturn(teacher());

        mockMvc.perform(get("/teacher/{publicId}", TEACHER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy thông tin chi tiết giáo viên thành công"))
                .andExpect(jsonPath("$.data.name").value(TEACHER_NAME));

        verify(teacherService).getTeacher(eq(TEACHER_ID));
    }

    // getTeacher(String publicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo has internal number 15 in the system",
            input = "publicId = \"15\"",
            returns = "HTTP 200, code 1000, message \"Lấy thông tin chi tiết giáo viên thành công\", lecturer is looked up by number 15")
    void UTC009_getTeacher_numericId_lookupById() throws Exception {
        given(teacherService.getTeacherById(15L)).willReturn(teacher());

        mockMvc.perform(get("/teacher/{publicId}", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy thông tin chi tiết giáo viên thành công"))
                .andExpect(jsonPath("$.data.name").value(TEACHER_NAME));

        verify(teacherService).getTeacherById(eq(15L));
        verify(teacherService, never()).getTeacher(any());
    }

    // getTeacher(String publicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer in the system has the requested identifier",
            input = "publicId = non-existent lecturer identifier",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC010_getTeacher_notFound_returnTeacherNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_NOT_FOUND)).given(teacherService).getTeacher(TEACHER_ID);

        expectError(mockMvc.perform(get("/teacher/{publicId}", TEACHER_ID.toString())), ErrorCode.TEACHER_NOT_FOUND);

        verify(teacherService).getTeacher(eq(TEACHER_ID));
    }

    // getTeacher(String publicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getTeacher", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC011_getTeacher_neitherUuidNorNumber_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/teacher/{publicId}", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(teacherService);
    }

    // ===== createTeacher =====

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "createTeacher", type = Type.NORMAL,
            precondition = "Lecturer code GV001 and email baotq@tlu.edu.vn are not used in the system",
            input = "request = {teacherCode: \"GV001\", firstName: \"Trần Quốc\", lastName: \"Bảo\", email: \"baotq@tlu.edu.vn\", majorPublicId: Kỹ thuật phần mềm, other fields valid}",
            returns = "HTTP 200, code 1000, message \"Thêm giáo viên thành công\"")
    void UTC012_createTeacher_validRequest_returnSuccess() throws Exception {
        given(teacherService.createTeacher(any(TeacherCreationRequest.class)))
                .willReturn(new TeacherCreationResult(1000, "Thêm giáo viên thành công"));

        mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody(TEACHER_CODE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm giáo viên thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());

        ArgumentCaptor<TeacherCreationRequest> captor = ArgumentCaptor.forClass(TeacherCreationRequest.class);
        verify(teacherService).createTeacher(captor.capture());
        assertThat(captor.getValue().getTeacherCode()).isEqualTo(TEACHER_CODE);
        assertThat(captor.getValue().getFirstName()).isEqualTo("Trần Quốc");
        assertThat(captor.getValue().getLastName()).isEqualTo("Bảo");
        assertThat(captor.getValue().getEmail()).isEqualTo(TEACHER_EMAIL);
        assertThat(captor.getValue().getMajorPublicId()).isEqualTo(MAJOR_ID);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "createTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (GV001) is already active in the system with the same information",
            input = "request = {teacherCode: \"GV001\", other fields valid}",
            returns = "HTTP 200, code 1100, message \"Giáo viên đã có trong hệ thống, thông tin không thay đổi\"")
    void UTC013_createTeacher_alreadyActive_returnWarning() throws Exception {
        given(teacherService.createTeacher(any(TeacherCreationRequest.class)))
                .willReturn(new TeacherCreationResult(ErrorCode.TEACHER_ALREADY_ACTIVE.getCode(),
                        ErrorCode.TEACHER_ALREADY_ACTIVE.getMessage()));

        mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody(TEACHER_CODE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1100))
                .andExpect(jsonPath("$.message").value("Giáo viên đã có trong hệ thống, thông tin không thay đổi"));

        ArgumentCaptor<TeacherCreationRequest> captor = ArgumentCaptor.forClass(TeacherCreationRequest.class);
        verify(teacherService).createTeacher(captor.capture());
        assertThat(captor.getValue().getTeacherCode()).isEqualTo(TEACHER_CODE);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "createTeacher", type = Type.ABNORMAL,
            input = "request = {teacherCode: \"\", other fields valid}",
            exception = "Mã giảng viên không được để trống")
    void UTC014_createTeacher_teacherCodeEmpty_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody("")))),
                ErrorCode.TEACHER_CODE_EMPTY);

        verifyNoInteractions(teacherService);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "createTeacher", type = Type.ABNORMAL,
            input = "request = {teacherCode: null, other fields valid}",
            exception = "Mã giảng viên không được để trống")
    void UTC015_createTeacher_teacherCodeMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody(null)))),
                ErrorCode.TEACHER_CODE_EMPTY);

        verifyNoInteractions(teacherService);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "createTeacher", type = Type.BOUNDARY,
            input = "request = {teacherCode: \"   \", other fields valid}",
            exception = "Mã giảng viên không được để trống")
    void UTC016_createTeacher_teacherCodeOnlySpaces_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody("   ")))),
                ErrorCode.TEACHER_CODE_EMPTY);

        verifyNoInteractions(teacherService);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "Lecturer code GV001 is already used by another lecturer",
            input = "request = {teacherCode: \"GV001\", other fields valid}",
            exception = "Mã giảng viên đã tồn tại trong hệ thống")
    void UTC017_createTeacher_teacherCodeExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_CODE_EXIST))
                .given(teacherService).createTeacher(any(TeacherCreationRequest.class));

        expectError(mockMvc.perform(post("/teacher")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationBody(TEACHER_CODE)))),
                ErrorCode.TEACHER_CODE_EXIST);

        ArgumentCaptor<TeacherCreationRequest> captor = ArgumentCaptor.forClass(TeacherCreationRequest.class);
        verify(teacherService).createTeacher(captor.capture());
        assertThat(captor.getValue().getTeacherCode()).isEqualTo(TEACHER_CODE);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "createTeacher", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_createTeacher_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/teacher").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(teacherService);
    }

    // ===== updateTeacher =====

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "updateTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo belongs to the major managed by the current Head of Major",
            input = "id = lecturer Trần Quốc Bảo\n" +
                    "request = {teacherCode: \"GV001\", email: \"baotq@tlu.edu.vn\", phone: \"0912345678\", other fields unchanged}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thông tin giảng viên thành công\"")
    void UTC019_updateTeacher_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(put("/teacher/{id}", TEACHER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody(TEACHER_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thông tin giảng viên thành công"));

        ArgumentCaptor<TeacherUpdateRequest> captor = ArgumentCaptor.forClass(TeacherUpdateRequest.class);
        verify(teacherService).updateTeacher(eq(TEACHER_ID.toString()), captor.capture());
        assertThat(captor.getValue().getTeacherCode()).isEqualTo(TEACHER_CODE);
        assertThat(captor.getValue().getEmail()).isEqualTo(TEACHER_EMAIL);
        assertThat(captor.getValue().getPhone()).isEqualTo("0912345678");
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "Email maitt@tlu.edu.vn is already used by another account",
            input = "id = lecturer Trần Quốc Bảo\n" +
                    "request = {email: \"maitt@tlu.edu.vn\", other fields unchanged}",
            exception = "Email đã tồn tại trong hệ thống")
    void UTC020_updateTeacher_emailExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.EMAIL_EXIST))
                .given(teacherService).updateTeacher(eq(TEACHER_ID.toString()), any(TeacherUpdateRequest.class));

        expectError(mockMvc.perform(put("/teacher/{id}", TEACHER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody("maitt@tlu.edu.vn")))),
                ErrorCode.EMAIL_EXIST);

        ArgumentCaptor<TeacherUpdateRequest> captor = ArgumentCaptor.forClass(TeacherUpdateRequest.class);
        verify(teacherService).updateTeacher(eq(TEACHER_ID.toString()), captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("maitt@tlu.edu.vn");
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo belongs to a major the current Head of Major does not manage",
            input = "id = lecturer Trần Quốc Bảo\n" +
                    "request = {teacherCode: \"GV001\", other fields unchanged}",
            exception = "Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
    void UTC021_updateTeacher_otherMajor_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR))
                .given(teacherService).updateTeacher(eq(TEACHER_ID.toString()), any(TeacherUpdateRequest.class));

        expectError(mockMvc.perform(put("/teacher/{id}", TEACHER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody(TEACHER_EMAIL)))),
                ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);

        ArgumentCaptor<TeacherUpdateRequest> captor = ArgumentCaptor.forClass(TeacherUpdateRequest.class);
        verify(teacherService).updateTeacher(eq(TEACHER_ID.toString()), captor.capture());
        assertThat(captor.getValue().getTeacherCode()).isEqualTo(TEACHER_CODE);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "updateTeacher", type = Type.ABNORMAL,
            input = "id = lecturer Trần Quốc Bảo\n" +
                    "request = malformed JSON {\"teacherCode\": \"GV001\",",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_updateTeacher_malformedJson_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/teacher/{id}", TEACHER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherCode\": \"GV001\",")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(teacherService);
    }

    // ===== deleteTeacher =====

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC023", method = "deleteTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo has no supervised students or related thesis data",
            input = "id = lecturer Trần Quốc Bảo",
            returns = "HTTP 200, code 1000, message \"Xóa giảng viên thành công\"")
    void UTC023_deleteTeacher_noRelatedData_returnSuccess() throws Exception {
        mockMvc.perform(delete("/teacher/{id}", TEACHER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa giảng viên thành công"));

        verify(teacherService).deleteTeacher(eq(TEACHER_ID.toString()));
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC024", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo is supervising students",
            input = "id = lecturer Trần Quốc Bảo",
            exception = "Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan")
    void UTC024_deleteTeacher_hasStudents_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS))
                .given(teacherService).deleteTeacher(TEACHER_ID.toString());

        expectError(mockMvc.perform(delete("/teacher/{id}", TEACHER_ID.toString())),
                ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS);

        verify(teacherService).deleteTeacher(eq(TEACHER_ID.toString()));
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC025", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer in the system has the requested identifier",
            input = "id = non-existent lecturer identifier",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC025_deleteTeacher_notFound_returnTeacherNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_NOT_FOUND))
                .given(teacherService).deleteTeacher(TEACHER_ID.toString());

        expectError(mockMvc.perform(delete("/teacher/{id}", TEACHER_ID.toString())),
                ErrorCode.TEACHER_NOT_FOUND);

        verify(teacherService).deleteTeacher(eq(TEACHER_ID.toString()));
    }

    // ===== getImportTemplate =====

    // getImportTemplate()
    @Test
    @UnitTestCase(id = "UTC026", method = "getImportTemplate", type = Type.NORMAL,
            input = "N/A",
            returns = "HTTP 200, the Excel template file mau_import_giang_vien.xlsx is downloaded")
    void UTC026_getImportTemplate_returnXlsxFile() throws Exception {
        MvcResult result = mockMvc.perform(get("/teacher/import/template"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, XLSX_TYPE))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment")
                .contains("mau_import_giang_vien.xlsx");
        byte[] body = result.getResponse().getContentAsByteArray();
        // File .xlsx là file zip, bắt đầu bằng 2 byte "PK"
        assertThat(body).isNotEmpty();
        assertThat(new String(body, 0, 2)).isEqualTo("PK");
        verifyNoInteractions(teacherService);
    }

    // ===== updateTeacherAmount =====

    // updateTeacherAmount(UUID publicId, Object payload)
    @Test
    @UnitTestCase(id = "UTC027", method = "updateTeacherAmount", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is a supervisor in the current semester",
            input = "publicId = lecturer Trần Quốc Bảo\n" +
                    "payload = {maxStudents: 5}",
            returns = "HTTP 200, code 1000, message \"Cập nhật số lượng hướng dẫn thành công\", quota of 5 students is saved")
    void UTC027_updateTeacherAmount_validAmount_returnSuccess() throws Exception {
        given(advisorService.updateAdvisorQuota(null, TEACHER_ID.toString(), 5))
                .willReturn(SemesterAdvisorResponse.builder().teacherPublicId(TEACHER_ID).name(TEACHER_NAME).maxStudents(5).build());

        mockMvc.perform(patch("/teacher/{publicId}/amount", TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật số lượng hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.maxStudents").value(5));

        verify(advisorService).updateAdvisorQuota(isNull(), eq(TEACHER_ID.toString()), eq(5));
    }

    // updateTeacherAmount(UUID publicId, Object payload)
    @Test
    @UnitTestCase(id = "UTC028", method = "updateTeacherAmount", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Quốc Bảo is a supervisor in the current semester and has no students yet",
            input = "publicId = lecturer Trần Quốc Bảo\n" +
                    "payload = {maxStudents: 0}",
            returns = "HTTP 200, code 1000, message \"Cập nhật số lượng hướng dẫn thành công\", quota of 0 students is saved")
    void UTC028_updateTeacherAmount_zeroAmount_returnSuccess() throws Exception {
        given(advisorService.updateAdvisorQuota(null, TEACHER_ID.toString(), 0))
                .willReturn(SemesterAdvisorResponse.builder().teacherPublicId(TEACHER_ID).name(TEACHER_NAME).maxStudents(0).build());

        mockMvc.perform(patch("/teacher/{publicId}/amount", TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật số lượng hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.maxStudents").value(0));

        verify(advisorService).updateAdvisorQuota(isNull(), eq(TEACHER_ID.toString()), eq(0));
    }

    // updateTeacherAmount(UUID publicId, Object payload)
    @Test
    @UnitTestCase(id = "UTC029", method = "updateTeacherAmount", type = Type.ABNORMAL,
            input = "publicId = \"abc\"\n" +
                    "payload = {maxStudents: 5}",
            exception = "Yêu cầu không hợp lệ")
    void UTC029_updateTeacherAmount_publicIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(patch("/teacher/{publicId}/amount", "abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 5}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(advisorService);
    }

    // updateTeacherAmount(UUID publicId, Object payload)
    @Test
    @UnitTestCase(id = "UTC030", method = "updateTeacherAmount", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo is not assigned as a supervisor in the current semester",
            input = "publicId = lecturer Trần Quốc Bảo\n" +
                    "payload = {maxStudents: 5}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC030_updateTeacherAmount_notAdvisor_returnAdvisorNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_NOT_FOUND))
                .given(advisorService).updateAdvisorQuota(null, TEACHER_ID.toString(), 5);

        expectError(mockMvc.perform(patch("/teacher/{publicId}/amount", TEACHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 5}")),
                ErrorCode.ADVISOR_NOT_FOUND);

        verify(advisorService).updateAdvisorQuota(isNull(), eq(TEACHER_ID.toString()), eq(5));
    }

    // updateTeacherAmount(UUID publicId, Object payload)
    @Test
    @UnitTestCase(id = "UTC031", method = "updateTeacherAmount", type = Type.BOUNDARY,
            precondition = "The system requires a number of students to update the supervising quota",
            input = "publicId = lecturer Trần Quốc Bảo\n" +
                    "payload = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC031_updateTeacherAmount_bodyMissing_passNullAmount() throws Exception {
        willThrow(new AppException(ErrorCode.INVALID_REQUEST))
                .given(advisorService).updateAdvisorQuota(null, TEACHER_ID.toString(), null);

        expectError(mockMvc.perform(patch("/teacher/{publicId}/amount", TEACHER_ID)),
                ErrorCode.INVALID_REQUEST);

        // Không gửi body -> số lượng chuyển xuống là null
        verify(advisorService).updateAdvisorQuota(isNull(), eq(TEACHER_ID.toString()), isNull());
    }

    // ===== importTeachers =====

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC032", method = "importTeachers", type = Type.NORMAL,
            precondition = "The uploaded file has 2 rows: row 2 is new lecturer Trần Quốc Bảo; row 3 has email = \"abc@\"",
            input = "file = .xlsx file \"ds_giang_vien.xlsx\"",
            returns = "HTTP 200, code 1000, message \"Xử lý file import hoàn tất\", 1 row succeeded and 1 row failed",
            log = "Row 2: \"Thêm giáo viên thành công\"; Row 3: \"Email không đúng định dạng\"")
    void UTC032_importTeachers_validXlsx_returnRowResults() throws Exception {
        TeacherImportResponse importResponse = TeacherImportResponse.builder()
                .totalRows(2).successCount(1).warningCount(0).errorCount(1)
                .rowResults(List.of(
                        TeacherImportRowResult.builder().rowNumber(2).status(RowImportStatus.SUCCESS)
                                .message("Thêm giáo viên thành công").build(),
                        TeacherImportRowResult.builder().rowNumber(3).status(RowImportStatus.ERROR)
                                .message("Email không đúng định dạng").build()))
                .build();
        given(teacherService.importTeachers(any(MultipartFile.class))).willReturn(importResponse);
        MockMultipartFile file = new MockMultipartFile("file", "ds_giang_vien.xlsx", XLSX_TYPE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/teacher/import").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý file import hoàn tất"))
                .andExpect(jsonPath("$.data.successCount").value(1))
                .andExpect(jsonPath("$.data.errorCount").value(1))
                .andExpect(jsonPath("$.data.rowResults[0].message").value("Thêm giáo viên thành công"))
                .andExpect(jsonPath("$.data.rowResults[1].message").value("Email không đúng định dạng"));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(teacherService).importTeachers(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("ds_giang_vien.xlsx");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC033", method = "importTeachers", type = Type.ABNORMAL,
            input = "file = not sent",
            exception = "File import không được để trống")
    void UTC033_importTeachers_fileMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/teacher/import")), ErrorCode.FILE_EMPTY);

        verifyNoInteractions(teacherService);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC034", method = "importTeachers", type = Type.ABNORMAL,
            input = "file = .docx file \"ds_giang_vien.docx\"",
            exception = "File import phải có định dạng .xlsx")
    void UTC034_importTeachers_docxFile_returnInvalidFormat() throws Exception {
        willThrow(new AppException(ErrorCode.FILE_INVALID_FORMAT))
                .given(teacherService).importTeachers(any(MultipartFile.class));
        MockMultipartFile file = new MockMultipartFile("file", "ds_giang_vien.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[]{1, 2, 3});

        expectError(mockMvc.perform(multipart("/teacher/import").file(file)), ErrorCode.FILE_INVALID_FORMAT);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(teacherService).importTeachers(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("ds_giang_vien.docx");
    }

    // ===== getAvailableTeachers =====

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC035", method = "getAvailableTeachers", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is not yet assigned as a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"Bảo\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giáo viên khả dụng thành công\", returns 1 lecturer")
    void UTC035_getAvailableTeachers_semesterAndKeyword_returnList() throws Exception {
        given(teacherService.getAvailableTeachers(SEMESTER_ID, "Bảo")).willReturn(List.of(teacher()));

        mockMvc.perform(get("/teacher/available")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("keyword", "Bảo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách giáo viên khả dụng thành công"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value(TEACHER_NAME));

        verify(teacherService).getAvailableTeachers(eq(SEMESTER_ID), eq("Bảo"));
    }

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC036", method = "getAvailableTeachers", type = Type.BOUNDARY,
            precondition = "In the current semester Học kỳ 1 năm học 2025-2026, lecturer Trần Quốc Bảo is not yet assigned as a supervisor",
            input = "semesterId = null\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns 1 available lecturer of the current semester")
    void UTC036_getAvailableTeachers_noParams_useCurrentSemester() throws Exception {
        given(teacherService.getAvailableTeachers((UUID) null, null)).willReturn(List.of(teacher()));

        mockMvc.perform(get("/teacher/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1));

        // Không chọn học kỳ -> học kỳ null chuyển xuống để service tự lấy kỳ hiện tại
        verify(teacherService).getAvailableTeachers((UUID) isNull(), isNull());
    }

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC037", method = "getAvailableTeachers", type = Type.ABNORMAL,
            precondition = "The chosen semester does not exist in the system",
            input = "semesterId = non-existent semester identifier\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC037_getAvailableTeachers_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(teacherService).getAvailableTeachers(SEMESTER_ID, (String) null);

        expectError(mockMvc.perform(get("/teacher/available").param("semesterId", SEMESTER_ID.toString())),
                ErrorCode.SEMESTER_NOT_FOUND);

        verify(teacherService).getAvailableTeachers(eq(SEMESTER_ID), (String) isNull());
    }

    // ===== getAcademicTitles =====

    // getAcademicTitles()
    @Test
    @UnitTestCase(id = "UTC038", method = "getAcademicTitles", type = Type.NORMAL,
            precondition = "The system has 4 academic titles: ThS., TS., PGS.TS., GS.TS.",
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Lấy danh mục học hàm, học vị thành công\", returns 4 academic titles")
    void UTC038_getAcademicTitles_returnFourTitles() throws Exception {
        given(teacherService.getAcademicTitles()).willReturn(List.of(
                AcademicTitle.builder().id(1L).code("MASTER").name("Thạc sĩ").abbreviation("ThS.").sortOrder(1).build(),
                AcademicTitle.builder().id(2L).code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").sortOrder(2).build(),
                AcademicTitle.builder().id(3L).code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").sortOrder(3).build(),
                AcademicTitle.builder().id(4L).code("PROFESSOR").name("Giáo sư").abbreviation("GS.TS.").sortOrder(4).build()));

        mockMvc.perform(get("/teacher/academic-titles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh mục học hàm, học vị thành công"))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].abbreviation").value("ThS."));

        verify(teacherService).getAcademicTitles();
    }

    // ===== getManagedMajor =====

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC039", method = "getManagedMajor", type = Type.NORMAL,
            precondition = "The signed-in Head of Major manages the major Kỹ thuật phần mềm",
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Lấy ngành phụ trách thành công\", returns major \"Kỹ thuật phần mềm\"")
    void UTC039_getManagedMajor_headOfMajor_returnMajor() throws Exception {
        given(teacherService.getManagedMajor()).willReturn(new MajorResponse(MAJOR_ID, "KTPM", MAJOR_NAME));

        mockMvc.perform(get("/teacher/managed-major"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy ngành phụ trách thành công"))
                .andExpect(jsonPath("$.data.name").value(MAJOR_NAME));

        verify(teacherService).getManagedMajor();
    }

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC040", method = "getManagedMajor", type = Type.BOUNDARY,
            precondition = "The signed-in user is an Admin, who is not limited to any major",
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Lấy ngành phụ trách thành công\", no major is returned")
    void UTC040_getManagedMajor_admin_returnNoData() throws Exception {
        given(teacherService.getManagedMajor()).willReturn(null);

        mockMvc.perform(get("/teacher/managed-major"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy ngành phụ trách thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(teacherService).getManagedMajor();
    }

    // ===== getMyInfo =====

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC041", method = "getMyInfo", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is signed in and has a lecturer profile",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns the personal information of lecturer \"Trần Quốc Bảo\"")
    void UTC041_getMyInfo_hasProfile_returnInfo() throws Exception {
        given(teacherService.getMyInfo()).willReturn(TeacherMyInfoResponse.builder()
                .teacherCode(TEACHER_CODE)
                .academicTitle("TS.")
                .name(TEACHER_NAME)
                .email(TEACHER_EMAIL)
                .majorName(MAJOR_NAME)
                .build());

        mockMvc.perform(get("/teacher/my-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data.teacherCode").value(TEACHER_CODE));

        verify(teacherService).getMyInfo();
    }

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC042", method = "getMyInfo", type = Type.ABNORMAL,
            precondition = "The signed-in account has a lecturer role but no lecturer profile",
            input = "N/A",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC042_getMyInfo_noProfile_returnTeacherNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_NOT_FOUND)).given(teacherService).getMyInfo();

        expectError(mockMvc.perform(get("/teacher/my-info")), ErrorCode.TEACHER_NOT_FOUND);

        verify(teacherService).getMyInfo();
    }

    // ===== updateMyInfo =====

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "updateMyInfo", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo is signed in with phone number 0912345678",
            input = "request = {firstName: \"Trần Quốc\", lastName: \"Bảo\", phone: \"0987654321\"}",
            returns = "HTTP 200, code 1000, message \"Đã cập nhật: Số điện thoại\"")
    void UTC043_updateMyInfo_phoneChanged_returnSuccess() throws Exception {
        given(teacherService.updateMyInfo(any(TeacherMyInfoUpdateRequest.class)))
                .willReturn(new TeacherCreationResult(1000, "Đã cập nhật: Số điện thoại"));

        mockMvc.perform(put("/teacher/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(myInfoBody("0987654321"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Số điện thoại"));

        ArgumentCaptor<TeacherMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(TeacherMyInfoUpdateRequest.class);
        verify(teacherService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Trần Quốc");
        assertThat(captor.getValue().getLastName()).isEqualTo("Bảo");
        assertThat(captor.getValue().getPhone()).isEqualTo("0987654321");
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "updateMyInfo", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Quốc Bảo is signed in with phone number 0912345678",
            input = "request = {firstName: \"Trần Quốc\", lastName: \"Bảo\", phone: \"0912345678\"}",
            returns = "HTTP 200, code 1104, message \"Thông tin giảng viên không thay đổi\"")
    void UTC044_updateMyInfo_noChange_returnNoChangeWarning() throws Exception {
        given(teacherService.updateMyInfo(any(TeacherMyInfoUpdateRequest.class)))
                .willReturn(new TeacherCreationResult(ErrorCode.TEACHER_UPDATE_NO_CHANGE.getCode(),
                        ErrorCode.TEACHER_UPDATE_NO_CHANGE.getMessage()));

        mockMvc.perform(put("/teacher/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(myInfoBody("0912345678"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1104))
                .andExpect(jsonPath("$.message").value("Thông tin giảng viên không thay đổi"));

        ArgumentCaptor<TeacherMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(TeacherMyInfoUpdateRequest.class);
        verify(teacherService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Trần Quốc");
        assertThat(captor.getValue().getLastName()).isEqualTo("Bảo");
        assertThat(captor.getValue().getPhone()).isEqualTo("0912345678");
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "Phone number 0987654321 is already used by another account",
            input = "request = {firstName: \"Trần Quốc\", lastName: \"Bảo\", phone: \"0987654321\"}",
            exception = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC045_updateMyInfo_phoneTaken_returnConflict() throws Exception {
        String message = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống";
        willThrow(new AppException(ErrorCode.ACCOUNT_DUPLICATED, message))
                .given(teacherService).updateMyInfo(any(TeacherMyInfoUpdateRequest.class));

        mockMvc.perform(put("/teacher/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(myInfoBody("0987654321"))))
                .andExpect(status().is(ErrorCode.ACCOUNT_DUPLICATED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCOUNT_DUPLICATED.getCode()))
                .andExpect(jsonPath("$.message").value(message));

        ArgumentCaptor<TeacherMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(TeacherMyInfoUpdateRequest.class);
        verify(teacherService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Trần Quốc");
        assertThat(captor.getValue().getLastName()).isEqualTo("Bảo");
        assertThat(captor.getValue().getPhone()).isEqualTo("0987654321");
    }
}
