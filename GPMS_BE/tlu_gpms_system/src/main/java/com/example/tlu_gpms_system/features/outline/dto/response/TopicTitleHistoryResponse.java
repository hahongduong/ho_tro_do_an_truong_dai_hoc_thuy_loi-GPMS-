package com.example.tlu_gpms_system.features.outline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TopicTitleHistoryResponse {

    UUID publicId;
    UUID topicPublicId;

    UUID studentPublicId;
    String studentCode;
    String studentName;

    String oldName;
    String newName;

    String status;
    String statusDescription;

    LocalDateTime requestedAt;
    LocalDateTime reviewedAt;

    UUID reviewerPublicId;
    String reviewerName;

    Boolean canReview;
}

