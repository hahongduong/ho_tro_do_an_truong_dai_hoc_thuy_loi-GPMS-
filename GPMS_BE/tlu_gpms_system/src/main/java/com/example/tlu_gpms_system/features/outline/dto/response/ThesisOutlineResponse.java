package com.example.tlu_gpms_system.features.outline.dto.response;

import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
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
public class ThesisOutlineResponse {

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

    UUID reviewerPublicId;
    String reviewerName;

    String title;
    String outlineFile;
    OutlineStatus status;
    String statusDescription;
    String reviewFeedback;
    String advisorFeedback;
    LocalDateTime submittedAt;
    LocalDateTime reviewedAt;

    boolean canReview;
    boolean canWriteAdvisorFeedback;

    String deadlineName;
    LocalDateTime deadlineStartDate;
    LocalDateTime deadlineEndDate;
    Boolean deadlineActive;
    String deadlineStatus;

    List<ThesisOutlineHistoryResponse> histories;
}

