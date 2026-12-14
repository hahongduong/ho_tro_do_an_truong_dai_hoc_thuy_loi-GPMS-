package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.registration.dto.request.ApproveRegistrationsRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.AssignAdvisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ChangeCoSupervisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ChangeSupervisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.RejectRegistrationsRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ToggleLockAssignmentRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorAssignmentWorkspaceResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.LecturerAssignmentItemResponse;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorAssignmentControllerTest {

    private static final String SEMESTER_ID = "12";
    private static final String BASE = "/semesters/" + SEMESTER_ID + "/advisor-assignments";

    private static final String SEMESTER_NAME = "Học kỳ 1 năm học 2026-2027";
    private static final String LECTURER_NAME = "Trần Quốc Bảo";
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";

    // Định danh đơn đăng ký, sinh viên Nguyễn Văn An và giảng viên dùng trong các case
    private static final UUID REGISTRATION_1 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-000000000001");
    private static final UUID REGISTRATION_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-000000000002");
    private static final UUID STUDENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-000000000010");
    private static final UUID TEACHER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-000000000020");
    private static final UUID CO_TEACHER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-000000000030");

    private static final String MSG_WORKSPACE = "Lấy dữ liệu phân công GVHD thành công";
    private static final String MSG_LECTURERS = "Lấy danh sách giảng viên phân công thành công";
    private static final String MSG_APPROVE = "Phê duyệt danh sách phân công GVHD thành công";
    private static final String MSG_REJECT = "Từ chối phân công sinh viên thành công";
    private static final String MSG_ASSIGN = "Phân công giảng viên hướng dẫn cho sinh viên thành công";
    private static final String MSG_CHANGE_SUPERVISOR = "Thay đổi giảng viên hướng dẫn chính thành công";
    private static final String MSG_CO_UPDATE = "Cập nhật giảng viên đồng hướng dẫn thành công";
    private static final String MSG_CO_REMOVE = "Gỡ bỏ giảng viên đồng hướng dẫn thành công";
    private static final String MSG_LOCK = "Khóa danh sách phân công GVHD thành công";
    private static final String MSG_UNLOCK = "Mở khóa danh sách phân công GVHD thành công";

    private static final String APPROVE_BODY = "{\"registrationPublicIds\": [\"" + REGISTRATION_1 + "\", \"" + REGISTRATION_2 + "\"]}";
    private static final String REJECT_BODY = "{\"registrationPublicIds\": [\"" + REGISTRATION_1 + "\"]}";
    private static final String ASSIGN_BODY = "{\"studentPublicIds\": [\"" + STUDENT_ID + "\"], \"teacherPublicId\": \"" + TEACHER_ID + "\"}";
    private static final String SUPERVISOR_BODY = "{\"newTeacherPublicId\": \"" + TEACHER_ID + "\"}";
    private static final String CO_SUPERVISOR_BODY = "{\"coTeacherPublicId\": \"" + CO_TEACHER_ID + "\"}";
    private static final String LOCK_BODY = "{\"isLocked\": true}";

    @Mock
    AdvisorAssignmentService advisorAssignmentService;

    @InjectMocks
    AdvisorAssignmentController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private AdvisorAssignmentWorkspaceResponse workspace() {
        return AdvisorAssignmentWorkspaceResponse.builder()
                .semesterName(SEMESTER_NAME)
                .students(List.of())
                .lecturers(List.of(lecturer()))
                .build();
    }

    private LecturerAssignmentItemResponse lecturer() {
        return LecturerAssignmentItemResponse.builder()
                .teacherPublicId(TEACHER_ID).teacherCode("GV015").fullName(LECTURER_NAME)
                .majorName(MAJOR_NAME).category("INTERNAL").quota(5).assignedCount(2).build();
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions putJson(String url, String body) throws Exception {
        return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ApproveRegistrationsRequest capturedApprove() {
        ArgumentCaptor<ApproveRegistrationsRequest> captor = ArgumentCaptor.forClass(ApproveRegistrationsRequest.class);
        verify(advisorAssignmentService).approveRegistrations(eq(SEMESTER_ID), captor.capture());
        return captor.getValue();
    }

    private RejectRegistrationsRequest capturedReject() {
        ArgumentCaptor<RejectRegistrationsRequest> captor = ArgumentCaptor.forClass(RejectRegistrationsRequest.class);
        verify(advisorAssignmentService).rejectRegistrations(eq(SEMESTER_ID), captor.capture());
        return captor.getValue();
    }

    private AssignAdvisorRequest capturedAssign() {
        ArgumentCaptor<AssignAdvisorRequest> captor = ArgumentCaptor.forClass(AssignAdvisorRequest.class);
        verify(advisorAssignmentService).assignAdvisor(eq(SEMESTER_ID), captor.capture());
        return captor.getValue();
    }

    private ChangeSupervisorRequest capturedSupervisor() {
        ArgumentCaptor<ChangeSupervisorRequest> captor = ArgumentCaptor.forClass(ChangeSupervisorRequest.class);
        verify(advisorAssignmentService).changeSupervisor(eq(SEMESTER_ID), eq(STUDENT_ID), captor.capture());
        return captor.getValue();
    }

    private ChangeCoSupervisorRequest capturedCoSupervisor() {
        ArgumentCaptor<ChangeCoSupervisorRequest> captor = ArgumentCaptor.forClass(ChangeCoSupervisorRequest.class);
        verify(advisorAssignmentService).changeCoSupervisor(eq(SEMESTER_ID), eq(STUDENT_ID), captor.capture());
        return captor.getValue();
    }

    private ToggleLockAssignmentRequest capturedLock() {
        ArgumentCaptor<ToggleLockAssignmentRequest> captor = ArgumentCaptor.forClass(ToggleLockAssignmentRequest.class);
        verify(advisorAssignmentService).toggleLockAssignment(eq(SEMESTER_ID), captor.capture());
        return captor.getValue();
    }

    // ===== getWorkspace =====

    // getWorkspace(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC001", method = "getWorkspace", type = Type.NORMAL,
            precondition = "Semester 12 has lecturer Trần Quốc Bảo of Kỹ thuật phần mềm available for assignment",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "category = \"INTERNAL\"\n" +
                    "keyword = \"Bảo\"",
            returns = "HTTP 200, code 1000, message \"Lấy dữ liệu phân công GVHD thành công\", returns the semester workspace with 1 lecturer")
    void UTC001_getWorkspace_allFilters_returnWorkspace() throws Exception {
        given(advisorAssignmentService.getWorkspace(SEMESTER_ID, "5", "INTERNAL", "INTERNAL", "Bảo")).willReturn(workspace());

        mockMvc.perform(get(BASE)
                        .param("majorId", "5")
                        .param("unitType", "INTERNAL")
                        .param("category", "INTERNAL")
                        .param("keyword", "Bảo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_WORKSPACE))
                .andExpect(jsonPath("$.data.semesterName").value(SEMESTER_NAME))
                .andExpect(jsonPath("$.data.lecturers.length()").value(1))
                .andExpect(jsonPath("$.data.lecturers[0].fullName").value(LECTURER_NAME));

        verify(advisorAssignmentService).getWorkspace(eq(SEMESTER_ID), eq("5"), eq("INTERNAL"), eq("INTERNAL"), eq("Bảo"));
    }

    // getWorkspace(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC002", method = "getWorkspace", type = Type.BOUNDARY,
            precondition = "Semester 12 exists",
            input = "semesterId = \"12\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns the whole semester workspace without filters")
    void UTC002_getWorkspace_noFilters_returnWorkspace() throws Exception {
        given(advisorAssignmentService.getWorkspace(eq(SEMESTER_ID), isNull(), isNull(), isNull(), isNull()))
                .willReturn(workspace());

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterName").value(SEMESTER_NAME));

        verify(advisorAssignmentService).getWorkspace(eq(SEMESTER_ID), isNull(), isNull(), isNull(), isNull());
    }

    // getWorkspace(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC003", method = "getWorkspace", type = Type.ABNORMAL,
            precondition = "No semester in the system has number 999",
            input = "semesterId = \"999\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC003_getWorkspace_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(advisorAssignmentService).getWorkspace(eq("999"), isNull(), isNull(), isNull(), isNull());

        expectError(mockMvc.perform(get("/semesters/999/advisor-assignments")), ErrorCode.SEMESTER_NOT_FOUND);

        verify(advisorAssignmentService).getWorkspace(eq("999"), isNull(), isNull(), isNull(), isNull());
    }

    // getWorkspace(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC004", method = "getWorkspace", type = Type.ABNORMAL,
            precondition = "Major number 9 is outside the majors managed by the current head of major",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"9\"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC004_getWorkspace_majorOutOfScope_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE))
                .given(advisorAssignmentService).getWorkspace(eq(SEMESTER_ID), eq("9"), isNull(), isNull(), isNull());

        expectError(mockMvc.perform(get(BASE).param("majorId", "9")), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(advisorAssignmentService).getWorkspace(eq(SEMESTER_ID), eq("9"), isNull(), isNull(), isNull());
    }

    // ===== getLecturers =====

    // getLecturers(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC005", method = "getLecturers", type = Type.NORMAL,
            precondition = "Semester 12 has lecturer Trần Quốc Bảo of Kỹ thuật phần mềm",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "category = \"INTERNAL\"\n" +
                    "keyword = \"Bảo\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giảng viên phân công thành công\", returns 1 lecturer \"Trần Quốc Bảo\"")
    void UTC005_getLecturers_allFilters_returnList() throws Exception {
        given(advisorAssignmentService.getLecturers(SEMESTER_ID, "5", "INTERNAL", "INTERNAL", "Bảo"))
                .willReturn(List.of(lecturer()));

        mockMvc.perform(get(BASE + "/lecturers")
                        .param("majorId", "5")
                        .param("unitType", "INTERNAL")
                        .param("category", "INTERNAL")
                        .param("keyword", "Bảo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_LECTURERS))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].fullName").value(LECTURER_NAME));

        verify(advisorAssignmentService).getLecturers(eq(SEMESTER_ID), eq("5"), eq("INTERNAL"), eq("INTERNAL"), eq("Bảo"));
    }

    // getLecturers(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC006", method = "getLecturers", type = Type.BOUNDARY,
            precondition = "The current semester has no lecturer available for assignment",
            input = "semesterId = \"current\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC006_getLecturers_noLecturer_returnEmptyList() throws Exception {
        given(advisorAssignmentService.getLecturers(eq("current"), isNull(), isNull(), isNull(), isNull()))
                .willReturn(List.of());

        mockMvc.perform(get("/semesters/current/advisor-assignments/lecturers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(advisorAssignmentService).getLecturers(eq("current"), isNull(), isNull(), isNull(), isNull());
    }

    // getLecturers(String semesterId, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC007", method = "getLecturers", type = Type.ABNORMAL,
            precondition = "No semester is currently in progress",
            input = "semesterId = \"current\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC007_getLecturers_noCurrentSemester_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND))
                .given(advisorAssignmentService).getLecturers(eq("current"), isNull(), isNull(), isNull(), isNull());

        expectError(mockMvc.perform(get("/semesters/current/advisor-assignments/lecturers")),
                ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verify(advisorAssignmentService).getLecturers(eq("current"), isNull(), isNull(), isNull(), isNull());
    }

    // ===== approveRegistrations =====

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "approveRegistrations", type = Type.NORMAL,
            precondition = "Two registrations in semester 12 have been accepted by their lecturers",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1, registration 2]}",
            returns = "HTTP 200, code 1000, message \"Phê duyệt danh sách phân công GVHD thành công\"")
    void UTC008_approve_twoRegistrations_returnSuccess() throws Exception {
        putJson(BASE + "/approve", APPROVE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_APPROVE));

        assertThat(capturedApprove().getRegistrationPublicIds()).containsExactly(REGISTRATION_1, REGISTRATION_2);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "approveRegistrations", type = Type.BOUNDARY,
            precondition = "Registration 1 in semester 12 has been accepted by its lecturer",
            input = "semesterId = \"12\"\n" +
                    "request = {ids: [registration 1]} (alternative field name)",
            returns = "HTTP 200, code 1000, message \"Phê duyệt danh sách phân công GVHD thành công\"; the list sent under the alternative name is accepted")
    void UTC009_approve_aliasIds_returnSuccess() throws Exception {
        putJson(BASE + "/approve", "{\"ids\": [\"" + REGISTRATION_1 + "\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_APPROVE));

        assertThat(capturedApprove().getRegistrationPublicIds()).containsExactly(REGISTRATION_1);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "approveRegistrations", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: []}",
            exception = "Danh sách đơn đăng ký không được để trống")
    void UTC010_approve_emptyList_returnValidationError() throws Exception {
        expectError(putJson(BASE + "/approve", "{\"registrationPublicIds\": []}"), ErrorCode.REGISTRATION_LIST_EMPTY);

        verifyNoInteractions(advisorAssignmentService);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "Registration 2 does not exist in the system",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1, registration 2]}",
            exception = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn")
    void UTC011_approve_registrationNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_NOT_FOUND))
                .given(advisorAssignmentService).approveRegistrations(eq(SEMESTER_ID), any(ApproveRegistrationsRequest.class));

        expectError(putJson(BASE + "/approve", APPROVE_BODY), ErrorCode.REGISTRATION_NOT_FOUND);

        assertThat(capturedApprove().getRegistrationPublicIds()).containsExactly(REGISTRATION_1, REGISTRATION_2);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "Registration 1 is still waiting for the lecturer's answer",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1, registration 2]}",
            exception = "Trạng thái đơn đăng ký không hợp lệ để thực hiện thao tác này")
    void UTC012_approve_statusInvalid_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_STATUS_INVALID))
                .given(advisorAssignmentService).approveRegistrations(eq(SEMESTER_ID), any(ApproveRegistrationsRequest.class));

        expectError(putJson(BASE + "/approve", APPROVE_BODY), ErrorCode.REGISTRATION_STATUS_INVALID);

        assertThat(capturedApprove().getRegistrationPublicIds()).containsExactly(REGISTRATION_1, REGISTRATION_2);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "Approving both registrations would exceed the lecturer's maximum number of students",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1, registration 2]}",
            exception = "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ")
    void UTC013_approve_quotaExceeded_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED))
                .given(advisorAssignmentService).approveRegistrations(eq(SEMESTER_ID), any(ApproveRegistrationsRequest.class));

        expectError(putJson(BASE + "/approve", APPROVE_BODY), ErrorCode.ADVISOR_QUOTA_EXCEEDED);

        assertThat(capturedApprove().getRegistrationPublicIds()).containsExactly(REGISTRATION_1, REGISTRATION_2);
    }

    // approveRegistrations(String semesterId, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "approveRegistrations", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [\"abc\"]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC014_approve_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(putJson(BASE + "/approve", "{\"registrationPublicIds\": [\"abc\"]}"), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(advisorAssignmentService);
    }

    // ===== rejectRegistrations =====

    // rejectRegistrations(String semesterId, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "rejectRegistrations", type = Type.NORMAL,
            precondition = "Registration 1 in semester 12 has been accepted by its lecturer",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1]}",
            returns = "HTTP 200, code 1000, message \"Từ chối phân công sinh viên thành công\"")
    void UTC015_reject_validRequest_returnSuccess() throws Exception {
        putJson(BASE + "/reject", REJECT_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REJECT));

        assertThat(capturedReject().getRegistrationPublicIds()).containsExactly(REGISTRATION_1);
    }

    // rejectRegistrations(String semesterId, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "rejectRegistrations", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: null}",
            exception = "Danh sách đơn đăng ký không được để trống")
    void UTC016_reject_listMissing_returnValidationError() throws Exception {
        expectError(putJson(BASE + "/reject", "{}"), ErrorCode.REGISTRATION_LIST_EMPTY);

        verifyNoInteractions(advisorAssignmentService);
    }

    // rejectRegistrations(String semesterId, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "rejectRegistrations", type = Type.ABNORMAL,
            precondition = "Registration 1 has already been approved by the head of major",
            input = "semesterId = \"12\"\n" +
                    "request = {registrationPublicIds: [registration 1]}",
            exception = "Trạng thái đơn đăng ký không hợp lệ để thực hiện thao tác này")
    void UTC017_reject_statusInvalid_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_STATUS_INVALID))
                .given(advisorAssignmentService).rejectRegistrations(eq(SEMESTER_ID), any(RejectRegistrationsRequest.class));

        expectError(putJson(BASE + "/reject", REJECT_BODY), ErrorCode.REGISTRATION_STATUS_INVALID);

        assertThat(capturedReject().getRegistrationPublicIds()).containsExactly(REGISTRATION_1);
    }

    // ===== assignAdvisor =====

    // assignAdvisor(String semesterId, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "assignAdvisor", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has no advisor; lecturer Trần Quốc Bảo still has free slots in semester 12",
            input = "semesterId = \"12\"\n" +
                    "request = {studentPublicIds: [Nguyễn Văn An], teacherPublicId: Trần Quốc Bảo}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên hướng dẫn cho sinh viên thành công\"")
    void UTC018_assign_validRequest_returnSuccess() throws Exception {
        postJson(BASE + "/assign", ASSIGN_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ASSIGN));

        AssignAdvisorRequest request = capturedAssign();
        assertThat(request.getStudentPublicIds()).containsExactly(STUDENT_ID);
        assertThat(request.getTeacherPublicId()).isEqualTo(TEACHER_ID);
    }

    // assignAdvisor(String semesterId, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "assignAdvisor", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {studentPublicIds: [], teacherPublicId: Trần Quốc Bảo}",
            exception = "Danh sách sinh viên không được để trống")
    void UTC019_assign_studentListEmpty_returnValidationError() throws Exception {
        expectError(postJson(BASE + "/assign", "{\"studentPublicIds\": [], \"teacherPublicId\": \"" + TEACHER_ID + "\"}"),
                ErrorCode.STUDENT_LIST_EMPTY);

        verifyNoInteractions(advisorAssignmentService);
    }

    // assignAdvisor(String semesterId, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "assignAdvisor", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {studentPublicIds: [Nguyễn Văn An], teacherPublicId: null}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC020_assign_teacherMissing_returnValidationError() throws Exception {
        expectError(postJson(BASE + "/assign", "{\"studentPublicIds\": [\"" + STUDENT_ID + "\"]}"),
                ErrorCode.ADVISOR_NOT_FOUND);

        verifyNoInteractions(advisorAssignmentService);
    }

    // assignAdvisor(String semesterId, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = "The advisor assignment list of semester 12 has been locked",
            input = "semesterId = \"12\"\n" +
                    "request = {studentPublicIds: [Nguyễn Văn An], teacherPublicId: Trần Quốc Bảo}",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC021_assign_listLocked_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED))
                .given(advisorAssignmentService).assignAdvisor(eq(SEMESTER_ID), any(AssignAdvisorRequest.class));

        expectError(postJson(BASE + "/assign", ASSIGN_BODY), ErrorCode.ASSIGNMENT_ALREADY_LOCKED);

        AssignAdvisorRequest request = capturedAssign();
        assertThat(request.getStudentPublicIds()).containsExactly(STUDENT_ID);
        assertThat(request.getTeacherPublicId()).isEqualTo(TEACHER_ID);
    }

    // assignAdvisor(String semesterId, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is not enrolled in semester 12",
            input = "semesterId = \"12\"\n" +
                    "request = {studentPublicIds: [Nguyễn Văn An], teacherPublicId: Trần Quốc Bảo}",
            exception = "Sinh viên không có trong học kỳ này")
    void UTC022_assign_studentNotInSemester_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER))
                .given(advisorAssignmentService).assignAdvisor(eq(SEMESTER_ID), any(AssignAdvisorRequest.class));

        expectError(postJson(BASE + "/assign", ASSIGN_BODY), ErrorCode.STUDENT_NOT_IN_SEMESTER);

        assertThat(capturedAssign().getStudentPublicIds()).containsExactly(STUDENT_ID);
    }

    // ===== changeSupervisor =====

    // changeSupervisor(String semesterId, UUID studentPublicId, ChangeSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "changeSupervisor", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An already has an advisor; lecturer Trần Quốc Bảo still has free slots",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {newTeacherPublicId: Trần Quốc Bảo}",
            returns = "HTTP 200, code 1000, message \"Thay đổi giảng viên hướng dẫn chính thành công\"")
    void UTC023_changeSupervisor_validRequest_returnSuccess() throws Exception {
        putJson(BASE + "/students/" + STUDENT_ID + "/supervisor", SUPERVISOR_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_CHANGE_SUPERVISOR));

        assertThat(capturedSupervisor().getNewTeacherPublicId()).isEqualTo(TEACHER_ID);
    }

    // changeSupervisor(String semesterId, UUID studentPublicId, ChangeSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "changeSupervisor", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {newTeacherPublicId: null}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC024_changeSupervisor_teacherMissing_returnValidationError() throws Exception {
        expectError(putJson(BASE + "/students/" + STUDENT_ID + "/supervisor", "{}"), ErrorCode.ADVISOR_NOT_FOUND);

        verifyNoInteractions(advisorAssignmentService);
    }

    // changeSupervisor(String semesterId, UUID studentPublicId, ChangeSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "changeSupervisor", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = \"abc\"\n" +
                    "request = {newTeacherPublicId: Trần Quốc Bảo}",
            exception = "Yêu cầu không hợp lệ")
    void UTC025_changeSupervisor_studentIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(putJson(BASE + "/students/abc/supervisor", SUPERVISOR_BODY), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(advisorAssignmentService);
    }

    // changeSupervisor(String semesterId, UUID studentPublicId, ChangeSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "changeSupervisor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Quốc Bảo has reached the maximum number of students",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {newTeacherPublicId: Trần Quốc Bảo}",
            exception = "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ")
    void UTC026_changeSupervisor_quotaExceeded_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED))
                .given(advisorAssignmentService).changeSupervisor(eq(SEMESTER_ID), eq(STUDENT_ID), any(ChangeSupervisorRequest.class));

        expectError(putJson(BASE + "/students/" + STUDENT_ID + "/supervisor", SUPERVISOR_BODY),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED);

        assertThat(capturedSupervisor().getNewTeacherPublicId()).isEqualTo(TEACHER_ID);
    }

    // ===== changeCoSupervisor =====

    // changeCoSupervisor(String semesterId, UUID studentPublicId, ChangeCoSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "changeCoSupervisor", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An already has a main advisor different from the chosen co-advisor",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {coTeacherPublicId: co-advisor lecturer}",
            returns = "HTTP 200, code 1000, message \"Cập nhật giảng viên đồng hướng dẫn thành công\"")
    void UTC027_changeCoSupervisor_assign_returnUpdateMessage() throws Exception {
        putJson(BASE + "/students/" + STUDENT_ID + "/co-supervisor", CO_SUPERVISOR_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_CO_UPDATE));

        assertThat(capturedCoSupervisor().getCoTeacherPublicId()).isEqualTo(CO_TEACHER_ID);
    }

    // changeCoSupervisor(String semesterId, UUID studentPublicId, ChangeCoSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "changeCoSupervisor", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An currently has a co-advisor",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {coTeacherPublicId: null}",
            returns = "HTTP 200, code 1000, message \"Gỡ bỏ giảng viên đồng hướng dẫn thành công\"")
    void UTC028_changeCoSupervisor_null_returnRemoveMessage() throws Exception {
        putJson(BASE + "/students/" + STUDENT_ID + "/co-supervisor", "{\"coTeacherPublicId\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_CO_REMOVE));

        assertThat(capturedCoSupervisor().getCoTeacherPublicId()).isNull();
    }

    // changeCoSupervisor(String semesterId, UUID studentPublicId, ChangeCoSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = "The chosen co-advisor is already the main advisor of Nguyễn Văn An",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {coTeacherPublicId: co-advisor lecturer}",
            exception = "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính")
    void UTC029_changeCoSupervisor_sameAsMain_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN))
                .given(advisorAssignmentService).changeCoSupervisor(eq(SEMESTER_ID), eq(STUDENT_ID), any(ChangeCoSupervisorRequest.class));

        expectError(putJson(BASE + "/students/" + STUDENT_ID + "/co-supervisor", CO_SUPERVISOR_BODY),
                ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);

        assertThat(capturedCoSupervisor().getCoTeacherPublicId()).isEqualTo(CO_TEACHER_ID);
    }

    // changeCoSupervisor(String semesterId, UUID studentPublicId, ChangeCoSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An has no main advisor yet",
            input = "semesterId = \"12\"\n" +
                    "studentPublicId = Nguyễn Văn An\n" +
                    "request = {coTeacherPublicId: co-advisor lecturer}",
            exception = "Sinh viên phải có giảng viên hướng dẫn chính trước khi phân công giảng viên phụ")
    void UTC030_changeCoSupervisor_noMainSupervisor_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR))
                .given(advisorAssignmentService).changeCoSupervisor(eq(SEMESTER_ID), eq(STUDENT_ID), any(ChangeCoSupervisorRequest.class));

        expectError(putJson(BASE + "/students/" + STUDENT_ID + "/co-supervisor", CO_SUPERVISOR_BODY),
                ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR);

        assertThat(capturedCoSupervisor().getCoTeacherPublicId()).isEqualTo(CO_TEACHER_ID);
    }

    // ===== toggleLockAssignment =====

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = "Every student of the managed majors in semester 12 has an advisor and no registration is pending",
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: true}",
            returns = "HTTP 200, code 1000, message \"Khóa danh sách phân công GVHD thành công\"")
    void UTC031_toggleLock_lock_returnLockMessage() throws Exception {
        putJson(BASE + "/lock-status", LOCK_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_LOCK));

        assertThat(capturedLock().getIsLocked()).isTrue();
    }

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = "The advisor assignment list of semester 12 is locked",
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: false}",
            returns = "HTTP 200, code 1000, message \"Mở khóa danh sách phân công GVHD thành công\"")
    void UTC032_toggleLock_unlock_returnUnlockMessage() throws Exception {
        putJson(BASE + "/lock-status", "{\"isLocked\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UNLOCK));

        assertThat(capturedLock().getIsLocked()).isFalse();
    }

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "toggleLockAssignment", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: null}",
            exception = "Yêu cầu không hợp lệ")
    void UTC033_toggleLock_isLockedMissing_returnInvalidRequest() throws Exception {
        expectError(putJson(BASE + "/lock-status", "{}"), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(advisorAssignmentService);
    }

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = "Semester 12 still has a registration waiting for the lecturer's answer",
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: true}",
            exception = "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách")
    void UTC034_toggleLock_pendingRegistrations_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.PENDING_REGISTRATIONS_REMAIN))
                .given(advisorAssignmentService).toggleLockAssignment(eq(SEMESTER_ID), any(ToggleLockAssignmentRequest.class));

        expectError(putJson(BASE + "/lock-status", LOCK_BODY), ErrorCode.PENDING_REGISTRATIONS_REMAIN);

        assertThat(capturedLock().getIsLocked()).isTrue();
    }

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = "The advisor assignment list of every managed major in semester 12 is already locked",
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: true}",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC035_toggleLock_alreadyLocked_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED))
                .given(advisorAssignmentService).toggleLockAssignment(eq(SEMESTER_ID), any(ToggleLockAssignmentRequest.class));

        expectError(putJson(BASE + "/lock-status", LOCK_BODY), ErrorCode.ASSIGNMENT_ALREADY_LOCKED);

        assertThat(capturedLock().getIsLocked()).isTrue();
    }

    // toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An in semester 12 has no advisor yet",
            input = "semesterId = \"12\"\n" +
                    "request = {isLocked: true}",
            exception = "Vẫn còn sinh viên chưa có giảng viên hướng dẫn, không thể chốt danh sách")
    void UTC036_toggleLock_unassignedStudents_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.UNASSIGNED_STUDENTS_REMAIN))
                .given(advisorAssignmentService).toggleLockAssignment(eq(SEMESTER_ID), any(ToggleLockAssignmentRequest.class));

        expectError(putJson(BASE + "/lock-status", LOCK_BODY), ErrorCode.UNASSIGNED_STUDENTS_REMAIN);

        assertThat(capturedLock().getIsLocked()).isTrue();
    }
}
