package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.service.StudentService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class StudentControllerTest {

    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final byte[] FILE_BYTES = {80, 75, 3, 4, 1, 2, 3};

    // Học kỳ 1 năm học 2025-2026, ngành Kỹ thuật phần mềm, sinh viên Lê Trung Đức
    private static final UUID SEMESTER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MAJOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID STUDENT_UUID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final String STUDENT_ID = STUDENT_UUID.toString();
    private static final String UNKNOWN_ID = "44444444-4444-4444-4444-444444444444";

    private static final String STUDENT_CODE = "2251172489";
    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String STUDENT_EMAIL = "2251172489@gmail.com";
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";
    private static final String CLASS_NAME = "64KTPM3";
    private static final String BATCH = "K64";
    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án tốt nghiệp";

    private static final String IMPORT_DONE = "Xử lý file import hoàn tất";
    private static final String CREATE_LIST_DONE = "Xử lý danh sách sinh viên hoàn tất";

    @Mock
    StudentService studentService;

    @InjectMocks
    StudentController studentController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        // Pageable cho danh sách, Sort riêng cho 2 API xuất Excel
        mockMvc = MockMvcBuilders.standaloneSetup(studentController)
                .setControllerAdvice(new GlobalException())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver(),
                        new SortHandlerMethodArgumentResolver())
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

    private MockMultipartFile excelFile(String fileName) {
        return new MockMultipartFile("file", fileName, XLSX_CONTENT_TYPE, FILE_BYTES);
    }

    private StudentResponse studentRow() {
        return StudentResponse.builder()
                .publicId(STUDENT_UUID).studentCode(STUDENT_CODE).name(STUDENT_NAME)
                .className(CLASS_NAME).batch(BATCH).majorName(MAJOR_NAME)
                .status("STAGE_1_ADVISOR_ASSIGNED").accountStatus(true)
                .build();
    }

    private StudentAccountResponse accountRow() {
        return StudentAccountResponse.builder()
                .publicId(STUDENT_UUID).studentCode(STUDENT_CODE).name(STUDENT_NAME).email(STUDENT_EMAIL)
                .className(CLASS_NAME).batch(BATCH).majorName(MAJOR_NAME).accountStatus(true)
                .build();
    }

    private StudentDetailResponse studentDetail() {
        return StudentDetailResponse.builder()
                .publicId(STUDENT_UUID).studentCode(STUDENT_CODE).name(STUDENT_NAME).email(STUDENT_EMAIL)
                .phone("0912345678").majorName(MAJOR_NAME).className(CLASS_NAME).batch(BATCH)
                .accountStatus(true)
                .build();
    }

    private StudentImportResponse importResult(int total, int success, int error) {
        return StudentImportResponse.builder()
                .totalRows(total).successCount(success).warningCount(0).errorCount(error)
                .rowResults(List.of())
                .build();
    }

    private StudentCreationRequest creationRequest(String studentCode, String lastName, String email) {
        return StudentCreationRequest.builder()
                .studentCode(studentCode).firstName("Lê Trung").lastName(lastName).email(email)
                .phone("0912345678").batch(BATCH).className(CLASS_NAME).major(MAJOR_NAME)
                .build();
    }

    private StudentUpdateRequest updateRequest(String className, String email) {
        return StudentUpdateRequest.builder()
                .studentCode(STUDENT_CODE).firstName("Lê Trung").lastName("Đức").email(email)
                .phone("0912345678").batch(BATCH).className(className)
                .build();
    }

    private StudentAccountUpdateRequest accountUpdateRequest(String major, Boolean accountStatus) {
        return StudentAccountUpdateRequest.builder()
                .studentCode(STUDENT_CODE).firstName("Lê Trung").lastName("Đức").email(STUDENT_EMAIL)
                .phone("0912345678").batch(BATCH).className(CLASS_NAME).major(major)
                .accountStatus(accountStatus)
                .build();
    }

    // ===== getImportTemplate =====

    // getImportTemplate()
    @Test
    @UnitTestCase(id = "UTC001", method = "getImportTemplate", type = Type.NORMAL,
            input = "N/A",
            returns = "HTTP 200, the Excel file mau_import_sinh_vien.xlsx is downloaded")
    void UTC001_getImportTemplate_request_returnTemplateFile() throws Exception {
        MvcResult result = mockMvc.perform(get("/student/import/template"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"mau_import_sinh_vien.xlsx\""))
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
        verifyNoInteractions(studentService);
    }

    // ===== getAllStudent =====

    // getAllStudent(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (K64, Kỹ thuật phần mềm) has an assigned advisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"đức\"\n" +
                    "batch = \"K64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = \"STAGE_1_ADVISOR_ASSIGNED\"\n" +
                    "pageable = page 0, size 15, sorted by name in ascending order",
            returns = "HTTP 200, code 1000, returns 1 student named \"Lê Trung Đức\"")
    void UTC002_getAllStudent_allFilters_returnStudentPage() throws Exception {
        Pageable pageable = PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "name"));
        Page<StudentResponse> page = new PageImpl<>(List.of(studentRow()), pageable, 1);
        given(studentService.getAllStudents(SEMESTER_ID, "đức", BATCH, MAJOR_ID, "STAGE_1_ADVISOR_ASSIGNED", pageable))
                .willReturn(page);

        mockMvc.perform(get("/student")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("keyword", "đức")
                        .param("batch", BATCH)
                        .param("majorId", MAJOR_ID.toString())
                        .param("status", "STAGE_1_ADVISOR_ASSIGNED")
                        .param("page", "0")
                        .param("size", "15")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.content[0].studentCode").value(STUDENT_CODE));

        verify(studentService).getAllStudents(eq(SEMESTER_ID), eq("đức"), eq(BATCH), eq(MAJOR_ID),
                eq("STAGE_1_ADVISOR_ASSIGNED"), eq(pageable));
    }

    // getAllStudent(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllStudent", type = Type.BOUNDARY,
            precondition = "The current semester has no students",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = not provided (default page 0, size 15, unsorted)",
            returns = "HTTP 200, code 1000, empty list on the first page of 15 records")
    void UTC003_getAllStudent_noParams_useDefaultPageable() throws Exception {
        Pageable pageable = PageRequest.of(0, 15);
        given(studentService.getAllStudents(null, null, null, null, null, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        mockMvc.perform(get("/student"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(0));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentService).getAllStudents(isNull(), isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
        assertThat(captor.getValue().getSort().isUnsorted()).isTrue();
    }

    // getAllStudent(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllStudent", type = Type.ABNORMAL,
            input = "semesterId = \"abc\"\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = not provided",
            returns = "HTTP 400, code 1006, the student list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getAllStudent_semesterIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/student").param("semesterId", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // getAllStudent(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAllStudent", type = Type.ABNORMAL,
            precondition = "\"ABC\" is not a valid student status",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"ABC\"\n" +
                    "pageable = not provided (default page 0, size 15)",
            returns = "HTTP 400, code 3026",
            exception = "Trạng thái lọc không hợp lệ")
    void UTC005_getAllStudent_statusInvalid_returnStatusFilterInvalid() throws Exception {
        Pageable pageable = PageRequest.of(0, 15);
        willThrow(new AppException(ErrorCode.STUDENT_STATUS_FILTER_INVALID))
                .given(studentService).getAllStudents(null, null, null, null, "ABC", pageable);

        expectError(mockMvc.perform(get("/student").param("status", "ABC")), ErrorCode.STUDENT_STATUS_FILTER_INVALID);

        verify(studentService).getAllStudents(isNull(), isNull(), isNull(), isNull(), eq("ABC"), eq(pageable));
    }

    // getAllStudent(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAllStudent", type = Type.ABNORMAL,
            precondition = "The student list cannot be sorted by password",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 15, sorted by password in ascending order",
            returns = "HTTP 400, code 1008",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC006_getAllStudent_sortFieldInvalid_returnInvalidSortField() throws Exception {
        Pageable pageable = PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "password"));
        willThrow(new AppException(ErrorCode.INVALID_SORT_FIELD))
                .given(studentService).getAllStudents(null, null, null, null, null, pageable);

        expectError(mockMvc.perform(get("/student").param("sort", "password,asc")), ErrorCode.INVALID_SORT_FIELD);

        verify(studentService).getAllStudents(isNull(), isNull(), isNull(), isNull(), isNull(), eq(pageable));
    }

    // ===== exportStudents =====

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC007", method = "exportStudents", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has students matching the filters",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"đức\"\n" +
                    "batch = \"K64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = \"STAGE_1_ADVISOR_ASSIGNED\"\n" +
                    "sort = sorted by name in ascending order",
            returns = "HTTP 200, the Excel file danh_sach_sinh_vien.xlsx is downloaded")
    void UTC007_exportStudents_allFilters_returnExcelFile() throws Exception {
        Sort sort = Sort.by(Sort.Direction.ASC, "name");
        given(studentService.exportStudents(SEMESTER_ID, "đức", BATCH, MAJOR_ID, "STAGE_1_ADVISOR_ASSIGNED", sort))
                .willReturn(FILE_BYTES);

        mockMvc.perform(get("/student/export")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("keyword", "đức")
                        .param("batch", BATCH)
                        .param("majorId", MAJOR_ID.toString())
                        .param("status", "STAGE_1_ADVISOR_ASSIGNED")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"danh_sach_sinh_vien.xlsx\""))
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(content().bytes(FILE_BYTES));

        verify(studentService).exportStudents(eq(SEMESTER_ID), eq("đức"), eq(BATCH), eq(MAJOR_ID),
                eq("STAGE_1_ADVISOR_ASSIGNED"), eq(sort));
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC008", method = "exportStudents", type = Type.BOUNDARY,
            precondition = "The current semester has students",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = unsorted",
            returns = "HTTP 200, the Excel file danh_sach_sinh_vien.xlsx is downloaded")
    void UTC008_exportStudents_noParams_returnExcelFile() throws Exception {
        given(studentService.exportStudents(null, null, null, null, null, Sort.unsorted())).willReturn(FILE_BYTES);

        mockMvc.perform(get("/student/export"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"danh_sach_sinh_vien.xlsx\""))
                .andExpect(content().bytes(FILE_BYTES));

        verify(studentService).exportStudents(isNull(), isNull(), isNull(), isNull(), isNull(), eq(Sort.unsorted()));
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC009", method = "exportStudents", type = Type.ABNORMAL,
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = \"abc\"\n" +
                    "status = null\n" +
                    "sort = unsorted",
            returns = "HTTP 400, code 1006, no file is exported",
            exception = "Yêu cầu không hợp lệ")
    void UTC009_exportStudents_majorIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/student/export").param("majorId", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC010", method = "exportStudents", type = Type.ABNORMAL,
            precondition = "The system fails to generate the Excel file",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = unsorted",
            returns = "HTTP 500, code 4000, error message instead of a file",
            exception = "Không tạo được file Excel, vui lòng thử lại")
    void UTC010_exportStudents_writeFail_returnExportFail() throws Exception {
        willThrow(new AppException(ErrorCode.FILE_EXPORT_FAIL))
                .given(studentService).exportStudents(null, null, null, null, null, Sort.unsorted());

        expectError(mockMvc.perform(get("/student/export")), ErrorCode.FILE_EXPORT_FAIL);

        verify(studentService).exportStudents(isNull(), isNull(), isNull(), isNull(), isNull(), eq(Sort.unsorted()));
    }

    // ===== getMyInfo =====

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC011", method = "getMyInfo", type = Type.NORMAL,
            precondition = "Logged-in student Lê Trung Đức has the topic \"Hệ thống quản lý đồ án tốt nghiệp\" in the current semester",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns student \"Lê Trung Đức\" with their topic")
    void UTC011_getMyInfo_studentHasTopic_returnInfo() throws Exception {
        given(studentService.getMyInfo()).willReturn(StudentMyInfoResponse.builder()
                .name(STUDENT_NAME).studentCode(STUDENT_CODE).topicName(TOPIC_NAME).majorName(MAJOR_NAME)
                .build());

        mockMvc.perform(get("/student/my-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        verify(studentService).getMyInfo();
    }

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC012", method = "getMyInfo", type = Type.ABNORMAL,
            precondition = "The logged-in account has no student profile",
            input = "N/A",
            returns = "HTTP 404, code 3008",
            exception = "Sinh viên không tồn tại")
    void UTC012_getMyInfo_studentNotFound_returnStudentNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_FOUND)).given(studentService).getMyInfo();

        expectError(mockMvc.perform(get("/student/my-info")), ErrorCode.STUDENT_NOT_FOUND);

        verify(studentService).getMyInfo();
    }

    // ===== updateMyInfo =====

    // updateMyInfo(StudentMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "updateMyInfo", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức currently has phone number 0912345678",
            input = "request = {firstName: \"Lê Trung\", lastName: \"Đức\", phone: \"0987654321\"}",
            returns = "HTTP 200, code 1000, message \"Đã cập nhật: Số điện thoại\"")
    void UTC013_updateMyInfo_phoneChanged_returnUpdated() throws Exception {
        given(studentService.updateMyInfo(any(StudentMyInfoUpdateRequest.class)))
                .willReturn(new StudentCreationResult(1000, "Đã cập nhật: Số điện thoại"));

        mockMvc.perform(put("/student/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new StudentMyInfoUpdateRequest("Lê Trung", "Đức", "0987654321"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Số điện thoại"));

        ArgumentCaptor<StudentMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(StudentMyInfoUpdateRequest.class);
        verify(studentService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Lê Trung");
        assertThat(captor.getValue().getLastName()).isEqualTo("Đức");
        assertThat(captor.getValue().getPhone()).isEqualTo("0987654321");
    }

    // updateMyInfo(StudentMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "updateMyInfo", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has exactly the submitted information",
            input = "request = {firstName: \"Lê Trung\", lastName: \"Đức\", phone: \"0912345678\"}",
            returns = "HTTP 200, code 1103, message \"Thông tin sinh viên không thay đổi\"")
    void UTC014_updateMyInfo_noChange_returnWarning() throws Exception {
        given(studentService.updateMyInfo(any(StudentMyInfoUpdateRequest.class)))
                .willReturn(new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                        ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage()));

        mockMvc.perform(put("/student/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new StudentMyInfoUpdateRequest("Lê Trung", "Đức", "0912345678"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1103))
                .andExpect(jsonPath("$.message").value("Thông tin sinh viên không thay đổi"));

        ArgumentCaptor<StudentMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(StudentMyInfoUpdateRequest.class);
        verify(studentService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Lê Trung");
        assertThat(captor.getValue().getLastName()).isEqualTo("Đức");
        assertThat(captor.getValue().getPhone()).isEqualTo("0912345678");
    }

    // updateMyInfo(StudentMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "Phone number 0987654321 is already used by another account",
            input = "request = {firstName: \"Lê Trung\", lastName: \"Đức\", phone: \"0987654321\"}",
            returns = "HTTP 409, code 3014",
            exception = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC015_updateMyInfo_phoneDuplicated_returnAccountDuplicated() throws Exception {
        String message = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống";
        willThrow(new AppException(ErrorCode.ACCOUNT_DUPLICATED, message))
                .given(studentService).updateMyInfo(any(StudentMyInfoUpdateRequest.class));

        expectError(mockMvc.perform(put("/student/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new StudentMyInfoUpdateRequest("Lê Trung", "Đức", "0987654321")))),
                ErrorCode.ACCOUNT_DUPLICATED, message);

        ArgumentCaptor<StudentMyInfoUpdateRequest> captor = ArgumentCaptor.forClass(StudentMyInfoUpdateRequest.class);
        verify(studentService).updateMyInfo(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Lê Trung");
        assertThat(captor.getValue().getLastName()).isEqualTo("Đức");
        assertThat(captor.getValue().getPhone()).isEqualTo("0987654321");
    }

    // updateMyInfo(StudentMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "updateMyInfo", type = Type.ABNORMAL,
            input = "request = malformed JSON \"{\\\"firstName\\\": \"",
            returns = "HTTP 400, code 1006, information is not updated",
            exception = "Yêu cầu không hợp lệ")
    void UTC016_updateMyInfo_malformedJson_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/student/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\": ")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== getStudentDetail =====

    // getStudentDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "getStudentDetail", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức exists in the system",
            input = "publicId = student Lê Trung Đức",
            returns = "HTTP 200, code 1000, returns details of student \"Lê Trung Đức\"")
    void UTC017_getStudentDetail_existingStudent_returnDetail() throws Exception {
        given(studentService.getStudentDetail(STUDENT_ID)).willReturn(studentDetail());

        mockMvc.perform(get("/student/{publicId}", STUDENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.studentCode").value(STUDENT_CODE));

        verify(studentService).getStudentDetail(eq(STUDENT_ID));
    }

    // getStudentDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "getStudentDetail", type = Type.ABNORMAL,
            precondition = "No student has identifier \"abc\"",
            input = "publicId = \"abc\"",
            returns = "HTTP 404, code 3008",
            exception = "Sinh viên không tồn tại")
    void UTC018_getStudentDetail_invalidId_returnStudentNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_FOUND)).given(studentService).getStudentDetail("abc");

        expectError(mockMvc.perform(get("/student/{publicId}", "abc")), ErrorCode.STUDENT_NOT_FOUND);

        verify(studentService).getStudentDetail(eq("abc"));
    }

    // ===== importStudents =====

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC019", method = "importStudents", type = Type.NORMAL,
            precondition = "The current semester is open; the file has 3 rows, 2 valid and 1 invalid",
            input = "file = danh_sach_sinh_vien.xlsx (Excel file following the template)",
            returns = "HTTP 200, code 1000, message \"Xử lý file import hoàn tất\", 2 rows succeeded, 1 failed")
    void UTC019_importStudents_validFile_returnImportResult() throws Exception {
        given(studentService.importStudents(any(MultipartFile.class))).willReturn(importResult(3, 2, 1));

        mockMvc.perform(multipart("/student/import").file(excelFile("danh_sach_sinh_vien.xlsx")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(IMPORT_DONE))
                .andExpect(jsonPath("$.data.totalRows").value(3))
                .andExpect(jsonPath("$.data.successCount").value(2))
                .andExpect(jsonPath("$.data.errorCount").value(1));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(studentService).importStudents(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("danh_sach_sinh_vien.xlsx");
        assertThat(captor.getValue().getBytes()).isEqualTo(FILE_BYTES);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC020", method = "importStudents", type = Type.ABNORMAL,
            input = "file = not attached",
            returns = "HTTP 400, code 4000, nothing is imported",
            exception = "File import không được để trống")
    void UTC020_importStudents_fileMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/student/import")), ErrorCode.FILE_EMPTY);

        verifyNoInteractions(studentService);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC021", method = "importStudents", type = Type.ABNORMAL,
            precondition = "Only .xlsx files can be imported",
            input = "file = danh_sach_sinh_vien.csv",
            returns = "HTTP 400, code 4000",
            exception = "File import phải có định dạng .xlsx")
    void UTC021_importStudents_csvFile_returnInvalidFormat() throws Exception {
        willThrow(new AppException(ErrorCode.FILE_INVALID_FORMAT))
                .given(studentService).importStudents(any(MultipartFile.class));

        expectError(mockMvc.perform(multipart("/student/import")
                        .file(new MockMultipartFile("file", "danh_sach_sinh_vien.csv", "text/csv", FILE_BYTES))),
                ErrorCode.FILE_INVALID_FORMAT);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(studentService).importStudents(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("danh_sach_sinh_vien.csv");
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC022", method = "importStudents", type = Type.ABNORMAL,
            precondition = "No semester is currently in progress",
            input = "file = danh_sach_sinh_vien.xlsx (Excel file following the template)",
            returns = "HTTP 409, code 3030",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC022_importStudents_noCurrentSemester_returnCurrentSemesterNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND))
                .given(studentService).importStudents(any(MultipartFile.class));

        expectError(mockMvc.perform(multipart("/student/import").file(excelFile("danh_sach_sinh_vien.xlsx"))),
                ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(studentService).importStudents(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("danh_sach_sinh_vien.xlsx");
    }

    // ===== createStudents =====

    // createStudents(List<StudentCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC023", method = "createStudents", type = Type.NORMAL,
            precondition = "The current semester is open; both students are new",
            input = "requests = [{studentCode: \"2251172489\", lastName: \"Đức\", other fields valid}, " +
                    "{studentCode: \"2251172490\", lastName: \"Minh\", other fields valid}]",
            returns = "HTTP 200, code 1000, message \"Xử lý danh sách sinh viên hoàn tất\", 2 rows succeeded")
    @SuppressWarnings("unchecked")
    void UTC023_createStudents_twoValidStudents_returnResult() throws Exception {
        List<StudentCreationRequest> requests = List.of(
                creationRequest(STUDENT_CODE, "Đức", STUDENT_EMAIL),
                creationRequest("2251172490", "Minh", "2251172490@gmail.com"));
        given(studentService.createStudents(anyList())).willReturn(importResult(2, 2, 0));

        mockMvc.perform(post("/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(requests)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(CREATE_LIST_DONE))
                .andExpect(jsonPath("$.data.successCount").value(2));

        ArgumentCaptor<List<StudentCreationRequest>> captor = ArgumentCaptor.forClass(List.class);
        verify(studentService).createStudents(captor.capture());
        assertThat(captor.getValue()).extracting(StudentCreationRequest::getStudentCode)
                .containsExactly(STUDENT_CODE, "2251172490");
        assertThat(captor.getValue()).extracting(StudentCreationRequest::getLastName)
                .containsExactly("Đức", "Minh");
    }

    // createStudents(List<StudentCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC024", method = "createStudents", type = Type.BOUNDARY,
            input = "requests = []",
            returns = "HTTP 400, code 4000",
            exception = "Danh sách sinh viên không được để trống")
    @SuppressWarnings("unchecked")
    void UTC024_createStudents_emptyList_returnListEmpty() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_LIST_EMPTY)).given(studentService).createStudents(anyList());

        expectError(mockMvc.perform(post("/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]")),
                ErrorCode.STUDENT_LIST_EMPTY);

        ArgumentCaptor<List<StudentCreationRequest>> captor = ArgumentCaptor.forClass(List.class);
        verify(studentService).createStudents(captor.capture());
        assertThat(captor.getValue()).isEmpty();
    }

    // createStudents(List<StudentCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC025", method = "createStudents", type = Type.ABNORMAL,
            input = "requests = not provided (empty request body)",
            returns = "HTTP 400, code 1006, no student is added",
            exception = "Yêu cầu không hợp lệ")
    void UTC025_createStudents_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/student").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== getMyMajor =====

    // getMyMajor()
    @Test
    @UnitTestCase(id = "UTC026", method = "getMyMajor", type = Type.NORMAL,
            precondition = "The logged-in head of major is in charge of Kỹ thuật phần mềm",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns major \"Kỹ thuật phần mềm\"")
    void UTC026_getMyMajor_headOfMajor_returnMajor() throws Exception {
        given(studentService.getMyMajor()).willReturn(MajorResponse.builder()
                .publicId(MAJOR_ID).code("7480103").name(MAJOR_NAME).build());

        mockMvc.perform(get("/student/my-major"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(MAJOR_NAME))
                .andExpect(jsonPath("$.data.publicId").value(MAJOR_ID.toString()));

        verify(studentService).getMyMajor();
    }

    // getMyMajor()
    @Test
    @UnitTestCase(id = "UTC027", method = "getMyMajor", type = Type.ABNORMAL,
            precondition = "The logged-in lecturer is not in charge of any major",
            input = "N/A",
            returns = "HTTP 403, code 3018",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC027_getMyMajor_noMajorInCharge_returnMajorNotInScope() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).given(studentService).getMyMajor();

        expectError(mockMvc.perform(get("/student/my-major")), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(studentService).getMyMajor();
    }

    // ===== getBatches =====

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getBatches", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has Kỹ thuật phần mềm students of batches K64 and K65",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "HTTP 200, code 1000, returns batches K64, K65")
    void UTC028_getBatches_semesterAndMajor_returnBatches() throws Exception {
        given(studentService.getBatches(SEMESTER_ID, MAJOR_ID)).willReturn(List.of("K64", "K65"));

        mockMvc.perform(get("/student/batch")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("majorId", MAJOR_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0]").value("K64"))
                .andExpect(jsonPath("$.data[1]").value("K65"));

        verify(studentService).getBatches(eq(SEMESTER_ID), eq(MAJOR_ID));
    }

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getBatches", type = Type.BOUNDARY,
            precondition = "No semester is currently in progress",
            input = "semesterId = null\n" +
                    "majorId = null",
            returns = "HTTP 200, code 1000, empty batch list")
    void UTC029_getBatches_noParams_returnEmptyList() throws Exception {
        given(studentService.getBatches(null, null)).willReturn(List.of());

        mockMvc.perform(get("/student/batch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(studentService).getBatches(isNull(), isNull());
    }

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC030", method = "getBatches", type = Type.ABNORMAL,
            input = "semesterId = \"abc\"\n" +
                    "majorId = null",
            returns = "HTTP 400, code 1006, the batch list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_getBatches_semesterIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/student/batch").param("semesterId", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== getAllBatches =====

    // getAllBatches()
    @Test
    @UnitTestCase(id = "UTC031", method = "getAllBatches", type = Type.NORMAL,
            precondition = "The system has students of batches K63, K64 and K65",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns batches K63, K64, K65")
    void UTC031_getAllBatches_studentsExist_returnBatches() throws Exception {
        given(studentService.getAllBatches()).willReturn(List.of("K63", "K64", "K65"));

        mockMvc.perform(get("/student/batch/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0]").value("K63"))
                .andExpect(jsonPath("$.data[2]").value("K65"));

        verify(studentService).getAllBatches();
    }

    // getAllBatches()
    @Test
    @UnitTestCase(id = "UTC032", method = "getAllBatches", type = Type.BOUNDARY,
            precondition = "The system has no students",
            input = "N/A",
            returns = "HTTP 200, code 1000, empty batch list")
    void UTC032_getAllBatches_noStudents_returnEmptyList() throws Exception {
        given(studentService.getAllBatches()).willReturn(List.of());

        mockMvc.perform(get("/student/batch/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(studentService).getAllBatches();
    }

    // ===== updateStudent =====

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "updateStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức currently belongs to class 64KTPM3",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {className: \"64KTPM1\", other fields unchanged}",
            returns = "HTTP 200, code 1000, message \"Đã cập nhật: Lớp\"")
    void UTC033_updateStudent_classChanged_returnUpdated() throws Exception {
        given(studentService.updateStudent(eq(STUDENT_ID), any(StudentUpdateRequest.class)))
                .willReturn(new StudentCreationResult(1000, "Đã cập nhật: Lớp"));

        mockMvc.perform(put("/student/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest("64KTPM1", STUDENT_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Lớp"));

        ArgumentCaptor<StudentUpdateRequest> captor = ArgumentCaptor.forClass(StudentUpdateRequest.class);
        verify(studentService).updateStudent(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getClassName()).isEqualTo("64KTPM1");
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "updateStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has exactly the submitted information",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {className: \"64KTPM3\", other fields unchanged}",
            returns = "HTTP 200, code 1103, message \"Thông tin sinh viên không thay đổi\"")
    void UTC034_updateStudent_noChange_returnWarning() throws Exception {
        given(studentService.updateStudent(eq(STUDENT_ID), any(StudentUpdateRequest.class)))
                .willReturn(new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                        ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage()));

        mockMvc.perform(put("/student/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(CLASS_NAME, STUDENT_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1103))
                .andExpect(jsonPath("$.message").value("Thông tin sinh viên không thay đổi"));

        ArgumentCaptor<StudentUpdateRequest> captor = ArgumentCaptor.forClass(StudentUpdateRequest.class);
        verify(studentService).updateStudent(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getClassName()).isEqualTo(CLASS_NAME);
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "The student to be updated does not exist",
            input = "publicId = non-existent student identifier\n" +
                    "request = {className: \"64KTPM1\", other fields valid}",
            returns = "HTTP 404, code 3008",
            exception = "Sinh viên không tồn tại")
    void UTC035_updateStudent_studentNotFound_returnStudentNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_FOUND))
                .given(studentService).updateStudent(eq(UNKNOWN_ID), any(StudentUpdateRequest.class));

        expectError(mockMvc.perform(put("/student/{publicId}", UNKNOWN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest("64KTPM1", STUDENT_EMAIL)))),
                ErrorCode.STUDENT_NOT_FOUND);

        ArgumentCaptor<StudentUpdateRequest> captor = ArgumentCaptor.forClass(StudentUpdateRequest.class);
        verify(studentService).updateStudent(eq(UNKNOWN_ID), captor.capture());
        assertThat(captor.getValue().getClassName()).isEqualTo("64KTPM1");
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "Email minh@gmail.com is already used by another account",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {email: \"minh@gmail.com\", other fields unchanged}",
            returns = "HTTP 409, code 3014",
            exception = "Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC036_updateStudent_emailDuplicated_returnAccountDuplicated() throws Exception {
        String message = "Email trùng với tài khoản đã tồn tại trong hệ thống";
        willThrow(new AppException(ErrorCode.ACCOUNT_DUPLICATED, message))
                .given(studentService).updateStudent(eq(STUDENT_ID), any(StudentUpdateRequest.class));

        expectError(mockMvc.perform(put("/student/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(CLASS_NAME, "minh@gmail.com")))),
                ErrorCode.ACCOUNT_DUPLICATED, message);

        ArgumentCaptor<StudentUpdateRequest> captor = ArgumentCaptor.forClass(StudentUpdateRequest.class);
        verify(studentService).updateStudent(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("minh@gmail.com");
    }

    // ===== deleteStudent =====

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC037", method = "deleteStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is in Học kỳ 1 năm học 2025-2026 and has not registered an advisor or topic",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, message \"Xóa sinh viên thành công\"")
    void UTC037_deleteStudent_notRegistered_returnDeleted() throws Exception {
        given(studentService.deleteStudent(STUDENT_ID, SEMESTER_ID)).willReturn("Xóa sinh viên thành công");

        mockMvc.perform(delete("/student/{publicId}", STUDENT_ID).param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa sinh viên thành công"));

        verify(studentService).deleteStudent(eq(STUDENT_ID), eq(SEMESTER_ID));
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC038", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "No semester is selected",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = null",
            returns = "HTTP 400, code 3022",
            exception = "Vui lòng chọn học kỳ")
    void UTC038_deleteStudent_semesterMissing_returnSemesterRequired() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_REQUIRED))
                .given(studentService).deleteStudent(STUDENT_ID, null);

        expectError(mockMvc.perform(delete("/student/{publicId}", STUDENT_ID)), ErrorCode.SEMESTER_REQUIRED);

        verify(studentService).deleteStudent(eq(STUDENT_ID), isNull());
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC039", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has already registered an advisor in Học kỳ 1 năm học 2025-2026",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 409, code 3028",
            exception = "Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa")
    void UTC039_deleteStudent_alreadyRegistered_returnCannotBeDeleted() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_CANNOT_BE_DELETED))
                .given(studentService).deleteStudent(STUDENT_ID, SEMESTER_ID);

        expectError(mockMvc.perform(delete("/student/{publicId}", STUDENT_ID)
                        .param("semesterId", SEMESTER_ID.toString())),
                ErrorCode.STUDENT_CANNOT_BE_DELETED);

        verify(studentService).deleteStudent(eq(STUDENT_ID), eq(SEMESTER_ID));
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC040", method = "deleteStudent", type = Type.ABNORMAL,
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = \"abc\"",
            returns = "HTTP 400, code 1006, the student is not deleted",
            exception = "Yêu cầu không hợp lệ")
    void UTC040_deleteStudent_semesterIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(delete("/student/{publicId}", STUDENT_ID).param("semesterId", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== getAllStudentAccounts =====

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC041", method = "getAllStudentAccounts", type = Type.NORMAL,
            precondition = "Student account Lê Trung Đức (K64, Kỹ thuật phần mềm) is active",
            input = "keyword = \"đức\"\n" +
                    "batch = \"K64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = true\n" +
                    "pageable = page 0, size 10, sorted by name in ascending order",
            returns = "HTTP 200, code 1000, returns 1 account of \"Lê Trung Đức\"")
    void UTC041_getAllStudentAccounts_allFilters_returnAccountPage() throws Exception {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "name"));
        given(studentService.getAllStudentAccounts("đức", BATCH, MAJOR_ID, true, pageable))
                .willReturn(new PageImpl<>(List.of(accountRow()), pageable, 1));

        mockMvc.perform(get("/student/account")
                        .param("keyword", "đức")
                        .param("batch", BATCH)
                        .param("majorId", MAJOR_ID.toString())
                        .param("status", "true")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.content[0].accountStatus").value(true));

        verify(studentService).getAllStudentAccounts(eq("đức"), eq(BATCH), eq(MAJOR_ID), eq(true), eq(pageable));
    }

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC042", method = "getAllStudentAccounts", type = Type.BOUNDARY,
            precondition = "The system has no student accounts",
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = not provided (default page 0, size 10, unsorted)",
            returns = "HTTP 200, code 1000, empty list on the first page of 10 records")
    void UTC042_getAllStudentAccounts_noParams_useDefaultPageable() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        given(studentService.getAllStudentAccounts(null, null, null, null, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        mockMvc.perform(get("/student/account"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(0));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentService).getAllStudentAccounts(isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort().isUnsorted()).isTrue();
    }

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC043", method = "getAllStudentAccounts", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"abc\"\n" +
                    "pageable = not provided",
            returns = "HTTP 400, code 1006, the account list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC043_getAllStudentAccounts_statusNotBoolean_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/student/account").param("status", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC044", method = "getAllStudentAccounts", type = Type.ABNORMAL,
            precondition = "The account list cannot be sorted by password",
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 10, sorted by password in ascending order",
            returns = "HTTP 400, code 1008",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC044_getAllStudentAccounts_sortFieldInvalid_returnInvalidSortField() throws Exception {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "password"));
        willThrow(new AppException(ErrorCode.INVALID_SORT_FIELD))
                .given(studentService).getAllStudentAccounts(null, null, null, null, pageable);

        expectError(mockMvc.perform(get("/student/account").param("sort", "password,asc")),
                ErrorCode.INVALID_SORT_FIELD);

        verify(studentService).getAllStudentAccounts(isNull(), isNull(), isNull(), isNull(), eq(pageable));
    }

    // ===== exportStudentAccounts =====

    // exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC045", method = "exportStudentAccounts", type = Type.NORMAL,
            precondition = "The system has active student accounts matching the filters",
            input = "keyword = \"đức\"\n" +
                    "batch = \"K64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = true\n" +
                    "sort = sorted by name in ascending order",
            returns = "HTTP 200, the Excel file danh_sach_tai_khoan_sinh_vien.xlsx is downloaded")
    void UTC045_exportStudentAccounts_allFilters_returnExcelFile() throws Exception {
        Sort sort = Sort.by(Sort.Direction.ASC, "name");
        given(studentService.exportStudentAccounts("đức", BATCH, MAJOR_ID, true, sort)).willReturn(FILE_BYTES);

        mockMvc.perform(get("/student/account/export")
                        .param("keyword", "đức")
                        .param("batch", BATCH)
                        .param("majorId", MAJOR_ID.toString())
                        .param("status", "true")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"danh_sach_tai_khoan_sinh_vien.xlsx\""))
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(content().bytes(FILE_BYTES));

        verify(studentService).exportStudentAccounts(eq("đức"), eq(BATCH), eq(MAJOR_ID), eq(true), eq(sort));
    }

    // exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC046", method = "exportStudentAccounts", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"abc\"\n" +
                    "sort = unsorted",
            returns = "HTTP 400, code 1006, no file is exported",
            exception = "Yêu cầu không hợp lệ")
    void UTC046_exportStudentAccounts_statusNotBoolean_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/student/account/export").param("status", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== createStudentAccount =====

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "createStudentAccount", type = Type.NORMAL,
            precondition = "Student code 2251172489 and email 2251172489@gmail.com are not used yet",
            input = "request = {studentCode: \"2251172489\", lastName: \"Đức\", email: \"2251172489@gmail.com\", other fields valid}",
            returns = "HTTP 200, code 1000, message \"Tạo tài khoản sinh viên thành công\"")
    void UTC047_createStudentAccount_validRequest_returnCreated() throws Exception {
        given(studentService.createStudentAccount(any(StudentCreationRequest.class)))
                .willReturn("Tạo tài khoản sinh viên thành công");

        mockMvc.perform(post("/student/account")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationRequest(STUDENT_CODE, "Đức", STUDENT_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Tạo tài khoản sinh viên thành công"));

        ArgumentCaptor<StudentCreationRequest> captor = ArgumentCaptor.forClass(StudentCreationRequest.class);
        verify(studentService).createStudentAccount(captor.capture());
        assertThat(captor.getValue().getStudentCode()).isEqualTo(STUDENT_CODE);
        assertThat(captor.getValue().getLastName()).isEqualTo("Đức");
        assertThat(captor.getValue().getEmail()).isEqualTo(STUDENT_EMAIL);
    }

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC048", method = "createStudentAccount", type = Type.ABNORMAL,
            precondition = "Student code 2251172489 and email 2251172489@gmail.com already belong to another account",
            input = "request = {studentCode: \"2251172489\", lastName: \"Đức\", email: \"2251172489@gmail.com\", other fields valid}",
            returns = "HTTP 409, code 3014",
            exception = "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC048_createStudentAccount_codeAndEmailDuplicated_returnAccountDuplicated() throws Exception {
        String message = "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống";
        willThrow(new AppException(ErrorCode.ACCOUNT_DUPLICATED, message))
                .given(studentService).createStudentAccount(any(StudentCreationRequest.class));

        expectError(mockMvc.perform(post("/student/account")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(creationRequest(STUDENT_CODE, "Đức", STUDENT_EMAIL)))),
                ErrorCode.ACCOUNT_DUPLICATED, message);

        ArgumentCaptor<StudentCreationRequest> captor = ArgumentCaptor.forClass(StudentCreationRequest.class);
        verify(studentService).createStudentAccount(captor.capture());
        assertThat(captor.getValue().getStudentCode()).isEqualTo(STUDENT_CODE);
        assertThat(captor.getValue().getLastName()).isEqualTo("Đức");
        assertThat(captor.getValue().getEmail()).isEqualTo(STUDENT_EMAIL);
    }

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC049", method = "createStudentAccount", type = Type.ABNORMAL,
            input = "request = malformed JSON \"{\\\"studentCode\\\": \"",
            returns = "HTTP 400, code 1006, no account is created",
            exception = "Yêu cầu không hợp lệ")
    void UTC049_createStudentAccount_malformedJson_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/student/account")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentCode\": ")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(studentService);
    }

    // ===== importStudentAccounts =====

    // importStudentAccounts(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC050", method = "importStudentAccounts", type = Type.NORMAL,
            precondition = "The file has 2 valid rows of new students",
            input = "file = tai_khoan_sinh_vien.xlsx (Excel file following the template)",
            returns = "HTTP 200, code 1000, message \"Xử lý file import hoàn tất\", 2 rows succeeded")
    void UTC050_importStudentAccounts_validFile_returnImportResult() throws Exception {
        given(studentService.importStudentAccounts(any(MultipartFile.class))).willReturn(importResult(2, 2, 0));

        mockMvc.perform(multipart("/student/account/import").file(excelFile("tai_khoan_sinh_vien.xlsx")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(IMPORT_DONE))
                .andExpect(jsonPath("$.data.successCount").value(2));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(studentService).importStudentAccounts(captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("tai_khoan_sinh_vien.xlsx");
    }

    // importStudentAccounts(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC051", method = "importStudentAccounts", type = Type.ABNORMAL,
            input = "file = not attached",
            returns = "HTTP 400, code 4000, nothing is imported",
            exception = "File import không được để trống")
    void UTC051_importStudentAccounts_fileMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/student/account/import")), ErrorCode.FILE_EMPTY);

        verifyNoInteractions(studentService);
    }

    // ===== updateStudentAccount =====

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC052", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Student account Lê Trung Đức is active",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {accountStatus: false, other fields unchanged}",
            returns = "HTTP 200, code 1000, message \"Đã cập nhật: Trạng thái tài khoản\"")
    void UTC052_updateStudentAccount_lockAccount_returnUpdated() throws Exception {
        given(studentService.updateStudentAccount(eq(STUDENT_ID), any(StudentAccountUpdateRequest.class)))
                .willReturn(new StudentCreationResult(1000, "Đã cập nhật: Trạng thái tài khoản"));

        mockMvc.perform(put("/student/account/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(accountUpdateRequest(MAJOR_NAME, false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Trạng thái tài khoản"));

        ArgumentCaptor<StudentAccountUpdateRequest> captor = ArgumentCaptor.forClass(StudentAccountUpdateRequest.class);
        verify(studentService).updateStudentAccount(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getAccountStatus()).isFalse();
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC053", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Student account Lê Trung Đức already has exactly the submitted information",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {accountStatus: null, other fields unchanged}",
            returns = "HTTP 200, code 1103, message \"Thông tin sinh viên không thay đổi\"")
    void UTC053_updateStudentAccount_noChange_returnWarning() throws Exception {
        given(studentService.updateStudentAccount(eq(STUDENT_ID), any(StudentAccountUpdateRequest.class)))
                .willReturn(new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                        ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage()));

        mockMvc.perform(put("/student/account/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(accountUpdateRequest(MAJOR_NAME, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1103))
                .andExpect(jsonPath("$.message").value("Thông tin sinh viên không thay đổi"));

        ArgumentCaptor<StudentAccountUpdateRequest> captor = ArgumentCaptor.forClass(StudentAccountUpdateRequest.class);
        verify(studentService).updateStudentAccount(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getAccountStatus()).isNull();
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC054", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức (Kỹ thuật phần mềm) is working on a thesis this semester",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {major: \"Hệ thống thông tin\", other fields unchanged}",
            returns = "HTTP 409, code 3033",
            exception = "Sinh viên đang làm đồ án, không thể đổi ngành")
    void UTC054_updateStudentAccount_changeMajorDuringThesis_returnCannotChangeMajor() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR))
                .given(studentService).updateStudentAccount(eq(STUDENT_ID), any(StudentAccountUpdateRequest.class));

        expectError(mockMvc.perform(put("/student/account/{publicId}", STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(accountUpdateRequest("Hệ thống thông tin", null)))),
                ErrorCode.STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR);

        ArgumentCaptor<StudentAccountUpdateRequest> captor = ArgumentCaptor.forClass(StudentAccountUpdateRequest.class);
        verify(studentService).updateStudentAccount(eq(STUDENT_ID), captor.capture());
        assertThat(captor.getValue().getMajor()).isEqualTo("Hệ thống thông tin");
    }

    // ===== getStudentAccountDetail =====

    // getStudentAccountDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC055", method = "getStudentAccountDetail", type = Type.NORMAL,
            precondition = "Student account Lê Trung Đức exists and is active",
            input = "publicId = student Lê Trung Đức",
            returns = "HTTP 200, code 1000, returns account details of \"Lê Trung Đức\"")
    void UTC055_getStudentAccountDetail_existingStudent_returnDetail() throws Exception {
        given(studentService.getStudentAccountDetail(STUDENT_ID)).willReturn(studentDetail());

        mockMvc.perform(get("/student/account/{publicId}", STUDENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.accountStatus").value(true));

        verify(studentService).getStudentAccountDetail(eq(STUDENT_ID));
    }

    // getStudentAccountDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC056", method = "getStudentAccountDetail", type = Type.ABNORMAL,
            precondition = "The requested student does not exist",
            input = "publicId = non-existent student identifier",
            returns = "HTTP 404, code 3008",
            exception = "Sinh viên không tồn tại")
    void UTC056_getStudentAccountDetail_studentNotFound_returnStudentNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_FOUND))
                .given(studentService).getStudentAccountDetail(UNKNOWN_ID);

        expectError(mockMvc.perform(get("/student/account/{publicId}", UNKNOWN_ID)), ErrorCode.STUDENT_NOT_FOUND);

        verify(studentService).getStudentAccountDetail(eq(UNKNOWN_ID));
    }

    // ===== deleteStudentAccount =====

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC057", method = "deleteStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has never taken part in a thesis",
            input = "publicId = student Lê Trung Đức",
            returns = "HTTP 200, code 1000, message \"Xóa tài khoản sinh viên thành công\"")
    void UTC057_deleteStudentAccount_noThesis_returnDeleted() throws Exception {
        given(studentService.deleteStudentAccount(STUDENT_ID)).willReturn("Xóa tài khoản sinh viên thành công");

        mockMvc.perform(delete("/student/account/{publicId}", STUDENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa tài khoản sinh viên thành công"));

        verify(studentService).deleteStudentAccount(eq(STUDENT_ID));
    }

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC058", method = "deleteStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has thesis data and an active account",
            input = "publicId = student Lê Trung Đức",
            returns = "HTTP 200, code 1000, message \"Sinh viên đã có dữ liệu đồ án nên không thể xóa, tài khoản đã bị khóa đăng nhập\"")
    void UTC058_deleteStudentAccount_hasThesis_returnLocked() throws Exception {
        String message = "Sinh viên đã có dữ liệu đồ án nên không thể xóa, tài khoản đã bị khóa đăng nhập";
        given(studentService.deleteStudentAccount(STUDENT_ID)).willReturn(message);

        mockMvc.perform(delete("/student/account/{publicId}", STUDENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(message));

        verify(studentService).deleteStudentAccount(eq(STUDENT_ID));
    }

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC059", method = "deleteStudentAccount", type = Type.ABNORMAL,
            precondition = "The student to be deleted does not exist",
            input = "publicId = non-existent student identifier",
            returns = "HTTP 404, code 3008",
            exception = "Sinh viên không tồn tại")
    void UTC059_deleteStudentAccount_studentNotFound_returnStudentNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_FOUND))
                .given(studentService).deleteStudentAccount(UNKNOWN_ID);

        expectError(mockMvc.perform(delete("/student/account/{publicId}", UNKNOWN_ID)), ErrorCode.STUDENT_NOT_FOUND);

        verify(studentService).deleteStudentAccount(eq(UNKNOWN_ID));
    }
}
