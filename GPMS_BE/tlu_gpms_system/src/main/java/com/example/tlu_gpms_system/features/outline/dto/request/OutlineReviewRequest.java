package com.example.tlu_gpms_system.features.outline.dto.request;

import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OutlineReviewRequest {

    @NotNull(message = "OUTLINE_DECISION_NULL")
    OutlineStatus decision;

    @NotBlank(message = "OUTLINE_FEEDBACK_EMPTY")
    @Size(max = 500, message = "OUTLINE_FEEDBACK_TOO_LONG")
    String feedback;
}

