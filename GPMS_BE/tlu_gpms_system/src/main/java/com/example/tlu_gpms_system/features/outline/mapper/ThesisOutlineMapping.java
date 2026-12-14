package com.example.tlu_gpms_system.features.outline.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineHistoryResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ThesisOutlineMapping {

    default ThesisOutlineHistoryResponse toHistoryResponse(ThesisOutlineHistory history) {
        if (history == null) {
            return null;
        }

        Teacher reviewer = history.getReviewer();
        Account reviewerAccount = reviewer != null ? reviewer.getAccount() : null;

        return ThesisOutlineHistoryResponse.builder()
                .publicId(history.getPublicId())
                .outlineHistoryFile(history.getOutlineHistoryFile())
                .submissionNote(history.getSubmissionNote())
                .status(history.getStatus())
                .statusDescription(history.getStatus() != null ? history.getStatus().getDescription() : null)
                .submittedAt(history.getSubmittedAt())
                .reviewerPublicId(reviewer != null ? reviewer.getPublicId() : null)
                .reviewerName(formatFullName(reviewerAccount))
                .reviewFeedback(history.getReviewFeedback())
                .advisorFeedback(history.getAdvisorFeedback())
                .reviewedAt(history.getReviewedAt())
                .build();
    }

    default ThesisOutlineResponse toResponse(
            ThesisOutline outline,
            List<ThesisOutlineHistoryResponse> histories,
            boolean canReview,
            boolean canWriteAdvisorFeedback
    ) {
        return toResponse(outline, histories, canReview, canWriteAdvisorFeedback, null);
    }

    default ThesisOutlineResponse toResponse(
            ThesisOutline outline,
            List<ThesisOutlineHistoryResponse> histories,
            boolean canReview,
            boolean canWriteAdvisorFeedback,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (outline == null) {
            return null;
        }

        Teacher reviewer = outline.getReviewer();
        ThesisOutlineResponse.ThesisOutlineResponseBuilder builder = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .reviewerPublicId(reviewer != null ? reviewer.getPublicId() : null)
                .reviewerName(formatFullName(reviewer != null ? reviewer.getAccount() : null))
                .title(outline.getTitle())
                .outlineFile(outline.getOutlineFile())
                .status(outline.getStatus())
                .statusDescription(outline.getStatus() != null ? outline.getStatus().getDescription() : null)
                .reviewFeedback(outline.getReviewFeedback())
                .advisorFeedback(outline.getAdvisorFeedback())
                .submittedAt(outline.getSubmittedAt())
                .reviewedAt(outline.getReviewedAt())
                .canReview(canReview)
                .canWriteAdvisorFeedback(canWriteAdvisorFeedback)
                .histories(histories);

        applyTopicFields(builder, outline.getThesisTopic());
        applyDeadlineFields(builder, deadline);
        return builder.build();
    }

    default ThesisOutlineResponse toResponseFromTopicAndDeadline(
            ThesisTopic topic,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (topic == null && deadline == null) {
            return null;
        }

        ThesisOutlineResponse.ThesisOutlineResponseBuilder builder = ThesisOutlineResponse.builder()
                .canReview(false)
                .canWriteAdvisorFeedback(false)
                .histories(List.of());

        applyTopicFields(builder, topic);
        applyDeadlineFields(builder, deadline);
        return builder.build();
    }

    private void applyTopicFields(
            ThesisOutlineResponse.ThesisOutlineResponseBuilder builder,
            ThesisTopic topic
    ) {
        if (topic == null) {
            return;
        }

        Student student = topic.getStudent();
        Account studentAccount = student != null ? student.getAccount() : null;
        Teacher lecturer = topic.getLecturer();
        Teacher coLecturer = topic.getCoLecturer();

        builder.topicPublicId(topic.getPublicId())
                .topicName(topic.getName())
                .currentStage(topic.getCurrentStage())
                .topicStatus(topic.getStatus())
                .disqualificationReason(topic.getDisqualificationReason())
                .studentPublicId(student != null ? student.getPublicId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(formatFullName(studentAccount))
                .lecturerPublicId(lecturer != null ? lecturer.getPublicId() : null)
                .lecturerName(formatFullName(lecturer != null ? lecturer.getAccount() : null))
                .coLecturerPublicId(coLecturer != null ? coLecturer.getPublicId() : null)
                .coLecturerName(formatFullName(coLecturer != null ? coLecturer.getAccount() : null));
    }

    private void applyDeadlineFields(
            ThesisOutlineResponse.ThesisOutlineResponseBuilder builder,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (deadline == null) {
            return;
        }

        builder.deadlineName(deadline.deadlineName())
                .deadlineStartDate(deadline.deadlineStartDate())
                .deadlineEndDate(deadline.deadlineEndDate())
                .deadlineActive(deadline.deadlineActive())
                .deadlineStatus(deadline.deadlineStatus());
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

