package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Điểm của 1 tiêu chí trên phiếu chấm.
 * score = null: bỏ trống tiêu chí (chỉ hợp lệ khi lưu nháp).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CriteriaScoreRequest {

    @NotNull(message = "EVALUATION_CRITERIA_ID_NULL")
    UUID criteriaPublicId;

    BigDecimal score;
}
