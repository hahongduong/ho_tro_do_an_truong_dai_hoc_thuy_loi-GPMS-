package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.enums.ScoreEntryStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Một đầu điểm cá nhân trên bảng điểm bảo vệ (GVHD / GVPB / thành viên Hội đồng).
 * - order: chỉ có với GVPB (1, 2); role: chỉ có với thành viên Hội đồng.
 * - score: chỉ có khi phiếu SUBMITTED và người xem được phép thấy (đã làm tròn 1 chữ số).
 * - deviated / deviation / deviationStep: chỉ có khi đã đủ dữ liệu chạy xét lệch.
 *   deviated = true: lệch >= 1.5, chỉ cảnh báo (điểm vẫn được tính), người chấm có thể tự sửa phiếu.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DefenseScoreEntryResponse {

    Integer order;
    CouncilMemberRole role;
    String teacherName;
    BigDecimal score;
    ScoreEntryStatus status;
    Boolean deviated;
    BigDecimal deviation;
    // Bước xét phát hiện điểm lệch (chỉ khi deviated = true)
    DefenseScoreGroup deviationStep;
    // Phiếu của chính người đang xem
    Boolean mine;
}
