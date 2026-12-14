package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseGraderSheetResponse;
import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseScoreTrialRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreTrialResponse;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 14 (Inter 3): Chấm điểm Hội đồng, bảng điểm realtime, biên bản bảo vệ, hoàn tất bảo vệ.
 */
@RestController
@RequiredArgsConstructor
public class DefenseEvaluationController {

    private final DefenseEvaluationService defenseEvaluationService;
    private final DefenseScoreBoardService defenseScoreBoardService;

    // ===================== Pha 1: chấm phiếu Hội đồng =====================

    /**
     * Màn Chấm điểm của Hội đồng: danh sách sinh viên + trạng thái phiếu của tôi, khung chấm, quyền biên bản.
     */
    @GetMapping("/defense-council/{councilPublicId}/council-evaluation")
    public APIResponse<CouncilGradingBoardResponse> getCouncilGradingBoard(@PathVariable UUID councilPublicId) {
        return APIResponse.<CouncilGradingBoardResponse>builder()
                .code(1000)
                .data(defenseEvaluationService.getCouncilGradingBoard(councilPublicId))
                .build();
    }

    /**
     * Bảng điểm bảo vệ của mọi sinh viên trong Hội đồng (màn Tổng hợp), cùng quy tắc xem điểm như /defense-score.
     */
    @GetMapping("/defense-council/{councilPublicId}/defense-score")
    public APIResponse<List<CouncilScoreSummaryItemResponse>> getCouncilScoreBoards(@PathVariable UUID councilPublicId) {
        return APIResponse.<List<CouncilScoreSummaryItemResponse>>builder()
                .code(1000)
                .data(defenseScoreBoardService.getCouncilScoreBoards(councilPublicId))
                .build();
    }

    /**
     * Form chấm phiếu Hội đồng (Rubric + điểm đã chấm) của thành viên đang đăng nhập.
     */
    @GetMapping("/defense-assignment/{defenseAssignmentPublicId}/council-evaluation")
    public APIResponse<CouncilEvaluationResponse> getCouncilEvaluation(@PathVariable UUID defenseAssignmentPublicId) {
        return APIResponse.<CouncilEvaluationResponse>builder()
                .code(1000)
                .data(defenseEvaluationService.getCouncilEvaluation(defenseAssignmentPublicId))
                .build();
    }

    /**
     * Thành viên Hội đồng tải phiếu chấm tóm tắt Rubric (.docx) của mình, sinh từ dữ liệu hiện tại.
     */
    @GetMapping("/defense-assignment/{defenseAssignmentPublicId}/council-evaluation/export")
    public ResponseEntity<byte[]> exportCouncilEvaluation(@PathVariable UUID defenseAssignmentPublicId) {
        RubricSheetFile file = defenseEvaluationService.exportCouncilEvaluation(defenseAssignmentPublicId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(RubricSheetFile.DOCX_CONTENT_TYPE))
                .body(file.content());
    }

