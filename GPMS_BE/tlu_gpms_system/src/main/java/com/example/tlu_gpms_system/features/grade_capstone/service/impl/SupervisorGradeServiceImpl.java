package com.example.tlu_gpms_system.features.grade_capstone.service.impl;

import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import org.springframework.transaction.annotation.Isolation;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationDetailRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.SheetStatusSummaryResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.grade_capstone.enums.SheetDisplayStatus;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.grade_capstone.service.SupervisorGradeService;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.AdvisorGradingRules;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.EvaluationScoreCalculator;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.EvaluationSheetAssembler;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.event.EvaluationSheetChangedEvent;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupervisorGradeServiceImpl implements SupervisorGradeService {

    private static final EvaluationType SHEET_TYPE = EvaluationType.ADVISOR;
    private static final String DISQUALIFY_REASON_ADVISOR_SCORE =
            "Điểm hướng dẫn dưới " + ScoreConstants.PASS_SCORE + ", không đủ điều kiện tham gia phản biện";

    private final EvaluationSheetRepository evaluationSheetRepository;
    private final EvaluationDetailRepository evaluationDetailRepository;
    private final ThesisScoreService thesisScoreService;
    private final DefenseLockService defenseLockService;
    private final EvaluationSheetCommandService evaluationSheetCommandService;
    private final ThesisTopicService thesisTopicService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final EvaluationTemplateService evaluationTemplateService;
    private final AuthenticationService authenticationService;
    private final AccountQueryService accountQueryService;
    // Điểm Tổng kết theo QĐ1305 thuộc feature defense: chỉ gọi qua service
    private final DefenseEvaluationService defenseEvaluationService;
    private final ApplicationEventPublisher eventPublisher;

    // ===== C1 - Danh sách đề tài cần chấm =====

    @Override
    @PreAuthorize("hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public AdvisorGradeTopicListResponse getTopics(UUID semesterPublicId) {
        Teacher teacher = getCurrentTeacher();
        Semester semester = semesterPublicId != null
                ? semesterService.getSemesterEntity(semesterPublicId)
                : semesterService.findCurrentSemesterEntity()
                        .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_REQUIRED));
        LocalDateTime now = LocalDateTime.now();

        // Chỉ GVHD chính chấm phiếu hướng dẫn; GV đồng hướng dẫn không thấy đề tài ở màn này
        List<ThesisTopic> topics = thesisTopicService
                .getTopicsForSupervisorInSemester(teacher.getId(), semester.getPublicId())
                .stream()
                .filter(topic -> AdvisorGradingRules.isAdvisor(topic, teacher))
                .toList();

        // Mốc tổ chức hội đồng bảo vệ chung cả khoa: chỉ truy vấn một lần cho cả học kỳ (không có đề tài thì bỏ qua)
        SemesterDeadline councilDeadline = topics.isEmpty() ? null : deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(semester.getId())
                .orElse(null);
        EvaluationTemplate semesterTemplate = semester.getAdvisorTemplate();

        // Đề tài sinh viên đã nộp báo cáo final (điều kiện được chấm)
        Set<Long> reportedTopicIds = topics.isEmpty() ? Set.of() : new HashSet<>(evaluationSheetRepository
                .findTopicIdsWithSubmittedFinalReport(topics.stream().map(ThesisTopic::getId).toList()));

        // Phiếu ADVISOR của chính giảng viên trong các đề tài (mỗi GVHD 1 phiếu / đề tài)
        Map<Long, EvaluationSheet> sheetByTopicId = new HashMap<>();
        if (!topics.isEmpty()) {
            List<Long> topicIds = topics.stream().map(ThesisTopic::getId).toList();
            for (EvaluationSheet sheet : evaluationSheetRepository.findByThesisTopicIdInAndType(topicIds, SHEET_TYPE)) {
                if (sheet.getEvaluator() == null || !Objects.equals(sheet.getEvaluator().getId(), teacher.getId())) {
                    continue;
                }
                sheetByTopicId.put(sheet.getThesisTopic().getId(), sheet);
            }
        }

        // Số tiêu chí đã chấm của từng phiếu
        Map<Long, Integer> gradedBySheetId = new HashMap<>();
        if (!sheetByTopicId.isEmpty()) {
            List<Long> sheetIds = sheetByTopicId.values().stream().map(EvaluationSheet::getId).toList();
            for (Object[] row : evaluationDetailRepository.countBySheetIds(sheetIds)) {
                gradedBySheetId.put((Long) row[0], ((Number) row[1]).intValue());
            }
        }

        // Tổng số tiêu chí: rubric trên phiếu, chưa có phiếu thì rubric hướng dẫn của học kỳ
        Map<Long, Long> templateIdByTopicId = new HashMap<>();
        for (ThesisTopic topic : topics) {
            EvaluationSheet sheet = sheetByTopicId.get(topic.getId());
            Long templateId = sheet != null
                    ? sheet.getTemplate().getId()
                    : (semesterTemplate != null ? semesterTemplate.getId() : null);
            if (templateId != null) {
                templateIdByTopicId.put(topic.getId(), templateId);
            }
        }
        Map<Long, Integer> totalByTemplateId = templateIdByTopicId.isEmpty()
                ? Map.of()
                : evaluationTemplateService.countCriteriaByTemplateIds(new HashSet<>(templateIdByTopicId.values()));

        List<AdvisorGradeTopicResponse> items = new ArrayList<>();
        int notStarted = 0;
        int draft = 0;
        int submitted = 0;
        for (ThesisTopic topic : topics) {
            EvaluationSheet sheet = sheetByTopicId.get(topic.getId());
            Long templateId = templateIdByTopicId.get(topic.getId());
            AdvisorGradeTopicResponse item = toTopicItem(topic, sheet, templateId,
                    reportedTopicIds.contains(topic.getId()), gradedBySheetId, totalByTemplateId, councilDeadline, now);
            items.add(item);

            switch (item.getSheetStatus()) {
                case NOT_STARTED -> notStarted++;
                case DRAFT -> draft++;
                case SUBMITTED -> submitted++;
            }
        }
        items.sort(TOPIC_ITEM_ORDER);

        return AdvisorGradeTopicListResponse.builder()
                .semesterId(semester.getPublicId())
                .summary(SheetStatusSummaryResponse.builder()
                        .notStarted(notStarted)
                        .draft(draft)
                        .submitted(submitted)
                        .build())
                .items(items)
                .build();
    }

    // ===== C2 - Mở phiếu chấm =====

    @Override
    @PreAuthorize("hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public EvaluationSheetResponse openSheet(UUID topicPublicId) {
        Teacher teacher = getCurrentTeacher();
        ThesisTopic topic = thesisTopicService.getTopicByPublicId(topicPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));
        if (!AdvisorGradingRules.isAdvisor(topic, teacher)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // Đã có phiếu thì trả luôn, kể cả khi đã khóa chấm hoặc đề tài đổi trạng thái (FE hiển thị chế độ chỉ xem)
        Optional<EvaluationSheet> existing = evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorId(topic.getId(), SHEET_TYPE, teacher.getId());
        if (existing.isPresent()) {
            EvaluationSheet sheet = existing.get();
            checkEvaluator(sheet, teacher);
            return buildSheetResponse(sheet, topic, evaluationDetailRepository.findBySheetId(sheet.getId()));
        }

        // Chưa có phiếu: chỉ tạo khi đề tài đủ điều kiện, chưa khóa chấm và học kỳ đã có rubric hướng dẫn
        if (!AdvisorGradingRules.isTopicEligible(topic, hasSubmittedFinalReport(topic))) {
            throw new AppException(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        }
        checkNotLocked(topic);
        EvaluationTemplate template = topic.getSemester().getAdvisorTemplate();
        if (template == null) {
            throw new AppException(ErrorCode.SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED);
        }

        try {
            evaluationSheetCommandService.createSheet(topic, teacher, template, SHEET_TYPE);
        } catch (DataIntegrityViolationException e) {
            // Request khác (bấm 2 lần / 2 tab) đã tạo phiếu của giảng viên này trước: dùng lại phiếu đó
            log.debug("Phiếu hướng dẫn của giảng viên đã được tạo bởi request khác");
        }

        // Phiếu được commit ở transaction riêng: đọc có khóa để thấy bản mới nhất (vượt snapshot REPEATABLE READ)
        EvaluationSheet sheet = evaluationSheetRepository.findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(
                        topic.getId(), SHEET_TYPE, teacher.getId())
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND));
        checkEvaluator(sheet, teacher);
        return buildSheetResponse(sheet, topic, evaluationDetailRepository.findBySheetId(sheet.getId()));
    }

    // ===== C3 - Chi tiết phiếu =====

    @Override
    @PreAuthorize("hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public EvaluationSheetResponse getSheet(UUID sheetPublicId) {
        Teacher teacher = getCurrentTeacher();
        EvaluationSheet sheet = evaluationSheetRepository.findDetailByPublicId(sheetPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND));
        ThesisTopic topic = loadOwnedSheetTopic(sheet, teacher);
        return buildSheetResponse(sheet, topic, evaluationDetailRepository.findBySheetId(sheet.getId()));
    }

    // ===== C4 - Lưu nháp =====

    @Override
    @PreAuthorize("hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveDraft(UUID sheetPublicId, EvaluationSheetRequest request) {
        defenseLockService.lockAssignmentByEvaluationSheet(sheetPublicId);
        Teacher teacher = getCurrentTeacher();
        EvaluationSheet sheet = lockSheet(sheetPublicId);
        ThesisTopic topic = loadOwnedSheetTopic(sheet, teacher);
        checkCanSaveDraft(sheet, topic);

        List<EvaluationCriteria> criteria = evaluationTemplateService.getCriteriaOfTemplate(sheet.getTemplate().getId());
        Map<UUID, BigDecimal> scores = collectScores(request.getDetails(), criteria);

        sheet.setGeneralComment(normalizeComment(request.getGeneralComment()));
        applyDetails(sheet, scores, criteria);
        // Chỉ đổi điểm tiêu chí thì Hibernate không cập nhật dòng phiếu, nên gán thời điểm lưu tường minh
        sheet.setUpdatedAt(LocalDateTime.now());
    }

    // ===== C5 - Nộp phiếu =====

    @Override
    @PreAuthorize("hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public EvaluationSheetResponse submit(UUID sheetPublicId, EvaluationSheetRequest request) {
        defenseLockService.lockAssignmentByEvaluationSheet(sheetPublicId);
        Teacher teacher = getCurrentTeacher();
        EvaluationSheet sheet = lockSheet(sheetPublicId);
        ThesisTopic topic = loadOwnedSheetTopic(sheet, teacher);
        // Phiếu đã nộp vẫn được nộp lại (sửa điểm) cho đến khi khóa chấm
        checkCanSubmit(topic);

        List<EvaluationCriteria> criteria = evaluationTemplateService.getCriteriaOfTemplate(sheet.getTemplate().getId());
        Map<UUID, BigDecimal> scores = collectScores(request.getDetails(), criteria);

        // Phải chấm đủ mọi tiêu chí của rubric
        boolean complete = criteria.stream().allMatch(c -> scores.containsKey(c.getPublicId()));
        if (!complete) {
            throw new AppException(ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        }
        String comment = normalizeComment(request.getGeneralComment());
        if (comment == null) {
            throw new AppException(ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        }

        // Lưu nội dung gửi lên rồi chuyển phiếu sang đã nộp; nộp lại thì tính lại điểm và cập nhật thời điểm nộp
        boolean resubmit = sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;
        sheet.setGeneralComment(comment);
        List<EvaluationDetail> details = applyDetails(sheet, scores, criteria);
        LocalDateTime now = LocalDateTime.now();
        sheet.setTotalScore(EvaluationScoreCalculator.calculateTotal(details));
        sheet.setStatus(EvaluationSheetStatus.SUBMITTED);
        sheet.setSubmittedAt(now);
        sheet.setUpdatedAt(now);

        // Cập nhật điểm hướng dẫn của đề tài (không xét ngưỡng đạt, không đổi stage):
        // = điểm phiếu của GVHD chính (GV đồng hướng dẫn không chấm).
        // Đi qua ThesisScoreService để khóa dòng điểm, tránh ghi đè điểm Phản biện / Hội đồng chấm cùng lúc
        BigDecimal advisorScore = AdvisorGradingRules.advisorScore(topic,
                evaluationSheetRepository.findByThesisTopicIdInAndType(List.of(topic.getId()), SHEET_TYPE));
        thesisScoreService.updateAdvisorScore(topic, advisorScore);
        // Xét lại điểm bảo vệ / điểm Tổng kết (QĐ1305) nếu sinh viên đã được gán Hội đồng
        defenseEvaluationService.recalculateByTopicId(topic.getId());
        // Đẩy bảng điểm bảo vệ realtime (sau commit)
        eventPublisher.publishEvent(new EvaluationSheetChangedEvent(topic.getId(), SHEET_TYPE));

        // Điểm hướng dẫn dưới ngưỡng đạt: đình chỉ đề tài ngay khi nộp (trượt, không được phản biện).
        // Đề tài đã đình chỉ thì phiếu chỉ còn xem, không sửa / nộp lại được nữa
        boolean failed = advisorScore != null && !ScoreConstants.isPassed(advisorScore);
        if (failed) {
            topic.setStatus(TopicStatus.DISQUALIFIED);
            topic.setDisqualificationReason(DISQUALIFY_REASON_ADVISOR_SCORE);
            thesisTopicService.save(topic);
        }

        notifyStudentAfterCommit(topic, resubmit, failed);
        return buildSheetResponse(sheet, topic, details);
    }

    // ===== Hàm hỗ trợ =====

    // Thứ tự màn danh sách: đang nháp -> chưa chấm còn chấm được -> chưa chấm không chấm được -> đã nộp; cùng nhóm theo mã SV
    private static final Comparator<AdvisorGradeTopicResponse> TOPIC_ITEM_ORDER = Comparator
            .comparingInt(SupervisorGradeServiceImpl::sortGroup)
            .thenComparing(AdvisorGradeTopicResponse::getStudentCode, Comparator.nullsLast(Comparator.naturalOrder()));

    private static int sortGroup(AdvisorGradeTopicResponse item) {
        return switch (item.getSheetStatus()) {
            case DRAFT -> 0;
            case NOT_STARTED -> Boolean.TRUE.equals(item.getCanGrade()) ? 1 : 2;
            case SUBMITTED -> 3;
        };
    }

    private AdvisorGradeTopicResponse toTopicItem(ThesisTopic topic, EvaluationSheet sheet, Long templateId,
                                                  boolean finalReportSubmitted,
                                                  Map<Long, Integer> gradedBySheetId,
                                                  Map<Long, Integer> totalByTemplateId,
                                                  SemesterDeadline councilDeadline, LocalDateTime now) {
        EvaluationSheetStatus status = sheet != null ? sheet.getStatus() : null;
        GradingReadonlyReason reason = AdvisorGradingRules.resolve(topic, finalReportSubmitted, councilDeadline,
                templateId != null, now);
        Student student = topic.getStudent();
        boolean submitted = status == EvaluationSheetStatus.SUBMITTED;

        return AdvisorGradeTopicResponse.builder()
                .topicPublicId(topic.getPublicId())
                .topicName(topic.getName())
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(student != null ? EvaluationSheetAssembler.fullName(student.getAccount()) : null)
                .className(student != null ? student.getClassName() : null)
                .topicStatus(topic.getStatus() != null ? topic.getStatus().name() : null)
                .currentStage(topic.getCurrentStage() != null ? topic.getCurrentStage().name() : null)
                .sheetPublicId(sheet != null ? sheet.getPublicId() : null)
                .sheetStatus(sheet == null ? SheetDisplayStatus.NOT_STARTED
                        : submitted ? SheetDisplayStatus.SUBMITTED : SheetDisplayStatus.DRAFT)
                .gradedCount(sheet != null ? gradedBySheetId.getOrDefault(sheet.getId(), 0) : 0)
                .totalCriteria(templateId != null ? totalByTemplateId.getOrDefault(templateId, 0) : null)
                .advisorScore(submitted ? EvaluationScoreCalculator.round1(sheet.getTotalScore()) : null)
                .lockAt(councilDeadline != null ? councilDeadline.getEndDate() : null)
                .canGrade(reason == null)
                .readonlyReason(reason)
                .build();
    }

    // Giảng viên đang đăng nhập; tài khoản không gắn hồ sơ giảng viên thì không có quyền chấm
    private Teacher getCurrentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
    }

    private void checkEvaluator(EvaluationSheet sheet, Teacher teacher) {
        if (sheet.getEvaluator() == null || !Objects.equals(sheet.getEvaluator().getId(), teacher.getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    // Đọc phiếu có khóa ghi; phải là lần đọc phiếu đầu tiên trong transaction để nhận bản mới nhất
    private EvaluationSheet lockSheet(UUID sheetPublicId) {
        return evaluationSheetRepository.findByPublicIdForUpdate(sheetPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND));
    }

    /**
     * Kiểm tra phiếu là phiếu hướng dẫn của giảng viên hiện tại (GVHD chính và là người chấm),
     * trả về đề tài đã nạp đủ sinh viên / học kỳ / GVHD.
     */
    private ThesisTopic loadOwnedSheetTopic(EvaluationSheet sheet, Teacher teacher) {
        if (sheet.getType() != SHEET_TYPE) {
            throw new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND);
        }
        ThesisTopic topic = thesisTopicService.getTopicByPublicId(sheet.getThesisTopic().getPublicId())
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));
        if (!AdvisorGradingRules.isAdvisor(topic, teacher)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        checkEvaluator(sheet, teacher);
        return topic;
    }

    // Điều kiện lưu nháp: phiếu chưa nộp (phiếu đã nộp chỉ được nộp lại) và đủ điều kiện nộp
    private void checkCanSaveDraft(EvaluationSheet sheet, ThesisTopic topic) {
        if (sheet.getStatus() == EvaluationSheetStatus.SUBMITTED) {
            throw new AppException(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED);
        }
        checkCanSubmit(topic);
    }

    // Điều kiện nộp / nộp lại: đề tài đủ điều kiện và chưa khóa chấm
    private void checkCanSubmit(ThesisTopic topic) {
        if (!AdvisorGradingRules.isTopicEligible(topic, hasSubmittedFinalReport(topic))) {
            throw new AppException(ErrorCode.GRADING_TOPIC_NOT_ELIGIBLE);
        }
        checkNotLocked(topic);
    }

    // Sinh viên đã nộp báo cáo final ít nhất một lần (PENDING / REQUEST_CHANGES / APPROVED đều được chấm)
    private boolean hasSubmittedFinalReport(ThesisTopic topic) {
        return !evaluationSheetRepository.findTopicIdsWithSubmittedFinalReport(List.of(topic.getId())).isEmpty();
    }

    // Đã qua endDate mốc tổ chức hội đồng bảo vệ của học kỳ thì khóa chấm
    private void checkNotLocked(ThesisTopic topic) {
        if (AdvisorGradingRules.lockReason(findCouncilDeadline(topic), LocalDateTime.now()) != null) {
            throw new AppException(ErrorCode.ADVISOR_GRADING_LOCKED);
        }
    }

    /**
     * Mốc TO_CHUC_HOI_DONG_BAO_VE (chung cả khoa) của học kỳ chứa đề tài; null nếu học kỳ chưa có mốc.
     */
    private SemesterDeadline findCouncilDeadline(ThesisTopic topic) {
        return deadlineCheckService.getToChucHoiDongBaoVeDeadline(topic.getSemester().getId()).orElse(null);
    }

    /**
     * Kiểm tra danh sách điểm gửi lên và trả về map publicId tiêu chí -> điểm (chỉ tiêu chí có điểm).
     * Tiêu chí gửi score = null coi như bỏ chấm.
     */
    private Map<UUID, BigDecimal> collectScores(List<EvaluationDetailRequest> details, List<EvaluationCriteria> criteria) {
        Set<UUID> templateCriteriaIds = new HashSet<>();
        for (EvaluationCriteria c : criteria) {
            templateCriteriaIds.add(c.getPublicId());
        }

        Set<UUID> seen = new HashSet<>();
        Map<UUID, BigDecimal> scores = new HashMap<>();
        for (EvaluationDetailRequest detail : details) {
            if (!seen.add(detail.getCriteriaId())) {
                throw new AppException(ErrorCode.EVALUATION_CRITERIA_DUPLICATED);
            }
            if (!templateCriteriaIds.contains(detail.getCriteriaId())) {
                throw new AppException(ErrorCode.EVALUATION_CRITERIA_NOT_IN_TEMPLATE);
            }
            if (detail.getScore() != null) {
                scores.put(detail.getCriteriaId(), detail.getScore());
            }
        }
        return scores;
    }

    /**
     * Thay toàn bộ điểm của phiếu theo map điểm: cập nhật tại chỗ tiêu chí đã có, xóa tiêu chí không còn điểm,
     * chỉ thêm mới tiêu chí chưa có. Không xóa rồi thêm lại cùng tiêu chí vì Hibernate flush INSERT trước DELETE,
     * sẽ vi phạm ràng buộc duy nhất (sheet_id, criteria_id).
     *
     * @return các điểm tiêu chí của phiếu sau khi cập nhật
     */
    private List<EvaluationDetail> applyDetails(EvaluationSheet sheet, Map<UUID, BigDecimal> scores,
                                                List<EvaluationCriteria> criteria) {
        List<EvaluationDetail> existing = evaluationDetailRepository.findBySheetId(sheet.getId());
        Set<UUID> kept = new HashSet<>();
        List<EvaluationDetail> result = new ArrayList<>();
        List<EvaluationDetail> toDelete = new ArrayList<>();

        for (EvaluationDetail detail : existing) {
            UUID criteriaId = detail.getCriteria().getPublicId();
            BigDecimal score = scores.get(criteriaId);
            if (score == null) {
                toDelete.add(detail);
            } else {
                detail.setScore(score);
                kept.add(criteriaId);
                result.add(detail);
            }
        }

        List<EvaluationDetail> toInsert = new ArrayList<>();
        for (EvaluationCriteria c : criteria) {
            BigDecimal score = scores.get(c.getPublicId());
            if (score != null && !kept.contains(c.getPublicId())) {
                toInsert.add(EvaluationDetail.builder()
                        .evaluationSheet(sheet)
                        .criteria(c)
                        .score(score)
                        .build());
            }
        }

        if (!toDelete.isEmpty()) {
            evaluationDetailRepository.deleteAll(toDelete);
        }
        if (!toInsert.isEmpty()) {
            result.addAll(evaluationDetailRepository.saveAll(toInsert));
        }
        return result;
    }

    // Nhận xét: bỏ khoảng trắng đầu / cuối, rỗng thì lưu null
    private String normalizeComment(String comment) {
        if (comment == null) {
            return null;
        }
        String trimmed = comment.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private EvaluationSheetResponse buildSheetResponse(EvaluationSheet sheet, ThesisTopic topic,
                                                       Collection<EvaluationDetail> details) {
        LocalDateTime now = LocalDateTime.now();
        List<EvaluationCriteria> criteria = evaluationTemplateService.getCriteriaOfTemplate(sheet.getTemplate().getId());
        SemesterDeadline councilDeadline = findCouncilDeadline(topic);
        GradingReadonlyReason reason = AdvisorGradingRules.resolve(topic, hasSubmittedFinalReport(topic),
                councilDeadline, true, now);
        return EvaluationSheetAssembler.toSheetResponse(sheet, criteria, details, councilDeadline, reason, now);
    }

    /**
     * Thông báo cho sinh viên sau khi nộp / nộp lại phiếu (không kèm số điểm); điểm dưới ngưỡng thì báo trượt.
     * Gửi sau khi commit, trong transaction riêng: lỗi gửi thông báo không hủy việc nộp phiếu.
     */
    private void notifyStudentAfterCommit(ThesisTopic topic, boolean resubmit, boolean failed) {
        Student student = topic.getStudent();
        Account recipient = student != null ? student.getAccount() : null;
        if (recipient == null) {
            return;
        }
        String action = resubmit ? "cập nhật" : "chấm";
        String message = "Giảng viên hướng dẫn đã " + action + " điểm hướng dẫn cho đồ án \"" + topic.getName() + "\" của bạn."
                + (failed ? " Điểm hướng dẫn chưa đạt " + ScoreConstants.PASS_SCORE
                        + " nên đồ án không đủ điều kiện tham gia phản biện." : "");
        Runnable send = () -> {
            try {
                evaluationSheetCommandService.sendNotification(message, recipient);
            } catch (Exception e) {
                log.warn("Gửi thông báo chấm điểm hướng dẫn thất bại: {}", e.getMessage());
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
