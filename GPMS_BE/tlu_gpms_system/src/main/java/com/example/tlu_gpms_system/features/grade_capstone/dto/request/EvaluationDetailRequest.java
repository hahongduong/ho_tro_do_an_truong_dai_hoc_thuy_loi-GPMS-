package com.example.tlu_gpms_system.features.grade_capstone.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Điểm của một tiêu chí trên phiếu chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationDetailRequest {

    // publicId của tiêu chí (phải thuộc rubric của phiếu)
    @NotNull(message = "EVALUATION_CRITERIA_ID_REQUIRED")
    UUID criteriaId;

    // Điểm thang 0 - 10, tối đa 1 chữ số thập phân; null = chưa chấm
    @DecimalMin(value = "0.0", message = "EVALUATION_SCORE_INVALID")
    @DecimalMax(value = "10.0", message = "EVALUATION_SCORE_INVALID")
    @Digits(integer = 2, fraction = 1, message = "EVALUATION_SCORE_INVALID")
    BigDecimal score;
}
