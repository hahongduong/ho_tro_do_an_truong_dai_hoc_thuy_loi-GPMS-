package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

// Tiêu chí trong request lưu rubric: có publicId = sửa tiêu chí cũ, publicId null = thêm tiêu chí mới
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteriaRequest {

    UUID publicId;

    @NotBlank(message = "EVALUATION_CRITERIA_NAME_EMPTY")
    @Size(max = 500, message = "EVALUATION_CRITERIA_NAME_TOO_LONG")
    String name;

    // Trọng số phần trăm, khớp cột DECIMAL(5,2): lớn hơn 0, tối đa 100, tối đa 2 chữ số thập phân
    @NotNull(message = "EVALUATION_CRITERIA_WEIGHT_NULL")
    @DecimalMin(value = "0", inclusive = false, message = "EVALUATION_CRITERIA_WEIGHT_INVALID")
    @DecimalMax(value = "100", message = "EVALUATION_CRITERIA_WEIGHT_INVALID")
    @Digits(integer = 3, fraction = 2, message = "EVALUATION_CRITERIA_WEIGHT_INVALID")
    BigDecimal weight;
}
