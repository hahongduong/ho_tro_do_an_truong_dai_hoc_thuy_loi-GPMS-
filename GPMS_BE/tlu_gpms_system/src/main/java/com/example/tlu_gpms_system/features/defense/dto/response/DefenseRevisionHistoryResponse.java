package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một lần sinh viên nộp bản sửa báo cáo sau bảo vệ.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseRevisionHistoryResponse {

    UUID historyPublicId;
    String revisedReportFile;
    String revisedReportFileName;
    String explanationFile;
    String explanationFileName;
    String studentNote;
    RevisionStatus status;
    LocalDateTime submittedAt;
    String reviewerName;
    LocalDateTime reviewedAt;
    String reviewNote;
}
