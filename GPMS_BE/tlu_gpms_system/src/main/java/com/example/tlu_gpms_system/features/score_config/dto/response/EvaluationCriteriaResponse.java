package com.example.tlu_gpms_system.features.score_config.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteriaResponse {

    UUID publicId;
    Integer displayOrder;
    String name;

    // Trọng số phần trăm (VD 15.00)
    BigDecimal weight;

    // Điểm tối đa hiển thị = weight * 10 / 100 (VD 1.5), không lưu DB
    BigDecimal maxScore;
}
