package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Tính toán và kiểm tra cây nhóm / tiêu chí của rubric.
 */
public final class TemplateTreeValidator {

    // Tổng trọng số bắt buộc khi áp dụng rubric
    public static final BigDecimal REQUIRED_TOTAL_WEIGHT = BigDecimal.valueOf(100);

    private TemplateTreeValidator() {
    }

    // Cộng trọng số, bỏ qua giá trị null
    public static BigDecimal sumWeights(Collection<BigDecimal> weights) {
        if (weights == null) {
            return BigDecimal.ZERO;
        }
        return weights.stream()
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static BigDecimal sumCriteriaWeights(Collection<EvaluationCriteria> criteria) {
        if (criteria == null) {
            return BigDecimal.ZERO;
        }
        return sumWeights(criteria.stream().map(EvaluationCriteria::getWeight).toList());
    }

    /**
     * Điểm tối đa hiển thị = weight * 10 / 100 (VD 15.00% -> 1.5, 20% -> 2).
     * Bỏ số 0 thừa ở phần thập phân, không để dạng mũ (2E+1).
     */
    public static BigDecimal maxScore(BigDecimal weight) {
        if (weight == null) {
            return null;
        }
        BigDecimal score = weight.movePointLeft(1).stripTrailingZeros();
        return score.scale() < 0 ? score.setScale(0) : score;
    }

    /**
     * Lý do rubric chưa áp dụng được; Optional rỗng nghĩa là đã hợp lệ.
     *
     * @param groups            nhóm của rubric theo thứ tự hiển thị
     * @param criteriaByGroupId tiêu chí theo id nhóm
     */
    public static Optional<String> applyBlockedReason(List<EvaluationCriteriaGroup> groups,
                                                      Map<Long, List<EvaluationCriteria>> criteriaByGroupId) {
        if (groups == null || groups.isEmpty()) {
            return Optional.of("Rubric chưa có nhóm tiêu chí nào");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (EvaluationCriteriaGroup group : groups) {
            List<EvaluationCriteria> criteria = criteriaByGroupId == null
                    ? List.of()
                    : criteriaByGroupId.getOrDefault(group.getId(), List.of());
            if (criteria.isEmpty()) {
                return Optional.of("Nhóm \"" + group.getName() + "\" chưa có tiêu chí");
            }
            total = total.add(sumCriteriaWeights(criteria));
        }
        if (total.compareTo(REQUIRED_TOTAL_WEIGHT) != 0) {
            return Optional.of("Tổng trọng số hiện là " + formatPercent(total) + ", cần đúng 100%");
        }
        return Optional.empty();
    }

    /**
     * Lý do cây trong request lưu rubric (A5) chưa đủ điều kiện áp dụng, cùng 3 điều kiện với applyBlockedReason:
     * có ít nhất 1 nhóm, nhóm nào cũng có tiêu chí, tổng trọng số đúng 100%. Optional rỗng nghĩa là hợp lệ.
     * Dùng cho rubric Sắp áp dụng: sửa xong vẫn phải đủ điều kiện, vì tới ngày áp dụng rubric tự thành Đang áp dụng.
     */
    public static Optional<String> requestBlockedReason(List<EvaluationCriteriaGroupRequest> groups) {
        if (groups == null || groups.isEmpty()) {
            return Optional.of("Rubric chưa có nhóm tiêu chí nào");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (EvaluationCriteriaGroupRequest group : groups) {
            List<EvaluationCriteriaRequest> criteria = group.getCriteria() == null ? List.of() : group.getCriteria();
            if (criteria.isEmpty()) {
                return Optional.of("Nhóm \"" + group.getName() + "\" chưa có tiêu chí");
            }
            total = total.add(sumWeights(criteria.stream().map(EvaluationCriteriaRequest::getWeight).toList()));
        }
        if (total.compareTo(REQUIRED_TOTAL_WEIGHT) != 0) {
            return Optional.of("Tổng trọng số hiện là " + formatPercent(total) + ", cần đúng 100%");
        }
        return Optional.empty();
    }

    /**
     * Kiểm tra cấu trúc request lưu rubric (A5) mà Bean Validation không bắt được:
     * phần tử null trong danh sách, publicId nhóm / tiêu chí bị lặp.
     * Vi phạm -> EVALUATION_TREE_ITEM_INVALID.
     */
    public static void validateTreeRequest(List<EvaluationCriteriaGroupRequest> groups) {
        if (groups == null) {
            return;
        }
        List<UUID> groupIds = new ArrayList<>();
        List<UUID> criteriaIds = new ArrayList<>();
        for (EvaluationCriteriaGroupRequest group : groups) {
            if (group == null) {
                throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
            }
            groupIds.add(group.getPublicId());
            if (group.getCriteria() == null) {
                continue;
            }
            for (EvaluationCriteriaRequest criteria : group.getCriteria()) {
                if (criteria == null) {
                    throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
                }
                criteriaIds.add(criteria.getPublicId());
            }
        }
        // publicId null là phần tử thêm mới, DuplicateUtils đã bỏ qua key null
        if (!DuplicateUtils.findDuplicateIndexes(groupIds).isEmpty()
                || !DuplicateUtils.findDuplicateIndexes(criteriaIds).isEmpty()) {
            throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
        }
    }

    // VD 90.00 -> "90%", 99.50 -> "99.5%"
    public static String formatPercent(BigDecimal value) {
        BigDecimal normalized = value == null ? BigDecimal.ZERO : value.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        return normalized.toPlainString() + "%";
    }
}
