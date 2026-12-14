package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TeacherAdvisorRegistrationControllerTest {

    private static final UUID SEMESTER_PUBLIC_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID TEACHER_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID STUDENT_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID REGISTRATION_PUBLIC_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final UUID UNKNOWN_REGISTRATION_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");

    private static final String TEACHER_NAME = "Nguyễn Văn An";
    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án";

    @Mock
    TeacherAdvisorRegistrationService registrationService;

    @InjectMocks
    TeacherAdvisorRegistrationController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private AdvisorRegistrationResponse registrationResponse(String status, String statusDescription) {
        return AdvisorRegistrationResponse.builder()
                .registrationPublicId(REGISTRATION_PUBLIC_ID)
                .studentPublicId(STUDENT_PUBLIC_ID)
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .teacherPublicId(TEACHER_PUBLIC_ID)
                .studentCode("2251172489")
                .studentName(STUDENT_NAME)
                .majorName("Kỹ thuật phần mềm")
                .teacherCode("GV001")
                .teacherName(TEACHER_NAME)
                .topicName(TOPIC_NAME)
                .status(status)
                .statusDescription(statusDescription)
                .build();
    }

    private TeacherAdvisorRegistrationListResponse listResponse(List<AdvisorRegistrationResponse> items,
                                                                long pendingCount,
                                                                long approvedCount,
                                                                long rejectedCount,
                                                                long totalCount) {
        return TeacherAdvisorRegistrationListResponse.builder()
                .registrations(items)
                .pendingCount(pendingCount)
                .approvedCount(approvedCount)
                .rejectedCount(rejectedCount)
                .totalCount(totalCount)
                .build();
    }

    // ===== getAllRegistrations =====

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllRegistrations", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An has 1 pending advisor registration from student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING\n" +
                    "keyword = \"Lê Trung Đức\"",
            returns = "HTTP 200, code 1000, returns 1 registration of student \"Lê Trung Đức\"")
    void UTC001_getAllRegistrations_validFilters_returnRegistrationList() throws Exception {
        AdvisorRegistrationResponse item = registrationResponse("PENDING", "Chờ duyệt");
        given(registrationService.getAllRegistrations(SEMESTER_PUBLIC_ID, RegistrationStatus.PENDING, STUDENT_NAME))
                .willReturn(listResponse(List.of(item), 1L, 0L, 0L, 1L));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString())
                        .param("status", "PENDING")
                        .param("keyword", STUDENT_NAME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations.length()").value(1))
                .andExpect(jsonPath("$.data.registrations[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.registrations[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.pendingCount").value(1))
                .andExpect(jsonPath("$.data.totalCount").value(1));

        verify(registrationService).getAllRegistrations(
                eq(SEMESTER_PUBLIC_ID), eq(RegistrationStatus.PENDING), eq(STUDENT_NAME));
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllRegistrations", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An has no advisor registrations in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC002_getAllRegistrations_optionalParamsOmitted_returnEmptyList() throws Exception {
        given(registrationService.getAllRegistrations(SEMESTER_PUBLIC_ID, null, null))
                .willReturn(listResponse(Collections.emptyList(), 0L, 0L, 0L, 0L));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations").isArray())
                .andExpect(jsonPath("$.data.registrations.length()").value(0))
                .andExpect(jsonPath("$.data.totalCount").value(0));

        verify(registrationService).getAllRegistrations(eq(SEMESTER_PUBLIC_ID), isNull(), isNull());
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllRegistrations", type = Type.ABNORMAL,
            input = "semesterPublicId = missing query parameter\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_getAllRegistrations_missingSemesterParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllRegistrations", type = Type.ABNORMAL,
            input = "semesterPublicId = \"abc\"\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getAllRegistrations_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAllRegistrations", type = Type.ABNORMAL,
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"INVALID_STATUS\"\n" +
                    "keyword = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC005_getAllRegistrations_invalidStatusEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString())
                        .param("status", "INVALID_STATUS"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getAllRegistrations(UUID semesterPublicId, RegistrationStatus status, String keyword)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "The signed-in lecturer account is inactive",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null\n" +
                    "keyword = null",
            exception = "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động")
    void UTC006_getAllRegistrations_teacherAccountInactive_returnBadRequest() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE))
                .given(registrationService).getAllRegistrations(SEMESTER_PUBLIC_ID, null, null);

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().is(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage()));

        verify(registrationService).getAllRegistrations(eq(SEMESTER_PUBLIC_ID), isNull(), isNull());
    }

    // ===== getRegistrationDetail =====

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getRegistrationDetail", type = Type.NORMAL,
            precondition = "Advisor registration of student Lê Trung Đức exists for lecturer Nguyễn Văn An",
            input = "publicId = registration of student Lê Trung Đức",
            returns = "HTTP 200, code 1000, returns registration detail of student \"Lê Trung Đức\"")
    void UTC007_getRegistrationDetail_validPublicId_returnDetail() throws Exception {
        given(registrationService.getRegistrationDetail(REGISTRATION_PUBLIC_ID))
                .willReturn(registrationResponse("PENDING", "Chờ duyệt"));

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", REGISTRATION_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrationPublicId").value(REGISTRATION_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        verify(registrationService).getRegistrationDetail(eq(REGISTRATION_PUBLIC_ID));
    }

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getRegistrationDetail", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC008_getRegistrationDetail_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getRegistrationDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getRegistrationDetail", type = Type.ABNORMAL,
            precondition = "The requested advisor registration does not exist or does not belong to the lecturer",
            input = "publicId = non-existent registration identifier",
            exception = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn")
    void UTC009_getRegistrationDetail_notFound_returnRegistrationNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_NOT_FOUND))
                .given(registrationService).getRegistrationDetail(UNKNOWN_REGISTRATION_ID);

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", UNKNOWN_REGISTRATION_ID))
                .andExpect(status().is(ErrorCode.REGISTRATION_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_NOT_FOUND.getMessage()));

        verify(registrationService).getRegistrationDetail(eq(UNKNOWN_REGISTRATION_ID));
    }

    // ===== approveRegistration =====

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a pending advisor registration and lecturer Nguyễn Văn An has remaining quota within the deadline",
            input = "publicId = pending registration of student Lê Trung Đức",
            returns = "HTTP 200, code 1000, message \"Duyệt đơn đăng ký giảng viên hướng dẫn thành công\", returns approved registration")
    void UTC010_approveRegistration_validPendingRegistration_returnApprovedRegistration() throws Exception {
        given(registrationService.approveRegistration(REGISTRATION_PUBLIC_ID))
                .willReturn(registrationResponse("TEACHER_APPROVED", "GV đã chấp thuận"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", REGISTRATION_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Duyệt đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"));

        verify(registrationService).approveRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "approveRegistration", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC011_approveRegistration_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "The requested advisor registration does not exist or does not belong to the lecturer",
            input = "publicId = non-existent registration identifier",
            exception = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn")
    void UTC012_approveRegistration_notFound_returnRegistrationNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_NOT_FOUND))
                .given(registrationService).approveRegistration(UNKNOWN_REGISTRATION_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", UNKNOWN_REGISTRATION_ID))
                .andExpect(status().is(ErrorCode.REGISTRATION_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_NOT_FOUND.getMessage()));

        verify(registrationService).approveRegistration(eq(UNKNOWN_REGISTRATION_ID));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Advisor registration of student Lê Trung Đức has already been processed",
            input = "publicId = already processed registration of student Lê Trung Đức",
            exception = "Trạng thái đơn đăng ký không hợp lệ để thực hiện thao tác này")
    void UTC013_approveRegistration_notPending_returnInvalidStatus() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_STATUS_INVALID))
                .given(registrationService).approveRegistration(REGISTRATION_PUBLIC_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", REGISTRATION_PUBLIC_ID))
                .andExpect(status().is(ErrorCode.REGISTRATION_STATUS_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_STATUS_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_STATUS_INVALID.getMessage()));

        verify(registrationService).approveRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // approveRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An has reached the maximum advising quota for the semester",
            input = "publicId = pending registration of student Lê Trung Đức",
            exception = "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ")
    void UTC014_approveRegistration_quotaExceeded_returnBadRequest() throws Exception {
        willThrow(new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED))
                .given(registrationService).approveRegistration(REGISTRATION_PUBLIC_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", REGISTRATION_PUBLIC_ID))
                .andExpect(status().is(ErrorCode.ADVISOR_QUOTA_EXCEEDED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_QUOTA_EXCEEDED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_QUOTA_EXCEEDED.getMessage()));

        verify(registrationService).approveRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // ===== rejectRegistration =====

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "rejectRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a pending advisor registration within the open registration deadline",
            input = "publicId = pending registration of student Lê Trung Đức",
            returns = "HTTP 200, code 1000, message \"Từ chối đơn đăng ký giảng viên hướng dẫn thành công\", returns rejected registration")
    void UTC015_rejectRegistration_validPendingRegistration_returnRejectedRegistration() throws Exception {
        given(registrationService.rejectRegistration(REGISTRATION_PUBLIC_ID))
                .willReturn(registrationResponse("REJECTED", "Đã từ chối"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", REGISTRATION_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Từ chối đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        verify(registrationService).rejectRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "rejectRegistration", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC016_rejectRegistration_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "The requested advisor registration does not exist or does not belong to the lecturer",
            input = "publicId = non-existent registration identifier",
            exception = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn")
    void UTC017_rejectRegistration_notFound_returnRegistrationNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_NOT_FOUND))
                .given(registrationService).rejectRegistration(UNKNOWN_REGISTRATION_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", UNKNOWN_REGISTRATION_ID))
                .andExpect(status().is(ErrorCode.REGISTRATION_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_NOT_FOUND.getMessage()));

        verify(registrationService).rejectRegistration(eq(UNKNOWN_REGISTRATION_ID));
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Advisor registration of student Lê Trung Đức has already been processed",
            input = "publicId = already processed registration of student Lê Trung Đức",
            exception = "Trạng thái đơn đăng ký không hợp lệ để thực hiện thao tác này")
    void UTC018_rejectRegistration_notPending_returnInvalidStatus() throws Exception {
        willThrow(new AppException(ErrorCode.REGISTRATION_STATUS_INVALID))
                .given(registrationService).rejectRegistration(REGISTRATION_PUBLIC_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", REGISTRATION_PUBLIC_ID))
                .andExpect(status().is(ErrorCode.REGISTRATION_STATUS_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.REGISTRATION_STATUS_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.REGISTRATION_STATUS_INVALID.getMessage()));

        verify(registrationService).rejectRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // rejectRegistration(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC019", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "The advisor assignment list for the student's major has been locked",
            input = "publicId = pending registration of student Lê Trung Đức",
            exception = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa")
    void UTC019_rejectRegistration_assignmentLocked_returnBadRequest() throws Exception {
        willThrow(new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED))
                .given(registrationService).rejectRegistration(REGISTRATION_PUBLIC_ID);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", REGISTRATION_PUBLIC_ID))
                .andExpect(status().is(ErrorCode.ASSIGNMENT_ALREADY_LOCKED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNMENT_ALREADY_LOCKED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ASSIGNMENT_ALREADY_LOCKED.getMessage()));

        verify(registrationService).rejectRegistration(eq(REGISTRATION_PUBLIC_ID));
    }

    // ===== getRegistrationDeadline =====

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC020", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "The advisor registration deadline is currently open in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns open registration deadline")
    void UTC020_getRegistrationDeadline_openDeadline_returnDeadline() throws Exception {
        AdvisorRegistrationDeadlineResponse deadline = AdvisorRegistrationDeadlineResponse.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .name("Đăng ký giảng viên hướng dẫn")
                .startDate(LocalDateTime.of(2025, 9, 1, 0, 0))
                .endDate(LocalDateTime.of(2025, 9, 15, 23, 59))
                .isActive(true)
                .status("OPEN")
                .build();
        given(registrationService.getRegistrationDeadline(SEMESTER_PUBLIC_ID)).willReturn(deadline);

        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterPublicId").value(SEMESTER_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.name").value("Đăng ký giảng viên hướng dẫn"))
                .andExpect(jsonPath("$.data.isActive").value(true))
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        verify(registrationService).getRegistrationDeadline(eq(SEMESTER_PUBLIC_ID));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC021", method = "getRegistrationDeadline", type = Type.BOUNDARY,
            precondition = "No advisor registration deadline has been configured for Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns deadline with status \"NOT_CONFIGURED\"")
    void UTC021_getRegistrationDeadline_notConfigured_returnNotConfiguredStatus() throws Exception {
        AdvisorRegistrationDeadlineResponse deadline = AdvisorRegistrationDeadlineResponse.builder()
                .semesterPublicId(SEMESTER_PUBLIC_ID)
                .name(null)
                .startDate(null)
                .endDate(null)
                .isActive(null)
                .status("NOT_CONFIGURED")
                .build();
        given(registrationService.getRegistrationDeadline(SEMESTER_PUBLIC_ID)).willReturn(deadline);

        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", SEMESTER_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterPublicId").value(SEMESTER_PUBLIC_ID.toString()))
                .andExpect(jsonPath("$.data.status").value("NOT_CONFIGURED"));

        verify(registrationService).getRegistrationDeadline(eq(SEMESTER_PUBLIC_ID));
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "getRegistrationDeadline", type = Type.ABNORMAL,
            input = "semesterPublicId = missing query parameter",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_getRegistrationDeadline_missingSemesterParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "getRegistrationDeadline", type = Type.ABNORMAL,
            input = "semesterPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC023_getRegistrationDeadline_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", "abc"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(registrationService);
    }

    // getRegistrationDeadline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getRegistrationDeadline", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterPublicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC024_getRegistrationDeadline_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(registrationService).getRegistrationDeadline(UNKNOWN_SEMESTER_ID);

        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(registrationService).getRegistrationDeadline(eq(UNKNOWN_SEMESTER_ID));
    }
}
