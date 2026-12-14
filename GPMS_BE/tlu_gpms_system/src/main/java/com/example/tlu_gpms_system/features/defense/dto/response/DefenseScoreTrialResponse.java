package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;

/**
 * Kết quả bảng thử điểm (không lưu). Các danh sách giữ đúng thứ tự của request.
 * - advisorScore = round1(TB điểm GVHD), examinerScore = round1(TB 2 GVPB), councilScore = round1(TB điểm HĐ có mặt);
 * - finalScore = round1(TB mọi điểm cá nhân); result: Đạt khi councilScore và finalScore đều >= 5.5.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseScoreTrialResponse {

    List<Entry> advisors;
    List<Entry> examiners;
    List<Entry> council;

    BigDecimal advisorScore;
    BigDecimal examinerScore;
    BigDecimal councilScore;
    BigDecimal finalScore;
    DefenseScoreResult result;
    // Có điểm lệch >= 1.5 (chỉ cảnh báo)
    boolean hasDeviation;

    /**
     * Một điểm cá nhân trong bảng thử: deviated = true khi lệch >= 1.5 so với trung bình so sánh của bước xét.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class Entry {
        BigDecimal score;
        Boolean deviated;
        BigDecimal deviation;
    }
}
