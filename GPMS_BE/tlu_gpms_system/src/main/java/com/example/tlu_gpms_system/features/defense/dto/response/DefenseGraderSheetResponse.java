package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;

/**
 * Phiếu đã nộp của 1 người chấm trên bảng điểm bảo vệ, cho Chủ tịch / Thư ký xem thử khi điểm lệch (chỉ đọc).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseGraderSheetResponse {

    String teacherName;
    String studentName;
    // Tổng điểm phiếu chưa làm tròn
    BigDecimal totalScore;
    List<EvaluationSheetDetailResponse.CriteriaGroupDto> groups;
    // Bộ điểm gốc (chưa làm tròn) để gọi API tính thử; null khi chưa đủ điểm để tính
    TrialInput trialInput;

    /**
     * Đúng thứ tự mà API tính thử yêu cầu; targetIndex là vị trí của người chấm này trong danh sách thuộc nhóm của họ.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class TrialInput {
        List<BigDecimal> advisorScores;
        List<BigDecimal> examinerScores;
        List<BigDecimal> councilScores;
        int targetIndex;
    }
}
