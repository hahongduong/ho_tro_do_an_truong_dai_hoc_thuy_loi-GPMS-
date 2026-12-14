package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisOutlineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ThesisOutlineController {

    private final ThesisOutlineService thesisOutlineService;

    /**
     * Sinh viên nộp hoặc nộp lại file đề cương trong thời hạn mở nộp
     */
    @PostMapping(value = "/outline/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> submitOutline(
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "submissionNote", required = false) String submissionNote,
            @RequestParam(name = "title", required = false) String title
    ) {
        thesisOutlineService.submitOutline(file, submissionNote, title);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Nộp đề cương thành công")
                .build();
    }

    /**
     * Sinh viên xem thông tin đề cương hiện tại và lịch sử các lần nộp của mình
     */
    @GetMapping("/outline/my-outline")
    public APIResponse<ThesisOutlineResponse> getMyOutline(
            @RequestParam(name = "semesterId", required = false) UUID semesterId
    ) {
        return APIResponse.<ThesisOutlineResponse>builder()
                .code(1000)
                .data(thesisOutlineService.getMyOutline(semesterId))
                .build();
    }

    /**
     * Giảng viên nhận xét xem danh sách đề cương được phân công thẩm định
     */
    @GetMapping("/outline/review-list")
    public APIResponse<List<ThesisOutlineResponse>> getOutlinesForReviewer(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "status", required = false) OutlineStatus status
    ) {
        return APIResponse.<List<ThesisOutlineResponse>>builder()
                .code(1000)
                .data(thesisOutlineService.getOutlinesForReviewer(semesterId, status))
                .build();
    }

    /**
     * Giảng viên hướng dẫn (chính hoặc đồng hướng dẫn) xem danh sách đề cương của sinh viên mình hướng dẫn
     */
    @GetMapping("/outline/supervisor-list")
    public APIResponse<List<ThesisOutlineResponse>> getOutlinesForSupervisor(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "status", required = false) OutlineStatus status
    ) {
        return APIResponse.<List<ThesisOutlineResponse>>builder()
                .code(1000)
                .data(thesisOutlineService.getOutlinesForSupervisor(semesterId, status))
                .build();
    }

    /**
     * Xem chi tiết một đề cương kèm lịch sử các lần nộp
     */
    @GetMapping("/outline/{publicId}")
    public APIResponse<ThesisOutlineResponse> getOutlineDetail(@PathVariable UUID publicId) {
        return APIResponse.<ThesisOutlineResponse>builder()
                .code(1000)
                .data(thesisOutlineService.getOutlineDetail(publicId))
                .build();
    }

    /**
     * Giảng viên nhận xét thẩm định và cho kết quả đề cương (APPROVED / REQUEST_CHANGES / REJECTED)
     */
    @PutMapping("/outline/{publicId}/review")
    public APIResponse<Void> reviewOutline(
            @PathVariable UUID publicId,
            @Valid @RequestBody OutlineReviewRequest request
    ) {
        thesisOutlineService.reviewOutline(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Thẩm định đề cương thành công")
                .build();
    }

    /**
     * Giảng viên hướng dẫn chính viết nhận xét góp ý cho đề cương của sinh viên
     */
    @PutMapping("/outline/{publicId}/advisor-feedback")
    public APIResponse<Void> writeAdvisorFeedback(
            @PathVariable UUID publicId,
            @Valid @RequestBody OutlineAdvisorFeedbackRequest request
    ) {
        thesisOutlineService.writeAdvisorFeedback(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Gửi nhận xét góp ý đề cương thành công")
                .build();
    }
}

