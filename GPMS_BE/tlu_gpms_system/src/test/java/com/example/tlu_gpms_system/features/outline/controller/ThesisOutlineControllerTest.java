package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisOutlineService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisOutlineControllerTest {

    private static final UUID SEMESTER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID OUTLINE_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_OUTLINE_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
    private static final UUID TOPIC_PUBLIC_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID STUDENT_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID LECTURER_PUBLIC_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID REVIEWER_PUBLIC_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String LECTURER_NAME = "Nguyễn Văn An";
    private static final String REVIEWER_NAME = "Trần Minh Quân";
    private static final String OUTLINE_TITLE = "Đề cương hệ thống quản lý đồ án";
    private static final String OUTLINE_FILE_NAME = "de_cuong_v1.pdf";

    @Mock
    ThesisOutlineService thesisOutlineService;

    @InjectMocks
    ThesisOutlineController thesisOutlineController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(thesisOutlineController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private MockMultipartFile pdfFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                MediaType.APPLICATION_PDF_VALUE,
                "PDF outline content".getBytes(StandardCharsets.UTF_8)
        );
    }

    private ThesisOutlineResponse outlineResponse(OutlineStatus status) {
        return ThesisOutlineResponse.builder()
                .publicId(OUTLINE_PUBLIC_ID)
                .topicPublicId(TOPIC_PUBLIC_ID)
                .topicName("Hệ thống quản lý đồ án tốt nghiệp")
                .studentPublicId(STUDENT_PUBLIC_ID)
                .studentCode("2251172489")
                .studentName(STUDENT_NAME)
                .lecturerPublicId(LECTURER_PUBLIC_ID)
                .lecturerName(LECTURER_NAME)
                .reviewerPublicId(REVIEWER_PUBLIC_ID)
                .reviewerName(REVIEWER_NAME)
                .title(OUTLINE_TITLE)
                .outlineFile("https://cdn.example.com/" + OUTLINE_FILE_NAME)
                .status(status)
                .statusDescription(status != null ? status.getDescription() : null)
                .histories(Collections.emptyList())
                .build();
    }

    // ===== submitOutline =====

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC001", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is eligible to submit the thesis outline within the submission period",
            input = "file = PDF file \"de_cuong_v1.pdf\"\n" +
                    "submissionNote = \"Nộp đề cương lần 1\"\n" +
                    "title = \"Đề cương hệ thống quản lý đồ án\"",
            returns = "HTTP 200, code 1000, message \"Nộp đề cương thành công\"")
    void UTC001_submitOutline_validMultipartWithAllParams_returnSuccess() throws Exception {
        MockMultipartFile file = pdfFile(OUTLINE_FILE_NAME);

        mockMvc.perform(multipart("/outline/submit")
                        .file(file)
                        .param("submissionNote", "Nộp đề cương lần 1")
                        .param("title", OUTLINE_TITLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisOutlineService).submitOutline(
                fileCaptor.capture(),
                eq("Nộp đề cương lần 1"),
                eq(OUTLINE_TITLE)
        );
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(OUTLINE_FILE_NAME);
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC002", method = "submitOutline", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is eligible to submit the thesis outline within the submission period",
            input = "file = PDF file \"de_cuong_v1.pdf\"\n" +
                    "submissionNote = null\n" +
                    "title = null",
            returns = "HTTP 200, code 1000, message \"Nộp đề cương thành công\"")
    void UTC002_submitOutline_onlyFileProvided_returnSuccess() throws Exception {
        MockMultipartFile file = pdfFile(OUTLINE_FILE_NAME);

        mockMvc.perform(multipart("/outline/submit")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisOutlineService).submitOutline(fileCaptor.capture(), isNull(), isNull());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(OUTLINE_FILE_NAME);
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC003", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = missing\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "File import không được để trống")
    void UTC003_submitOutline_missingFilePart_returnFileEmptyError() throws Exception {
        mockMvc.perform(multipart("/outline/submit")
                        .param("submissionNote", "Nộp đề cương")
                        .param("title", "Đề cương"))
                .andExpect(status().is(ErrorCode.FILE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.FILE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.FILE_EMPTY.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC004", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = JSON request instead of multipart\n" +
                    "submissionNote = null\n" +
                    "title = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_submitOutline_unsupportedMediaType_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/outline/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC005", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "The thesis outline submission deadline has closed",
            input = "file = PDF file \"de_cuong_v1.pdf\"\n" +
                    "submissionNote = \"Nộp muộn\"\n" +
                    "title = null",
            exception = "Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc")
    void UTC005_submitOutline_deadlineClosed_returnForbidden() throws Exception {
        MockMultipartFile file = pdfFile(OUTLINE_FILE_NAME);
        willThrow(new AppException(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED))
                .given(thesisOutlineService).submitOutline(any(MultipartFile.class), eq("Nộp muộn"), isNull());

        mockMvc.perform(multipart("/outline/submit")
                        .file(file)
                        .param("submissionNote", "Nộp muộn"))
                .andExpect(status().is(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED.getMessage()));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisOutlineService).submitOutline(fileCaptor.capture(), eq("Nộp muộn"), isNull());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(OUTLINE_FILE_NAME);
    }

    // ===== getMyOutline =====

    // getMyOutline(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getMyOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a thesis outline in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns outline of student \"Lê Trung Đức\"")
    void UTC006_getMyOutline_validSemester_returnOutline() throws Exception {
        given(thesisOutlineService.getMyOutline(SEMESTER_ID))
                .willReturn(outlineResponse(OutlineStatus.PENDING));

        mockMvc.perform(get("/outline/my-outline")
                        .param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.title").value(OUTLINE_TITLE))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        verify(thesisOutlineService).getMyOutline(eq(SEMESTER_ID));
    }

    // getMyOutline(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getMyOutline", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a thesis outline in the ongoing semester",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns outline of student \"Lê Trung Đức\"")
    void UTC007_getMyOutline_nullSemester_returnOutline() throws Exception {
        given(thesisOutlineService.getMyOutline(null))
                .willReturn(outlineResponse(OutlineStatus.PENDING));

        mockMvc.perform(get("/outline/my-outline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.title").value(OUTLINE_TITLE));

        verify(thesisOutlineService).getMyOutline(isNull());
    }

    // getMyOutline(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getMyOutline", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC008_getMyOutline_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/my-outline")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getMyOutline(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getMyOutline", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC009_getMyOutline_semesterNotFound_returnNotFound() throws Exception {
        given(thesisOutlineService.getMyOutline(UNKNOWN_SEMESTER_ID))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/outline/my-outline")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisOutlineService).getMyOutline(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== getOutlinesForReviewer =====

    // getOutlinesForReviewer(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC010", method = "getOutlinesForReviewer", type = Type.NORMAL,
            precondition = "Reviewer Trần Minh Quân is assigned 1 pending outline of student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            returns = "HTTP 200, code 1000, returns 1 outline of student \"Lê Trung Đức\"")
    void UTC010_getOutlinesForReviewer_validParams_returnOutlineList() throws Exception {
        given(thesisOutlineService.getOutlinesForReviewer(SEMESTER_ID, OutlineStatus.PENDING))
                .willReturn(List.of(outlineResponse(OutlineStatus.PENDING)));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));

        verify(thesisOutlineService).getOutlinesForReviewer(eq(SEMESTER_ID), eq(OutlineStatus.PENDING));
    }

    // getOutlinesForReviewer(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC011", method = "getOutlinesForReviewer", type = Type.BOUNDARY,
            precondition = "Reviewer Trần Minh Quân has no assigned outlines in the ongoing semester",
            input = "semesterId = null\n" +
                    "status = null",
            returns = "HTTP 200, code 1000, returns an empty outline list")
    void UTC011_getOutlinesForReviewer_nullParams_returnEmptyList() throws Exception {
        given(thesisOutlineService.getOutlinesForReviewer(null, null))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/outline/review-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(thesisOutlineService).getOutlinesForReviewer(isNull(), isNull());
    }

    // getOutlinesForReviewer(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC012", method = "getOutlinesForReviewer", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"\n" +
                    "status = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC012_getOutlinesForReviewer_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getOutlinesForReviewer(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC013", method = "getOutlinesForReviewer", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"UNKNOWN\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC013_getOutlinesForReviewer_invalidStatusEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "UNKNOWN"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getOutlinesForReviewer(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC014", method = "getOutlinesForReviewer", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier\n" +
                    "status = PENDING",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC014_getOutlinesForReviewer_semesterNotFound_returnNotFound() throws Exception {
        given(thesisOutlineService.getOutlinesForReviewer(UNKNOWN_SEMESTER_ID, OutlineStatus.PENDING))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisOutlineService).getOutlinesForReviewer(eq(UNKNOWN_SEMESTER_ID), eq(OutlineStatus.PENDING));
    }

    // ===== getOutlinesForSupervisor =====

    // getOutlinesForSupervisor(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC015", method = "getOutlinesForSupervisor", type = Type.NORMAL,
            precondition = "Supervisor Nguyễn Văn An has 1 approved outline of student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = APPROVED",
            returns = "HTTP 200, code 1000, returns 1 outline of student \"Lê Trung Đức\"")
    void UTC015_getOutlinesForSupervisor_validParams_returnOutlineList() throws Exception {
        given(thesisOutlineService.getOutlinesForSupervisor(SEMESTER_ID, OutlineStatus.APPROVED))
                .willReturn(List.of(outlineResponse(OutlineStatus.APPROVED)));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data[0].status").value("APPROVED"));

        verify(thesisOutlineService).getOutlinesForSupervisor(eq(SEMESTER_ID), eq(OutlineStatus.APPROVED));
    }

    // getOutlinesForSupervisor(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC016", method = "getOutlinesForSupervisor", type = Type.BOUNDARY,
            precondition = "Supervisor Nguyễn Văn An has no supervised student outlines in the ongoing semester",
            input = "semesterId = null\n" +
                    "status = null",
            returns = "HTTP 200, code 1000, returns an empty outline list")
    void UTC016_getOutlinesForSupervisor_nullParams_returnEmptyList() throws Exception {
        given(thesisOutlineService.getOutlinesForSupervisor(null, null))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/outline/supervisor-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(thesisOutlineService).getOutlinesForSupervisor(isNull(), isNull());
    }

    // getOutlinesForSupervisor(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC017", method = "getOutlinesForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"\n" +
                    "status = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC017_getOutlinesForSupervisor_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getOutlinesForSupervisor(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC018", method = "getOutlinesForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"UNKNOWN\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_getOutlinesForSupervisor_invalidStatusEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "UNKNOWN"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getOutlinesForSupervisor(UUID semesterId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC019", method = "getOutlinesForSupervisor", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier\n" +
                    "status = APPROVED",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC019_getOutlinesForSupervisor_semesterNotFound_returnNotFound() throws Exception {
        given(thesisOutlineService.getOutlinesForSupervisor(UNKNOWN_SEMESTER_ID, OutlineStatus.APPROVED))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString())
                        .param("status", "APPROVED"))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisOutlineService).getOutlinesForSupervisor(eq(UNKNOWN_SEMESTER_ID), eq(OutlineStatus.APPROVED));
    }

    // ===== getOutlineDetail =====

    // getOutlineDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC020", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Thesis outline of student Lê Trung Đức exists in the system",
            input = "publicId = outline of student Lê Trung Đức",
            returns = "HTTP 200, code 1000, returns outline detail of student \"Lê Trung Đức\"")
    void UTC020_getOutlineDetail_validId_returnOutlineDetail() throws Exception {
        given(thesisOutlineService.getOutlineDetail(OUTLINE_PUBLIC_ID))
                .willReturn(outlineResponse(OutlineStatus.PENDING));

        mockMvc.perform(get("/outline/{publicId}", OUTLINE_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.title").value(OUTLINE_TITLE));

        verify(thesisOutlineService).getOutlineDetail(eq(OUTLINE_PUBLIC_ID));
    }

    // getOutlineDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC021", method = "getOutlineDetail", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC021_getOutlineDetail_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/outline/{publicId}", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // getOutlineDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "getOutlineDetail", type = Type.ABNORMAL,
            precondition = "The specified thesis outline does not exist in the system",
            input = "publicId = non-existent outline identifier",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC022_getOutlineDetail_notFound_returnNotFound() throws Exception {
        given(thesisOutlineService.getOutlineDetail(UNKNOWN_OUTLINE_ID))
                .willThrow(new AppException(ErrorCode.THESIS_OUTLINE_NOT_FOUND));

        mockMvc.perform(get("/outline/{publicId}", UNKNOWN_OUTLINE_ID))
                .andExpect(status().is(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage()));

        verify(thesisOutlineService).getOutlineDetail(eq(UNKNOWN_OUTLINE_ID));
    }

    // ===== reviewOutline =====

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Thesis outline of student Lê Trung Đức is pending review by reviewer Trần Minh Quân",
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đề cương đạt yêu cầu\"}",
            returns = "HTTP 200, code 1000, message \"Thẩm định đề cương thành công\"")
    void UTC023_reviewOutline_approved_returnSuccess() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đề cương đạt yêu cầu")
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ArgumentCaptor<OutlineReviewRequest> captor = ArgumentCaptor.forClass(OutlineReviewRequest.class);
        verify(thesisOutlineService).reviewOutline(eq(OUTLINE_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(captor.getValue().getFeedback()).isEqualTo("Đề cương đạt yêu cầu");
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Thesis outline of student Lê Trung Đức is pending review by reviewer Trần Minh Quân",
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REQUEST_CHANGES, feedback: \"Cần bổ sung mục tiêu nghiên cứu\"}",
            returns = "HTTP 200, code 1000, message \"Thẩm định đề cương thành công\"")
    void UTC024_reviewOutline_requestChanges_returnSuccess() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Cần bổ sung mục tiêu nghiên cứu")
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ArgumentCaptor<OutlineReviewRequest> captor = ArgumentCaptor.forClass(OutlineReviewRequest.class);
        verify(thesisOutlineService).reviewOutline(eq(OUTLINE_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(captor.getValue().getFeedback()).isEqualTo("Cần bổ sung mục tiêu nghiên cứu");
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "reviewOutline", type = Type.BOUNDARY,
            precondition = "Thesis outline of student Lê Trung Đức is pending review by reviewer Trần Minh Quân",
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Thẩm định đề cương thành công\"")
    void UTC025_reviewOutline_feedbackMaxLength500_returnSuccess() throws Exception {
        String maxFeedback = "A".repeat(500);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback(maxFeedback)
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ArgumentCaptor<OutlineReviewRequest> captor = ArgumentCaptor.forClass(OutlineReviewRequest.class);
        verify(thesisOutlineService).reviewOutline(eq(OUTLINE_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(captor.getValue().getFeedback()).isEqualTo(maxFeedback);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: null, feedback: \"Đề cương đạt yêu cầu\"}",
            exception = "Vui lòng chọn kết quả thẩm định đề cương")
    void UTC026_reviewOutline_nullDecision_returnValidationError() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(null)
                .feedback("Đề cương đạt yêu cầu")
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.OUTLINE_DECISION_NULL.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_DECISION_NULL.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_DECISION_NULL.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"   \"}",
            exception = "Vui lòng nhập ý kiến nhận xét đề cương")
    void UTC027_reviewOutline_blankFeedback_returnValidationError() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("   ")
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: 501-character string}",
            exception = "Ý kiến nhận xét đề cương không được vượt quá 500 ký tự")
    void UTC028_reviewOutline_feedbackExceeds500_returnValidationError() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("A".repeat(501))
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: \"INVALID\", feedback: \"Nhận xét\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC029_reviewOutline_invalidDecisionEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"INVALID\",\"feedback\":\"Nhận xét\"}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"\n" +
                    "request = {decision: APPROVED, feedback: \"Đề cương đạt yêu cầu\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_reviewOutline_invalidPathUuid_returnInvalidRequest() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đề cương đạt yêu cầu")
                .build();

        mockMvc.perform(put("/outline/{publicId}/review", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "reviewOutline", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = missing body",
            exception = "Yêu cầu không hợp lệ")
    void UTC031_reviewOutline_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/outline/{publicId}/review", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // reviewOutline(UUID publicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "The specified thesis outline does not exist in the system",
            input = "publicId = non-existent outline identifier\n" +
                    "request = {decision: APPROVED, feedback: \"Đề cương đạt yêu cầu\"}",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC032_reviewOutline_outlineNotFound_returnNotFound() throws Exception {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đề cương đạt yêu cầu")
                .build();
        willThrow(new AppException(ErrorCode.THESIS_OUTLINE_NOT_FOUND))
                .given(thesisOutlineService).reviewOutline(eq(UNKNOWN_OUTLINE_ID), any(OutlineReviewRequest.class));

        mockMvc.perform(put("/outline/{publicId}/review", UNKNOWN_OUTLINE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage()));

        ArgumentCaptor<OutlineReviewRequest> captor = ArgumentCaptor.forClass(OutlineReviewRequest.class);
        verify(thesisOutlineService).reviewOutline(eq(UNKNOWN_OUTLINE_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(captor.getValue().getFeedback()).isEqualTo("Đề cương đạt yêu cầu");
    }

    // ===== writeAdvisorFeedback =====

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "writeAdvisorFeedback", type = Type.NORMAL,
            precondition = "Thesis outline of student Lê Trung Đức is ready for feedback from main supervisor Nguyễn Văn An",
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Cấu trúc đề cương hợp lý, cần làm rõ phạm vi\"}",
            returns = "HTTP 200, code 1000, message \"Gửi nhận xét góp ý đề cương thành công\"")
    void UTC033_writeAdvisorFeedback_validRequest_returnSuccess() throws Exception {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Cấu trúc đề cương hợp lý, cần làm rõ phạm vi")
                .build();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        ArgumentCaptor<OutlineAdvisorFeedbackRequest> captor = ArgumentCaptor.forClass(OutlineAdvisorFeedbackRequest.class);
        verify(thesisOutlineService).writeAdvisorFeedback(eq(OUTLINE_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getFeedback()).isEqualTo("Cấu trúc đề cương hợp lý, cần làm rõ phạm vi");
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "writeAdvisorFeedback", type = Type.BOUNDARY,
            precondition = "Thesis outline of student Lê Trung Đức is ready for feedback from main supervisor Nguyễn Văn An",
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Gửi nhận xét góp ý đề cương thành công\"")
    void UTC034_writeAdvisorFeedback_feedbackMaxLength500_returnSuccess() throws Exception {
        String maxFeedback = "B".repeat(500);
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback(maxFeedback)
                .build();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        ArgumentCaptor<OutlineAdvisorFeedbackRequest> captor = ArgumentCaptor.forClass(OutlineAdvisorFeedbackRequest.class);
        verify(thesisOutlineService).writeAdvisorFeedback(eq(OUTLINE_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getFeedback()).isEqualTo(maxFeedback);
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"   \"}",
            exception = "Vui lòng nhập ý kiến nhận xét đề cương")
    void UTC035_writeAdvisorFeedback_blankFeedback_returnValidationError() throws Exception {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("   ")
                .build();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: 501-character string}",
            exception = "Ý kiến nhận xét đề cương không được vượt quá 500 ký tự")
    void UTC036_writeAdvisorFeedback_feedbackExceeds500_returnValidationError() throws Exception {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("B".repeat(501))
                .build();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.OUTLINE_FEEDBACK_TOO_LONG.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            input = "publicId = outline of student Lê Trung Đức\n" +
                    "request = malformed JSON body",
            exception = "Yêu cầu không hợp lệ")
    void UTC037_writeAdvisorFeedback_malformedJson_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", OUTLINE_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"\n" +
                    "request = {feedback: \"Cần chỉnh sửa phần mục tiêu\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC038_writeAdvisorFeedback_invalidPathUuid_returnInvalidRequest() throws Exception {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Cần chỉnh sửa phần mục tiêu")
                .build();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisOutlineService);
    }

    // writeAdvisorFeedback(UUID publicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "The specified thesis outline does not exist in the system",
            input = "publicId = non-existent outline identifier\n" +
                    "request = {feedback: \"Cần chỉnh sửa phần mục tiêu\"}",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC039_writeAdvisorFeedback_outlineNotFound_returnNotFound() throws Exception {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Cần chỉnh sửa phần mục tiêu")
                .build();
        willThrow(new AppException(ErrorCode.THESIS_OUTLINE_NOT_FOUND))
                .given(thesisOutlineService).writeAdvisorFeedback(eq(UNKNOWN_OUTLINE_ID), any(OutlineAdvisorFeedbackRequest.class));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", UNKNOWN_OUTLINE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage()));

        ArgumentCaptor<OutlineAdvisorFeedbackRequest> captor = ArgumentCaptor.forClass(OutlineAdvisorFeedbackRequest.class);
        verify(thesisOutlineService).writeAdvisorFeedback(eq(UNKNOWN_OUTLINE_ID), captor.capture());
        assertThat(captor.getValue().getFeedback()).isEqualTo("Cần chỉnh sửa phần mục tiêu");
    }
}
