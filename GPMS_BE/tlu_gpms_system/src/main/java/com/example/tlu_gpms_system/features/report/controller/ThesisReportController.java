package com.example.tlu_gpms_system.features.report.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.report.dto.response.PlagiarismPrecheckResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ThesisReportController {

    private final ThesisReportService thesisReportService;

    /**
     * GVHD chính nộp hoặc cập nhật Phiếu theo dõi tiến độ cho sinh viên
     */
    @PostMapping(value = "/report/progress-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> submitProgressReport(
            @RequestParam("topicPublicId") UUID topicPublicId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "supervisorNote", required = false) String supervisorNote
    ) {
        thesisReportService.submitProgressReport(topicPublicId, file, supervisorNote);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Nộp phiếu theo dõi tiến độ thành công")
                .build();
    }

    /**
     * Sinh viên nộp hoặc nộp lại Báo cáo Final trong thời hạn mở nộp
     */
    @PostMapping(value = "/report/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> submitFinalReport(@RequestPart("file") MultipartFile file) {
        thesisReportService.submitFinalReport(file);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Nộp báo cáo Final thành công")
                .build();
    }

    /**
     * GVHD chính kiểm tra đạo văn và thẩm định Báo cáo Final (APPROVED / REQUEST_CHANGES / REJECTED)
     */
    @PutMapping(value = "/report/{publicId}/review", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> reviewFinalReport(
            @PathVariable UUID publicId,
            @RequestParam(name = "plagiarismRate", required = false) Double plagiarismRate,
            @RequestPart(name = "plagiarismFile", required = false) MultipartFile plagiarismFile,
            @RequestParam(name = "decision", required = false) FinalReportStatus decision,
            @RequestParam(name = "feedback", required = false) String feedback
    ) {
        thesisReportService.reviewFinalReport(publicId, plagiarismRate, plagiarismFile, decision, feedback);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Thẩm định báo cáo Final thành công")
                .build();
    }

    /**
     * GVHD chính vừa chọn file báo cáo kiểm tra trùng lặp: đọc file và đối chiếu Mã sinh viên trước khi Lưu.
     * Chỉ đọc, không lưu. studentIdStatus = UNVERIFIED -> FE hiện cảnh báo vàng, không chặn GVHD.
     */
    @PostMapping(value = "/report/{publicId}/plagiarism-precheck", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<PlagiarismPrecheckResponse> precheckPlagiarismReport(
            @PathVariable UUID publicId,
            @RequestPart(name = "plagiarismFile", required = false) MultipartFile plagiarismFile
    ) {
        return APIResponse.<PlagiarismPrecheckResponse>builder()
                .code(1000)
                .data(thesisReportService.precheckPlagiarismReport(publicId, plagiarismFile))
                .build();
    }

    /**
     * Sinh viên xem thông tin Báo cáo Final, lịch sử các lần nộp và Phiếu theo dõi tiến độ của mình
     */
    @GetMapping("/report/my-report")
    public APIResponse<ThesisFinalReportResponse> getMyFinalReport(
            @RequestParam(name = "semesterId", required = false) UUID semesterId
    ) {
        return APIResponse.<ThesisFinalReportResponse>builder()
                .code(1000)
                .data(thesisReportService.getMyFinalReport(semesterId))
                .build();
    }

    /**
     * Sinh viên xem Phiếu theo dõi tiến độ do GVHD nộp
     */
    @GetMapping("/report/my-progress-report")
    public APIResponse<ThesisProgressReportResponse> getMyProgressReport(
            @RequestParam(name = "semesterId", required = false) UUID semesterId
    ) {
        return APIResponse.<ThesisProgressReportResponse>builder()
                .code(1000)
                .data(thesisReportService.getMyProgressReport(semesterId))
                .build();
    }

    /**
     * GVHD (chính hoặc đồng hướng dẫn) xem danh sách Báo cáo Final của sinh viên mình hướng dẫn
     */
    @GetMapping("/report/supervisor-list")
    public APIResponse<List<ThesisFinalReportResponse>> getFinalReportsForSupervisor(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "status", required = false) FinalReportStatus status
    ) {
        return APIResponse.<List<ThesisFinalReportResponse>>builder()
                .code(1000)
                .data(thesisReportService.getFinalReportsForSupervisor(semesterId, status))
                .build();
    }

    /**
     * Xem chi tiết một Báo cáo Final kèm lịch sử nộp và Phiếu theo dõi tiến độ
     */
    @GetMapping("/report/{publicId}")
    public APIResponse<ThesisFinalReportResponse> getFinalReportDetail(@PathVariable UUID publicId) {
        return APIResponse.<ThesisFinalReportResponse>builder()
                .code(1000)
                .data(thesisReportService.getFinalReportDetail(publicId))
                .build();
    }
}

