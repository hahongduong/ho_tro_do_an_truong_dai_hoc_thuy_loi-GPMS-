package com.example.tlu_gpms_system.features.report.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.report.dto.request.AdvisorEvaluationRequest;
import com.example.tlu_gpms_system.features.report.dto.response.AdvisorEvaluationResponse;
import com.example.tlu_gpms_system.features.report.service.AdvisorEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * GVHD chính chấm phiếu hướng dẫn (ADVISOR) – trong mốc nộp báo cáo ĐATN & Phiếu theo dõi tiến độ.
 */
@RestController
@RequiredArgsConstructor
public class AdvisorEvaluationController {

    private final AdvisorEvaluationService advisorEvaluationService;

    /**
     * Danh sách đề tài mình là GVHD chính kèm trạng thái phiếu hướng dẫn (semesterPublicId bỏ trống = học kỳ đang diễn ra).
     */
    @GetMapping("/report/advisor-evaluation/my")
    public APIResponse<List<AdvisorEvaluationResponse>> getMyAdvisorEvaluations(
            @RequestParam(required = false) UUID semesterPublicId) {
        return APIResponse.<List<AdvisorEvaluationResponse>>builder()
                .code(1000)
                .data(advisorEvaluationService.getMyAdvisorEvaluations(semesterPublicId))
                .build();
    }

    /**
     * Form chấm phiếu hướng dẫn (Rubric + điểm đã chấm) của 1 đề tài.
     */
    @GetMapping("/report/advisor-evaluation/{topicPublicId}")
    public APIResponse<AdvisorEvaluationResponse> getAdvisorEvaluation(@PathVariable UUID topicPublicId) {
        return APIResponse.<AdvisorEvaluationResponse>builder()
                .code(1000)
                .data(advisorEvaluationService.getAdvisorEvaluation(topicPublicId))
                .build();
    }

    /**
     * Lưu nháp (submit=false) / nộp (submit=true) phiếu hướng dẫn.
     */
    @PutMapping("/report/advisor-evaluation/{topicPublicId}")
    public APIResponse<Void> saveAdvisorEvaluation(
            @PathVariable UUID topicPublicId,
            @Valid @RequestBody AdvisorEvaluationRequest request) {
        advisorEvaluationService.saveAdvisorEvaluation(topicPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(request.isSubmit() ? "Nộp phiếu chấm hướng dẫn thành công" : "Lưu nháp phiếu chấm hướng dẫn thành công")
                .build();
    }
}
