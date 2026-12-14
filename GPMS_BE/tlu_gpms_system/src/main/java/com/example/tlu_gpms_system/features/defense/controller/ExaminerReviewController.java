package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchAssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerDecisionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilExaminerBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerReviewViewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyExaminerAssignmentResponse;
import com.example.tlu_gpms_system.features.defense.service.ExaminerReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 12 (Inter 3): Phân công GVPB, lịch phản biện, quyết định & chấm điểm phản biện.
 */
@RestController
@RequiredArgsConstructor
public class ExaminerReviewController {

    private final ExaminerReviewService examinerReviewService;

    // ===================== Thành viên Hội đồng (Chủ tịch / Thư ký / Ủy viên) =====================

    /**
     * Các Hội đồng mà giảng viên đang đăng nhập là thành viên (kèm vai trò).
     */
    @GetMapping("/defense-council/my")
    public APIResponse<List<MyCouncilResponse>> getMyCouncils(
            @RequestParam(required = false) String semesterId) {
        return APIResponse.<List<MyCouncilResponse>>builder()
                .code(1000)
                .data(examinerReviewService.getMyCouncils(semesterId))
                .build();
    }

    /**
     * Bảng phân công GVPB của 1 Hội đồng: thành viên + danh sách sinh viên + 2 suất phản biện.
     */
    @GetMapping("/defense-council/{councilPublicId}/examiner")
    public APIResponse<CouncilExaminerBoardResponse> getCouncilExaminerBoard(
            @PathVariable UUID councilPublicId) {
        return APIResponse.<CouncilExaminerBoardResponse>builder()
                .code(1000)
                .data(examinerReviewService.getCouncilExaminerBoard(councilPublicId))
                .build();
    }

    /**
     * Chủ tịch / Thư ký xem nhận xét phản biện của từng GVPB cho 1 sinh viên.
     */
    @GetMapping("/defense-assignment/{defenseAssignmentPublicId}/examiner-review")
    public APIResponse<ExaminerReviewViewResponse> getExaminerReviews(
            @PathVariable UUID defenseAssignmentPublicId) {
        return APIResponse.<ExaminerReviewViewResponse>builder()
                .code(1000)
                .data(examinerReviewService.getExaminerReviews(defenseAssignmentPublicId))
                .build();
    }

    /**
     * Pha 1: Chủ tịch / Thư ký lưu phân công GVPB cho nhiều sinh viên của Hội đồng trong 1 lần.
     */
    @PutMapping("/defense-council/{councilPublicId}/examiner")
    public APIResponse<Void> batchAssignExaminers(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody BatchAssignExaminersRequest request) {
        int changed = examinerReviewService.batchAssignExaminers(councilPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(changed > 0
                        ? String.format("Đã lưu phân công phản biện cho %d sinh viên", changed)
                        : "Phân công phản biện không có thay đổi")
                .build();
    }

    /**
     * Pha 1: Chủ tịch / Thư ký phân công (hoặc đổi) 2 GVPB cho sinh viên.
     */
    @PutMapping("/defense-assignment/{defenseAssignmentPublicId}/examiner")
    public APIResponse<Void> assignExaminers(
            @PathVariable UUID defenseAssignmentPublicId,
            @Valid @RequestBody AssignExaminersRequest request) {
        examinerReviewService.assignExaminers(defenseAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Phân công Giảng viên phản biện thành công")
                .build();
    }

    // ===================== Giảng viên phản biện =====================

    /**
     * Danh sách sinh viên mà giảng viên đang đăng nhập được phân công phản biện.
     */
    @GetMapping("/examiner-assignment/my")
    public APIResponse<List<MyExaminerAssignmentResponse>> getMyExaminerAssignments(
            @RequestParam(required = false) String semesterId) {
        return APIResponse.<List<MyExaminerAssignmentResponse>>builder()
                .code(1000)
                .data(examinerReviewService.getMyExaminerAssignments(semesterId))
                .build();
    }

    /**
     * Pha 2: GVPB tạo / sửa lịch phản biện cho suất của mình (2 GVPB có lịch độc lập).
     */
    @PutMapping("/examiner-assignment/{examinerAssignmentPublicId}/schedule")
    public APIResponse<Void> scheduleExaminerReview(
            @PathVariable UUID examinerAssignmentPublicId,
            @Valid @RequestBody ScheduleExaminerReviewRequest request) {
        examinerReviewService.scheduleExaminerReview(examinerAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật lịch phản biện thành công")
                .build();
    }

    /**
     * Pha 3: Form chấm phản biện (Rubric + điểm đã chấm + quyết định + câu hỏi + file nhận xét).
     */
    @GetMapping("/examiner-assignment/{examinerAssignmentPublicId}/evaluation")
    public APIResponse<ExaminerEvaluationResponse> getMyEvaluation(
            @PathVariable UUID examinerAssignmentPublicId) {
        return APIResponse.<ExaminerEvaluationResponse>builder()
                .code(1000)
                .data(examinerReviewService.getMyEvaluation(examinerAssignmentPublicId))
                .build();
    }

    /**
     * Pha 3: GVPB tải phiếu chấm tóm tắt Rubric (.docx) của mình, sinh từ dữ liệu hiện tại.
     */
    @GetMapping("/examiner-assignment/{examinerAssignmentPublicId}/evaluation/export")
    public ResponseEntity<byte[]> exportMyEvaluation(@PathVariable UUID examinerAssignmentPublicId) {
        RubricSheetFile file = examinerReviewService.exportMyEvaluation(examinerAssignmentPublicId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(RubricSheetFile.DOCX_CONTENT_TYPE))
                .body(file.content());
    }

    /**
     * Pha 3: Lưu nháp (submit=false) / nộp (submit=true) phiếu chấm phản biện.
     */
    @PutMapping("/examiner-assignment/{examinerAssignmentPublicId}/evaluation")
    public APIResponse<Void> saveEvaluation(
            @PathVariable UUID examinerAssignmentPublicId,
            @Valid @RequestBody ExaminerEvaluationRequest request) {
        examinerReviewService.saveEvaluation(examinerAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(request.isSubmit() ? "Nộp phiếu chấm phản biện thành công" : "Lưu nháp phiếu chấm phản biện thành công")
                .build();
    }

    /**
     * Pha 3: GVPB quyết định Đồng ý / Không đồng ý cho sinh viên ra Hội đồng.
     */
    @PatchMapping("/examiner-assignment/{examinerAssignmentPublicId}/decision")
    public APIResponse<Void> decide(
            @PathVariable UUID examinerAssignmentPublicId,
            @Valid @RequestBody ExaminerDecisionRequest request) {
        examinerReviewService.decide(examinerAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật quyết định phản biện thành công")
                .build();
    }

    /**
     * Pha 3: Upload file bản mềm nhận xét phản biện (PDF / DOC / DOCX, tùy chọn).
     */
    @PostMapping(value = "/examiner-assignment/{examinerAssignmentPublicId}/review-file",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> uploadReviewFile(
            @PathVariable UUID examinerAssignmentPublicId,
            @RequestPart("file") MultipartFile file) {
        examinerReviewService.uploadReviewFile(examinerAssignmentPublicId, file);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Tải lên file nhận xét phản biện thành công")
                .build();
    }
}
