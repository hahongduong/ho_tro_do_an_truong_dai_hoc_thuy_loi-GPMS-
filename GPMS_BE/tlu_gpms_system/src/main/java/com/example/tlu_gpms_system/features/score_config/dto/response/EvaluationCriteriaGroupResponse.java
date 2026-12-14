package com.example.tlu_gpms_system.features.score_config.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteriaGroupResponse {

    UUID publicId;
    Integer displayOrder;
    String name;

    // Tổng trọng số / điểm tối đa của nhóm, tính từ tiêu chí con
    BigDecimal totalWeight;
    BigDecimal maxScore;

    @Builder.Default
    List<EvaluationCriteriaResponse> criteria = new ArrayList<>();
}
