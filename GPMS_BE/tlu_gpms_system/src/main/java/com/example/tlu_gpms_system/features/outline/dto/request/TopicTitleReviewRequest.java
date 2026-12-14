package com.example.tlu_gpms_system.features.outline.dto.request;

import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TopicTitleReviewRequest {

    @NotNull(message = "TOPIC_TITLE_DECISION_NULL")
    TopicTitleChangeStatus decision;
}

