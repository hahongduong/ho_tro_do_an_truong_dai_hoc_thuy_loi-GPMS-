package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * Tính điểm phiếu chấm.
 * - Tổng phiếu = Σ(score * weight / 100), giữ 5 chữ số thập phân, không làm tròn thêm.
 * - Điểm hướng dẫn = tổng phiếu làm tròn 1 chữ số (HALF_UP).
 */
public final class EvaluationScoreCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int TOTAL_SCALE = 5;

    private EvaluationScoreCalculator() {
    }

    /**
     * Tổng phiếu từ các điểm tiêu chí đã chấm. Bỏ qua detail chưa có điểm.
     */
    public static BigDecimal calculateTotal(Collection<EvaluationDetail> details) {
        BigDecimal total = BigDecimal.ZERO;
        if (details != null) {
            for (EvaluationDetail detail : details) {
                if (detail.getScore() == null || detail.getCriteria() == null || detail.getCriteria().getWeight() == null) {
                    continue;
                }
                total = total.add(detail.getScore().multiply(detail.getCriteria().getWeight()));
            }
        }
        // score có 1 chữ số thập phân, weight tối đa 2 chữ số -> chia 100 luôn ra đúng trong 5 chữ số
        return total.divide(HUNDRED, TOTAL_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Làm tròn 1 chữ số thập phân (HALF_UP). null -> null.
     */
    public static BigDecimal round1(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * Điểm đóng góp tối đa của tiêu chí vào thang 10 = weight / 10.
     */
    public static BigDecimal maxScore(BigDecimal weight) {
        return weight == null ? null : clean(weight.divide(BigDecimal.TEN));
    }

    /**
     * Bỏ số 0 thừa ở phần thập phân để hiển thị gọn (5.00 -> 5, 0.500 -> 0.5), không ra dạng mũ (20 không thành 2E+1).
     */
    public static BigDecimal clean(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
