package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RegistrationOverviewResponse {

    UUID semesterPublicId;
    String mentorName;
    String coMentorName;
    String topicName;
    String deadlineName;
    LocalDateTime deadlineStartDate;
    LocalDateTime deadlineEndDate;
    Boolean deadlineActive;
    String deadlineStatus;
    Boolean isAssignmentLocked;

    public UUID semesterPublicId() {
        return semesterPublicId;
    }

    public String mentorName() {
        return mentorName;
    }

    public String coMentorName() {
        return coMentorName;
    }

    public String topicName() {
        return topicName;
    }

    public String deadlineName() {
        return deadlineName;
    }

    public LocalDateTime deadlineStartDate() {
        return deadlineStartDate;
    }

    public LocalDateTime deadlineEndDate() {
        return deadlineEndDate;
    }

    public Boolean deadlineActive() {
        return deadlineActive;
    }

    public String deadlineStatus() {
        return deadlineStatus;
    }

    public Boolean isAssignmentLocked() {
        return isAssignmentLocked;
    }
}
