package com.example.tlu_gpms_system.features.report.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportHistoryResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ThesisReportMapping {

    default ThesisProgressReportResponse toProgressReportResponse(ThesisProgressReport progressReport) {
        if (progressReport == null) {
            return null;
        }

        ThesisTopic topic = progressReport.getThesisTopic();
        Teacher supervisor = progressReport.getSupervisor();

        return ThesisProgressReportResponse.builder()
                .publicId(progressReport.getPublicId())
                .topicPublicId(topic != null ? topic.getPublicId() : null)
                .supervisorPublicId(supervisor != null ? supervisor.getPublicId() : null)
                .supervisorName(formatFullName(supervisor != null ? supervisor.getAccount() : null))
                .progressFile(progressReport.getProgressFile())
                .supervisorNote(progressReport.getSupervisorNote())
                .submittedAt(progressReport.getSubmittedAt())
                .build();
    }

    default ThesisFinalReportHistoryResponse toHistoryResponse(ThesisFinalReportHistory history) {
        if (history == null) {
            return null;
        }

        return ThesisFinalReportHistoryResponse.builder()
                .publicId(history.getPublicId())
                .finalHistoryFile(history.getFinalHistoryFile())
                .plagiarismRate(history.getPlagiarismRate())
                .plagiarismHistoryFile(history.getPlagiarismHistoryFile())
                .status(history.getStatus())
                .statusDescription(history.getStatus() != null ? history.getStatus().getDescription() : null)
                .supervisorFeedback(history.getSupervisorFeedback())
                .submittedAt(history.getSubmittedAt())
                .reviewedAt(history.getReviewedAt())
                .build();
    }

    default ThesisFinalReportResponse toResponse(
            ThesisFinalReport report,
            ThesisProgressReportResponse progressReport,
            List<ThesisFinalReportHistoryResponse> histories,
            boolean canSubmitProgressReport,
            boolean canReview
    ) {
        return toResponse(report, progressReport, histories, canSubmitProgressReport, canReview, null);
    }

    default ThesisFinalReportResponse toResponse(
            ThesisFinalReport report,
            ThesisProgressReportResponse progressReport,
            List<ThesisFinalReportHistoryResponse> histories,
            boolean canSubmitProgressReport,
            boolean canReview,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (report == null) {
            return null;
        }

        ThesisFinalReportResponse.ThesisFinalReportResponseBuilder builder = ThesisFinalReportResponse.builder()
                .publicId(report.getPublicId())
                .finalReportFile(report.getFinalReportFile())
                .plagiarismRate(report.getPlagiarismRate())
                .plagiarismFile(report.getPlagiarismFile())
                .supervisorFeedback(report.getSupervisorFeedback())
                .status(report.getStatus())
                .statusDescription(report.getStatus() != null ? report.getStatus().getDescription() : null)
                .submittedAt(report.getSubmittedAt())
                .reviewedAt(report.getReviewedAt())
                .progressReport(progressReport)
                .canSubmitProgressReport(canSubmitProgressReport)
                .canReview(canReview)
                .histories(histories);

        applyTopicFields(builder, report.getThesisTopic());
        applyDeadlineFields(builder, deadline);
        return builder.build();
    }

    default ThesisFinalReportResponse toResponseFromTopic(
            ThesisTopic topic,
            ThesisProgressReportResponse progressReport,
            boolean canSubmitProgressReport,
            boolean canReview,
            OutlineDeadlineHelper.DeadlineSnapshot deadline
    ) {
        if (topic == null && deadline == null) {
            return null;
        }

        ThesisFinalReportResponse.ThesisFinalReportResponseBuilder builder = ThesisFinalReportResponse.builder()
                .progressReport(progressReport)
                .canSubmitProgressReport(canSubmitProgressReport)
                .canReview(canReview)
                .histories(List.of());

        applyTopicFields(builder, topic);
        applyDeadlineFields(builder, deadline);
        return builder.build();
    }

    private void applyTopicFields(
            ThesisFinalReportResponse.ThesisFinalReportResponseBuilder builder,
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
            ThesisFinalReportResponse.ThesisFinalReportResponseBuilder builder,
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

