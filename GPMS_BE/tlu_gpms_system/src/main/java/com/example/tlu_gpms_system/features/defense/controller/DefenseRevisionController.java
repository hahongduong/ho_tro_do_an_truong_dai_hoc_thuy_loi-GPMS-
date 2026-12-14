package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseRevisionReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilRevisionItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseRevisionResponse;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 14 – Pha 3b (Inter 3): Sinh viên nộp lại báo cáo cuối cùng sau bảo vệ, Thư ký / Chủ tịch duyệt.
 */
@RestController
@RequiredArgsConstructor
public class DefenseRevisionController {

    private final DefenseRevisionService defenseRevisionService;

    // ===================== Sinh viên =====================

    /**
     * Yêu cầu chỉnh sửa báo cáo sau bảo vệ của sinh viên đang đăng nhập (data rỗng = không có yêu cầu).
     */
    @GetMapping("/defense-revision/my")
    public APIResponse<DefenseRevisionResponse> getMyRevision(@RequestParam(required = false) String semesterId) {
        return APIResponse.<DefenseRevisionResponse>builder()
                .code(1000)
                .data(defenseRevisionService.getMyRevision(semesterId))
                .build();
    }

    /**
     * Nộp bản sửa: revisedReportFile bắt buộc, explanationFile tùy chọn (PDF / DOC / DOCX, < 10MB).
     */
    @PostMapping(value = "/defense-revision/{revisionPublicId}/submission",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> submitRevision(
            @PathVariable UUID revisionPublicId,
            @RequestPart("revisedReportFile") MultipartFile revisedReportFile,
            @RequestPart(value = "explanationFile", required = false) MultipartFile explanationFile,
            @RequestParam(value = "studentNote", required = false) String studentNote) {
        defenseRevisionService.submitRevision(revisionPublicId, revisedReportFile, explanationFile, studentNote);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Nộp báo cáo sau bảo vệ thành công")
                .build();
    }

    // ===================== Hội đồng / TBM =====================

    /**
     * Kết quả bảo vệ + cột "Chỉnh sửa sau bảo vệ" của mọi sinh viên trong Hội đồng.
     */
    @GetMapping("/defense-council/{councilPublicId}/defense-revision")
    public APIResponse<List<CouncilRevisionItemResponse>> getCouncilRevisions(@PathVariable UUID councilPublicId) {
        return APIResponse.<List<CouncilRevisionItemResponse>>builder()
                .code(1000)
                .data(defenseRevisionService.getCouncilRevisions(councilPublicId))
                .build();
    }

    @GetMapping("/defense-revision/{revisionPublicId}")
    public APIResponse<DefenseRevisionResponse> getRevisionDetail(@PathVariable UUID revisionPublicId) {
        return APIResponse.<DefenseRevisionResponse>builder()
                .code(1000)
                .data(defenseRevisionService.getRevisionDetail(revisionPublicId))
                .build();
    }

    /**
     * Thư ký / Chủ tịch duyệt (APPROVED) hoặc trả lại (RETURNED, bắt buộc lý do) bản sửa.
     */
    @PatchMapping("/defense-revision/{revisionPublicId}/review")
    public APIResponse<Void> reviewRevision(
            @PathVariable UUID revisionPublicId,
            @Valid @RequestBody DefenseRevisionReviewRequest request) {
        defenseRevisionService.reviewRevision(revisionPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(request.getDecision() == RevisionStatus.APPROVED
                        ? "Duyệt bản sửa báo cáo thành công"
                        : "Trả lại bản sửa báo cáo thành công")
                .build();
    }
}