    /**
     * Lưu nháp (submit=false) / nộp (submit=true) phiếu chấm Hội đồng.
     */
    @PutMapping("/defense-assignment/{defenseAssignmentPublicId}/council-evaluation")
    public APIResponse<Void> saveCouncilEvaluation(
            @PathVariable UUID defenseAssignmentPublicId,
            @Valid @RequestBody CouncilEvaluationRequest request) {
        defenseEvaluationService.saveCouncilEvaluation(defenseAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(request.isSubmit() ? "Nộp phiếu chấm Hội đồng thành công" : "Lưu nháp phiếu chấm Hội đồng thành công")
                .build();
    }

    // ===================== Pha 1c: bảng điểm realtime =====================

    /**
     * Tải lần đầu / sau khi kết nối lại WebSocket: snapshot bảng điểm theo quyền người xem.
     */
    @GetMapping("/defense-score/{defenseAssignmentPublicId}")
    public APIResponse<DefenseScoreBoardResponse> getScoreBoard(@PathVariable UUID defenseAssignmentPublicId) {
        return APIResponse.<DefenseScoreBoardResponse>builder()
                .code(1000)
                .data(defenseScoreBoardService.getScoreBoard(defenseAssignmentPublicId))
                .build();
    }

    /**
     * Bảng thử điểm của Chủ tịch / Thư ký: tính điểm Hội đồng, điểm Tổng kết và cảnh báo lệch cho bộ điểm giả định.
     * Không lưu; muốn đổi điểm thật thì người chấm tự sửa phiếu của mình.
     */
    @PostMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-score/trial")
    public APIResponse<DefenseScoreTrialResponse> trialScore(
            @PathVariable UUID defenseAssignmentPublicId,
            @Valid @RequestBody DefenseScoreTrialRequest request) {
        return APIResponse.<DefenseScoreTrialResponse>builder()
                .code(1000)
                .data(defenseEvaluationService.trialScore(defenseAssignmentPublicId, request))
                .build();
    }

    /**
     * Phiếu đã nộp của người chấm có điểm trên bảng điểm (Chủ tịch / Thư ký xem thử khi điểm lệch). Chỉ đọc.
     * group: ADVISOR | EXAMINER | COUNCIL; graderPublicId: mã giảng viên chấm lấy từ bảng điểm.
     */
    @GetMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-score/sheet")
    public APIResponse<DefenseGraderSheetResponse> getGraderSheet(
            @PathVariable UUID defenseAssignmentPublicId,
            @RequestParam DefenseScoreGroup group,
            @RequestParam UUID graderPublicId) {
        return APIResponse.<DefenseGraderSheetResponse>builder()
                .code(1000)
                .data(defenseEvaluationService.getGraderSheet(defenseAssignmentPublicId, group, graderPublicId))
                .build();
    }

    // ===================== Pha 2: biên bản bảo vệ =====================

    @GetMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-minutes")
    public APIResponse<DefenseMinutesResponse> getDefenseMinutes(@PathVariable UUID defenseAssignmentPublicId) {
        return APIResponse.<DefenseMinutesResponse>builder()
                .code(1000)
                .data(defenseEvaluationService.getDefenseMinutes(defenseAssignmentPublicId))
                .build();
    }

    /**
     * Thư ký lưu nháp biên bản bảo vệ.
     */
    @PutMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-minutes")
    public APIResponse<Void> saveDefenseMinutes(
            @PathVariable UUID defenseAssignmentPublicId,
            @Valid @RequestBody DefenseMinutesRequest request) {
        defenseEvaluationService.saveDefenseMinutes(defenseAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Lưu nháp biên bản bảo vệ thành công")
                .build();
    }

    /**
     * Thư ký chốt biên bản bảo vệ (không sửa được nữa).
     */
    @PatchMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-minutes/finalize")
    public APIResponse<Void> finalizeDefenseMinutes(@PathVariable UUID defenseAssignmentPublicId) {
        defenseEvaluationService.finalizeDefenseMinutes(defenseAssignmentPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Chốt biên bản bảo vệ thành công")
                .build();
    }

    @PatchMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-minutes/reopen")
    public APIResponse<Void> reopenDefenseMinutes(@PathVariable UUID defenseAssignmentPublicId) {
        defenseEvaluationService.reopenDefenseMinutes(defenseAssignmentPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Mở lại biên bản bảo vệ thành công")
                .build();
    }

    /**
     * Chủ tịch / Thư ký bấm "Chốt ca": khóa chấm điểm Hội đồng của các sinh viên trong ca.
     */
    @PatchMapping("/defense-session/{sessionPublicId}/finalize")
    public APIResponse<Void> finalizeDefenseSession(@PathVariable UUID sessionPublicId) {
        defenseEvaluationService.finalizeDefenseSession(sessionPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Chốt ca bảo vệ thành công")
                .build();
    }

    // ===================== Pha 3: hoàn tất bảo vệ =====================

    /**
     * Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ".
     */
    @PostMapping("/defense-assignment/{defenseAssignmentPublicId}/completion")
    public APIResponse<Void> completeDefense(@PathVariable UUID defenseAssignmentPublicId,
            @RequestParam(defaultValue = "false") boolean confirmAbsent) {
        defenseEvaluationService.completeDefense(defenseAssignmentPublicId, confirmAbsent);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Hoàn tất bảo vệ thành công")
                .build();
    }
}
