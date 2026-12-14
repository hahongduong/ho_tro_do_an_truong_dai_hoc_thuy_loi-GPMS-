package com.example.tlu_gpms_system.features.report.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.StudentIdCheckStatus;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.report.dto.response.PlagiarismPrecheckResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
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
import org.springframework.http.HttpMethod;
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
class ThesisReportControllerTest {

    private static final UUID SEMESTER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID REPORT_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_REPORT_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
    private static final UUID TOPIC_PUBLIC_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PROGRESS_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID STUDENT_PUBLIC_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID LECTURER_PUBLIC_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String LECTURER_NAME = "Nguyễn Văn An";
    private static final String TOPIC_NAME = "Hệ thống quản lý đồ án tốt nghiệp";
    private static final String PROGRESS_FILE_NAME = "phieu_theo_doi.pdf";
    private static final String FINAL_REPORT_FILE_NAME = "bao_cao_final.pdf";
    private static final String PLAGIARISM_FILE_NAME = "bao_cao_dao_van.pdf";

    @Mock
    ThesisReportService thesisReportService;

    @InjectMocks
    ThesisReportController thesisReportController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(thesisReportController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private MockMultipartFile pdfFile(String partName, String fileName) {
        return new MockMultipartFile(
                partName,
                fileName,
                MediaType.APPLICATION_PDF_VALUE,
                "PDF report content".getBytes(StandardCharsets.UTF_8)
        );
    }

    private ThesisProgressReportResponse progressReportResponse() {
        return ThesisProgressReportResponse.builder()
                .publicId(PROGRESS_PUBLIC_ID)
                .topicPublicId(TOPIC_PUBLIC_ID)
                .supervisorPublicId(LECTURER_PUBLIC_ID)
                .supervisorName(LECTURER_NAME)
                .progressFile("https://cdn.example.com/" + PROGRESS_FILE_NAME)
                .supervisorNote("Sinh viên bám sát tiến độ")
                .build();
    }

    private ThesisFinalReportResponse finalReportResponse(FinalReportStatus status) {
        return ThesisFinalReportResponse.builder()
                .publicId(REPORT_PUBLIC_ID)
                .topicPublicId(TOPIC_PUBLIC_ID)
                .topicName(TOPIC_NAME)
                .studentPublicId(STUDENT_PUBLIC_ID)
                .studentCode("2251172489")
                .studentName(STUDENT_NAME)
                .lecturerPublicId(LECTURER_PUBLIC_ID)
                .lecturerName(LECTURER_NAME)
                .finalReportFile("https://cdn.example.com/" + FINAL_REPORT_FILE_NAME)
                .status(status)
                .statusDescription(status != null ? status.getDescription() : null)
                .progressReport(progressReportResponse())
                .histories(Collections.emptyList())
                .build();
    }

    // ===== submitProgressReport =====

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC001", method = "submitProgressReport", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn An is eligible to submit the progress report for student Lê Trung Đức",
            input = "topicPublicId = topic of student Lê Trung Đức\n" +
                    "file = PDF file \"phieu_theo_doi.pdf\"\n" +
                    "supervisorNote = \"Sinh viên bám sát tiến độ\"",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu theo dõi tiến độ thành công\"")
    void UTC001_submitProgressReport_validParamsWithNote_returnSuccess() throws Exception {
        MockMultipartFile file = pdfFile("file", PROGRESS_FILE_NAME);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(file)
                        .param("topicPublicId", TOPIC_PUBLIC_ID.toString())
                        .param("supervisorNote", "Sinh viên bám sát tiến độ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu theo dõi tiến độ thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).submitProgressReport(
                eq(TOPIC_PUBLIC_ID),
                fileCaptor.capture(),
                eq("Sinh viên bám sát tiến độ")
        );
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PROGRESS_FILE_NAME);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC002", method = "submitProgressReport", type = Type.BOUNDARY,
            precondition = "Main supervisor Nguyễn Văn An is eligible to submit the progress report for student Lê Trung Đức",
            input = "topicPublicId = topic of student Lê Trung Đức\n" +
                    "file = PDF file \"phieu_theo_doi.pdf\"\n" +
                    "supervisorNote = null",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu theo dõi tiến độ thành công\"")
    void UTC002_submitProgressReport_nullSupervisorNote_returnSuccess() throws Exception {
        MockMultipartFile file = pdfFile("file", PROGRESS_FILE_NAME);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(file)
                        .param("topicPublicId", TOPIC_PUBLIC_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu theo dõi tiến độ thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).submitProgressReport(eq(TOPIC_PUBLIC_ID), fileCaptor.capture(), isNull());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PROGRESS_FILE_NAME);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC003", method = "submitProgressReport", type = Type.ABNORMAL,
            input = "topicPublicId = missing\n" +
                    "file = PDF file \"phieu_theo_doi.pdf\"\n" +
                    "supervisorNote = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_submitProgressReport_missingTopicPublicId_returnInvalidRequest() throws Exception {
        MockMultipartFile file = pdfFile("file", PROGRESS_FILE_NAME);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(file))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC004", method = "submitProgressReport", type = Type.ABNORMAL,
            input = "topicPublicId = \"invalid-uuid\"\n" +
                    "file = PDF file \"phieu_theo_doi.pdf\"\n" +
                    "supervisorNote = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_submitProgressReport_invalidTopicUuid_returnInvalidRequest() throws Exception {
        MockMultipartFile file = pdfFile("file", PROGRESS_FILE_NAME);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(file)
                        .param("topicPublicId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC005", method = "submitProgressReport", type = Type.ABNORMAL,
            input = "topicPublicId = topic of student Lê Trung Đức\n" +
                    "file = missing\n" +
                    "supervisorNote = null",
            exception = "File import không được để trống")
    void UTC005_submitProgressReport_missingFilePart_returnFileEmptyError() throws Exception {
        mockMvc.perform(multipart("/report/progress-report")
                        .param("topicPublicId", TOPIC_PUBLIC_ID.toString()))
                .andExpect(status().is(ErrorCode.FILE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.FILE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.FILE_EMPTY.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC006", method = "submitProgressReport", type = Type.ABNORMAL,
            input = "topicPublicId = null\n" +
                    "file = JSON request instead of multipart\n" +
                    "supervisorNote = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC006_submitProgressReport_unsupportedMediaType_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/report/progress-report")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC007", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "The progress report submission deadline has closed",
            input = "topicPublicId = topic of student Lê Trung Đức\n" +
                    "file = PDF file \"phieu_theo_doi.pdf\"\n" +
                    "supervisorNote = \"Nộp muộn\"",
            exception = "Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc")
    void UTC007_submitProgressReport_deadlineClosed_returnForbidden() throws Exception {
        MockMultipartFile file = pdfFile("file", PROGRESS_FILE_NAME);
        willThrow(new AppException(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED))
                .given(thesisReportService)
                .submitProgressReport(eq(TOPIC_PUBLIC_ID), any(MultipartFile.class), eq("Nộp muộn"));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(file)
                        .param("topicPublicId", TOPIC_PUBLIC_ID.toString())
                        .param("supervisorNote", "Nộp muộn"))
                .andExpect(status().is(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED.getMessage()));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).submitProgressReport(eq(TOPIC_PUBLIC_ID), fileCaptor.capture(), eq("Nộp muộn"));
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PROGRESS_FILE_NAME);
    }

    // ===== submitFinalReport =====

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC008", method = "submitFinalReport", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is eligible to submit the final report within the submission period",
            input = "file = PDF file \"bao_cao_final.pdf\"",
            returns = "HTTP 200, code 1000, message \"Nộp báo cáo Final thành công\"")
    void UTC008_submitFinalReport_validMultipartFile_returnSuccess() throws Exception {
        MockMultipartFile file = pdfFile("file", FINAL_REPORT_FILE_NAME);

        mockMvc.perform(multipart("/report/submit")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp báo cáo Final thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).submitFinalReport(fileCaptor.capture());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(FINAL_REPORT_FILE_NAME);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC009", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = missing",
            exception = "File import không được để trống")
    void UTC009_submitFinalReport_missingFilePart_returnFileEmptyError() throws Exception {
        mockMvc.perform(multipart("/report/submit"))
                .andExpect(status().is(ErrorCode.FILE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.FILE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.FILE_EMPTY.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC010", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = JSON request instead of multipart",
            exception = "Yêu cầu không hợp lệ")
    void UTC010_submitFinalReport_unsupportedMediaType_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/report/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC011", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "The final report submission deadline has closed",
            input = "file = PDF file \"bao_cao_final.pdf\"",
            exception = "Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc")
    void UTC011_submitFinalReport_deadlineClosed_returnForbidden() throws Exception {
        MockMultipartFile file = pdfFile("file", FINAL_REPORT_FILE_NAME);
        willThrow(new AppException(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED))
                .given(thesisReportService).submitFinalReport(any(MultipartFile.class));

        mockMvc.perform(multipart("/report/submit")
                        .file(file))
                .andExpect(status().is(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED.getMessage()));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).submitFinalReport(fileCaptor.capture());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(FINAL_REPORT_FILE_NAME);
    }

    // ===== reviewFinalReport =====

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC012", method = "reviewFinalReport", type = Type.NORMAL,
            precondition = "Final report of student Lê Trung Đức is pending review by supervisor Nguyễn Văn An",
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismRate = 12.5\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Báo cáo đạt yêu cầu\"",
            returns = "HTTP 200, code 1000, message \"Thẩm định báo cáo Final thành công\"")
    void UTC012_reviewFinalReport_validApproved_returnSuccess() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", REPORT_PUBLIC_ID)
                        .file(plagiarismFile)
                        .param("plagiarismRate", "12.5")
                        .param("decision", "APPROVED")
                        .param("feedback", "Báo cáo đạt yêu cầu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).reviewFinalReport(
                eq(REPORT_PUBLIC_ID),
                eq(12.5),
                fileCaptor.capture(),
                eq(FinalReportStatus.APPROVED),
                eq("Báo cáo đạt yêu cầu")
        );
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PLAGIARISM_FILE_NAME);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC013", method = "reviewFinalReport", type = Type.BOUNDARY,
            precondition = "Final report of student Lê Trung Đức is pending review by supervisor Nguyễn Văn An",
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismRate = 0.0\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = REQUEST_CHANGES\n" +
                    "feedback = null",
            returns = "HTTP 200, code 1000, message \"Thẩm định báo cáo Final thành công\"")
    void UTC013_reviewFinalReport_zeroPlagiarismAndNullFeedback_returnSuccess() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", REPORT_PUBLIC_ID)
                        .file(plagiarismFile)
                        .param("plagiarismRate", "0.0")
                        .param("decision", "REQUEST_CHANGES"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).reviewFinalReport(
                eq(REPORT_PUBLIC_ID),
                eq(0.0),
                fileCaptor.capture(),
                eq(FinalReportStatus.REQUEST_CHANGES),
                isNull()
        );
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PLAGIARISM_FILE_NAME);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC014", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"\n" +
                    "plagiarismRate = 12.5\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Báo cáo đạt yêu cầu\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC014_reviewFinalReport_invalidPathUuid_returnInvalidRequest() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", "invalid-uuid")
                        .file(plagiarismFile)
                        .param("plagiarismRate", "12.5")
                        .param("decision", "APPROVED")
                        .param("feedback", "Báo cáo đạt yêu cầu"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC015", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismRate = \"abc\"\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = APPROVED\n" +
                    "feedback = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC015_reviewFinalReport_invalidPlagiarismRate_returnInvalidRequest() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", REPORT_PUBLIC_ID)
                        .file(plagiarismFile)
                        .param("plagiarismRate", "abc")
                        .param("decision", "APPROVED"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC016", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismRate = 12.5\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = \"INVALID\"\n" +
                    "feedback = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC016_reviewFinalReport_invalidDecisionEnum_returnInvalidRequest() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", REPORT_PUBLIC_ID)
                        .file(plagiarismFile)
                        .param("plagiarismRate", "12.5")
                        .param("decision", "INVALID"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC017", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismRate = null\n" +
                    "plagiarismFile = JSON request instead of multipart\n" +
                    "decision = null\n" +
                    "feedback = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC017_reviewFinalReport_unsupportedMediaType_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/report/{publicId}/review", REPORT_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // reviewFinalReport(UUID publicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC018", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The specified final report does not exist in the system",
            input = "publicId = non-existent final report identifier\n" +
                    "plagiarismRate = 12.5\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Báo cáo đạt yêu cầu\"",
            exception = "Không tìm thấy báo cáo Final của đề tài")
    void UTC018_reviewFinalReport_reportNotFound_returnNotFound() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);
        willThrow(new AppException(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND))
                .given(thesisReportService)
                .reviewFinalReport(
                        eq(UNKNOWN_REPORT_ID),
                        eq(12.5),
                        any(MultipartFile.class),
                        eq(FinalReportStatus.APPROVED),
                        eq("Báo cáo đạt yêu cầu")
                );

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", UNKNOWN_REPORT_ID)
                        .file(plagiarismFile)
                        .param("plagiarismRate", "12.5")
                        .param("decision", "APPROVED")
                        .param("feedback", "Báo cáo đạt yêu cầu"))
                .andExpect(status().is(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getMessage()));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).reviewFinalReport(
                eq(UNKNOWN_REPORT_ID),
                eq(12.5),
                fileCaptor.capture(),
                eq(FinalReportStatus.APPROVED),
                eq("Báo cáo đạt yêu cầu")
        );
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PLAGIARISM_FILE_NAME);
    }

    // ===== getMyFinalReport =====

    // getMyFinalReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC019", method = "getMyFinalReport", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a final report in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns final report of student \"Lê Trung Đức\"")
    void UTC019_getMyFinalReport_validSemester_returnFinalReport() throws Exception {
        given(thesisReportService.getMyFinalReport(SEMESTER_ID))
                .willReturn(finalReportResponse(FinalReportStatus.PENDING));

        mockMvc.perform(get("/report/my-report")
                        .param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        verify(thesisReportService).getMyFinalReport(eq(SEMESTER_ID));
    }

    // getMyFinalReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC020", method = "getMyFinalReport", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a final report in the ongoing semester",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns final report of student \"Lê Trung Đức\"")
    void UTC020_getMyFinalReport_nullSemester_returnFinalReport() throws Exception {
        given(thesisReportService.getMyFinalReport(null))
                .willReturn(finalReportResponse(FinalReportStatus.PENDING));

        mockMvc.perform(get("/report/my-report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME));

        verify(thesisReportService).getMyFinalReport(isNull());
    }

    // getMyFinalReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC021", method = "getMyFinalReport", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC021_getMyFinalReport_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/report/my-report")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // getMyFinalReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC022", method = "getMyFinalReport", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC022_getMyFinalReport_semesterNotFound_returnNotFound() throws Exception {
        given(thesisReportService.getMyFinalReport(UNKNOWN_SEMESTER_ID))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/report/my-report")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisReportService).getMyFinalReport(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== getMyProgressReport =====

    // getMyProgressReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC023", method = "getMyProgressReport", type = Type.NORMAL,
            precondition = "Supervisor Nguyễn Văn An has submitted a progress report for student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns progress report submitted by \"Nguyễn Văn An\"")
    void UTC023_getMyProgressReport_validSemester_returnProgressReport() throws Exception {
        given(thesisReportService.getMyProgressReport(SEMESTER_ID))
                .willReturn(progressReportResponse());

        mockMvc.perform(get("/report/my-progress-report")
                        .param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.supervisorName").value(LECTURER_NAME))
                .andExpect(jsonPath("$.data.progressFile").value("https://cdn.example.com/" + PROGRESS_FILE_NAME));

        verify(thesisReportService).getMyProgressReport(eq(SEMESTER_ID));
    }

    // getMyProgressReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getMyProgressReport", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has no progress report in the ongoing semester",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns no progress report data")
    void UTC024_getMyProgressReport_nullSemesterNoReport_returnEmptyData() throws Exception {
        given(thesisReportService.getMyProgressReport(null))
                .willReturn(null);

        mockMvc.perform(get("/report/my-progress-report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(thesisReportService).getMyProgressReport(isNull());
    }

    // getMyProgressReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getMyProgressReport", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC025_getMyProgressReport_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/report/my-progress-report")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // getMyProgressReport(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC026", method = "getMyProgressReport", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC026_getMyProgressReport_semesterNotFound_returnNotFound() throws Exception {
        given(thesisReportService.getMyProgressReport(UNKNOWN_SEMESTER_ID))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/report/my-progress-report")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisReportService).getMyProgressReport(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== getFinalReportsForSupervisor =====

    // getFinalReportsForSupervisor(UUID semesterId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC027", method = "getFinalReportsForSupervisor", type = Type.NORMAL,
            precondition = "Supervisor Nguyễn Văn An has 1 pending final report of student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            returns = "HTTP 200, code 1000, returns 1 final report of student \"Lê Trung Đức\"")
    void UTC027_getFinalReportsForSupervisor_validParams_returnReportList() throws Exception {
        given(thesisReportService.getFinalReportsForSupervisor(SEMESTER_ID, FinalReportStatus.PENDING))
                .willReturn(List.of(finalReportResponse(FinalReportStatus.PENDING)));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));

        verify(thesisReportService).getFinalReportsForSupervisor(eq(SEMESTER_ID), eq(FinalReportStatus.PENDING));
    }

    // getFinalReportsForSupervisor(UUID semesterId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC028", method = "getFinalReportsForSupervisor", type = Type.BOUNDARY,
            precondition = "Supervisor Nguyễn Văn An has no supervised final reports in the ongoing semester",
            input = "semesterId = null\n" +
                    "status = null",
            returns = "HTTP 200, code 1000, returns an empty final report list")
    void UTC028_getFinalReportsForSupervisor_nullParams_returnEmptyList() throws Exception {
        given(thesisReportService.getFinalReportsForSupervisor(null, null))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/report/supervisor-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(thesisReportService).getFinalReportsForSupervisor(isNull(), isNull());
    }

    // getFinalReportsForSupervisor(UUID semesterId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC029", method = "getFinalReportsForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"\n" +
                    "status = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC029_getFinalReportsForSupervisor_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // getFinalReportsForSupervisor(UUID semesterId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC030", method = "getFinalReportsForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"UNKNOWN\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_getFinalReportsForSupervisor_invalidStatusEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "UNKNOWN"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // getFinalReportsForSupervisor(UUID semesterId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC031", method = "getFinalReportsForSupervisor", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier\n" +
                    "status = PENDING",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC031_getFinalReportsForSupervisor_semesterNotFound_returnNotFound() throws Exception {
        given(thesisReportService.getFinalReportsForSupervisor(UNKNOWN_SEMESTER_ID, FinalReportStatus.PENDING))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(thesisReportService).getFinalReportsForSupervisor(eq(UNKNOWN_SEMESTER_ID), eq(FinalReportStatus.PENDING));
    }

    // ===== getFinalReportDetail =====

    // getFinalReportDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "getFinalReportDetail", type = Type.NORMAL,
            precondition = "Final report of student Lê Trung Đức exists in the system",
            input = "publicId = final report of student Lê Trung Đức",
            returns = "HTTP 200, code 1000, returns final report detail of student \"Lê Trung Đức\"")
    void UTC032_getFinalReportDetail_validId_returnReportDetail() throws Exception {
        given(thesisReportService.getFinalReportDetail(REPORT_PUBLIC_ID))
                .willReturn(finalReportResponse(FinalReportStatus.PENDING));

        mockMvc.perform(get("/report/{publicId}", REPORT_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.topicName").value(TOPIC_NAME));

        verify(thesisReportService).getFinalReportDetail(eq(REPORT_PUBLIC_ID));
    }

    // getFinalReportDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "getFinalReportDetail", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC033_getFinalReportDetail_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/report/{publicId}", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(thesisReportService);
    }

    // getFinalReportDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC034", method = "getFinalReportDetail", type = Type.ABNORMAL,
            precondition = "The specified final report does not exist in the system",
            input = "publicId = non-existent final report identifier",
            exception = "Không tìm thấy báo cáo Final của đề tài")
    void UTC034_getFinalReportDetail_notFound_returnNotFound() throws Exception {
        given(thesisReportService.getFinalReportDetail(UNKNOWN_REPORT_ID))
                .willThrow(new AppException(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND));

        mockMvc.perform(get("/report/{publicId}", UNKNOWN_REPORT_ID))
                .andExpect(status().is(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND.getMessage()));

        verify(thesisReportService).getFinalReportDetail(eq(UNKNOWN_REPORT_ID));
    }

    // ===== precheckPlagiarismReport =====

    // precheckPlagiarismReport(UUID publicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC035", method = "precheckPlagiarismReport", type = Type.NORMAL,
            precondition = "Final report of student Lê Trung Đức (code 2251172489) is pending review; the plagiarism PDF document name contains student code 2251172489",
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"",
            returns = "HTTP 200, code 1000, the student code check result is MATCHED with document name \"64KTPM1_2251172489_LeTrungDuc\" and score 12.5")
    void UTC035_precheckPlagiarismReport_matched_returnSuccess() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);
        given(thesisReportService.precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), any(MultipartFile.class)))
                .willReturn(PlagiarismPrecheckResponse.builder()
                        .studentIdStatus(StudentIdCheckStatus.MATCHED)
                        .documentName("64KTPM1_2251172489_LeTrungDuc")
                        .similarityScore(12.5)
                        .build());

        mockMvc.perform(multipart("/report/{publicId}/plagiarism-precheck", REPORT_PUBLIC_ID)
                        .file(plagiarismFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentIdStatus").value("MATCHED"))
                .andExpect(jsonPath("$.data.documentName").value("64KTPM1_2251172489_LeTrungDuc"))
                .andExpect(jsonPath("$.data.similarityScore").value(12.5));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(thesisReportService).precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), fileCaptor.capture());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo(PLAGIARISM_FILE_NAME);
    }

    // precheckPlagiarismReport(UUID publicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC036", method = "precheckPlagiarismReport", type = Type.NORMAL,
            precondition = "Final report of student Lê Trung Đức is pending review; the plagiarism PDF document name has no student code",
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"",
            returns = "HTTP 200, code 1000, the student code check result is UNVERIFIED (the screen shows a warning, not an error)")
    void UTC036_precheckPlagiarismReport_unverified_returnSuccess() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);
        given(thesisReportService.precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), any(MultipartFile.class)))
                .willReturn(PlagiarismPrecheckResponse.builder()
                        .studentIdStatus(StudentIdCheckStatus.UNVERIFIED)
                        .documentName("K64_DATN_Dot1_Check_CNTT_64KTPM1_LeTrungDuc")
                        .similarityScore(12.5)
                        .build());

        mockMvc.perform(multipart("/report/{publicId}/plagiarism-precheck", REPORT_PUBLIC_ID)
                        .file(plagiarismFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentIdStatus").value("UNVERIFIED"));

        verify(thesisReportService).precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), any(MultipartFile.class));
    }

    // precheckPlagiarismReport(UUID publicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC037", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            precondition = "Final report of student Lê Trung Đức is pending review; the plagiarism PDF document name contains the code of another student",
            input = "publicId = final report of student Lê Trung Đức\n" +
                    "plagiarismFile = PDF file \"bao_cao_dao_van.pdf\"",
            exception = "Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt.")
    void UTC037_precheckPlagiarismReport_studentCodeMismatch_returnBadRequest() throws Exception {
        MockMultipartFile plagiarismFile = pdfFile("plagiarismFile", PLAGIARISM_FILE_NAME);
        given(thesisReportService.precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), any(MultipartFile.class)))
                .willThrow(new AppException(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH));

        mockMvc.perform(multipart("/report/{publicId}/plagiarism-precheck", REPORT_PUBLIC_ID)
                        .file(plagiarismFile))
                .andExpect(status().is(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH.getMessage()));

        verify(thesisReportService).precheckPlagiarismReport(eq(REPORT_PUBLIC_ID), any(MultipartFile.class));
    }
}
