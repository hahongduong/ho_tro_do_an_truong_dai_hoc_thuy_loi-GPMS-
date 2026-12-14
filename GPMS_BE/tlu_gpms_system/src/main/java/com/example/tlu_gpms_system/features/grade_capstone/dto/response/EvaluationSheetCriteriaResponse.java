package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Một tiêu chí trên phiếu chấm kèm điểm đã chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheetCriteriaResponse {
    UUID publicId;
    String name;
    Integer displayOrder;
    BigDecimal weight;
    // Điểm đóng góp tối đa vào thang 10 = weight / 10
    BigDecimal maxScore;
    // null = chưa chấm
    BigDecimal score;
}
