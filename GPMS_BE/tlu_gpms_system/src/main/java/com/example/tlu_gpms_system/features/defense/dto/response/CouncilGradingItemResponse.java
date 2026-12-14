package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một sinh viên trên màn "Chấm điểm" của Hội đồng, kèm trạng thái phiếu COUNCIL của chính người đang xem.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilGradingItemResponse {

    UUID defenseAssignmentPublicId;
    String studentCode;
    String studentName;
    String className;
    String topicName;
    String supervisorName;
    DefenseStatus defenseStatus;

    Integer slotOrder;
    // Ca bảo vệ chứa sinh viên (null = chưa xếp ca)
    UUID sessionPublicId;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    String room;

    // Phiếu COUNCIL của tôi: null = chưa chấm
    EvaluationSheetStatus mySheetStatus;
    // Điểm phiếu của tôi đã nộp (làm tròn 1 chữ số), null khi chưa nộp
    BigDecimal myScore;

    // Link Báo cáo Final của sinh viên (null = chưa có)
    String reportFileUrl;

    // Trạng thái biên bản bảo vệ (null = Thư ký chưa lập)
    DefenseMinutesStatus minutesStatus;

    // Sinh viên còn được Hội đồng chấm / sửa phiếu (chưa hoàn tất bảo vệ)
    boolean editable;
}
