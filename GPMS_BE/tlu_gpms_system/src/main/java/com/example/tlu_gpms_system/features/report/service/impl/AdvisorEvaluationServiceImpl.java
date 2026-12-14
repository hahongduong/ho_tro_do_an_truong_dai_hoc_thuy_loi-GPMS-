package com.example.tlu_gpms_system.features.report.service.impl;

import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import org.springframework.transaction.annotation.Isolation;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.report.dto.request.AdvisorEvaluationRequest;
import com.example.tlu_gpms_system.features.report.dto.response.AdvisorEvaluationResponse;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
import com.example.tlu_gpms_system.features.report.service.AdvisorEvaluationService;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.AdvisorGradingRules;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * GVHD chính chấm phiếu hướng dẫn (ADVISOR) – nguồn điểm GVHD cho Bước 14 (inter_3.md Pha 1b).
 *
 * Quy ước nghiệp vụ đã chốt:
 * - Chỉ GVHD chính (thesisTopic.lecturer) chấm, mỗi đề tài 1 phiếu; đồng GVHD không chấm.
 * - Chấm / sửa / nộp lại trong mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI (cùng hạn nộp Phiếu theo dõi tiến độ):
 *   startDate <= now <= endDate và mốc chưa COMPLETED.
 * - Đề tài đang thực hiện, từ STAGE_3_OUTLINE_APPROVED đến trước khi hoàn tất bảo vệ.
 * - Nộp: advisorScore = round1(tổng phiếu). Phiếu đã nộp chỉ được nộp lại, không lưu nháp đè.
 *   Sau mỗi lần lưu xét lại điểm bảo vệ (Pha 1b) nếu sinh viên đã được gán Hội đồng.
 */
@Service
@RequiredArgsConstructor
public class AdvisorEvaluationServiceImpl implements AdvisorEvaluationService {

    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER')";

