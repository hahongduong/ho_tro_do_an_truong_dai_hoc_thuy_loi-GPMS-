package com.example.tlu_gpms_system.features.report.dto.response;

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
public class ThesisProgressReportResponse {

    UUID publicId;
    UUID topicPublicId;

    UUID supervisorPublicId;
    String supervisorName;

    String progressFile;
    String supervisorNote;
    LocalDateTime submittedAt;
}

