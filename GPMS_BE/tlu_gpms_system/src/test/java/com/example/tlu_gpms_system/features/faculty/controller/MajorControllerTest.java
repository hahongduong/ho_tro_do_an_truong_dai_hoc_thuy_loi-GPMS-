package com.example.tlu_gpms_system.features.faculty.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorHeadRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class MajorControllerTest {

    // Ngành Kỹ thuật phần mềm
    private static final UUID MAJOR_PUBLIC_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-222222222222");
    private static final String MAJOR_ID = MAJOR_PUBLIC_ID.toString();
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";
    private static final String HEAD_NAME = "Trần Quốc Bảo";

    private static final String MSG_UPDATE = "Cập nhật ngành thành công";
    private static final String MSG_HEAD = "Gán Trưởng ngành thành công";
    private static final String MSG_DELETE = "Xóa thành công";

    @Mock
    MajorService majorService;

    @InjectMocks
    MajorController majorController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(majorController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private MajorResponse softwareMajor() {
        return MajorResponse.builder()
                .publicId(MAJOR_PUBLIC_ID)
                .code("KTPM")
                .name(MAJOR_NAME)
                .statusCode(ActiveStatus.ACTIVE)
                .status(ActiveStatus.ACTIVE.getDescription())
                .headAccountId(42L)
                .headTeacherId(15L)
                .headFullName(HEAD_NAME)
                .build();
    }

    private MajorResponse itMajor() {
        return MajorResponse.builder()
                .publicId(UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-888888888888"))
                .code("CNTT")
                .name("Công nghệ thông tin")
                .statusCode(ActiveStatus.ACTIVE)
                .build();
    }

    // Body sửa ngành đầy đủ thông tin
    private String fullUpdateBody(String status) {
        return "{\"code\": \"KTPM\", \"name\": \"Kỹ thuật phần mềm\", \"status\": \"" + status + "\", "
                + "\"description\": \"Đào tạo kỹ sư phần mềm\", \"headTeacherId\": 15}";
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private MajorUpdateRequest capturedUpdate() {
        ArgumentCaptor<MajorUpdateRequest> captor = ArgumentCaptor.forClass(MajorUpdateRequest.class);
        verify(majorService).update(eq(MAJOR_ID), captor.capture());
        return captor.getValue();
    }

    private MajorHeadRequest capturedHead() {
        ArgumentCaptor<MajorHeadRequest> captor = ArgumentCaptor.forClass(MajorHeadRequest.class);
        verify(majorService).assignHead(eq(MAJOR_ID), captor.capture());
        return captor.getValue();
    }

    // ===== getAllMajors =====

    // getAllMajors()
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllMajors", type = Type.NORMAL,
            precondition = "The system has 2 majors: Kỹ thuật phần mềm and Công nghệ thông tin",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns 2 majors")
    void UTC001_getAllMajors_twoMajors_returnList() throws Exception {
        given(majorService.getAllMajors()).willReturn(List.of(softwareMajor(), itMajor()));

        mockMvc.perform(get("/major"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value(MAJOR_NAME))
                .andExpect(jsonPath("$.data[1].name").value("Công nghệ thông tin"));

        verify(majorService).getAllMajors();
    }

    // getAllMajors()
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllMajors", type = Type.NORMAL,
            precondition = "The system has 2 majors: Kỹ thuật phần mềm and Công nghệ thông tin",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns 2 majors via the second address /majors")
    void UTC002_getAllMajors_majorsUrl_returnList() throws Exception {
        given(majorService.getAllMajors()).willReturn(List.of(softwareMajor(), itMajor()));

        mockMvc.perform(get("/majors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2));

        verify(majorService).getAllMajors();
    }

    // getAllMajors()
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllMajors", type = Type.BOUNDARY,
            precondition = "The system has no majors yet",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC003_getAllMajors_noMajor_returnEmptyList() throws Exception {
        given(majorService.getAllMajors()).willReturn(List.of());

        mockMvc.perform(get("/major"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(majorService).getAllMajors();
    }

    // ===== getById =====

    // getById(String majorId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getById", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm exists with head of major Trần Quốc Bảo",
            input = "majorId = Kỹ thuật phần mềm",
            returns = "HTTP 200, code 1000, returns major \"Kỹ thuật phần mềm\" with head of major \"Trần Quốc Bảo\"")
    void UTC004_getById_validPublicId_returnMajor() throws Exception {
        given(majorService.getById(MAJOR_ID)).willReturn(softwareMajor());

        mockMvc.perform(get("/major/{majorId}", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(MAJOR_NAME))
                .andExpect(jsonPath("$.data.headFullName").value(HEAD_NAME));

        verify(majorService).getById(eq(MAJOR_ID));
    }

    // getById(String majorId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getById", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has internal number 3",
            input = "majorId = \"3\"",
            returns = "HTTP 200, code 1000, returns major \"Kỹ thuật phần mềm\" looked up by number 3")
    void UTC005_getById_numericId_returnMajor() throws Exception {
        given(majorService.getById("3")).willReturn(softwareMajor());

        mockMvc.perform(get("/majors/{majorId}", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value(MAJOR_NAME));

        verify(majorService).getById(eq("3"));
    }

    // getById(String majorId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getById", type = Type.ABNORMAL,
            precondition = "No major in the system has the requested identifier",
            input = "majorId = non-existent major identifier",
            exception = "Ngành học không tồn tại")
    void UTC006_getById_notFound_returnMajorNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_FOUND)).given(majorService).getById(MAJOR_ID);

        expectError(mockMvc.perform(get("/major/{majorId}", MAJOR_ID)), ErrorCode.MAJOR_NOT_FOUND);

        verify(majorService).getById(eq(MAJOR_ID));
    }

    // ===== update =====

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "update", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm exists; lecturer Trần Quốc Bảo (number 15) teaches in this major",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {code: \"KTPM\", name: \"Kỹ thuật phần mềm\", status: ACTIVE, description: \"Đào tạo kỹ sư phần mềm\", headTeacherId: 15}",
            returns = "HTTP 200, code 1000, message \"Cập nhật ngành thành công\"")
    void UTC007_update_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("ACTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        MajorUpdateRequest request = capturedUpdate();
        assertThat(request.getCode()).isEqualTo("KTPM");
        assertThat(request.getName()).isEqualTo(MAJOR_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(request.getDescription()).isEqualTo("Đào tạo kỹ sư phần mềm");
        assertThat(request.getHeadTeacherId()).isEqualTo(15L);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "update", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm exists and is active",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {status: INACTIVE, other fields unchanged}",
            returns = "HTTP 200, code 1000, message \"Cập nhật ngành thành công\" via /majors, the major is set to inactive")
    void UTC008_update_majorsUrlInactive_returnSuccess() throws Exception {
        mockMvc.perform(put("/majors/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("INACTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        assertThat(capturedUpdate().getStatus()).isEqualTo(ActiveStatus.INACTIVE);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "update", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm exists",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: ACTIVE, code: null, description: null, headAccountId: null, headTeacherId: null}",
            returns = "HTTP 200, code 1000, message \"Cập nhật ngành thành công\" with only the required fields sent")
    void UTC009_update_onlyRequiredFields_returnSuccess() throws Exception {
        mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Kỹ thuật phần mềm\", \"status\": \"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        MajorUpdateRequest request = capturedUpdate();
        assertThat(request.getName()).isEqualTo(MAJOR_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(request.getCode()).isNull();
        assertThat(request.getDescription()).isNull();
        assertThat(request.getHeadAccountId()).isNull();
        assertThat(request.getHeadTeacherId()).isNull();
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "update", type = Type.ABNORMAL,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"\", status: ACTIVE, other fields valid}",
            exception = "Tên ngành không được để trống")
    void UTC010_update_nameEmpty_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"KTPM\", \"name\": \"\", \"status\": \"ACTIVE\"}")),
                ErrorCode.MAJOR_NAME_EMPTY);

        verifyNoInteractions(majorService);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "update", type = Type.BOUNDARY,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"   \", status: ACTIVE, other fields valid}",
            exception = "Tên ngành không được để trống")
    void UTC011_update_nameOnlySpaces_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"KTPM\", \"name\": \"   \", \"status\": \"ACTIVE\"}")),
                ErrorCode.MAJOR_NAME_EMPTY);

        verifyNoInteractions(majorService);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "update", type = Type.ABNORMAL,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: null, other fields valid}",
            exception = "Trạng thái ngành không được để trống")
    void UTC012_update_statusMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"KTPM\", \"name\": \"Kỹ thuật phần mềm\"}")),
                ErrorCode.MAJOR_STATUS_NULL);

        verifyNoInteractions(majorService);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "update", type = Type.ABNORMAL,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: \"ABC\", other fields valid}",
            exception = "Yêu cầu không hợp lệ")
    void UTC013_update_unknownStatus_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("ABC"))),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(majorService);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "update", type = Type.ABNORMAL,
            precondition = "Another major in the same faculty is already named \"Kỹ thuật phần mềm\"",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: ACTIVE, other fields valid}",
            exception = "Tên ngành đã tồn tại trong cùng một khoa")
    void UTC014_update_nameExistInFaculty_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NAME_EXIST_IN_FACULTY))
                .given(majorService).update(eq(MAJOR_ID), any(MajorUpdateRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("ACTIVE"))),
                ErrorCode.MAJOR_NAME_EXIST_IN_FACULTY);

        MajorUpdateRequest request = capturedUpdate();
        assertThat(request.getName()).isEqualTo(MAJOR_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "update", type = Type.ABNORMAL,
            precondition = "Major code KTPM is already used by another major",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {code: \"KTPM\", other fields valid}",
            exception = "Mã ngành đã tồn tại trong hệ thống")
    void UTC015_update_codeExist_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_CODE_EXIST))
                .given(majorService).update(eq(MAJOR_ID), any(MajorUpdateRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("ACTIVE"))),
                ErrorCode.MAJOR_CODE_EXIST);

        assertThat(capturedUpdate().getCode()).isEqualTo("KTPM");
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "update", type = Type.ABNORMAL,
            precondition = "No major in the system has the requested identifier",
            input = "majorId = non-existent major identifier\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: ACTIVE, other fields valid}",
            exception = "Ngành học không tồn tại")
    void UTC016_update_majorNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_FOUND))
                .given(majorService).update(eq(MAJOR_ID), any(MajorUpdateRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullUpdateBody("ACTIVE"))),
                ErrorCode.MAJOR_NOT_FOUND);

        MajorUpdateRequest request = capturedUpdate();
        assertThat(request.getName()).isEqualTo(MAJOR_NAME);
        assertThat(request.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
    }

    // update(String majorId, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "update", type = Type.ABNORMAL,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC017_update_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}", MAJOR_ID).contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(majorService);
    }

    // ===== assignHead =====

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "assignHead", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) works at the university in Kỹ thuật phần mềm and is active",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: 15}",
            returns = "HTTP 200, code 1000, message \"Gán Trưởng ngành thành công\"")
    void UTC018_assignHead_byTeacherId_returnSuccess() throws Exception {
        mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\": 15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_HEAD));

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isNull();
        assertThat(request.getTeacherId()).isEqualTo(15L);
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "assignHead", type = Type.NORMAL,
            precondition = "Account number 42 of lecturer Trần Quốc Bảo works at the university in Kỹ thuật phần mềm and is active",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: 42, teacherId: null}",
            returns = "HTTP 200, code 1000, message \"Gán Trưởng ngành thành công\" via /majors")
    void UTC019_assignHead_byAccountIdMajorsUrl_returnSuccess() throws Exception {
        mockMvc.perform(put("/majors/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\": 42}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_HEAD));

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isEqualTo(42L);
        assertThat(request.getTeacherId()).isNull();
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "assignHead", type = Type.ABNORMAL,
            precondition = "No lecturer is chosen as head of major",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: null}",
            exception = "Tài khoản Trưởng ngành không được để trống")
    void UTC020_assignHead_noAccountChosen_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_HEAD_ACCOUNT_NULL))
                .given(majorService).assignHead(eq(MAJOR_ID), any(MajorHeadRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")),
                ErrorCode.MAJOR_HEAD_ACCOUNT_NULL);

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isNull();
        assertThat(request.getTeacherId()).isNull();
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "assignHead", type = Type.ABNORMAL,
            precondition = "Lecturer number 15 works outside the university",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: 15}",
            exception = "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
    void UTC021_assignHead_notEligible_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR))
                .given(majorService).assignHead(eq(MAJOR_ID), any(MajorHeadRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\": 15}")),
                ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR);

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isNull();
        assertThat(request.getTeacherId()).isEqualTo(15L);
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "assignHead", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo (number 15) is already head of major Công nghệ thông tin",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: 15}",
            exception = "Tài khoản này đang là Trưởng ngành của ngành khác")
    void UTC022_assignHead_headOfOtherMajor_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.ACCOUNT_ALREADY_HEAD_OF_OTHER_MAJOR))
                .given(majorService).assignHead(eq(MAJOR_ID), any(MajorHeadRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\": 15}")),
                ErrorCode.ACCOUNT_ALREADY_HEAD_OF_OTHER_MAJOR);

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isNull();
        assertThat(request.getTeacherId()).isEqualTo(15L);
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "assignHead", type = Type.ABNORMAL,
            precondition = "No account in the system has number 999",
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: 999, teacherId: null}",
            exception = "Tài khoản được chọn làm Trưởng ngành không tồn tại")
    void UTC023_assignHead_accountNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.HEAD_OF_MAJOR_NOT_FOUND))
                .given(majorService).assignHead(eq(MAJOR_ID), any(MajorHeadRequest.class));

        expectError(mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\": 999}")),
                ErrorCode.HEAD_OF_MAJOR_NOT_FOUND);

        MajorHeadRequest request = capturedHead();
        assertThat(request.getAccountId()).isEqualTo(999L);
        assertThat(request.getTeacherId()).isNull();
    }

    // assignHead(String majorId, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "assignHead", type = Type.ABNORMAL,
            input = "majorId = Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: \"abc\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC024_assignHead_teacherIdNotNumber_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/major/{majorId}/head", MAJOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\": \"abc\"}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(majorService);
    }

    // ===== delete =====

    // delete(String majorId)
    @Test
    @UnitTestCase(id = "UTC025", method = "delete", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no students or lecturers",
            input = "majorId = Kỹ thuật phần mềm",
            returns = "HTTP 200, code 1000, message \"Xóa thành công\"")
    void UTC025_delete_emptyMajor_returnSuccess() throws Exception {
        mockMvc.perform(delete("/major/{majorId}", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DELETE));

        verify(majorService).delete(eq(MAJOR_ID));
    }

    // delete(String majorId)
    @Test
    @UnitTestCase(id = "UTC026", method = "delete", type = Type.ABNORMAL,
            precondition = "Major Kỹ thuật phần mềm still has students and lecturers",
            input = "majorId = Kỹ thuật phần mềm",
            exception = "Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này")
    void UTC026_delete_majorHasData_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_CANNOT_BE_DELETED)).given(majorService).delete(MAJOR_ID);

        expectError(mockMvc.perform(delete("/major/{majorId}", MAJOR_ID)), ErrorCode.MAJOR_CANNOT_BE_DELETED);

        verify(majorService).delete(eq(MAJOR_ID));
    }

    // delete(String majorId)
    @Test
    @UnitTestCase(id = "UTC027", method = "delete", type = Type.ABNORMAL,
            precondition = "No major in the system has the requested identifier",
            input = "majorId = non-existent major identifier",
            exception = "Ngành học không tồn tại")
    void UTC027_delete_majorNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_FOUND)).given(majorService).delete(MAJOR_ID);

        expectError(mockMvc.perform(delete("/major/{majorId}", MAJOR_ID)), ErrorCode.MAJOR_NOT_FOUND);

        verify(majorService).delete(eq(MAJOR_ID));
    }
}
