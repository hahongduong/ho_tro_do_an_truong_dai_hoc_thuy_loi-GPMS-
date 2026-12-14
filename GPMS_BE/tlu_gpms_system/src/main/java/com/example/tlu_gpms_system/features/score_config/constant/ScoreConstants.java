package com.example.tlu_gpms_system.features.score_config.constant;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Hằng số điểm dùng chung cho mọi bước chấm điểm ĐATN (phản biện Bước 12, bảo vệ Bước 14).
 * Căn cứ QĐ 1305/QĐ-ĐHTL – Điều 2.3 (hệ chính quy): điểm đạt (mức "trung bình") là >= 5.5.
 * Đổi ngưỡng thì chỉ sửa ở đây.
 */
public final class ScoreConstants {

    // Điểm đạt hệ chính quy
    public static final BigDecimal PASS_SCORE = new BigDecimal("5.5");

    // Độ lệch từ 1.5 điểm trở lên thì điểm bị coi là không hợp lệ (QĐ1305 – Điều 9)
    public static final BigDecimal INVALID_DEVIATION = new BigDecimal("1.5");

    // Số chữ số thập phân của điểm lưu / hiển thị
    public static final int DISPLAY_SCALE = 1;

    private ScoreConstants() {
    }

    // Làm tròn điểm lưu / hiển thị: 1 chữ số thập phân, HALF_UP
    public static BigDecimal round1(BigDecimal value) {
        return value == null ? null : value.setScale(DISPLAY_SCALE, RoundingMode.HALF_UP);
    }

    public static boolean isPassed(BigDecimal score) {
        return score != null && score.compareTo(PASS_SCORE) >= 0;
    }
}
