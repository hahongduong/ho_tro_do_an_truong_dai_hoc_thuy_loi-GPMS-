package com.example.tlu_gpms_system.features.defense.service.impl;

import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.PlatformTransactionManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.EntityManager;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.common.utils.file.DocumentFileValidator;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseRevisionReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilRevisionItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseRevisionHistoryResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseRevisionResponse;
import com.example.tlu_gpms_system.features.defense.entity.*;
import com.example.tlu_gpms_system.features.defense.enums.RevisionReminderType;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.example.tlu_gpms_system.features.defense.event.DefenseRevisionEvent;
import com.example.tlu_gpms_system.features.defense.repository.*;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BƯỚC 14 – Pha 3b (Inter 3): Sinh viên nộp lại báo cáo cuối cùng sau bảo vệ.
 *
 * Quy ước nghiệp vụ đã chốt:
 * - Chỉ sinh viên có biên bản revisionRequired = true và kết quả bảo vệ Đạt mới có yêu cầu (tạo trong completeDefense).
 * - Nộp trong mốc HOAN_THIEN_HO_SO_SAU_BAO_VE; file báo cáo đã sửa bắt buộc, file giải trình tùy chọn (PDF/DOC/DOCX < 10MB).
 * - Người duyệt: Thư ký, Chủ tịch (permission REVIEW_DEFENSE_REVISION của vai trò trong Hội đồng).
 *   APPROVED -> thesisTopic.status = COMPLETED; RETURNED bắt buộc lý do, sinh viên nộp lại nếu còn trong mốc.
 * - Hết mốc mà chưa được duyệt (REQUIRED / RETURNED / SUBMITTED) -> OVERDUE, GIỮ điểm,
 *   đề tài chuyển DISQUALIFIED (không đạt). Đã nộp mà người duyệt không thao tác trước hạn cũng tính trượt.
 * - Sau khi hết mốc, Thư ký / Chủ tịch KHÔNG được duyệt / trả lại nữa.
 * - OVERDUE không phải trạng thái cuối: mốc chung được lùi ngày kết thúc (còn hạn) thì tự mở lại
 *   (đã nộp chưa duyệt -> SUBMITTED, đã từng bị trả lại -> RETURNED, chưa nộp -> REQUIRED),
 *   đề tài trở lại IN_PROGRESS, job gửi thông báo hạn mới (trừ bản đang chờ duyệt).
 * - Nộp / duyệt / job khóa dòng defense_revision trước khi ghi để không ghi đè nhau.
 * - Thông báo (hệ thống + email theo bảng inter_3.md) gửi sau commit qua DefenseRevisionEvent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseRevisionServiceImpl implements DefenseRevisionService {

    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER', 'ADMIN')";

    private static final String REVISION_FILE_FOLDER = "gpms/defense-revision";
    // Sinh viên nộp được khi còn trong mốc; OVERDUE nộp được khi mốc đã được gia hạn
    private static final Set<RevisionStatus> SUBMITTABLE_STATUSES =
            EnumSet.of(RevisionStatus.REQUIRED, RevisionStatus.RETURNED, RevisionStatus.OVERDUE);
    // Job quét hạn: thêm SUBMITTED vì hết mốc mà chưa được duyệt cũng tính trượt
    private static final Set<RevisionStatus> DEADLINE_SCAN_STATUSES =
            EnumSet.of(RevisionStatus.REQUIRED, RevisionStatus.RETURNED, RevisionStatus.OVERDUE, RevisionStatus.SUBMITTED);
    static final String DISQUALIFY_REASON_REVISION = "Không hoàn thành nộp lại báo cáo sau bảo vệ đúng hạn";
    private static final Duration REMIND_D3 = Duration.ofDays(3);
    private static final Duration REMIND_D1 = Duration.ofDays(1);

    private final DefenseRevisionRepository revisionRepository;
    private final DefenseRevisionHistoryRepository historyRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseMinutesRepository minutesRepository;
    private final AccountQueryService accountQueryService;
    private final AuthenticationService authenticationService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final ThesisTopicService thesisTopicService;
    private final EvaluationSheetManageService evaluationSheetService;
    private final CouncilPermissionService councilPermissionService;
    private final MajorScopeResolver majorScopeResolver;
    private final CloudinaryFunction cloudinaryFunction;
    private final ApplicationEventPublisher eventPublisher;
    private final EntityManager entityManager;
    private final PlatformTransactionManager transactionManager;

    // =========================================================================
    // SINH VIÊN
    // =========================================================================

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public DefenseRevisionResponse getMyRevision(String semesterId) {
        Account me = authenticationService.getAccountInfo();
        Long semesterFilter = (semesterId != null && !semesterId.isBlank())
                ? semesterService.resolveSemesterEntity(semesterId).getId()
                : null;

        // Danh sách đã sắp mới nhất trước
        DefenseRevision summary = revisionRepository.findAllByStudentAccountId(me.getId()).stream()
                .filter(r -> semesterFilter == null
                        || r.getDefenseAssignment().getCouncil().getSemester().getId().equals(semesterFilter))
                .findFirst()
                .orElse(null);
        if (summary == null) {
            return null;
        }
        DefenseRevision revision = revisionRepository.findByIdWithDetails(summary.getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_REVISION_NOT_FOUND));
        return toResponse(revision, false);
    }

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile,
                               MultipartFile explanationFile, String studentNote) {
        DefenseRevision revision = revisionRepository.findByPublicIdWithDetails(revisionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_REVISION_NOT_FOUND));
        DefenseAssignment assignment = revision.getDefenseAssignment();
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();

        // Chỉ chủ của đề tài
        Account me = authenticationService.getAccountInfo();
        if (topic.getStudent().getAccount() == null || !topic.getStudent().getAccount().getId().equals(me.getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        requireSubmittable(revision);
        // Thời điểm nộp tính lúc nhận yêu cầu: upload kéo dài qua hạn không làm bản nộp thành trễ
        LocalDateTime requestedAt = LocalDateTime.now();
        // Trong mốc HOAN_THIEN_HO_SO_SAU_BAO_VE: startDate <= now <= endDate
        deadlineCheckService.checkHoanThienHoSoSauBaoVe(council.getSemester().getId());

        // File báo cáo đã sửa bắt buộc; file giải trình tùy chọn
        DocumentFileValidator.validateDocumentFile(revisedReportFile,
                ErrorCode.REPORT_FILE_EMPTY, ErrorCode.REPORT_FILE_INVALID_FORMAT, ErrorCode.REPORT_FILE_TOO_LARGE);
        boolean hasExplanation = explanationFile != null && !explanationFile.isEmpty();
        if (hasExplanation) {
            DocumentFileValidator.validateDocumentFile(explanationFile,
                    ErrorCode.REPORT_FILE_EMPTY, ErrorCode.REPORT_FILE_INVALID_FORMAT, ErrorCode.REPORT_FILE_TOO_LARGE);
        }

        List<String> uploadedIds = new ArrayList<>();
        try {
            CloudinaryUploadResult report = cloudinaryFunction.uploadFile(revisedReportFile, REVISION_FILE_FOLDER);
            uploadedIds.add(report.publicId());
            CloudinaryUploadResult explanation = null;
            if (hasExplanation) {
                explanation = cloudinaryFunction.uploadFile(explanationFile, REVISION_FILE_FOLDER);
                uploadedIds.add(explanation.publicId());
            }

            // Chỉ khóa SAU khi upload xong để không giữ khóa trong lúc gọi mạng; đọc lại bản mới nhất rồi kiểm tra lại
            // (nộp 2 lần cùng lúc, hoặc job vừa đổi trạng thái)
            entityManager.refresh(revision, LockModeType.PESSIMISTIC_WRITE);
            requireSubmittable(revision);

            String note = trimToNull(studentNote);
            // File cũ giữ lại trên Cloudinary vì lịch sử nộp vẫn tham chiếu
            revision.setRevisedReportFile(report.url());
            revision.setRevisedReportFilePublicId(report.publicId());
            revision.setRevisedReportFileName(fileName(revisedReportFile));
            revision.setExplanationFile(explanation != null ? explanation.url() : null);
            revision.setExplanationFilePublicId(explanation != null ? explanation.publicId() : null);
            revision.setExplanationFileName(explanation != null ? fileName(explanationFile) : null);
            revision.setStudentNote(note);
            // Nộp từ OVERDUE (mốc đã gia hạn nhưng job chưa kịp mở lại): đưa đề tài về IN_PROGRESS
            reopenTopicIfDisqualified(topic);
            revision.setStatus(RevisionStatus.SUBMITTED);
            revision.setSubmittedAt(requestedAt);
            revision.setReviewedBy(null);
            revision.setReviewedAt(null);
            revision.setReviewNote(null);
            revisionRepository.save(revision);

            historyRepository.saveAndFlush(DefenseRevisionHistory.builder()
                    .revision(revision)
                    .revisedReportFile(report.url())
                    .revisedReportFileName(fileName(revisedReportFile))
                    .explanationFile(explanation != null ? explanation.url() : null)
                    .explanationFileName(explanation != null ? fileName(explanationFile) : null)
                    .studentNote(note)
                    .status(RevisionStatus.SUBMITTED)
                    .submittedAt(requestedAt)
                    .build());
        } catch (RuntimeException ex) {
            // Lưu lỗi thì xóa file vừa upload để không để rác trên Cloudinary
            for (String publicId : uploadedIds) {
                try {
                    cloudinaryFunction.deleteFile(publicId);
                } catch (RuntimeException deleteEx) {
                    log.warn("Không xóa được file bản sửa báo cáo vừa upload trên Cloudinary: {}", publicId);
                }
            }
            throw ex;
        }

        eventPublisher.publishEvent(new DefenseRevisionEvent(revision.getId(), DefenseRevisionEvent.Type.SUBMITTED));
    }

    // =========================================================================
    // HỘI ĐỒNG / TBM
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public List<CouncilRevisionItemResponse> getCouncilRevisions(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        boolean canReview = requireReviewerOrViewer(council) && !isDeadlinePassed(council);

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilIdWithTopicDetails(council.getId());
        if (assignments.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> assignmentIds = assignments.stream().map(DefenseAssignment::getId).toList();
        List<Long> topicIds = assignments.stream().map(a -> a.getThesisTopic().getId()).toList();

        Map<Long, DefenseRevision> revisionByAssignment = revisionRepository.findAllByDefenseAssignmentIdIn(assignmentIds).stream()
                .collect(Collectors.toMap(r -> r.getDefenseAssignment().getId(), Function.identity()));
        Map<Long, DefenseMinutes> minutesByAssignment = minutesRepository.findAllByDefenseAssignmentIdIn(assignmentIds).stream()
                .collect(Collectors.toMap(m -> m.getDefenseAssignment().getId(), Function.identity()));
        Map<Long, ThesisScore> scoreByTopic = evaluationSheetService.findThesisScores(topicIds).stream()
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));

        return assignments.stream().map(a -> {
            ThesisTopic topic = a.getThesisTopic();
            DefenseRevision r = revisionByAssignment.get(a.getId());
            DefenseMinutes m = minutesByAssignment.get(a.getId());
            ThesisScore s = scoreByTopic.get(topic.getId());
            return CouncilRevisionItemResponse.builder()
                    .defenseAssignmentPublicId(a.getPublicId())
                    .studentCode(topic.getStudent().getStudentCode())
                    .studentName(fullName(topic.getStudent().getAccount()))
                    .topicName(topic.getName())
                    .defenseStatus(a.getDefenseStatus())
                    .councilScore(s != null ? s.getCouncilScore() : null)
                    .finalScore(s != null ? s.getFinalScore() : null)
                    .minutesStatus(m != null ? m.getStatus() : null)
                    .revisionRequired(m != null ? m.getRevisionRequired() : null)
                    .revisionPublicId(r != null ? r.getPublicId() : null)
                    .revisionStatus(r != null ? r.getStatus() : null)
                    .submittedAt(r != null ? r.getSubmittedAt() : null)
                    .canReview(canReview && r != null && isPendingReview(r))
                    .build();
        }).toList();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public DefenseRevisionResponse getRevisionDetail(UUID revisionPublicId) {
        DefenseRevision revision = revisionRepository.findByPublicIdWithDetails(revisionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_REVISION_NOT_FOUND));
        DefenseCouncil council = revision.getDefenseAssignment().getCouncil();
        boolean canReview = requireReviewerOrViewer(council) && !isDeadlinePassed(council);
        return toResponse(revision, canReview && isPendingReview(revision));
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest req) {
        // Khóa trước khi đọc: 2 người duyệt / job chạy cùng lúc phải lần lượt
        revisionRepository.findIdByPublicId(revisionPublicId).ifPresent(revisionRepository::findByIdForUpdate);
        DefenseRevision revision = revisionRepository.findByPublicIdWithDetails(revisionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_REVISION_NOT_FOUND));
        DefenseAssignment assignment = revision.getDefenseAssignment();
        Teacher me = currentCouncilTeacher();

        // Thư ký / Chủ tịch của đúng Hội đồng
        councilPermissionService.requirePermission(assignment.getCouncil(), me, CouncilPermissionService.REVIEW_DEFENSE_REVISION);
        if (!isPendingReview(revision)) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_REVIEW_NOT_ALLOWED);
        }
        // Hết mốc thì không duyệt / trả lại nữa: job chuyển bản chưa duyệt sang OVERDUE (không đạt).
        // TBM gia hạn mốc thì duyệt được ngay, kể cả khi job chưa kịp mở lại bản OVERDUE.
        if (isDeadlinePassed(assignment.getCouncil())) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_REVIEW_DEADLINE_PASSED);
        }
        if (req.getDecision() != RevisionStatus.APPROVED && req.getDecision() != RevisionStatus.RETURNED) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_DECISION_INVALID);
        }
        String note = trimToNull(req.getReviewNote());
        if (req.getDecision() == RevisionStatus.RETURNED && note == null) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_REVIEW_NOTE_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now();
        revision.setStatus(req.getDecision());
        revision.setReviewedBy(me);
        revision.setReviewedAt(now);
        revision.setReviewNote(note);
        revisionRepository.save(revision);

        historyRepository.findFirstByRevisionIdOrderBySubmittedAtDesc(revision.getId()).ifPresent(h -> {
            h.setStatus(req.getDecision());
            h.setReviewedBy(me);
            h.setReviewedAt(now);
            h.setReviewNote(note);
            historyRepository.save(h);
        });

        ThesisTopic topic = assignment.getThesisTopic();
        if (req.getDecision() == RevisionStatus.APPROVED) {
            // Đồ án xong hẳn (kể cả đề tài đang bị đình chỉ do quá hạn, nay được duyệt trong hạn gia hạn)
            topic.setStatus(TopicStatus.COMPLETED);
            topic.setDisqualificationReason(null);
            thesisTopicService.save(topic);
        } else {
            // Trả lại trong hạn gia hạn: đề tài đang bị đình chỉ do quá hạn thì mở lại để sinh viên nộp lại
            reopenTopicIfDisqualified(topic);
        }

        eventPublisher.publishEvent(new DefenseRevisionEvent(revision.getId(),
                req.getDecision() == RevisionStatus.APPROVED
                        ? DefenseRevisionEvent.Type.APPROVED
                        : DefenseRevisionEvent.Type.RETURNED));
    }

    // =========================================================================
    // NỘI BỘ: TẠO YÊU CẦU (completeDefense) & JOB HẠN NỘP
    // =========================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DefenseRevision createRevision(DefenseAssignment assignment, DefenseMinutes minutes) {
        DefenseCouncil council = assignment.getCouncil();
        boolean deadlineConfigured = deadlineCheckService
                .getHoanThienHoSoSauBaoVeDeadline(council.getSemester().getId())
                .map(d -> d.getEndDate() != null)
                .orElse(false);

        DefenseRevision revision = revisionRepository.save(DefenseRevision.builder()
                .defenseAssignment(assignment)
                .requirement(minutes.getRevisionRequirement().trim())
                .status(RevisionStatus.REQUIRED)
                // Chưa cấu hình mốc: thông báo ghi "sẽ được thông báo sau", job gửi lại khi TBM cấu hình
                .deadlineNotified(deadlineConfigured)
                .build());

        eventPublisher.publishEvent(new DefenseRevisionEvent(revision.getId(), DefenseRevisionEvent.Type.REQUIRED));
        return revision;
    }

    // Không đặt @Transactional ở đây: mỗi yêu cầu chạy trong 1 transaction riêng,
    // để khóa được giữ ngắn và 1 bản ghi lỗi không làm rollback cả lượt quét.
    @Override
    public void processRevisionDeadlines() {
        List<Long> ids = revisionRepository.findIdsByStatusIn(DEADLINE_SCAN_STATUSES);
        if (ids.isEmpty()) {
            return;
        }
        TransactionTemplate perRevision = new TransactionTemplate(transactionManager);
        perRevision.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        perRevision.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        LocalDateTime now = LocalDateTime.now();
        // Mốc chung cả khoa: mỗi học kỳ chỉ truy vấn một lần
        Map<Long, Optional<SemesterDeadline>> deadlineCache = new HashMap<>();
        for (Long id : ids) {
            try {
                perRevision.executeWithoutResult(status -> processRevisionDeadline(id, now, deadlineCache));
            } catch (RuntimeException ex) {
                log.error("Không xử lý được hạn nộp của yêu cầu sửa báo cáo (revisionId={}): {}", id, ex.getMessage(), ex);
            }
        }
    }

    // Đề tài bị DISQUALIFIED do quá hạn nộp lại (yêu cầu sửa đang OVERDUE) -> mở lại IN_PROGRESS khi mốc được gia hạn
    private void reopenTopicIfDisqualified(ThesisTopic topic) {
        if (topic.getStatus() == TopicStatus.DISQUALIFIED) {
            topic.setStatus(TopicStatus.IN_PROGRESS);
            topic.setDisqualificationReason(null);
            thesisTopicService.save(topic);
        }
    }

    private void processRevisionDeadline(Long revisionId, LocalDateTime now,
                                         Map<Long, Optional<SemesterDeadline>> deadlineCache) {
        // Khóa và đọc bản mới nhất: trạng thái có thể đã đổi từ lúc lấy danh sách (sinh viên vừa nộp)
        DefenseRevision r = revisionRepository.findByIdForUpdate(revisionId).orElse(null);
        if (r == null || !DEADLINE_SCAN_STATUSES.contains(r.getStatus())) {
            return;
        }
        Long semesterId = r.getDefenseAssignment().getCouncil().getSemester().getId();
        SemesterDeadline deadline = deadlineCache
                .computeIfAbsent(semesterId, deadlineCheckService::getHoanThienHoSoSauBaoVeDeadline)
                .orElse(null);
        if (deadline == null || deadline.getEndDate() == null) {
            // Chưa cấu hình mốc: chờ TBM cấu hình
            return;
        }
        LocalDateTime end = deadline.getEndDate();

        if (r.getStatus() == RevisionStatus.OVERDUE) {
            if (now.isAfter(end)) {
                return;
            }
            // Mốc đã được gia hạn: mở lại.
            // Đã nộp mà chưa được duyệt (nộp xong thì reviewedAt bị xóa) -> SUBMITTED, người duyệt xử lý tiếp;
            // còn lại đoạn dưới sẽ gửi thông báo hạn mới.
            boolean pendingReview = r.getSubmittedAt() != null && r.getReviewedAt() == null;
            r.setStatus(pendingReview ? RevisionStatus.SUBMITTED
                    : r.getReviewedAt() != null ? RevisionStatus.RETURNED : RevisionStatus.REQUIRED);
            r.setDeadlineNotified(pendingReview);
            r.setLastReminderType(null);
            reopenTopicIfDisqualified(r.getDefenseAssignment().getThesisTopic());
            if (pendingReview) {
                revisionRepository.save(r);
                return;
            }
        }

        // Hết mốc mà chưa được duyệt (chưa nộp / bị trả lại chưa nộp lại / đã nộp nhưng chưa ai duyệt)
        // -> OVERDUE (giữ điểm), đề tài DISQUALIFIED (không đạt)
        if (now.isAfter(end)) {
            r.setStatus(RevisionStatus.OVERDUE);
            r.setDeadlineNotified(true);
            revisionRepository.save(r);
            ThesisTopic topic = r.getDefenseAssignment().getThesisTopic();
            if (topic.getStatus() == TopicStatus.IN_PROGRESS) {
                topic.setStatus(TopicStatus.DISQUALIFIED);
                topic.setDisqualificationReason(DISQUALIFY_REASON_REVISION);
                thesisTopicService.save(topic);
            }
            publish(r, DefenseRevisionEvent.Type.OVERDUE);
            return;
        }

        // Đang chờ duyệt: không nhắc hạn sinh viên
        if (r.getStatus() == RevisionStatus.SUBMITTED) {
            return;
        }

        Duration left = Duration.between(now, end);
        RevisionReminderType due = left.compareTo(REMIND_D1) <= 0 ? RevisionReminderType.D1
                : left.compareTo(REMIND_D3) <= 0 ? RevisionReminderType.D3
                : null;

        // TBM mới cấu hình / gia hạn mốc: gửi thông báo có hạn nộp cụ thể (đã kèm hạn nên tính luôn là đã nhắc mốc hiện tại)
        if (!Boolean.TRUE.equals(r.getDeadlineNotified())) {
            r.setDeadlineNotified(true);
            if (due != null) {
                r.setLastReminderType(due);
            }
            revisionRepository.save(r);
            publish(r, DefenseRevisionEvent.Type.DEADLINE_ANNOUNCED);
            return;
        }

        // Nhắc hạn: mỗi mốc (D3, D1) chỉ gửi 1 lần
        if (due == RevisionReminderType.D1 && r.getLastReminderType() != RevisionReminderType.D1) {
            r.setLastReminderType(RevisionReminderType.D1);
            revisionRepository.save(r);
            publish(r, DefenseRevisionEvent.Type.REMINDER_D1);
        } else if (due == RevisionReminderType.D3 && r.getLastReminderType() == null) {
            r.setLastReminderType(RevisionReminderType.D3);
            revisionRepository.save(r);
            publish(r, DefenseRevisionEvent.Type.REMINDER_D3);
        }
    }

    // =========================================================================

    private void requireSubmittable(DefenseRevision revision) {
        if (!SUBMITTABLE_STATUSES.contains(revision.getStatus())) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_SUBMIT_NOT_ALLOWED);
        }
    }

    // Bản đang chờ duyệt: SUBMITTED, hoặc OVERDUE do hết hạn khi đã nộp mà chưa ai duyệt
    // (nộp xong thì reviewedAt bị xóa) — loại sau chỉ duyệt được khi mốc đã được gia hạn
    private boolean isPendingReview(DefenseRevision r) {
        return r.getStatus() == RevisionStatus.SUBMITTED
                || (r.getStatus() == RevisionStatus.OVERDUE && r.getSubmittedAt() != null && r.getReviewedAt() == null);
    }

    // Đã qua ngày kết thúc mốc HOAN_THIEN_HO_SO_SAU_BAO_VE của học kỳ (chưa cấu hình mốc thì chưa tính là hết hạn)
    private boolean isDeadlinePassed(DefenseCouncil council) {
        return deadlineCheckService.getHoanThienHoSoSauBaoVeDeadline(council.getSemester().getId())
                .map(SemesterDeadline::getEndDate)
                .map(end -> LocalDateTime.now().isAfter(end))
                .orElse(false);
    }

    private void publish(DefenseRevision r, DefenseRevisionEvent.Type type) {
        eventPublisher.publishEvent(new DefenseRevisionEvent(r.getId(), type));
    }

    /**
     * ADMIN và TBM đúng ngành: chỉ xem. Thành viên Hội đồng: phải có REVIEW_DEFENSE_REVISION (Thư ký / Chủ tịch).
     *
     * @return true nếu người xem được duyệt
     */
    private boolean requireReviewerOrViewer(DefenseCouncil council) {
        if (hasRole("ADMIN")) {
            return false;
        }
        if (hasRole("HEAD_OF_MAJOR") && majorScopeResolver.current().allows(council.getMajor())) {
            Teacher me = accountQueryService.findTeacherByAccountId(authenticationService.getAccountInfo().getId()).orElse(null);
            DefenseCouncilMember membership = me == null ? null
                    : memberRepository.findMembership(council.getId(), council.getSemester().getId(), me.getId()).orElse(null);
            return councilPermissionService.hasPermission(membership, CouncilPermissionService.REVIEW_DEFENSE_REVISION);
        }
        councilPermissionService.requirePermission(council, currentTeacher(), CouncilPermissionService.REVIEW_DEFENSE_REVISION);
        return true;
    }

    private boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    private DefenseRevisionResponse toResponse(DefenseRevision r, boolean canReview) {
        DefenseAssignment a = r.getDefenseAssignment();
        DefenseCouncil council = a.getCouncil();
        ThesisTopic topic = a.getThesisTopic();
        SemesterDeadline deadline = deadlineCheckService
                .getHoanThienHoSoSauBaoVeDeadline(council.getSemester().getId())
                .orElse(null);
        LocalDateTime now = LocalDateTime.now();
        boolean submitOpen = SUBMITTABLE_STATUSES.contains(r.getStatus())
                && deadline != null && deadline.isOpenAt(now);

        List<DefenseRevisionHistoryResponse> histories = historyRepository.findAllByRevisionIdOrderBySubmittedAtDesc(r.getId()).stream()
                .map(h -> DefenseRevisionHistoryResponse.builder()
                        .historyPublicId(h.getPublicId())
                        .revisedReportFile(h.getRevisedReportFile())
                        .revisedReportFileName(h.getRevisedReportFileName())
                        .explanationFile(h.getExplanationFile())
                        .explanationFileName(h.getExplanationFileName())
                        .studentNote(h.getStudentNote())
                        .status(h.getStatus())
                        .submittedAt(h.getSubmittedAt())
                        .reviewerName(h.getReviewedBy() != null ? fullName(h.getReviewedBy().getAccount()) : null)
                        .reviewedAt(h.getReviewedAt())
                        .reviewNote(h.getReviewNote())
                        .build())
                .toList();

        return DefenseRevisionResponse.builder()
                .revisionPublicId(r.getPublicId())
                .defenseAssignmentPublicId(a.getPublicId())
                .councilCode(council.getCode())
                .councilName(council.getName())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .topicName(topic.getName())
                .requirement(r.getRequirement())
                .status(r.getStatus())
                .deadlineStartAt(deadline != null ? deadline.getStartDate() : null)
                .deadlineEndAt(deadline != null ? deadline.getEndDate() : null)
                .submitOpen(submitOpen)
                .canReview(canReview)
                .revisedReportFile(r.getRevisedReportFile())
                .revisedReportFileName(r.getRevisedReportFileName())
                .explanationFile(r.getExplanationFile())
                .explanationFileName(r.getExplanationFileName())
                .studentNote(r.getStudentNote())
                .submittedAt(r.getSubmittedAt())
                .reviewerName(r.getReviewedBy() != null ? fullName(r.getReviewedBy().getAccount()) : null)
                .reviewedAt(r.getReviewedAt())
                .reviewNote(r.getReviewNote())
                .histories(histories)
                .build();
    }

    // Người duyệt phải là thành viên Hội đồng: tài khoản không phải giảng viên (ví dụ ADMIN) thì báo không thuộc Hội đồng (3120)
    private Teacher currentCouncilTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_COUNCIL_MEMBER));
    }

    private Teacher currentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private String fileName(MultipartFile file) {
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "";
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    private String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
