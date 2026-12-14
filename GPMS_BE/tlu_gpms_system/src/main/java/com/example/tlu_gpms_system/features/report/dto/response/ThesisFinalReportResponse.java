package com.example.tlu_gpms_system.features.report.dto.response;

import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisFinalReportResponse {

    UUID publicId;
    UUID topicPublicId;
    String topicName;
    ThesisStage currentStage;
    TopicStatus topicStatus;
    String disqualificationReason;

    UUID studentPublicId;
    String studentCode;
    String studentName;

    UUID lecturerPublicId;
    String lecturerName;
    UUID coLecturerPublicId;
    String coLecturerName;

    String finalReportFile;
    Double plagiarismRate;
    String plagiarismFile;
    String supervisorFeedback;
    FinalReportStatus status;
    String statusDescription;
    LocalDateTime submittedAt;
    LocalDateTime reviewedAt;

    ThesisProgressReportResponse progressReport;

    boolean canSubmitProgressReport;
    boolean canReview;

    String deadlineName;
    LocalDateTime deadlineStartDate;
    LocalDateTime deadlineEndDate;
    Boolean deadlineActive;
    String deadlineStatus;

    List<ThesisFinalReportHistoryResponse> histories;
}

