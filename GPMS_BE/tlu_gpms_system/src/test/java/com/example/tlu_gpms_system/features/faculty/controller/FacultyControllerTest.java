package com.example.tlu_gpms_system.features.faculty.controller;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.faculty.dto.request.FacultyCreationRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.FacultyUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorCreationRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.FacultyDetailResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.FacultyResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.HeadCandidateResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.service.FacultyService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class FacultyControllerTest {

    // Khoa Công nghệ thông tin
    private static final UUID FACULTY_PUBLIC_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-999999999999");
    private static final String FACULTY_ID = FACULTY_PUBLIC_ID.toString();
    private static final String FACULTY_NAME = "Khoa Công nghệ thông tin";
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";
    private static final String HEAD_NAME = "Trần Quốc Bảo";

    private static final String MSG_CREATE = "Thêm mới khoa thành công";
    private static final String MSG_UPDATE = "Cập nhật thông tin khoa thành công";
    private static final String MSG_DELETE = "Xóa thành công";
    private static final String MSG_ADD_MAJOR = "Thêm mới ngành thành công";

    @Mock
    FacultyService facultyService;

    @InjectMocks
    FacultyController facultyController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(facultyController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private PageResponse<FacultyResponse> facultyPage() {
        FacultyResponse faculty = FacultyResponse.builder()
                .publicId(FACULTY_PUBLIC_ID).code("CNTT").name(FACULTY_NAME)
                .totalMajors(2L).statusCode(ActiveStatus.ACTIVE).build();
        return PageResponse.<FacultyResponse>builder()
                .totalElements(1).totalPages(1).page(0).size(10).content(List.of(faculty)).build();
    }

    private PageResponse<MajorResponse> majorPage(int page, int size) {
        MajorResponse major = new MajorResponse(UUID.randomUUID(), "KTPM", MAJOR_NAME);
        return PageResponse.<MajorResponse>builder()
                .totalElements(1).totalPages(1).page(page).size(size).content(List.of(major)).build();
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

    private Pageable capturedFacultyPageable(String keyword, String status) {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        if (keyword == null) {
            verify(facultyService).getAll(isNull(), status == null ? isNull() : eq(status), captor.capture());
        } else {
            verify(facultyService).getAll(eq(keyword), status == null ? isNull() : eq(status), captor.capture());
        }
        return captor.getValue();
    }

    private Pageable capturedMajorPageable(String keyword, String status) {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        if (keyword == null) {
            verify(facultyService).getMajorsByFaculty(eq(FACULTY_ID), isNull(), status == null ? isNull() : eq(status), captor.capture());
        } else {
            verify(facultyService).getMajorsByFaculty(eq(FACULTY_ID), eq(keyword), status == null ? isNull() : eq(status), captor.capture());
        }
        return captor.getValue();
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private FacultyCreationRequest capturedCreate() {
        ArgumentCaptor<FacultyCreationRequest> captor = ArgumentCaptor.forClass(FacultyCreationRequest.class);
        verify(facultyService).create(captor.capture());
        return captor.getValue();
    }

    private FacultyUpdateRequest capturedUpdate() {
        ArgumentCaptor<FacultyUpdateRequest> captor = ArgumentCaptor.forClass(FacultyUpdateRequest.class);
        verify(facultyService).update(eq(FACULTY_ID), captor.capture());
        return captor.getValue();
    }

    private MajorCreationRequest capturedAddMajor() {
        ArgumentCaptor<MajorCreationRequest> captor = ArgumentCaptor.forClass(MajorCreationRequest.class);
        verify(facultyService).addMajor(eq(FACULTY_ID), captor.capture());
        return captor.getValue();
    }

    private static final String FULL_CREATE_BODY = "{\"code\": \"CNTT\", \"name\": \"Khoa Công nghệ thông tin\", "
            + "\"description\": \"Đào tạo ngành CNTT\", \"status\": \"ACTIVE\"}";

    private static String updateBody(String status) {
        return "{\"code\": \"CNTT\", \"name\": \"Khoa Công nghệ thông tin\", "
                + "\"description\": \"Đào tạo ngành CNTT\", \"status\": \"" + status + "\"}";
    }

    private static final String ADD_MAJOR_BODY = "{\"code\": \"KTPM\", \"name\": \"Kỹ thuật phần mềm\", "
            + "\"status\": \"ACTIVE\", \"headTeacherId\": 15}";

    // ===== getAll =====

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Khoa Công nghệ thông tin, which is active",
            input = "keyword = \"Công nghệ\"\n" +
                    "status = \"ACTIVE\"\n" +
                    "page = 0\n" +
                    "size = 10\n" +
                    "sortBy = \"name\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, returns 1 faculty on page 0 with 10 records per page, sorted by name in ascending order")
    void UTC001_getAll_allParams_returnPage() throws Exception {
        given(facultyService.getAll(eq("Công nghệ"), eq("ACTIVE"), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculty")
                        .param("keyword", "Công nghệ")
                        .param("status", "ACTIVE")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "name")
                        .param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value(FACULTY_NAME));

        assertPageable(capturedFacultyPageable("Công nghệ", "ACTIVE"), 0, 10, "name", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has Khoa Công nghệ thông tin",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, no filter applied, page 0 with 10 records per page, most recently created faculties first")
    void UTC002_getAll_noParams_useDefaults() throws Exception {
        given(facultyService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculty"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        assertPageable(capturedFacultyPageable(null, null), 0, 10, "createdAt", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Khoa Công nghệ thông tin",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"code\"\n" +
                    "sortDir = \"asc\"",
            returns = "HTTP 200, code 1000, faculties sorted by faculty code in ascending order via /faculties")
    void UTC003_getAll_sortByCodeLowercaseAsc_returnPage() throws Exception {
        given(facultyService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculties")
                        .param("sortBy", "code")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedFacultyPageable(null, null), 0, 10, "code", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has Khoa Công nghệ thông tin",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"password\"\n" +
                    "sortDir = \"xyz\"",
            returns = "HTTP 200, code 1000, an unsupported sort is ignored and the most recently created faculties are shown first")
    void UTC004_getAll_unsupportedSort_fallBackToCreatedAtDesc() throws Exception {
        given(facultyService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculty")
                        .param("sortBy", "password")
                        .param("sortDir", "xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedFacultyPageable(null, null), 0, 10, "createdAt", Sort.Direction.DESC);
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
        expectError(mockMvc.perform(get("/faculty").param("page", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(facultyService);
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
        expectError(mockMvc.perform(get("/faculty").param("size", "0")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(facultyService);
    }

    // ===== getHeadCandidates =====

    // getHeadCandidates()
    @Test
    @UnitTestCase(id = "UTC007", method = "getHeadCandidates", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo works at the university in Kỹ thuật phần mềm and is active",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns 1 candidate \"Trần Quốc Bảo\"")
    void UTC007_getHeadCandidates_oneCandidate_returnList() throws Exception {
        given(facultyService.getHeadCandidates()).willReturn(List.of(HeadCandidateResponse.builder()
                .id(42L).teacherId(15L).fullName(HEAD_NAME).academicRank("TS.").majorName(MAJOR_NAME).build()));

        mockMvc.perform(get("/faculty/head-candidates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].fullName").value(HEAD_NAME));

        verify(facultyService).getHeadCandidates();
    }

    // getHeadCandidates()
    @Test
    @UnitTestCase(id = "UTC008", method = "getHeadCandidates", type = Type.BOUNDARY,
            precondition = "No lecturer is eligible to be head of major",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC008_getHeadCandidates_noCandidate_returnEmptyList() throws Exception {
        given(facultyService.getHeadCandidates()).willReturn(List.of());

        mockMvc.perform(get("/faculties/head-candidates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(facultyService).getHeadCandidates();
    }

    // ===== getById =====

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC009", method = "getById", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has 2 majors",
            input = "id = Khoa Công nghệ thông tin",
            returns = "HTTP 200, code 1000, returns \"Khoa Công nghệ thông tin\" with 2 majors")
    void UTC009_getById_existing_returnDetail() throws Exception {
        given(facultyService.getById(FACULTY_ID)).willReturn(FacultyDetailResponse.builder()
                .publicId(FACULTY_PUBLIC_ID).code("CNTT").name(FACULTY_NAME).statusCode(ActiveStatus.ACTIVE)
                .majors(List.of(new MajorResponse(UUID.randomUUID(), "KTPM", MAJOR_NAME),
                        new MajorResponse(UUID.randomUUID(), "CNTT", "Công nghệ thông tin")))
                .build());

        mockMvc.perform(get("/faculty/{id}", FACULTY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(FACULTY_NAME))
                .andExpect(jsonPath("$.data.majors.length()").value(2));

        verify(facultyService).getById(eq(FACULTY_ID));
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC010", method = "getById", type = Type.ABNORMAL,
            precondition = "No faculty in the system has the requested identifier",
            input = "id = non-existent faculty identifier",
            exception = "Khoa không tồn tại")
    void UTC010_getById_notFound_returnFacultyNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_NOT_FOUND)).given(facultyService).getById(FACULTY_ID);

        expectError(mockMvc.perform(get("/faculty/{id}", FACULTY_ID)), ErrorCode.FACULTY_NOT_FOUND);

        verify(facultyService).getById(eq(FACULTY_ID));
    }

    // ===== create =====

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "create", type = Type.NORMAL,
            precondition = "Faculty code CNTT and name \"Khoa Công nghệ thông tin\" are not used yet",
            input = "request = {code: \"CNTT\", name: \"Khoa Công nghệ thông tin\", description: \"Đào tạo ngành CNTT\", status: ACTIVE}",
            returns = "HTTP 200, code 1000, message \"Thêm mới khoa thành công\"")
    void UTC011_create_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(post("/faculty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(FULL_CREATE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_CREATE));

        FacultyCreationRequest request = capturedCreate();
        assertThat(request.getCode()).isEqualTo("CNTT");
        assertThat(request.getName()).isEqualTo(FACULTY_NAME);
        assertThat(request.getDescription()).isEqualTo("Đào tạo ngành CNTT");
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "create", type = Type.BOUNDARY,
            precondition = "Faculty code CNTT and name \"Khoa Công nghệ thông tin\" are not used yet",
            input = "request = {code: \"CNTT\", name: \"Khoa Công nghệ thông tin\", description: null, status: null}",
            returns = "HTTP 200, code 1000, message \"Thêm mới khoa thành công\" with only the required fields sent")
    void UTC012_create_onlyRequiredFields_returnSuccess() throws Exception {
        mockMvc.perform(post("/faculties")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"CNTT\", \"name\": \"Khoa Công nghệ thông tin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_CREATE));

        FacultyCreationRequest request = capturedCreate();
        assertThat(request.getCode()).isEqualTo("CNTT");
        assertThat(request.getName()).isEqualTo(FACULTY_NAME);
        assertThat(request.getDescription()).isNull();
        assertThat(request.getStatus()).isNull();
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "create", type = Type.ABNORMAL,
            input = "request = {code: \"\", name: \"Khoa Công nghệ thông tin\", other fields valid}",
            exception = "Mã khoa không được để trống")
    void UTC013_create_codeEmpty_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/faculty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"\", \"name\": \"Khoa Công nghệ thông tin\", \"status\": \"ACTIVE\"}")),
                ErrorCode.FACULTY_CODE_EMPTY);

        verifyNoInteractions(facultyService);
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "create", type = Type.ABNORMAL,
            input = "request = {code: \"CNTT\", name: null, other fields valid}",
            exception = "Tên khoa không được để trống")
    void UTC014_create_nameMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/faculty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"CNTT\", \"status\": \"ACTIVE\"}")),
                ErrorCode.FACULTY_NAME_EMPTY);

        verifyNoInteractions(facultyService);
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "create", type = Type.ABNORMAL,
            precondition = "Faculty code CNTT is already used by another faculty",
            input = "request = {code: \"CNTT\", other fields valid}",
            exception = "Mã khoa đã tồn tại trong hệ thống")
    void UTC015_create_codeExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_CODE_EXIST))
                .given(facultyService).create(any(FacultyCreationRequest.class));

        expectError(mockMvc.perform(post("/faculty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(FULL_CREATE_BODY)),
                ErrorCode.FACULTY_CODE_EXIST);

        assertThat(capturedCreate().getCode()).isEqualTo("CNTT");
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "create", type = Type.ABNORMAL,
            precondition = "Faculty name \"Khoa Công nghệ thông tin\" is already used by another faculty",
            input = "request = {name: \"Khoa Công nghệ thông tin\", other fields valid}",
            exception = "Tên khoa đã tồn tại trong hệ thống")
    void UTC016_create_nameExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_NAME_EXIST))
                .given(facultyService).create(any(FacultyCreationRequest.class));

        expectError(mockMvc.perform(post("/faculty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(FULL_CREATE_BODY)),
                ErrorCode.FACULTY_NAME_EXIST);

        assertThat(capturedCreate().getName()).isEqualTo(FACULTY_NAME);
    }

    // create(FacultyCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "create", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC017_create_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/faculty").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(facultyService);
    }

    // ===== update =====

    // update(String id, FacultyUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "update", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin exists",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {code: \"CNTT\", name: \"Khoa Công nghệ thông tin\", description: \"Đào tạo ngành CNTT\", status: ACTIVE}",
            returns = "HTTP 200, code 1000, message \"Cập nhật thông tin khoa thành công\"")
    void UTC018_update_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(put("/faculty/{id}", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("ACTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        FacultyUpdateRequest request = capturedUpdate();
        assertThat(request.getCode()).isEqualTo("CNTT");
        assertThat(request.getName()).isEqualTo(FACULTY_NAME);
        assertThat(request.getDescription()).isEqualTo("Đào tạo ngành CNTT");
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    // update(String id, FacultyUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.ABNORMAL,
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {code: \"CNTT\", name: \"Khoa Công nghệ thông tin\", status: null}",
            exception = "Trạng thái khoa không được để trống")
    void UTC019_update_statusMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/faculty/{id}", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"CNTT\", \"name\": \"Khoa Công nghệ thông tin\"}")),
                ErrorCode.FACULTY_STATUS_NULL);

        verifyNoInteractions(facultyService);
    }

    // update(String id, FacultyUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.BOUNDARY,
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {code: \"CNTT\", name: \"   \", status: ACTIVE}",
            exception = "Tên khoa không được để trống")
    void UTC020_update_nameOnlySpaces_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/faculty/{id}", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"CNTT\", \"name\": \"   \", \"status\": \"ACTIVE\"}")),
                ErrorCode.FACULTY_NAME_EMPTY);

        verifyNoInteractions(facultyService);
    }

    // update(String id, FacultyUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.ABNORMAL,
            precondition = "Khoa Công nghệ thông tin still has active majors",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {status: INACTIVE, other fields unchanged}",
            exception = "Không thể vô hiệu hóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó")
    void UTC021_update_deactivateWithActiveMajors_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_CANNOT_BE_DEACTIVATED))
                .given(facultyService).update(eq(FACULTY_ID), any(FacultyUpdateRequest.class));

        expectError(mockMvc.perform(put("/faculty/{id}", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("INACTIVE"))),
                ErrorCode.FACULTY_CANNOT_BE_DEACTIVATED);

        assertThat(capturedUpdate().getStatus()).isEqualTo(ActiveStatus.INACTIVE);
    }

    // update(String id, FacultyUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            precondition = "No faculty in the system has the requested identifier",
            input = "id = non-existent faculty identifier\n" +
                    "request = {code: \"CNTT\", name: \"Khoa Công nghệ thông tin\", status: ACTIVE, other fields valid}",
            exception = "Khoa không tồn tại")
    void UTC022_update_notFound_returnFacultyNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_NOT_FOUND))
                .given(facultyService).update(eq(FACULTY_ID), any(FacultyUpdateRequest.class));

        expectError(mockMvc.perform(put("/faculty/{id}", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("ACTIVE"))),
                ErrorCode.FACULTY_NOT_FOUND);

        FacultyUpdateRequest request = capturedUpdate();
        assertThat(request.getCode()).isEqualTo("CNTT");
        assertThat(request.getName()).isEqualTo(FACULTY_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    // ===== delete =====

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC023", method = "delete", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has no majors, students or lecturers",
            input = "id = Khoa Công nghệ thông tin",
            returns = "HTTP 200, code 1000, message \"Xóa thành công\"")
    void UTC023_delete_emptyFaculty_returnSuccess() throws Exception {
        mockMvc.perform(delete("/faculties/{id}", FACULTY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DELETE));

        verify(facultyService).delete(eq(FACULTY_ID));
    }

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC024", method = "delete", type = Type.ABNORMAL,
            precondition = "Khoa Công nghệ thông tin still has active majors",
            input = "id = Khoa Công nghệ thông tin",
            exception = "Không thể xóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó")
    void UTC024_delete_facultyHasData_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_CANNOT_BE_DELETED)).given(facultyService).delete(FACULTY_ID);

        expectError(mockMvc.perform(delete("/faculty/{id}", FACULTY_ID)), ErrorCode.FACULTY_CANNOT_BE_DELETED);

        verify(facultyService).delete(eq(FACULTY_ID));
    }

    // ===== getMajors =====

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC025", method = "getMajors", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has the active major Kỹ thuật phần mềm",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "keyword = \"phần mềm\"\n" +
                    "status = \"ACTIVE\"\n" +
                    "page = 1\n" +
                    "size = 5\n" +
                    "sortBy = \"name\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, returns major \"Kỹ thuật phần mềm\" on page 1 with 5 records per page, sorted by name in ascending order")
    void UTC025_getMajors_allParams_returnPage() throws Exception {
        given(facultyService.getMajorsByFaculty(eq(FACULTY_ID), eq("phần mềm"), eq("ACTIVE"), any(Pageable.class)))
                .willReturn(majorPage(1, 5));

        mockMvc.perform(get("/faculty/{id}/majors", FACULTY_ID)
                        .param("keyword", "phần mềm")
                        .param("status", "ACTIVE")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "name")
                        .param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content[0].name").value(MAJOR_NAME));

        assertPageable(capturedMajorPageable("phần mềm", "ACTIVE"), 1, 5, "name", Sort.Direction.ASC);
    }

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC026", method = "getMajors", type = Type.BOUNDARY,
            precondition = "Khoa Công nghệ thông tin has the major Kỹ thuật phần mềm",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, no filter applied, page 0 with 10 records per page, most recently created majors first")
    void UTC026_getMajors_noParams_useDefaults() throws Exception {
        given(facultyService.getMajorsByFaculty(eq(FACULTY_ID), isNull(), isNull(), any(Pageable.class)))
                .willReturn(majorPage(0, 10));

        mockMvc.perform(get("/faculties/{id}/majors", FACULTY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        assertPageable(capturedMajorPageable(null, null), 0, 10, "createdAt", Sort.Direction.DESC);
    }

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC027", method = "getMajors", type = Type.BOUNDARY,
            precondition = "Khoa Công nghệ thông tin has the major Kỹ thuật phần mềm",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"code\"\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, sorting majors by code is not supported so the most recently created majors are shown first")
    void UTC027_getMajors_sortByCode_fallBackToCreatedAt() throws Exception {
        given(facultyService.getMajorsByFaculty(eq(FACULTY_ID), isNull(), isNull(), any(Pageable.class)))
                .willReturn(majorPage(0, 10));

        mockMvc.perform(get("/faculty/{id}/majors", FACULTY_ID).param("sortBy", "code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedMajorPageable(null, null), 0, 10, "createdAt", Sort.Direction.DESC);
    }

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC028", method = "getMajors", type = Type.ABNORMAL,
            precondition = "No faculty in the system has the requested identifier",
            input = "id = non-existent faculty identifier\n" +
                    "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            exception = "Khoa không tồn tại")
    void UTC028_getMajors_facultyNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.FACULTY_NOT_FOUND))
                .given(facultyService).getMajorsByFaculty(eq(FACULTY_ID), isNull(), isNull(), any(Pageable.class));

        expectError(mockMvc.perform(get("/faculty/{id}/majors", FACULTY_ID)), ErrorCode.FACULTY_NOT_FOUND);

        assertPageable(capturedMajorPageable(null, null), 0, 10, "createdAt", Sort.Direction.DESC);
    }

    // ===== addMajor =====

    // addMajor(String id, MajorCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "addMajor", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has no major named \"Kỹ thuật phần mềm\"; lecturer Trần Quốc Bảo (number 15) is eligible as head of major",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {code: \"KTPM\", name: \"Kỹ thuật phần mềm\", status: ACTIVE, headTeacherId: 15}",
            returns = "HTTP 200, code 1000, message \"Thêm mới ngành thành công\"")
    void UTC029_addMajor_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(post("/faculty/{id}/majors", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ADD_MAJOR_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ADD_MAJOR));

        MajorCreationRequest request = capturedAddMajor();
        assertThat(request.getCode()).isEqualTo("KTPM");
        assertThat(request.getName()).isEqualTo(MAJOR_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(request.getHeadTeacherId()).isEqualTo(15L);
    }

    // addMajor(String id, MajorCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "addMajor", type = Type.ABNORMAL,
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {name: \"\", other fields valid}",
            exception = "Tên ngành không được để trống")
    void UTC030_addMajor_nameEmpty_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/faculty/{id}/majors", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"KTPM\", \"name\": \"\", \"status\": \"ACTIVE\"}")),
                ErrorCode.MAJOR_NAME_EMPTY);

        verifyNoInteractions(facultyService);
    }

    // addMajor(String id, MajorCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "addMajor", type = Type.ABNORMAL,
            precondition = "Khoa Công nghệ thông tin already has a major named \"Kỹ thuật phần mềm\"",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", other fields valid}",
            exception = "Tên ngành đã tồn tại trong cùng một khoa")
    void UTC031_addMajor_nameExistInFaculty_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NAME_EXIST_IN_FACULTY))
                .given(facultyService).addMajor(eq(FACULTY_ID), any(MajorCreationRequest.class));

        expectError(mockMvc.perform(post("/faculty/{id}/majors", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ADD_MAJOR_BODY)),
                ErrorCode.MAJOR_NAME_EXIST_IN_FACULTY);

        assertThat(capturedAddMajor().getName()).isEqualTo(MAJOR_NAME);
    }

    // addMajor(String id, MajorCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "addMajor", type = Type.ABNORMAL,
            precondition = "Major code KTPM is already used by another major",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {code: \"KTPM\", other fields valid}",
            exception = "Mã ngành đã tồn tại trong hệ thống")
    void UTC032_addMajor_codeExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_CODE_EXIST))
                .given(facultyService).addMajor(eq(FACULTY_ID), any(MajorCreationRequest.class));

        expectError(mockMvc.perform(post("/faculties/{id}/majors", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ADD_MAJOR_BODY)),
                ErrorCode.MAJOR_CODE_EXIST);

        assertThat(capturedAddMajor().getCode()).isEqualTo("KTPM");
    }

    // addMajor(String id, MajorCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "addMajor", type = Type.ABNORMAL,
            precondition = "No lecturer in the system has number 15",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "request = {headTeacherId: 15, other fields valid}",
            exception = "Tài khoản được chọn làm Trưởng ngành không tồn tại")
    void UTC033_addMajor_headNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.HEAD_OF_MAJOR_NOT_FOUND))
                .given(facultyService).addMajor(eq(FACULTY_ID), any(MajorCreationRequest.class));

        expectError(mockMvc.perform(post("/faculty/{id}/majors", FACULTY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ADD_MAJOR_BODY)),
                ErrorCode.HEAD_OF_MAJOR_NOT_FOUND);

        assertThat(capturedAddMajor().getHeadTeacherId()).isEqualTo(15L);
    }

    // ===== Bổ sung case để phủ đủ nhánh sắp xếp và phân trang =====

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC034", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Khoa Công nghệ thông tin",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"status\"\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, faculties sorted by status in descending order")
    void UTC034_getAll_sortByStatus_returnPage() throws Exception {
        given(facultyService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculty").param("sortBy", "status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedFacultyPageable(null, null), 0, 10, "status", Sort.Direction.DESC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC035", method = "getAll", type = Type.NORMAL,
            precondition = "The system has Khoa Công nghệ thông tin",
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"id\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, faculties sorted by identifier in ascending order")
    void UTC035_getAll_sortByIdAsc_returnPage() throws Exception {
        given(facultyService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(facultyPage());

        mockMvc.perform(get("/faculty").param("sortBy", "id").param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedFacultyPageable(null, null), 0, 10, "id", Sort.Direction.ASC);
    }

    // getAll(String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC036", method = "getAll", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "status = null\n" +
                    "page = -1\n" +
                    "size = not sent\n" +
                    "sortBy = not sent\n" +
                    "sortDir = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC036_getAll_negativePage_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/faculty").param("page", "-1")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(facultyService);
    }

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC037", method = "getMajors", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has major Kỹ thuật phần mềm",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"status\"\n" +
                    "sortDir = not sent",
            returns = "HTTP 200, code 1000, majors sorted by status in descending order")
    void UTC037_getMajors_sortByStatus_returnPage() throws Exception {
        given(facultyService.getMajorsByFaculty(eq(FACULTY_ID), isNull(), isNull(), any(Pageable.class)))
                .willReturn(majorPage(0, 10));

        mockMvc.perform(get("/faculty/{id}/majors", FACULTY_ID).param("sortBy", "status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedMajorPageable(null, null), 0, 10, "status", Sort.Direction.DESC);
    }

    // getMajors(String id, String keyword, String status, int page, int size, String sortBy, String sortDir)
    @Test
    @UnitTestCase(id = "UTC038", method = "getMajors", type = Type.NORMAL,
            precondition = "Khoa Công nghệ thông tin has major Kỹ thuật phần mềm",
            input = "id = Khoa Công nghệ thông tin\n" +
                    "keyword = null\n" +
                    "status = null\n" +
                    "page = not sent\n" +
                    "size = not sent\n" +
                    "sortBy = \"id\"\n" +
                    "sortDir = \"ASC\"",
            returns = "HTTP 200, code 1000, majors sorted by identifier in ascending order")
    void UTC038_getMajors_sortByIdAsc_returnPage() throws Exception {
        given(facultyService.getMajorsByFaculty(eq(FACULTY_ID), isNull(), isNull(), any(Pageable.class)))
                .willReturn(majorPage(0, 10));

        mockMvc.perform(get("/faculty/{id}/majors", FACULTY_ID).param("sortBy", "id").param("sortDir", "ASC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertPageable(capturedMajorPageable(null, null), 0, 10, "id", Sort.Direction.ASC);
    }
}
