package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.registration.dto.request.AssignStudentRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
class AdvisorRegistrationControllerTest {

    private static final UUID SEMESTER_PUBLIC_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID TEACHER_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SECOND_TEACHER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID STUDENT_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID SECOND_STUDENT_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID REGISTRATION_PUBLIC_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

    private static final String TEACHER_NAME = "Nguyễn Văn An";
    private static final String SECOND_TEACHER_NAME = "Trần Thị Bình";
    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án";
    private static final String UPDATED_TOPIC_NAME = "Đề tài cập nhật";
    private static final String SEMESTER_ID_STR = "HK1_2025_2026";

    @Mock
    AdvisorRegistrationService advisorRegistrationService;

    @Mock
    AdvisorAssignmentService advisorAssignmentService;

    @InjectMocks
    AdvisorRegistrationController advisorRegistrationController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(advisorRegistrationController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private AdvisorRegistrationResponse registrationResponse(UUID teacherId, String teacherName, String topicName) {
        return AdvisorRegistrationResponse.builder()
                .registrationPublicId(REGISTRATION_PUBLIC_ID)
                .studentPublicId(STUDENT_PUBLIC_ID)
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(teacherId)
                .studentName(STUDENT_NAME)
                .teacherName(teacherName)
                .topicName(topicName)
                .status("PENDING")
                .build();
    }

    private AvailableAdvisorResponse availableAdvisorResponse() {
        return AvailableAdvisorResponse.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .teacherCode("GV001")
                .teacherName(TEACHER_NAME)
                .maxStudents(10)
                .occupiedStudents(3L)
                .remainingSlots(7L)
                .pendingCount(1L)
                .build();
    }

    private RegistrationOverviewResponse overviewResponse() {
        return RegistrationOverviewResponse.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .mentorName(TEACHER_NAME)
                .topicName(TOPIC_NAME)
                .deadlineName("Đăng ký giảng viên hướng dẫn")
                .deadlineActive(true)
                .deadlineStatus("OPEN")
                .isAssignmentLocked(false)
                .build();
    }

    // Tạo JSON body đúng 4 field của AssignStudentRegistrationRequest (tránh serialize getter getEffectiveStudentPublicIds)
    private String assignBody(UUID studentPublicId, List<UUID> studentPublicIds, UUID teacherPublicId, String semesterId)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("studentPublicId", studentPublicId);
        body.put("studentPublicIds", studentPublicIds);
        body.put("teacherPublicId", teacherPublicId);
        body.put("semesterId", semesterId);
        return objectMapper.writeValueAsString(body);
    }

    // ===== getHistory =====

    // getHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 1 advisor registration with lecturer Nguyễn Văn An in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns 1 registration with lecturer \"Nguyễn Văn An\"")
    void UTC001_getHistory_validSemester_returnRegistrationList() throws Exception {
        given(advisorRegistrationService.getRegistrationHistory(SEMESTER_PUBLIC_ID))
                .willReturn(List.of(registrationResponse(TEACHER_PUBLIC_ID, TEACHER_NAME, TOPIC_NAME)));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].teacherName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data[0].topicName").value(TOPIC_NAME));

