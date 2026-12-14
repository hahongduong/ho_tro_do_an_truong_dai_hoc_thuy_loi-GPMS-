package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseGraderSheetResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseScoreTrialRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreTrialResponse;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;

import java.util.UUID;

/**
 * BƯỚC 14 (Inter 3): Chấm điểm Hội đồng, cảnh báo điểm lệch, bảng thử điểm, biên bản bảo vệ, hoàn tất bảo vệ.
 */
public interface DefenseEvaluationService {

    // Chốt ca bảo vệ (Chủ tịch / Thư ký): khóa phiếu chấm Hội đồng của sinh viên trong ca
    void finalizeDefenseSession(UUID sessionPublicId);

    // Pha 1: danh sách sinh viên của Hội đồng kèm trạng thái phiếu COUNCIL của tôi (màn Chấm điểm)
    CouncilGradingBoardResponse getCouncilGradingBoard(UUID councilPublicId);

    // Pha 1: form chấm phiếu COUNCIL của thành viên Hội đồng đang đăng nhập
    CouncilEvaluationResponse getCouncilEvaluation(UUID defenseAssignmentPublicId);

    // Pha 1: thành viên Hội đồng xuất phiếu chấm tóm tắt Rubric (.docx) của mình
    RubricSheetFile exportCouncilEvaluation(UUID defenseAssignmentPublicId);

    // Pha 1 + 1b: lưu nháp / nộp phiếu COUNCIL, rồi xét lại cảnh báo lệch và điểm
    void saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request);

    // Pha 1b: bảng thử điểm của Chủ tịch / Thư ký (chỉ tính, không lưu)
    DefenseScoreTrialResponse trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request);

    // Phiếu đã nộp của 1 người chấm (xác định bằng nhóm + mã giảng viên trên bảng điểm), chỉ đọc, cho Chủ tịch / Thư ký
    DefenseGraderSheetResponse getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group,
                                              UUID graderPublicId);

    // Pha 2: xem biên bản bảo vệ
    DefenseMinutesResponse getDefenseMinutes(UUID defenseAssignmentPublicId);

    // Pha 2: Thư ký lưu nháp biên bản
    void saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request);

    // Pha 2: Thư ký chốt biên bản (DRAFT -> FINALIZED)
    void finalizeDefenseMinutes(UUID defenseAssignmentPublicId);

    // Pha 3: Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ"
    void completeDefense(UUID defenseAssignmentPublicId);

    // confirmAbsent = true: người bấm xác nhận coi thành viên đang để phiếu nháp là vắng
    void completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent);

    // Thư ký mở lại biên bản đã chốt (FINALIZED -> DRAFT) khi chưa Hoàn tất bảo vệ
    void reopenDefenseMinutes(UUID defenseAssignmentPublicId);

    /**
     * Xét lại điểm bảo vệ (Pha 1b) của đề tài khi phiếu ADVISOR thay đổi (feature report gọi tới).
     * Bỏ qua nếu đề tài chưa được gán Hội đồng hoặc đã hoàn tất bảo vệ. Không đặt @PreAuthorize (gọi nội bộ).
     */
    void recalculateByTopicId(Long topicId);

    /**
     * Đề tài đã được Chủ tịch / Thư ký Hoàn tất bảo vệ (DefenseAssignment = COMPLETED) chưa.
     * Dùng để quyết định sinh viên đã được xem điểm Hội đồng / Tổng kết. Không đặt @PreAuthorize (gọi nội bộ).
     */
    boolean isDefenseCompleted(Long topicId);
}
