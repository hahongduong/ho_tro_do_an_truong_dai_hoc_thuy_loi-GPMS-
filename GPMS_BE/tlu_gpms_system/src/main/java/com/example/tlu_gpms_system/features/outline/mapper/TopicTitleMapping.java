package com.example.tlu_gpms_system.features.outline.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface TopicTitleMapping {

    default TopicTitleHistoryResponse toResponse(TopicTitleHistory history, Boolean canReview) {
        if (history == null) {
            return null;
        }

        ThesisTopic topic = history.getThesisTopic();
        Student student = topic != null ? topic.getStudent() : null;
        Account studentAccount = student != null ? student.getAccount() : null;
        Teacher reviewer = history.getReviewer();
        Account reviewerAccount = reviewer != null ? reviewer.getAccount() : null;

        return TopicTitleHistoryResponse.builder()
                .publicId(history.getPublicId())
                .topicPublicId(topic != null ? topic.getPublicId() : null)
                .studentPublicId(student != null ? student.getPublicId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(formatFullName(studentAccount))
                .oldName(history.getOldName())
                .newName(history.getNewName())
                .status(history.getStatus() != null ? history.getStatus().name() : null)
                .statusDescription(history.getStatus() != null ? history.getStatus().getDescription() : null)
                .requestedAt(history.getRequestedAt())
                .reviewedAt(history.getReviewedAt())
                .reviewerPublicId(reviewer != null ? reviewer.getPublicId() : null)
                .reviewerName(formatFullName(reviewerAccount))
                .canReview(canReview)
                .build();
    }

    default StudentTopicOverviewResponse toOverviewResponse(ThesisTopic topic, List<TopicTitleHistoryResponse> histories) {
        return toOverviewResponse(topic, histories, null);
    }

    default StudentTopicOverviewResponse toOverviewResponse(
            ThesisTopic topic,
            List<TopicTitleHistoryResponse> histories,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (topic == null && deadline == null) {
            return null;
        }

        StudentTopicOverviewResponse.StudentTopicOverviewResponseBuilder builder = StudentTopicOverviewResponse.builder()
                .histories(histories != null ? histories : List.of());

        if (topic != null) {
            Teacher lecturer = topic.getLecturer();
            Teacher coLecturer = topic.getCoLecturer();
            String provisionalName = topic.getAdvisorRegistration() != null
                    ? topic.getAdvisorRegistration().getTopicName()
                    : null;

            builder.topicPublicId(topic.getPublicId())
                    .officialName(topic.getName())
                    .provisionalName(provisionalName)
                    .currentStage(topic.getCurrentStage() != null ? topic.getCurrentStage().name() : null)
                    .currentStageDescription(topic.getCurrentStage() != null ? topic.getCurrentStage().getDescription() : null)
                    .status(topic.getStatus() != null ? topic.getStatus().name() : null)
                    .disqualificationReason(topic.getDisqualificationReason())
                    .lecturerPublicId(lecturer != null ? lecturer.getPublicId() : null)
                    .lecturerName(formatFullName(lecturer != null ? lecturer.getAccount() : null))
                    .coLecturerPublicId(coLecturer != null ? coLecturer.getPublicId() : null)
                    .coLecturerName(formatFullName(coLecturer != null ? coLecturer.getAccount() : null));
        }

        if (deadline != null) {
            builder.deadlineName(deadline.deadlineName())
                    .deadlineStartDate(deadline.deadlineStartDate())
                    .deadlineEndDate(deadline.deadlineEndDate())
                    .deadlineActive(deadline.deadlineActive())
                    .deadlineStatus(deadline.deadlineStatus());
        }

        return builder.build();
    }

    default String formatFullName(Account account) {
        if (account == null) {
            return null;
        }
        String first = account.getFirstName() == null ? "" : account.getFirstName().trim();
        String last = account.getLastName() == null ? "" : account.getLastName().trim();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? null : full;
    }
}

