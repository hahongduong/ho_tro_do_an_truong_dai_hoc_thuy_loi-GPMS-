package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bảng thử điểm (Chủ tịch / Thư ký): bộ điểm giả định để xem điểm Hội đồng, điểm Tổng kết và cảnh báo lệch thay đổi ra sao.
 * Chỉ tính, KHÔNG lưu; muốn đổi điểm thật thì người chấm tự sửa phiếu của mình.
 * - advisorScores: điểm từng GVHD (GVHD chính trước, GV đồng hướng dẫn sau), đúng số GVHD của đề tài.
 * - examinerScores: điểm GVPB 1, 2. councilScores: điểm các thành viên Hội đồng có mặt (3 - 5, người vắng bỏ ra). Mỗi điểm trong khoảng 0 - 10.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseScoreTrialRequest {

    @NotNull(message = "DEFENSE_TRIAL_SCORES_REQUIRED")
    List<BigDecimal> advisorScores;

    @NotNull(message = "DEFENSE_TRIAL_SCORES_REQUIRED")
    List<BigDecimal> examinerScores;

    @NotNull(message = "DEFENSE_TRIAL_SCORES_REQUIRED")
    List<BigDecimal> councilScores;
}
