package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Một nhóm tiêu chí trên phiếu chấm. weight = tổng trọng số các tiêu chí trong nhóm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheetGroupResponse {
    UUID publicId;
    String name;
    Integer displayOrder;
    BigDecimal weight;
    List<EvaluationSheetCriteriaResponse> criteria;
}
