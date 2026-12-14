package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.file.DocumentFileValidator;
import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineHistoryResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.mapper.ThesisOutlineMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.outline.service.ThesisOutlineService;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThesisOutlineServiceImpl implements ThesisOutlineService {

    private static final String DISQUALIFY_REASON_OUTLINE = "Không hoàn thành phê duyệt đề cương đúng hạn";
    private static final String OUTLINE_SUBMITTED_MAIL_TITLE =
            "[TLU GPMS] Thông báo sinh viên nộp đề cương tốt nghiệp";
    private static final String OUTLINE_REVIEWED_MAIL_TITLE =
            "[TLU GPMS] Thông báo kết quả thẩm định đề cương";
    private static final String OUTLINE_ADVISOR_FEEDBACK_MAIL_TITLE =
            "[TLU GPMS] Thông báo góp ý đề cương từ giảng viên hướng dẫn";
    private static final String OUTLINE_EXPIRED_MAIL_TITLE =
            "[TLU GPMS] Thông báo đình chỉ đồ án do quá hạn nộp đề cương";

    private final ThesisOutlineRepository thesisOutlineRepository;
    private final ThesisOutlineHistoryRepository thesisOutlineHistoryRepository;
    private final ThesisTopicRepository thesisTopicRepository;
    private final TopicTitleHistoryRepository topicTitleHistoryRepository;
    private final ThesisOutlineMapping thesisOutlineMapping;
    private final AuthenticationService authenticationService;
    private final TeacherService teacherService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final CloudinaryFunction cloudinaryFunction;
    private final SendGridMailService sendGridMailService;

    // =========================================================
    // 1. SINH VIÊN NỘP / NỘP LẠI ĐỀ CƯƠNG (PHA 2)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('SUBMIT_OUTLINE') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public void submitOutline(MultipartFile file, String submissionNote, String title) {
        DocumentFileValidator.validateDocumentFile(
                file,
                ErrorCode.OUTLINE_FILE_EMPTY,
                ErrorCode.OUTLINE_FILE_INVALID_FORMAT,
                ErrorCode.OUTLINE_FILE_TOO_LARGE
        );
        String normalizedTitle = normalizeOptionalTitle(title);

        Account account = getCurrentAccount();
        Semester semester = findOngoingSemester();

        ThesisTopic topic = thesisTopicRepository
                .findByStudentAccountIdAndSemesterId(account.getId(), semester.getId())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"
                ));

        validateTopicEligibleForSubmission(topic);

        // GV nhận xét do TBM phân công được lưu ở ThesisOutline.reviewer (module assignment).
        // Sinh viên có thể nộp đề cương sau khi có GVHD và tên đề tài, chưa cần có GV nhận xét.
        ThesisOutline outline = thesisOutlineRepository.findByThesisTopicId(topic.getId())
                .orElse(null);
        Teacher assignedReviewer = outline != null ? outline.getReviewer() : null;

        if (outline != null
                && (outline.getStatus() == OutlineStatus.APPROVED || outline.getStatus() == OutlineStatus.REJECTED)) {
            throw new AppException(ErrorCode.OUTLINE_ALREADY_FINALIZED);
        }

        // Chỉ nộp ở STAGE_2_TOPIC_CONFIRMED khi đã có tên đề tài chính thức.
        // Kiểm tra sau OUTLINE_ALREADY_FINALIZED để đề tài đã duyệt đạt
        // (STAGE_3 trở đi, đề cương APPROVED) vẫn nhận đúng lỗi "đã có kết quả cuối cùng".
        if (topic.getCurrentStage().getOrder() > ThesisStage.STAGE_2_TOPIC_CONFIRMED.getOrder()) {
            throw new AppException(ErrorCode.OUTLINE_STAGE_INVALID);
        }
        if (topic.getCurrentStage() != ThesisStage.STAGE_2_TOPIC_CONFIRMED
                || topic.getName() == null || topic.getName().isBlank()) {
            throw new AppException(ErrorCode.OUTLINE_TOPIC_TITLE_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now();
        // Nộp đề cương: không kiểm tra giờ bắt đầu, mốc chưa thiết lập / chưa đặt giờ kết thúc thì không chặn
        SemesterDeadline deadline = findOutlineDeadline(semester.getId(), outline);
        validateSubmissionWindowOpen(deadline, now);

        // Upload file đề cương lên Cloudinary (chỉ nhận .doc, .docx, .pdf dưới 10 MB)
        String fileUrl = cloudinaryFunction.uploadFile(file);

        ThesisOutline targetOutline = outline != null
                ? outline
                : ThesisOutline.builder()
                        .thesisTopic(topic)
                        .reviewer(assignedReviewer)
                        .deadline(deadline)
                        .build();

        if (targetOutline.getReviewer() == null) {
            targetOutline.setReviewer(assignedReviewer);
        }
        if (targetOutline.getDeadline() == null) {
            targetOutline.setDeadline(deadline);
        }

        String resolvedTitle = resolveOutlineTitle(normalizedTitle, targetOutline, topic);
        String normalizedNote = normalizeOptionalText(submissionNote);

        boolean isPendingBefore = targetOutline.getStatus() == OutlineStatus.PENDING;

        // Nếu nộp lại sau khi có kết quả (REQUEST_CHANGES) hoặc lần đầu,
        // nếu lần nộp trước có advisorFeedback mà history trước chưa có, đồng bộ vào history trước đó
        if (!isPendingBefore && targetOutline.getId() != null && targetOutline.getAdvisorFeedback() != null) {
            thesisOutlineHistoryRepository
                    .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(targetOutline.getId())
                    .ifPresent(previousHistory -> {
                        if (previousHistory.getAdvisorFeedback() == null) {
                            previousHistory.setAdvisorFeedback(targetOutline.getAdvisorFeedback());
                            thesisOutlineHistoryRepository.save(previousHistory);
                        }
                    });
        }

        // Khi nộp lại bản mới (!isPendingBefore), reset nhận xét thẩm định & góp ý cũ trên đề cương chính
        if (!isPendingBefore) {
            targetOutline.setAdvisorFeedback(null);
            targetOutline.setReviewFeedback(null);
            targetOutline.setReviewedAt(null);
        }

        targetOutline.setOutlineFile(fileUrl);
        targetOutline.setTitle(resolvedTitle);
        targetOutline.setStatus(OutlineStatus.PENDING);
        targetOutline.setSubmittedAt(now);
        ThesisOutline persistedOutline = thesisOutlineRepository.save(targetOutline);
        ThesisOutline historyOutline = persistedOutline != null ? persistedOutline : targetOutline;

        // Phương án B: Nếu nộp đè khi đang PENDING thì cập nhật vào bản ghi history PENDING gần nhất
        // Nếu nộp lần đầu (status == null) hoặc nộp lại bản sửa (status == REQUEST_CHANGES) thì tạo mới
        if (isPendingBefore && historyOutline.getId() != null) {
            Optional<ThesisOutlineHistory> pendingHistoryOpt = thesisOutlineHistoryRepository
                    .findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                            historyOutline.getId(),
                            OutlineStatus.PENDING
                    );
            if (pendingHistoryOpt.isPresent()) {
                ThesisOutlineHistory pendingHistory = pendingHistoryOpt.get();
                pendingHistory.setOutlineHistoryFile(fileUrl);
                pendingHistory.setSubmissionNote(normalizedNote);
                pendingHistory.setSubmittedAt(now);
                thesisOutlineHistoryRepository.save(pendingHistory);
            } else {
                ThesisOutlineHistory history = ThesisOutlineHistory.builder()
                        .thesisOutline(historyOutline)
                        .outlineHistoryFile(fileUrl)
                        .submissionNote(normalizedNote)
                        .submittedAt(now)
                        .status(OutlineStatus.PENDING)
                        .build();
                thesisOutlineHistoryRepository.save(history);
            }
        } else {
            ThesisOutlineHistory history = ThesisOutlineHistory.builder()
                    .thesisOutline(historyOutline)
                    .outlineHistoryFile(fileUrl)
                    .submissionNote(normalizedNote)
                    .submittedAt(now)
                    .status(OutlineStatus.PENDING)
                    .build();
            thesisOutlineHistoryRepository.save(history);
        }

        if (assignedReviewer != null && assignedReviewer.getAccount() != null) {
            notificationService.pushNotification(
                    "Sinh viên " + getStudentName(topic) + " đã nộp đề cương chờ bạn thẩm định.",
                    assignedReviewer.getAccount()
            );
            sendOutlineSubmittedMailToReviewer(assignedReviewer, topic, resolvedTitle, normalizedNote);
        }
    }

    // =========================================================
    // 2. GIẢNG VIÊN NHẬN XÉT THẨM ĐỊNH ĐỀ CƯƠNG (PHA 3)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_OUTLINE') or hasRole('COMMENTING_LECTURER')")
    @Transactional(rollbackFor = Exception.class)
    public void reviewOutline(UUID outlinePublicId, OutlineReviewRequest request) {
        if (request == null || request.getDecision() == null) {
            throw new AppException(ErrorCode.OUTLINE_DECISION_NULL);
        }
        if (request.getFeedback() == null || request.getFeedback().isBlank()) {
            throw new AppException(ErrorCode.OUTLINE_FEEDBACK_EMPTY);
        }

        Teacher currentTeacher = getCurrentTeacher();
        ThesisOutline outline = findOutlineByPublicId(outlinePublicId);

        if (outline.getReviewer() == null || !outline.getReviewer().getId().equals(currentTeacher.getId())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không phải giảng viên nhận xét được phân công cho đề cương này"
            );
        }

        ThesisTopic topic = outline.getThesisTopic();
        validateTopicAndSemesterActive(topic, "Học kỳ không còn trong thời gian thẩm định đề cương");

        // Đề cương được nộp và chấm song song với chốt tên (STAGE_1 hoặc STAGE_2)
        if (topic.getCurrentStage() != ThesisStage.STAGE_1_ADVISOR_ASSIGNED
                && topic.getCurrentStage() != ThesisStage.STAGE_2_TOPIC_CONFIRMED) {
            throw new AppException(ErrorCode.OUTLINE_STAGE_INVALID);
        }

        if (outline.getStatus() != OutlineStatus.PENDING) {
            throw new AppException(ErrorCode.OUTLINE_NOT_PENDING);
        }

        LocalDateTime now = LocalDateTime.now();
        SemesterDeadline deadline = getConfiguredOutlineDeadline(topic.getSemester().getId(), outline);
        OutlineStatus decision = request.getDecision();
        validateReviewDecisionAndDeadline(deadline, decision, now);

        if (decision == OutlineStatus.APPROVED) {
            validateTopicTitleConfirmedForApproval(topic);
        }

        String trimmedFeedback = request.getFeedback().trim();

        // Cập nhật bản ghi lịch sử PENDING gần nhất của đề cương
        thesisOutlineHistoryRepository
                .findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(outline.getId(), OutlineStatus.PENDING)
                .ifPresent(history -> {
                    history.setReviewer(currentTeacher);
                    history.setReviewFeedback(trimmedFeedback);
                    history.setStatus(decision);
                    history.setReviewedAt(now);
                    thesisOutlineHistoryRepository.save(history);
                });

        outline.setStatus(decision);
        outline.setReviewFeedback(trimmedFeedback);
        outline.setReviewedAt(now);
        thesisOutlineRepository.save(outline);

        applyTopicOutcomeForReview(topic, decision);
        notifyStudentReviewOutcome(topic, decision, trimmedFeedback);
    }

    // =========================================================
    // 3. GIẢNG VIÊN HƯỚNG DẪN CHÍNH VIẾT GÓP Ý ĐỀ CƯƠNG (PHA 3B)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public void writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request) {
        if (request == null || request.getFeedback() == null || request.getFeedback().isBlank()) {
            throw new AppException(ErrorCode.OUTLINE_FEEDBACK_EMPTY);
        }

        Teacher currentTeacher = getCurrentTeacher();
        ThesisOutline outline = findOutlineByPublicId(outlinePublicId);
        ThesisTopic topic = outline.getThesisTopic();

        // Chỉ GVHD chính được viết nhận xét; đồng GVHD chỉ có quyền xem
        if (isCoSupervisorOnly(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền ghi nhận xét đề cương"
            );
        }
        if (!isMainSupervisor(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không có quyền nhận xét đề cương của đề tài này"
            );
        }

        validateTopicAndSemesterActive(topic, "Học kỳ không còn trong thời gian xử lý đề cương");

        if (outline.getStatus() == null || outline.getOutlineFile() == null) {
            throw new AppException(ErrorCode.OUTLINE_NOT_SUBMITTED);
        }

        LocalDateTime now = LocalDateTime.now();
        SemesterDeadline deadline = getConfiguredOutlineDeadline(topic.getSemester().getId(), outline);
        validateGradingWindowOpen(deadline, now);

        // Nhận xét của GVHD chỉ mang tính góp ý, không đổi trạng thái hay mốc tiến trình
        String trimmedFeedback = request.getFeedback().trim();
        outline.setAdvisorFeedback(trimmedFeedback);
        thesisOutlineRepository.save(outline);

        if (outline.getId() != null) {
            thesisOutlineHistoryRepository
                    .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())
                    .ifPresent(latestHistory -> {
                        latestHistory.setAdvisorFeedback(trimmedFeedback);
                        thesisOutlineHistoryRepository.save(latestHistory);
                    });
        }

        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            notificationService.pushNotification(
                    "GVHD đã nhận xét đề cương của bạn.",
                    topic.getStudent().getAccount()
            );
            sendAdvisorFeedbackMailToStudent(topic, outline.getTitle(), trimmedFeedback);
        }
    }

    // =========================================================
    // 4. CÁC HÀM TRUY VẤN (READ-ONLY)
    // =========================================================

    @Override
    //@PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_OUTLINE') or hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public ThesisOutlineResponse getMyOutline(UUID semesterPublicId) {
        Account account = getCurrentAccount();
        Semester semester = findSemester(semesterPublicId);
        OutlineDeadlineHelper.DeadlineSnapshot deadline = OutlineDeadlineHelper.resolve(
                deadlineCheckService.getSvNopDeCuongDeadline(semester.getId())
        );

        Optional<ThesisTopic> topicOpt = thesisTopicRepository
                .findByStudentAccountIdAndSemesterId(account.getId(), semester.getId());
        if (topicOpt.isEmpty()) {
            return thesisOutlineMapping.toResponseFromTopicAndDeadline(null, deadline);
        }

        ThesisTopic topic = topicOpt.get();
        Optional<ThesisOutline> outlineOpt = thesisOutlineRepository.findByThesisTopicId(topic.getId());
        if (outlineOpt.isEmpty()) {
            return thesisOutlineMapping.toResponseFromTopicAndDeadline(topic, deadline);
        }

        ThesisOutline outline = outlineOpt.get();
        List<ThesisOutlineHistoryResponse> histories = loadOutlineHistories(outline.getId());
        return thesisOutlineMapping.toResponse(outline, histories, false, false, deadline);
    }

    @Override
    //@PreAuthorize("hasAuthority('VIEW_REVIEW_STUDENT') or hasAuthority('REVIEW_OUTLINE') or hasRole('COMMENTING_LECTURER')")
    @Transactional(readOnly = true)
    public List<ThesisOutlineResponse> getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status) {
        Teacher teacher = getCurrentTeacher();
        Semester semester = findSemester(semesterPublicId);

        List<ThesisOutline> outlines = thesisOutlineRepository
                .findForReviewerView(teacher.getId(), semester.getPublicId(), status);

        return outlines.stream()
                .map(o -> thesisOutlineMapping.toResponse(o, null, o.getStatus() != null, false))
                .toList();
    }

    @Override
    //@PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public List<ThesisOutlineResponse> getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status) {
        Teacher teacher = getCurrentTeacher();
        Semester semester = findSemester(semesterPublicId);

        List<ThesisOutline> outlines = thesisOutlineRepository
                .findForSupervisorView(teacher.getId(), semester.getPublicId(), status);

        List<ThesisOutlineResponse> responses = new ArrayList<>(outlines.stream()
                .map(o -> thesisOutlineMapping.toResponse(
                        o,
                        null,
                        false,
                        isMainSupervisor(o.getThesisTopic(), teacher)
                ))
                .toList());

        // Không lọc theo trạng thái: thêm cả sinh viên chưa có bản ghi đề cương (chưa nộp, chưa phân công GVNX)
        // để GVHD thấy đủ danh sách sinh viên mình hướng dẫn. Các dòng này không có publicId đề cương.
        if (status == null) {
            Set<Long> topicIdsWithOutline = outlines.stream()
                    .map(o -> o.getThesisTopic().getId())
                    .collect(Collectors.toSet());
            thesisTopicRepository.findForSupervisorInSemester(teacher.getId(), semester.getPublicId())
                    .stream()
                    .filter(topic -> !topicIdsWithOutline.contains(topic.getId()))
                    .map(topic -> thesisOutlineMapping.toResponseFromTopicAndDeadline(topic, null))
                    .forEach(responses::add);
        }

        return responses;
    }

    @Override
    //@PreAuthorize("hasAnyRole('STUDENT', 'COMMENTING_LECTURER', 'SUPERVISOR') or hasAnyAuthority('VIEW_TOPIC', 'SUBMIT_OUTLINE', 'VIEW_REVIEW_STUDENT', 'REVIEW_OUTLINE', 'VIEW_ADVISED_STUDENT')")
    @Transactional(readOnly = true)
    public ThesisOutlineResponse getOutlineDetail(UUID outlinePublicId) {
        Account account = getCurrentAccount();
        ThesisOutline outline = findOutlineByPublicId(outlinePublicId);
        ThesisTopic topic = outline.getThesisTopic();

        boolean isOwningStudent = topic != null
                && topic.getStudent() != null
                && topic.getStudent().getAccount() != null
                && topic.getStudent().getAccount().getId().equals(account.getId());

        Optional<Teacher> teacherOpt = isOwningStudent
                ? Optional.empty()
                : teacherService.findTeacherByEmail(account.getEmail());

        boolean isReviewer = teacherOpt.isPresent()
                && outline.getReviewer() != null
                && outline.getReviewer().getId().equals(teacherOpt.get().getId());
        boolean isMainSupervisor = teacherOpt.isPresent() && isMainSupervisor(topic, teacherOpt.get());
        boolean isCoSupervisor = teacherOpt.isPresent() && isCoSupervisor(topic, teacherOpt.get());

        if (!isOwningStudent && !isReviewer && !isMainSupervisor && !isCoSupervisor) {
            throw new AppException(ErrorCode.FORBIDDEN, "Bạn không có quyền truy cập thông tin đề cương này");
        }

        List<ThesisOutlineHistoryResponse> histories = loadOutlineHistories(outline.getId());
        return thesisOutlineMapping.toResponse(outline, histories, isReviewer, isMainSupervisor);
    }

    // =========================================================
    // 5. JOB TỰ ĐỘNG QUÉT HẾT HẠN NỘP ĐỀ CƯƠNG (PHA 4)
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredOutlineSubmissionDeadlines() {
        List<Semester> ongoingSemesters = semesterService.findOngoingSemesterEntities();
        if (ongoingSemesters.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (Semester semester : ongoingSemesters) {
            Optional<SemesterDeadline> deadlineOpt = deadlineCheckService.getSvNopDeCuongDeadline(semester.getId());
            if (!isStudentSubmissionClosed(deadlineOpt, now)) {
                continue;
            }

            // Đề tài STAGE_1 / STAGE_2 còn IN_PROGRESS (đề cương nộp song song với chốt tên)
            List<ThesisTopic> scanTopics = thesisTopicRepository.findTopicsForOutlineScan(semester.getId());
            if (scanTopics.isEmpty()) {
                continue;
            }

            List<Long> topicIds = scanTopics.stream().map(ThesisTopic::getId).toList();
            Map<Long, ThesisOutline> outlineByTopicId = thesisOutlineRepository.findAllByThesisTopicIdIn(topicIds)
                    .stream()
                    .collect(Collectors.toMap(
                            o -> o.getThesisTopic().getId(),
                            Function.identity(),
                            (first, second) -> first
                    ));

            for (ThesisTopic topic : scanTopics) {
                ThesisOutline outline = outlineByTopicId.get(topic.getId());

                // Ưu tiên 1: SV đã nộp đúng hạn đang chờ GV nhận xét chấm (PENDING) -> bỏ qua hoàn toàn
                if (outline != null
                        && (outline.getStatus() == OutlineStatus.PENDING
                        || outline.getStatus() == OutlineStatus.APPROVED)) {
                    continue;
                }

                // Ưu tiên 2: Chưa nộp (outline == null hoặc status == null) hoặc đang REQUEST_CHANGES -> đình chỉ đồ án
                if (outline != null && outline.getStatus() == OutlineStatus.REQUEST_CHANGES) {
                    outline.setStatus(OutlineStatus.REJECTED);
                    thesisOutlineRepository.save(outline);
                }

                topic.setStatus(TopicStatus.DISQUALIFIED);
                topic.setDisqualificationReason(DISQUALIFY_REASON_OUTLINE);
                thesisTopicRepository.save(topic);

                if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
                    String expiredMessage =
                            "Đã hết hạn nộp đề cương. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt đề cương đúng hạn.";
                    notificationService.pushNotification(
                            expiredMessage,
                            topic.getStudent().getAccount()
                    );
                    sendStudentOutlineMail(topic, OUTLINE_EXPIRED_MAIL_TITLE, expiredMessage, null, null);
                }
            }
        }
    }

    // =========================================================
    // HELPER METHODS
    // =========================================================

    private void validateTopicEligibleForSubmission(ThesisTopic topic) {
        if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        }
        // Phải đã được phân công GVHD chính và qua giai đoạn đăng ký GVHD.
        // Điều kiện có tên đề tài chính thức và cận trên STAGE_2 kiểm tra sau OUTLINE_ALREADY_FINALIZED
        if (topic.getLecturer() == null
                || topic.getCurrentStage() == null
                || topic.getCurrentStage().getOrder() < ThesisStage.STAGE_1_ADVISOR_ASSIGNED.getOrder()) {
            throw new AppException(ErrorCode.OUTLINE_STAGE_INVALID);
        }
    }

    // GV nhận xét chỉ duyệt ĐẠT khi GVHD đã xác nhận tên: có tên chính thức, đã lên STAGE_2
    // và không còn yêu cầu chốt tên / đổi tên PENDING
    private void validateTopicTitleConfirmedForApproval(ThesisTopic topic) {
        boolean hasOfficialName = topic.getName() != null && !topic.getName().isBlank();
        if (!hasOfficialName
                || topic.getCurrentStage() != ThesisStage.STAGE_2_TOPIC_CONFIRMED
                || topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(
                        topic.getId(), TopicTitleChangeStatus.PENDING)) {
            throw new AppException(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);
        }
    }

    private void validateTopicAndSemesterActive(ThesisTopic topic, String expiredSemesterMessage) {
        if (topic == null || topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        }
        if (topic.getSemester() == null || topic.getSemester().getStatus() != SemesterStatus.ONGOING) {
            throw new AppException(ErrorCode.FORBIDDEN, expiredSemesterMessage);
        }
    }

    private SemesterDeadline getConfiguredOutlineDeadline(Long semesterId, ThesisOutline outline) {
        SemesterDeadline deadline = findOutlineDeadline(semesterId, outline);
        if (deadline == null || deadline.getStartDate() == null) {
            throw new AppException(ErrorCode.OUTLINE_DEADLINE_NOT_FOUND);
        }
        return deadline;
    }

    // Mốc nộp đề cương gắn với đề cương, chưa có thì lấy mốc của học kỳ; có thể null (chưa thiết lập)
    private SemesterDeadline findOutlineDeadline(Long semesterId, ThesisOutline outline) {
        SemesterDeadline deadline = outline != null ? outline.getDeadline() : null;
        if (deadline == null) {
            deadline = deadlineCheckService.getSvNopDeCuongDeadline(semesterId).orElse(null);
        }
        return deadline;
    }

    // Sinh viên nộp đề cương: không kiểm tra giờ bắt đầu; chỉ chặn khi đã quá giờ kết thúc (nếu có)
    // hoặc mốc đang gia hạn chấm (EXTENDED) / đã đóng (COMPLETED)
    private void validateSubmissionWindowOpen(SemesterDeadline deadline, LocalDateTime now) {
        if (deadline == null) {
            return;
        }
        if (deadline.isEndedAt(now)
                || deadline.getStatus() == DeadlineStatus.EXTENDED
                || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED);
        }
    }

    private void validateGradingWindowOpen(SemesterDeadline deadline, LocalDateTime now) {
        if (now.isBefore(deadline.getStartDate())) {
            throw new AppException(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED);
        }
        // Hạn chấm = giờ kết thúc mốc, không có ân hạn: hết hạn là GV không chấm được nữa,
        // TBM gia hạn chấm (EXTENDED, lùi ngày kết thúc) nếu cần
        if (deadline.isEndedAt(now) || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(ErrorCode.OUTLINE_GRADING_CLOSED);
        }
    }

    private void validateReviewDecisionAndDeadline(
            SemesterDeadline deadline,
            OutlineStatus decision,
            LocalDateTime now
    ) {
        validateGradingWindowOpen(deadline, now);

        // TBM gia hạn chấm: SV không sửa được nữa, nên GV chỉ chốt kết quả cuối cùng ĐẠT / KHÔNG ĐẠT
        if (deadline.getStatus() == DeadlineStatus.EXTENDED) {
            if (decision != OutlineStatus.APPROVED && decision != OutlineStatus.REJECTED) {
                throw new AppException(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD);
            }
        } else {
            if (decision != OutlineStatus.APPROVED && decision != OutlineStatus.REQUEST_CHANGES) {
                throw new AppException(ErrorCode.OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD);
            }
        }
    }

    private boolean isStudentSubmissionClosed(Optional<SemesterDeadline> deadlineOpt, LocalDateTime now) {
        return deadlineOpt
                .filter(d -> d.getStartDate() != null)
                .map(d -> !now.isBefore(d.getStartDate())
                        && (d.isEndedAt(now)
                        || d.getStatus() == DeadlineStatus.EXTENDED
                        || d.getStatus() == DeadlineStatus.COMPLETED))
                .orElse(false);
    }

    private void applyTopicOutcomeForReview(ThesisTopic topic, OutlineStatus decision) {
        if (decision == OutlineStatus.APPROVED) {
            topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
            thesisTopicRepository.save(topic);
        } else if (decision == OutlineStatus.REJECTED) {
            topic.setStatus(TopicStatus.DISQUALIFIED);
            topic.setDisqualificationReason(DISQUALIFY_REASON_OUTLINE);
            thesisTopicRepository.save(topic);
        }
    }

    private void notifyStudentReviewOutcome(ThesisTopic topic, OutlineStatus decision, String feedback) {
        if (topic.getStudent() == null || topic.getStudent().getAccount() == null) {
            return;
        }
        String baseMessage = switch (decision) {
            case APPROVED -> "Đề cương của bạn đã được giảng viên nhận xét phê duyệt ĐẠT.";
            case REQUEST_CHANGES ->
                    "Đề cương của bạn cần chỉnh sửa theo góp ý của giảng viên nhận xét. Vui lòng sửa và nộp lại trước hạn.";
            case REJECTED ->
                    "Đề cương của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này.";
            case PENDING -> null;
        };
        if (baseMessage != null) {
            String message = (feedback != null && !feedback.isBlank())
                    ? baseMessage + " Nhận xét: " + feedback
                    : baseMessage;
            notificationService.pushNotification(message, topic.getStudent().getAccount());
            sendStudentOutlineMail(topic, OUTLINE_REVIEWED_MAIL_TITLE, baseMessage, topic.getName(), feedback);
        }
    }

    private void sendOutlineSubmittedMailToReviewer(
            Teacher reviewer,
            ThesisTopic topic,
            String outlineTitle,
            String submissionNote
    ) {
        if (reviewer == null
                || reviewer.getAccount() == null
                || !StringUtils.hasText(reviewer.getAccount().getEmail())) {
            return;
        }

        Account reviewerAccount = reviewer.getAccount();
        String reviewerName = thesisOutlineMapping.formatFullName(reviewerAccount);
        String studentName = getStudentName(topic);
        String studentCode = topic.getStudent() != null ? topic.getStudent().getStudentCode() : null;

        StringBuilder content = new StringBuilder();
        content.append(StringUtils.hasText(reviewerName)
                ? "Kính gửi Thầy/Cô " + reviewerName + ",\n\n"
                : "Kính gửi Thầy/Cô,\n\n");
        content.append("Sinh viên ").append(studentName);
        if (StringUtils.hasText(studentCode)) {
            content.append(" (").append(studentCode).append(")");
        }
        content.append(" đã nộp đề cương tốt nghiệp chờ Thầy/Cô thẩm định");
        if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
            content.append(" trong học kỳ ").append(topic.getSemester().getName());
        }
        content.append(".\n");
        if (StringUtils.hasText(outlineTitle)) {
            content.append("Tên đề tài/đề cương: ").append(outlineTitle).append("\n");
        }
        if (StringUtils.hasText(submissionNote)) {
            content.append("Ghi chú của sinh viên: ").append(submissionNote).append("\n");
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết và thẩm định đề cương.");

        sendMailAfterCommit(OUTLINE_SUBMITTED_MAIL_TITLE, content.toString(), List.of(reviewerAccount.getEmail()));
    }

    private void sendAdvisorFeedbackMailToStudent(ThesisTopic topic, String outlineTitle, String feedback) {
        String resolvedTitle = StringUtils.hasText(outlineTitle) ? outlineTitle : topic.getName();
        sendStudentOutlineMail(
                topic,
                OUTLINE_ADVISOR_FEEDBACK_MAIL_TITLE,
                "Giảng viên hướng dẫn đã gửi nhận xét góp ý cho đề cương của bạn.",
                resolvedTitle,
                feedback
        );
    }

    private void sendStudentOutlineMail(
            ThesisTopic topic,
            String mailTitle,
            String bodyMessage,
            String outlineTitle,
            String feedback
    ) {
        if (topic == null
                || topic.getStudent() == null
                || topic.getStudent().getAccount() == null
                || !StringUtils.hasText(topic.getStudent().getAccount().getEmail())) {
            return;
        }

        Account studentAccount = topic.getStudent().getAccount();
        String studentName = getStudentName(topic);

        StringBuilder content = new StringBuilder();
        content.append("Xin chào ").append(studentName).append(",\n\n");
        content.append(bodyMessage).append("\n");
        if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
            content.append("Học kỳ: ").append(topic.getSemester().getName()).append("\n");
        }
        if (StringUtils.hasText(outlineTitle)) {
            content.append("Đề tài/Đề cương: ").append(outlineTitle).append("\n");
        }
        if (StringUtils.hasText(feedback)) {
            content.append("Nhận xét: ").append(feedback).append("\n");
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết.");

        sendMailAfterCommit(mailTitle, content.toString(), List.of(studentAccount.getEmail()));
    }

    private void sendMailAfterCommit(String title, String content, List<String> recipientEmails) {
        if (sendGridMailService == null || recipientEmails == null || recipientEmails.isEmpty()) {
            return;
        }

        Runnable sendMail = () -> CompletableFuture.runAsync(() -> {
            try {
                sendGridMailService.sendBulk(title, content, recipientEmails);
            } catch (Exception e) {
                log.error("Gửi mail thông báo đề cương thất bại: {}", e.getMessage());
            }
        });

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendMail.run();
                }
            });
        } else {
            sendMail.run();
        }
    }

    private ThesisOutline findOutlineByPublicId(UUID outlinePublicId) {
        return thesisOutlineRepository.findByPublicId(outlinePublicId)
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_OUTLINE_NOT_FOUND));
    }

    private List<ThesisOutlineHistoryResponse> loadOutlineHistories(Long outlineId) {
        return thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outlineId)
                .stream()
                .map(thesisOutlineMapping::toHistoryResponse)
                .toList();
    }

    private String normalizeOptionalTitle(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String trimmed = title.trim();
        if (trimmed.length() > 500) {
            throw new AppException(ErrorCode.OUTLINE_TITLE_TOO_LONG);
        }
        return trimmed;
    }

    private String normalizeOptionalText(String text) {
        return (text == null || text.isBlank()) ? null : text.trim();
    }

    private String resolveOutlineTitle(String requestedTitle, ThesisOutline outline, ThesisTopic topic) {
        if (requestedTitle != null) {
            return requestedTitle;
        }
        if (outline.getTitle() != null && !outline.getTitle().isBlank()) {
            return outline.getTitle();
        }
        // Chỉ kế thừa tên chính thức (STAGE_2). Ở STAGE_1, thesis_topic.name có thể null hoặc là tên dự kiến
        // từ đơn đăng ký GVHD, không dùng làm tiêu đề; để null và lấy lại tên chính thức ở lần nộp sau
        if (topic.getCurrentStage() == ThesisStage.STAGE_2_TOPIC_CONFIRMED
                && topic.getName() != null && !topic.getName().isBlank()) {
            return topic.getName();
        }
        return null;
    }

    private boolean isMainSupervisor(ThesisTopic topic, Teacher teacher) {
        return topic != null
                && teacher != null
                && topic.getLecturer() != null
                && topic.getLecturer().getId().equals(teacher.getId());
    }

    private boolean isCoSupervisor(ThesisTopic topic, Teacher teacher) {
        return topic != null
                && teacher != null
                && topic.getCoLecturer() != null
                && topic.getCoLecturer().getId().equals(teacher.getId());
    }

    private boolean isCoSupervisorOnly(ThesisTopic topic, Teacher teacher) {
        return isCoSupervisor(topic, teacher) && !isMainSupervisor(topic, teacher);
    }

    private Account getCurrentAccount() {
        Account account = authenticationService.getAccountInfo();
        if (account == null || account.getId() == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED, "Không xác định được tài khoản đăng nhập");
        }
        if (!Boolean.TRUE.equals(account.getStatus())) {
            throw new AppException(ErrorCode.FORBIDDEN, "Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động");
        }
        return account;
    }

    private Teacher getCurrentTeacher() {
        Account account = getCurrentAccount();
        return teacherService.findTeacherByEmail(account.getEmail())
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN, "Tài khoản hiện tại không phải là giảng viên"));
    }

    private Semester findOngoingSemester() {
        List<Semester> semesters = semesterService.findOngoingSemesterEntities();
        if (semesters.isEmpty()) {
            throw new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        }
        if (semesters.size() > 1) {
            throw new AppException(ErrorCode.SEMESTER_CONFIG_INVALID, "Có nhiều hơn một học kỳ đang diễn ra");
        }
        return semesters.get(0);
    }

    private Semester findSemester(UUID semesterPublicId) {
        if (semesterPublicId == null) {
            return findOngoingSemester();
        }
        return semesterService.getSemesterEntity(semesterPublicId);
    }

    private String getStudentName(ThesisTopic topic) {
        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            String name = thesisOutlineMapping.formatFullName(topic.getStudent().getAccount());
            return name != null ? name : "Sinh viên";
        }
        return "Sinh viên";
    }
}

