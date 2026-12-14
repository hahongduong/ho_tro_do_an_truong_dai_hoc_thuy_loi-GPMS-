package com.example.tlu_gpms_system.features.outline.dto.response;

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
public class StudentTopicOverviewResponse {

    UUID topicPublicId;
    String officialName;
    String provisionalName;

    String currentStage;
    String currentStageDescription;

    String status;
    String disqualificationReason;

    UUID lecturerPublicId;
    String lecturerName;

    UUID coLecturerPublicId;
    String coLecturerName;

    String deadlineName;
    LocalDateTime deadlineStartDate;
    LocalDateTime deadlineEndDate;
    Boolean deadlineActive;
    String deadlineStatus;

    List<TopicTitleHistoryResponse> histories;
}