    private final ThesisTopicService thesisTopicService;
    private final EvaluationSheetManageService evaluationSheetService;
    private final DeadlineCheckService deadlineCheckService;
    private final SemesterService semesterService;
    private final AccountQueryService accountQueryService;
    private final AuthenticationService authenticationService;
    private final DefenseEvaluationService defenseEvaluationService;
    private final DefenseLockService defenseLockService;
    private final ThesisProgressReportRepository progressReportRepository;

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public List<AdvisorEvaluationResponse> getMyAdvisorEvaluations(UUID semesterPublicId) {
        Teacher me = currentTeacher();
        Semester semester = resolveSemester(semesterPublicId);

        List<ThesisTopic> topics = thesisTopicService.getTopicsForSupervisorInSemester(me.getId(), semester.getPublicId()).stream()
                .filter(t -> AdvisorGradingRules.isAdvisor(t, me))
                .toList();
        if (topics.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> topicIds = topics.stream().map(ThesisTopic::getId).toList();
        Map<Long, EvaluationSheet> sheetByTopic = evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.ADVISOR).stream()
                .filter(s -> s.getEvaluator().getId().equals(me.getId()))
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));
        Map<Long, ThesisScore> scoreByTopic = evaluationSheetService.findThesisScores(topicIds).stream()
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));
        SemesterDeadline deadline = deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(semester.getId()).orElse(null);
        Map<Long, ThesisProgressReport> progressByTopic = progressReportRepository.findAllByThesisTopicIdIn(topicIds).stream()
                .collect(Collectors.toMap(p -> p.getThesisTopic().getId(), Function.identity()));

        return topics.stream()
                .map(t -> toResponse(t, sheetByTopic.get(t.getId()), scoreByTopic.get(t.getId()), deadline,
                        progressByTopic.get(t.getId())).build())
                .toList();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public AdvisorEvaluationResponse getAdvisorEvaluation(UUID topicPublicId) {
        ThesisTopic topic = findTopic(topicPublicId);
        Teacher me = currentTeacher();
        requireAdvisor(topic, me);
        EvaluationTemplate template = requireAdvisorTemplate(topic);

        EvaluationSheet sheet = evaluationSheetService.findSheet(topic.getId(), me.getId(), EvaluationType.ADVISOR).orElse(null);
        ThesisScore score = evaluationSheetService.findThesisScore(topic.getId()).orElse(null);
        SemesterDeadline deadline = deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(topic.getSemester().getId()).orElse(null);

        ThesisProgressReport progress = progressReportRepository.findByThesisTopicId(topic.getId()).orElse(null);

        return toResponse(topic, sheet, score, deadline, progress)
                .sheet(evaluationSheetService.getSheetDetail(template, sheet))
                .build();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveAdvisorEvaluation(UUID topicPublicId, AdvisorEvaluationRequest req) {
        defenseLockService.lockAssignmentByTopic(topicPublicId);
        ThesisTopic topic = findTopic(topicPublicId);
        Teacher me = currentTeacher();
        requireAdvisor(topic, me);
        if (!isGradable(topic)) {
            throw new AppException(ErrorCode.ADVISOR_EVALUATION_NOT_ALLOWED);
        }

        SemesterDeadline deadline = deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(topic.getSemester().getId())
                .orElse(null);
        if (deadline == null || deadline.getStartDate() == null || deadline.getEndDate() == null) {
            throw new AppException(ErrorCode.REPORT_DEADLINE_NOT_FOUND);
        }
        // Trong mốc nộp báo cáo, hoặc trong buổi bảo vệ (mốc tổ chức Hội đồng, bảo vệ chưa hoàn tất) để sửa khi điểm bị lệch
        if (!isWindowOpen(deadline, LocalDateTime.now()) && !isDefenseWindowOpen(topic)) {
            throw new AppException(ErrorCode.ADVISOR_EVALUATION_DEADLINE_CLOSED);
        }
        EvaluationTemplate template = requireAdvisorTemplate(topic);

        EvaluationSheet sheet = evaluationSheetService.saveSheet(
                topic, me, template, req.getCriteriaScores(), req.getGeneralComment(), req.isSubmit());

        // Điểm Hướng dẫn = round1(TB phiếu đã nộp của mọi GVHD: chính + đồng hướng dẫn); còn GVHD chưa nộp thì chưa có điểm
        evaluationSheetService.updateAdvisorScore(topic, AdvisorGradingRules.advisorScore(topic,
                evaluationSheetService.findSheetsByTopicIds(List.of(topic.getId()), EvaluationType.ADVISOR)));

        // Bước 14 – Pha 1b: xét lại điểm bảo vệ nếu sinh viên đã được gán Hội đồng và chưa hoàn tất
        defenseEvaluationService.recalculateByTopicId(topic.getId());
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    private AdvisorEvaluationResponse.AdvisorEvaluationResponseBuilder toResponse(
            ThesisTopic topic, EvaluationSheet sheet, ThesisScore score, SemesterDeadline deadline,
            ThesisProgressReport progress) {
        return AdvisorEvaluationResponse.builder()
                .topicPublicId(topic.getPublicId())
                .studentCode(topic.getStudent() != null ? topic.getStudent().getStudentCode() : null)
                .studentName(topic.getStudent() != null ? fullName(topic.getStudent().getAccount()) : null)
                .className(topic.getStudent() != null ? topic.getStudent().getClassName() : null)
                .topicName(topic.getName())
                .currentStage(topic.getCurrentStage())
                .topicStatus(topic.getStatus())
                .progressFileUrl(progress != null ? progress.getProgressFile() : null)
                .progressSubmittedAt(progress != null ? progress.getSubmittedAt() : null)
                .progressNote(progress != null ? progress.getSupervisorNote() : null)
                .sheetStatus(sheet != null ? sheet.getStatus() : null)
                .advisorScore(score != null ? score.getAdvisorScore() : null)
                .gradingStartAt(deadline != null ? deadline.getStartDate() : null)
                .gradingEndAt(deadline != null ? deadline.getEndDate() : null)
                .gradingOpen((deadline != null && deadline.getStartDate() != null && deadline.getEndDate() != null
                        && isWindowOpen(deadline, LocalDateTime.now())) || isDefenseWindowOpen(topic))
                .editable(isGradable(topic));
    }

    // Đề tài đang thực hiện, từ GĐ3 (đã duyệt đề cương) đến trước khi hoàn tất bảo vệ
    private boolean isGradable(ThesisTopic topic) {
        return (topic.getStatus() == TopicStatus.IN_PROGRESS || topic.getStatus() == TopicStatus.OFFICIAL)
                && topic.getCurrentStage().compareTo(ThesisStage.STAGE_3_OUTLINE_APPROVED) >= 0
                && topic.getCurrentStage().compareTo(ThesisStage.STAGE_6_DEFENSE_COMPLETED) < 0;
    }

    // Cùng quy tắc với nộp Phiếu theo dõi tiến độ: startDate <= now <= endDate, mốc chưa COMPLETED
    private boolean isWindowOpen(SemesterDeadline deadline, LocalDateTime now) {
        return !now.isBefore(deadline.getStartDate())
                && !now.isAfter(deadline.getEndDate())
                && deadline.getStatus() != DeadlineStatus.COMPLETED;
    }

    private EvaluationTemplate requireAdvisorTemplate(ThesisTopic topic) {
        EvaluationTemplate template = topic.getSemester().getAdvisorTemplate();
        if (template == null) {
            throw new AppException(ErrorCode.ADVISOR_TEMPLATE_NOT_CONFIGURED);
        }
        return template;
    }

    // GVHD chính hoặc GV đồng hướng dẫn: mỗi người chấm phiếu hướng dẫn của riêng mình
    private void requireAdvisor(ThesisTopic topic, Teacher me) {
        if (!AdvisorGradingRules.isAdvisor(topic, me)) {
            throw new AppException(ErrorCode.NOT_MAIN_SUPERVISOR);
        }
    }

    // Mốc tổ chức Hội đồng bảo vệ (chung cả khoa) của học kỳ đang mở
    private boolean isDefenseWindowOpen(ThesisTopic topic) {
        return deadlineCheckService.isToChucHoiDongBaoVeOpen(topic.getSemester().getId());
    }

    private ThesisTopic findTopic(UUID topicPublicId) {
        return thesisTopicService.getTopicByPublicId(topicPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));
    }

    private Semester resolveSemester(UUID semesterPublicId) {
        if (semesterPublicId != null) {
            return semesterService.getSemesterEntity(semesterPublicId);
        }
        List<Semester> ongoing = semesterService.findOngoingSemesterEntities();
        if (ongoing.isEmpty()) {
            throw new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        }
        return ongoing.get(0);
    }

    private Teacher currentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }
}
