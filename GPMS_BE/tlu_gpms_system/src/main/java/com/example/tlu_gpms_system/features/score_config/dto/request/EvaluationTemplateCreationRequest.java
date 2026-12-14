package com.example.tlu_gpms_system.features.score_config.dto.request;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

// Tạo rubric Nháp trống (A3)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateCreationRequest {

    @NotNull(message = "EVALUATION_TYPE_NULL")
    EvaluationType type;

    @NotBlank(message = "EVALUATION_TEMPLATE_NAME_EMPTY")
    @Size(max = 255, message = "EVALUATION_TEMPLATE_NAME_TOO_LONG")
    String name;
}
