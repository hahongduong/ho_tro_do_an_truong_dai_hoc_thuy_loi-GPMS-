package com.example.tlu_gpms_system.features.grade_capstone.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;
import com.example.tlu_gpms_system.features.grade_capstone.service.SupervisorGradeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Chấm điểm hướng dẫn (GVHD chính chấm phiếu ADVISOR)
@RestController
@RequiredArgsConstructor
public class SupervisorGradeController {

    private final SupervisorGradeService supervisorGradeService;

    // C1 - Danh sách đề tài cần chấm; bỏ trống semesterId = học kỳ đang diễn ra
    @GetMapping("/advisor-grade/topic")
    public APIResponse<AdvisorGradeTopicListResponse> getTopics(
            @RequestParam(name = "semesterId", required = false) UUID semesterId) {
        return APIResponse.<AdvisorGradeTopicListResponse>builder()
                .code(1000)
                .data(supervisorGradeService.getTopics(semesterId))
                .build();
    }

    // C2 - Mở phiếu chấm của đề tài (chưa có thì tạo phiếu nháp)
    @PostMapping("/advisor-grade/topic/{topicPublicId}/sheet")
    public APIResponse<EvaluationSheetResponse> openSheet(@PathVariable UUID topicPublicId) {
        return APIResponse.<EvaluationSheetResponse>builder()
                .code(1000)
                .data(supervisorGradeService.openSheet(topicPublicId))
                .build();
    }

    // C3 - Chi tiết phiếu chấm
    @GetMapping("/advisor-grade/sheet/{sheetPublicId}")
    public APIResponse<EvaluationSheetResponse> getSheet(@PathVariable UUID sheetPublicId) {
        return APIResponse.<EvaluationSheetResponse>builder()
                .code(1000)
                .data(supervisorGradeService.getSheet(sheetPublicId))
                .build();
    }

    // C4 - Lưu nháp
    @PutMapping("/advisor-grade/sheet/{sheetPublicId}")
    public APIResponse<Void> saveDraft(@PathVariable UUID sheetPublicId,
                                       @RequestBody @Valid EvaluationSheetRequest request) {
        supervisorGradeService.saveDraft(sheetPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Lưu nháp thành công")
                .build();
    }

    // C5 - Nộp phiếu, trả về chi tiết phiếu đã khóa
    @PostMapping("/advisor-grade/sheet/{sheetPublicId}/submit")
    public APIResponse<EvaluationSheetResponse> submit(@PathVariable UUID sheetPublicId,
                                                       @RequestBody @Valid EvaluationSheetRequest request) {
        return APIResponse.<EvaluationSheetResponse>builder()
                .code(1000)
                .message("Nộp phiếu thành công")
                .data(supervisorGradeService.submit(sheetPublicId, request))
                .build();
    }
}
