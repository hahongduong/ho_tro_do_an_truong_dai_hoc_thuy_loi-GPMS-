package com.example.tlu_gpms_system.features.outline.dto.response;

import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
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
public class ThesisOutlineHistoryResponse {

    UUID publicId;
    String outlineHistoryFile;
    String submissionNote;

    OutlineStatus status;
    String statusDescription;

    LocalDateTime submittedAt;

    UUID reviewerPublicId;
    String reviewerName;
    String reviewFeedback;
    String advisorFeedback;
    LocalDateTime reviewedAt;
}