        verify(advisorRegistrationService).getRegistrationHistory(eq(SEMESTER_PUBLIC_ID));
    }

    // getHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has no advisor registrations in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC002_getHistory_noRegistrations_returnEmptyList() throws Exception {
        given(advisorRegistrationService.getRegistrationHistory(SEMESTER_PUBLIC_ID))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(advisorRegistrationService).getRegistrationHistory(eq(SEMESTER_PUBLIC_ID));
    }

    // getHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getHistory", type = Type.ABNORMAL,
            input = "semesterPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_getHistory_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getHistory", type = Type.ABNORMAL,
            input = "semesterPublicId = missing query parameter",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getHistory_missingSemesterParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getHistory", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC005_getHistory_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(advisorRegistrationService).getRegistrationHistory(UNKNOWN_SEMESTER_ID);

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(advisorRegistrationService).getRegistrationHistory(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== getCurrent =====

    // getCurrent()
    @Test
    @UnitTestCase(id = "UTC006", method = "getCurrent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a current advisor registration with lecturer Nguyễn Văn An",
            input = "N/A",
            returns = "HTTP 200, code 1000, returns current registration with lecturer \"Nguyễn Văn An\"")
    void UTC006_getCurrent_hasRegistration_returnCurrentRegistration() throws Exception {
        given(advisorRegistrationService.getCurrentRegistration())
                .willReturn(registrationResponse(TEACHER_PUBLIC_ID, TEACHER_NAME, TOPIC_NAME));

        mockMvc.perform(get("/api/student/advisor-registrations/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.teacherName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        verify(advisorRegistrationService).getCurrentRegistration();
    }

    // getCurrent()
    @Test
    @UnitTestCase(id = "UTC007", method = "getCurrent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has no advisor registration in the current semester",
            input = "N/A",
            exception = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn")
    void UTC007_getCurrent_notFound_returnRegistrationNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_NOT_FOUND))
                .given(advisorRegistrationService).getCurrentRegistration();

        mockMvc.perform(get("/api/student/advisor-registrations/current"))
                .andExpect(status().is(ErrorCode.REGISTRATION_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_NOT_FOUND.getMessage()));

        verify(advisorRegistrationService).getCurrentRegistration();
    }

    // ===== getAvailableAdvisors =====

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getAvailableAdvisors", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is available for advising in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns 1 available advisor named \"Nguyễn Văn An\"")
    void UTC008_getAvailableAdvisors_validSemester_returnAdvisorList() throws Exception {
        given(advisorRegistrationService.getAvailableAdvisors(SEMESTER_PUBLIC_ID))
                .willReturn(List.of(availableAdvisorResponse()));

        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].teacherName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data[0].remainingSlots").value(7));

        verify(advisorRegistrationService).getAvailableAdvisors(eq(SEMESTER_PUBLIC_ID));
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getAvailableAdvisors", type = Type.BOUNDARY,
            precondition = "No lecturers are available for advising in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC009_getAvailableAdvisors_noAdvisors_returnEmptyList() throws Exception {
        given(advisorRegistrationService.getAvailableAdvisors(SEMESTER_PUBLIC_ID))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(advisorRegistrationService).getAvailableAdvisors(eq(SEMESTER_PUBLIC_ID));
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            input = "semesterPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC010_getAvailableAdvisors_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            input = "semesterPublicId = missing query parameter",
            exception = "Yêu cầu không hợp lệ")
    void UTC011_getAvailableAdvisors_missingSemesterParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getAvailableAdvisors(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC012_getAvailableAdvisors_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(advisorRegistrationService).getAvailableAdvisors(UNKNOWN_SEMESTER_ID);

        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(advisorRegistrationService).getAvailableAdvisors(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== submit =====

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "submit", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has remaining advising slots during the open registration period",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            returns = "HTTP 200, code 1000, message \"Đăng ký giảng viên hướng dẫn thành công\", returns created registration")
    void UTC013_submit_validRequest_returnCreatedRegistration() throws Exception {
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .topicName(TOPIC_NAME)
                .build();
        given(advisorRegistrationService.submit(any(SubmitAdvisorRegistrationRequest.class)))
                .willReturn(registrationResponse(TEACHER_PUBLIC_ID, TEACHER_NAME, TOPIC_NAME));

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        ArgumentCaptor<SubmitAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(SubmitAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).submit(captor.capture());
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(TOPIC_NAME);
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "submit", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has remaining advising slots during the open registration period",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: null}",
            returns = "HTTP 200, code 1000, message \"Đăng ký giảng viên hướng dẫn thành công\"")
    void UTC014_submit_nullTopicName_returnSuccess() throws Exception {
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .topicName(null)
                .build();
        given(advisorRegistrationService.submit(any(SubmitAdvisorRegistrationRequest.class)))
                .willReturn(registrationResponse(TEACHER_PUBLIC_ID, TEACHER_NAME, null));

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"));

        ArgumentCaptor<SubmitAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(SubmitAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).submit(captor.capture());
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getTopicName()).isNull();
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "submit", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has remaining advising slots during the open registration period",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Đăng ký giảng viên hướng dẫn thành công\"")
    void UTC015_submit_topicName500Chars_returnSuccess() throws Exception {
        String topic500 = "A".repeat(500);
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .topicName(topic500)
                .build();
        given(advisorRegistrationService.submit(any(SubmitAdvisorRegistrationRequest.class)))
                .willReturn(registrationResponse(TEACHER_PUBLIC_ID, TEACHER_NAME, topic500));

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"));

        ArgumentCaptor<SubmitAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(SubmitAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).submit(captor.capture());
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(topic500);
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "submit", type = Type.ABNORMAL,
            input = "request = {teacherPublicId: null, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Vui lòng chọn giảng viên hướng dẫn")
    void UTC016_submit_nullTeacherPublicId_returnValidationError() throws Exception {
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(null)
                .topicName(TOPIC_NAME)
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "submit", type = Type.ABNORMAL,
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC017_submit_topicName501Chars_returnValidationError() throws Exception {
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .topicName("A".repeat(501))
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "submit", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_submit_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // submit(SubmitAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "submit", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An has reached the maximum advising quota for the semester",
            input = "request = {teacherPublicId: lecturer Nguyễn Văn An, topicName: \"Hệ thống quản lý đồ án\"}",
            exception = "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này")
    void UTC019_submit_advisorQuotaFull_returnConflict() throws Exception {
        SubmitAdvisorRegistrationRequest request = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .topicName(TOPIC_NAME)
                .build();
        willThrow(new AppException(ErrorCode.ADVISOR_QUOTA_FULL))
                .given(advisorRegistrationService).submit(any(SubmitAdvisorRegistrationRequest.class));

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_QUOTA_FULL.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_QUOTA_FULL.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_QUOTA_FULL.getMessage()));

        ArgumentCaptor<SubmitAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(SubmitAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).submit(captor.capture());
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(TOPIC_NAME);
    }

    // ===== update =====

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a pending advisor registration in Học kỳ 1 năm học 2025-2026",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: \"Đề tài cập nhật\"}",
            returns = "HTTP 200, code 1000, message \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\", returns updated registration")
    void UTC020_update_validRequest_returnUpdatedRegistration() throws Exception {
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(SECOND_TEACHER_ID)
                .topicName(UPDATED_TOPIC_NAME)
                .build();
        given(advisorRegistrationService.update(any(UpdateAdvisorRegistrationRequest.class)))
                .willReturn(registrationResponse(SECOND_TEACHER_ID, SECOND_TEACHER_NAME, UPDATED_TOPIC_NAME));

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value(SECOND_TEACHER_NAME))
                .andExpect(jsonPath("$.data.topicName").value(UPDATED_TOPIC_NAME));

        ArgumentCaptor<UpdateAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(UpdateAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).update(captor.capture());
        assertThat(captor.getValue().getSemesterPublicId()).isEqualTo(SEMESTER_PUBLIC_ID);
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(SECOND_TEACHER_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(UPDATED_TOPIC_NAME);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a pending advisor registration in Học kỳ 1 năm học 2025-2026",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\"")
    void UTC021_update_topicName500Chars_returnSuccess() throws Exception {
        String topic500 = "B".repeat(500);
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(SECOND_TEACHER_ID)
                .topicName(topic500)
                .build();
        given(advisorRegistrationService.update(any(UpdateAdvisorRegistrationRequest.class)))
                .willReturn(registrationResponse(SECOND_TEACHER_ID, SECOND_TEACHER_NAME, topic500));

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"));

        ArgumentCaptor<UpdateAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(UpdateAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).update(captor.capture());
        assertThat(captor.getValue().getSemesterPublicId()).isEqualTo(SEMESTER_PUBLIC_ID);
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(SECOND_TEACHER_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(topic500);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            input = "request = {semesterPublicId: null, teacherPublicId: lecturer Trần Thị Bình, topicName: \"Đề tài cập nhật\"}",
            exception = "Vui lòng chọn học kỳ")
    void UTC022_update_nullSemesterPublicId_returnValidationError() throws Exception {
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(null)
                .teacherPublicId(SECOND_TEACHER_ID)
                .topicName(UPDATED_TOPIC_NAME)
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.SEMESTER_PUBLIC_ID_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_PUBLIC_ID_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_PUBLIC_ID_REQUIRED.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.ABNORMAL,
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: null, topicName: \"Đề tài cập nhật\"}",
            exception = "Vui lòng chọn giảng viên hướng dẫn")
    void UTC023_update_nullTeacherPublicId_returnValidationError() throws Exception {
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(null)
                .topicName(UPDATED_TOPIC_NAME)
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TEACHER_PUBLIC_ID_REQUIRED.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "update", type = Type.ABNORMAL,
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC024_update_topicName501Chars_returnValidationError() throws Exception {
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(SECOND_TEACHER_ID)
                .topicName("B".repeat(501))
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "update", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC025_update_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // update(UpdateAdvisorRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "update", type = Type.ABNORMAL,
            precondition = "The advisor registration of student Lê Trung Đức is no longer in pending status",
            input = "request = {semesterPublicId: Học kỳ 1 năm học 2025-2026, teacherPublicId: lecturer Trần Thị Bình, topicName: \"Đề tài cập nhật\"}",
            exception = "Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt")
    void UTC026_update_registrationNotPending_returnConflict() throws Exception {
        UpdateAdvisorRegistrationRequest request = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(SECOND_TEACHER_ID)
                .topicName(UPDATED_TOPIC_NAME)
                .build();
        willThrow(new AppException(ErrorCode.ADVISOR_REGISTRATION_NOT_PENDING))
                .given(advisorRegistrationService).update(any(UpdateAdvisorRegistrationRequest.class));

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_REGISTRATION_NOT_PENDING.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_REGISTRATION_NOT_PENDING.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_REGISTRATION_NOT_PENDING.getMessage()));

        ArgumentCaptor<UpdateAdvisorRegistrationRequest> captor =
                ArgumentCaptor.forClass(UpdateAdvisorRegistrationRequest.class);
        verify(advisorRegistrationService).update(captor.capture());
        assertThat(captor.getValue().getSemesterPublicId()).isEqualTo(SEMESTER_PUBLIC_ID);
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(SECOND_TEACHER_ID);
        assertThat(captor.getValue().getTopicName()).isEqualTo(UPDATED_TOPIC_NAME);
    }

    // ===== getRegistrationOverview =====

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC027", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is assigned to lecturer Nguyễn Văn An in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns registration overview with mentor \"Nguyễn Văn An\"")
    void UTC027_getRegistrationOverview_validSemester_returnOverview() throws Exception {
        given(advisorRegistrationService.getRegistrationOverview(SEMESTER_PUBLIC_ID))
                .willReturn(overviewResponse());

        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.mentorName").value(TEACHER_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        verify(advisorRegistrationService).getRegistrationOverview(eq(SEMESTER_PUBLIC_ID));
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getRegistrationOverview", type = Type.ABNORMAL,
            input = "semesterPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC028_getRegistrationOverview_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getRegistrationOverview", type = Type.ABNORMAL,
            input = "semesterPublicId = missing query parameter",
            exception = "Yêu cầu không hợp lệ")
    void UTC029_getRegistrationOverview_missingSemesterParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // getRegistrationOverview(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC030", method = "getRegistrationOverview", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC030_getRegistrationOverview_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(advisorRegistrationService).getRegistrationOverview(UNKNOWN_SEMESTER_ID);

        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(advisorRegistrationService).getRegistrationOverview(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== assignStudentToAdvisor =====

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "assignStudentToAdvisor", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức and lecturer Nguyễn Văn An are eligible for assignment in Học kỳ 1 năm học 2025-2026",
            input = "request = {studentPublicId: student Lê Trung Đức, studentPublicIds: null, teacherPublicId: lecturer Nguyễn Văn An, semesterId: \"HK1_2025_2026\"}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên hướng dẫn cho sinh viên thành công\"")
    void UTC031_assignStudentToAdvisor_singleStudent_returnSuccess() throws Exception {
        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody(STUDENT_PUBLIC_ID, null, TEACHER_PUBLIC_ID, SEMESTER_ID_STR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Phân công giảng viên hướng dẫn cho sinh viên thành công"));

        ArgumentCaptor<AssignStudentRegistrationRequest> captor =
                ArgumentCaptor.forClass(AssignStudentRegistrationRequest.class);
        verify(advisorAssignmentService).assignStudent(captor.capture());
        assertThat(captor.getValue().getStudentPublicId()).isEqualTo(STUDENT_PUBLIC_ID);
        assertThat(captor.getValue().getStudentPublicIds()).isNull();
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getSemesterId()).isEqualTo(SEMESTER_ID_STR);
    }

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "assignStudentToAdvisor", type = Type.NORMAL,
            precondition = "Students Lê Trung Đức, Phạm Minh Tuấn and lecturer Nguyễn Văn An are eligible for assignment in Học kỳ 1 năm học 2025-2026",
            input = "request = {studentPublicId: null, studentPublicIds: [student Lê Trung Đức, student Phạm Minh Tuấn], teacherPublicId: lecturer Nguyễn Văn An, semesterId: \"HK1_2025_2026\"}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên hướng dẫn cho sinh viên thành công\"")
    void UTC032_assignStudentToAdvisor_multipleStudents_returnSuccess() throws Exception {
        List<UUID> studentIds = List.of(STUDENT_PUBLIC_ID, SECOND_STUDENT_ID);

        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody(null, studentIds, TEACHER_PUBLIC_ID, SEMESTER_ID_STR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Phân công giảng viên hướng dẫn cho sinh viên thành công"));

        ArgumentCaptor<AssignStudentRegistrationRequest> captor =
                ArgumentCaptor.forClass(AssignStudentRegistrationRequest.class);
        verify(advisorAssignmentService).assignStudent(captor.capture());
        assertThat(captor.getValue().getStudentPublicId()).isNull();
        assertThat(captor.getValue().getStudentPublicIds()).containsExactly(STUDENT_PUBLIC_ID, SECOND_STUDENT_ID);
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getSemesterId()).isEqualTo(SEMESTER_ID_STR);
    }

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "assignStudentToAdvisor", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức and lecturer Nguyễn Văn An are eligible for assignment in the ongoing semester",
            input = "request = {studentPublicId: student Lê Trung Đức, studentPublicIds: null, teacherPublicId: lecturer Nguyễn Văn An, semesterId: null}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên hướng dẫn cho sinh viên thành công\"")
    void UTC033_assignStudentToAdvisor_nullSemesterId_returnSuccess() throws Exception {
        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody(STUDENT_PUBLIC_ID, null, TEACHER_PUBLIC_ID, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Phân công giảng viên hướng dẫn cho sinh viên thành công"));

        ArgumentCaptor<AssignStudentRegistrationRequest> captor =
                ArgumentCaptor.forClass(AssignStudentRegistrationRequest.class);
        verify(advisorAssignmentService).assignStudent(captor.capture());
        assertThat(captor.getValue().getStudentPublicId()).isEqualTo(STUDENT_PUBLIC_ID);
        assertThat(captor.getValue().getStudentPublicIds()).isNull();
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getSemesterId()).isNull();
    }

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "assignStudentToAdvisor", type = Type.ABNORMAL,
            input = "request = {studentPublicId: student Lê Trung Đức, teacherPublicId: null, other fields valid}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC034_assignStudentToAdvisor_nullTeacherPublicId_returnValidationError() throws Exception {
        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody(STUDENT_PUBLIC_ID, null, null, SEMESTER_ID_STR)))
                .andExpect(status().is(ErrorCode.ADVISOR_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_NOT_FOUND.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "assignStudentToAdvisor", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC035_assignStudentToAdvisor_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(advisorRegistrationService, advisorAssignmentService);
    }

    // assignStudentToAdvisor(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "assignStudentToAdvisor", type = Type.ABNORMAL,
            precondition = "No students are specified in the assignment request",
            input = "request = {studentPublicId: null, studentPublicIds: null, teacherPublicId: lecturer Nguyễn Văn An, semesterId: \"HK1_2025_2026\"}",
            exception = "Danh sách sinh viên không được để trống")
    void UTC036_assignStudentToAdvisor_emptyStudents_returnBadRequest() throws Exception {
        willThrow(new AppException(ErrorCode.STUDENT_LIST_EMPTY))
                .given(advisorAssignmentService).assignStudent(any(AssignStudentRegistrationRequest.class));

        mockMvc.perform(post("/api/registrations/assign-student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody(null, null, TEACHER_PUBLIC_ID, SEMESTER_ID_STR)))
                .andExpect(status().is(ErrorCode.STUDENT_LIST_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.STUDENT_LIST_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.STUDENT_LIST_EMPTY.getMessage()));

        ArgumentCaptor<AssignStudentRegistrationRequest> captor =
                ArgumentCaptor.forClass(AssignStudentRegistrationRequest.class);
        verify(advisorAssignmentService).assignStudent(captor.capture());
        assertThat(captor.getValue().getStudentPublicId()).isNull();
        assertThat(captor.getValue().getStudentPublicIds()).isNull();
        assertThat(captor.getValue().getTeacherPublicId()).isEqualTo(TEACHER_PUBLIC_ID);
        assertThat(captor.getValue().getSemesterId()).isEqualTo(SEMESTER_ID_STR);
    }
}
