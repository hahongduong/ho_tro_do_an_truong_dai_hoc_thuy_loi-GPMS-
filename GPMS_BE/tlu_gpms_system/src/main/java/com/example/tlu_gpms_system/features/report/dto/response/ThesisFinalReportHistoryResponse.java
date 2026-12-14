package com.example.tlu_gpms_system.features.report.dto.response;

import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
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
public class ThesisFinalReportHistoryResponse {

    UUID publicId;
    String finalHistoryFile;
    Double plagiarismRate;
    String plagiarismHistoryFile;

    FinalReportStatus status;
    String statusDescription;

    String supervisorFeedback;
    LocalDateTime submittedAt;
    LocalDateTime reviewedAt;
}

