package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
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
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.mapper.TopicTitleMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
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

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class TopicTitleServiceImpl implements TopicTitleService {

    /** Tên mốc dùng chung SV_CHINH_SUA_NOP_LAI_DE_CUONG khi hiển thị trong thông báo lỗi */
    private static final String TITLE_DEADLINE_LABEL = "nộp đề cương và cập nhật tên đề tài";
    private static final String INITIAL_TITLE_MAIL_TITLE =
            "[TLU GPMS] Thông báo yêu cầu chốt tên đề tài mới";
    private static final String CHANGE_TITLE_MAIL_TITLE =
            "[TLU GPMS] Thông báo yêu cầu đổi tên đề tài";
    private static final String REVIEW_TITLE_MAIL_TITLE =
            "[TLU GPMS] Thông báo kết quả duyệt tên đề tài";
    private static final String EXPIRED_TITLE_MAIL_TITLE =
            "[TLU GPMS] Thông báo đình chỉ đồ án do quá hạn chốt tên đề tài";

    private final TopicTitleHistoryRepository topicTitleHistoryRepository;
    private final ThesisTopicRepository thesisTopicRepository;
    private final TopicTitleMapping topicTitleMapping;
    private final AuthenticationService authenticationService;
    private final TeacherService teacherService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final SendGridMailService sendGridMailService;

    // =========================================================
    // 1. SINH VIÊN CHỐT TÊN ĐỀ TÀI LẦN ĐẦU (GIAI ĐOẠN 2)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REGISTER_TOPIC') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public void confirmInitialTitle(TopicTitleSubmitRequest request) {
        Account account = getCurrentAccount();
        Semester semester = findOngoingSemester();

        ThesisTopic topic = thesisTopicRepository
                .findByStudentAccountIdAndSemesterId(account.getId(), semester.getId())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"
                ));

        if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(
                    ErrorCode.TOPIC_NOT_IN_PROGRESS,
                    "Đề tài không ở trạng thái đang thực hiện"
            );
        }

        boolean isStageValid = topic.getCurrentStage() == ThesisStage.STAGE_1_ADVISOR_ASSIGNED
                || topic.getCurrentStage() == ThesisStage.STAGE_2_TOPIC_CONFIRMED;
        if (!isStageValid || topic.getName() != null) {
            throw new AppException(
                    ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE,
                    "Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu"
            );
        }

        // Chốt tên lần đầu dùng chung mốc đề cương SV_CHINH_SUA_NOP_LAI_DE_CUONG (đóng khi ngoài hạn hoặc đang EXTENDED)
        checkTopicConfirmationDeadlineOpen(semester.getId());

        // Kiểm tra chống gửi trùng lặp yêu cầu đang PENDING
        if (topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING)) {
            throw new AppException(
                    ErrorCode.TOPIC_TITLE_PENDING_EXISTS,
                    "Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận"
            );
        }

        String normalizedName = normalizeTopicName(request.getNewName());

        TopicTitleHistory history = TopicTitleHistory.builder()
                .thesisTopic(topic)
                .oldName(null)
                .newName(normalizedName)
                .status(TopicTitleChangeStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .build();

        topicTitleHistoryRepository.save(history);

        // Gửi thông báo SSE và email đến GVHD chính
        notifySupervisor(topic, "Sinh viên " + getStudentName(topic) + " đã gửi tên đề tài chính thức chờ bạn xác nhận.");
        sendTopicTitleRequestMailToSupervisor(topic, null, normalizedName, false);
    }

    // =========================================================
    // 2. SINH VIÊN XIN ĐỔI TÊN ĐỀ TÀI (SAU KHI ĐÃ CÓ TÊN CHÍNH THỨC)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('UPDATE_TOPIC') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public void requestChangeTitle(TopicTitleSubmitRequest request) {
        Account account = getCurrentAccount();
        Semester semester = findOngoingSemester();

        ThesisTopic topic = thesisTopicRepository
                .findByStudentAccountIdAndSemesterId(account.getId(), semester.getId())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"
                ));

        if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(
                    ErrorCode.TOPIC_NOT_IN_PROGRESS,
                    "Đề tài không ở trạng thái đang thực hiện"
            );
        }

        // Chỉ đổi tên khi đã có tên chính thức và đề cương chưa được duyệt ĐẠT (từ STAGE_3 trở đi bị chặn)
        if (topic.getCurrentStage() != ThesisStage.STAGE_2_TOPIC_CONFIRMED || topic.getName() == null) {
            throw new AppException(
                    ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE,
                    "Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt"
            );
        }

        // Đổi tên dùng chung mốc đề cương SV_CHINH_SUA_NOP_LAI_DE_CUONG (đóng khi ngoài hạn hoặc đang gia hạn chấm EXTENDED)
        checkTopicConfirmationDeadlineOpen(semester.getId());

        // Kiểm tra chống gửi trùng lặp yêu cầu đang PENDING
        if (topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING)) {
            throw new AppException(
                    ErrorCode.TOPIC_TITLE_PENDING_EXISTS,
                    "Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận"
            );
        }

        String normalizedName = normalizeTopicName(request.getNewName());
        if (normalizedName.equalsIgnoreCase(topic.getName())) {
            throw new AppException(
                    ErrorCode.TOPIC_NEW_NAME_UNCHANGED,
                    "Tên đề tài mới trùng với tên đề tài hiện tại"
            );
        }

        TopicTitleHistory history = TopicTitleHistory.builder()
                .thesisTopic(topic)
                .oldName(topic.getName())
                .newName(normalizedName)
                .status(TopicTitleChangeStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .build();

        topicTitleHistoryRepository.save(history);

        // Gửi thông báo SSE và email đến GVHD chính
        notifySupervisor(topic, "Sinh viên " + getStudentName(topic) + " đã gửi yêu cầu xin đổi tên đề tài.");
        sendTopicTitleRequestMailToSupervisor(topic, topic.getName(), normalizedName, true);
    }

    // =========================================================
    // 3. GIẢNG VIÊN HƯỚNG DẪN CHÍNH DUYỆT HOẶC TỪ CHỐI
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_TOPIC') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public void reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request) {
        if (request.getDecision() == null) {
            throw new AppException(ErrorCode.TOPIC_TITLE_DECISION_NULL);
        }
        if (request.getDecision() != TopicTitleChangeStatus.APPROVED && request.getDecision() != TopicTitleChangeStatus.REJECTED) {
            throw new AppException(ErrorCode.TOPIC_TITLE_DECISION_INVALID);
        }

        Teacher currentTeacher = getCurrentTeacher();

        TopicTitleHistory history = topicTitleHistoryRepository.findByPublicId(historyPublicId)
                .orElseThrow(() -> new AppException(
                        ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND,
                        "Không tìm thấy yêu cầu chốt/đổi tên đề tài"
                ));

        ThesisTopic topic = history.getThesisTopic();

        // Kiểm tra quyền hạn: Chỉ GVHD chính được duyệt; đồng GVHD chỉ được xem
        if (topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(currentTeacher.getId())
                && (topic.getLecturer() == null || !topic.getLecturer().getId().equals(currentTeacher.getId()))) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài"
            );
        }

        if (topic.getLecturer() == null || !topic.getLecturer().getId().equals(currentTeacher.getId())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không có quyền xử lý yêu cầu của đề tài này"
            );
        }

        if (history.getStatus() != TopicTitleChangeStatus.PENDING) {
            throw new AppException(
                    ErrorCode.TOPIC_TITLE_NOT_PENDING,
                    "Yêu cầu này đã được xử lý trước đó"
            );
        }

        if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(
                    ErrorCode.TOPIC_NOT_IN_PROGRESS,
                    "Đề tài không ở trạng thái đang thực hiện"
            );
        }

        if (topic.getSemester() == null || topic.getSemester().getStatus() != SemesterStatus.ONGOING) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Học kỳ không còn trong thời gian xử lý tên đề tài"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        // Chốt tên lần đầu khi đề tài chưa có tên (oldName == null hoặc topic.getName() == null);
        // Đổi tên khi đề tài đã có tên chính thức và ở STAGE_2_TOPIC_CONFIRMED
        boolean isInitialConfirmation = history.getOldName() == null || topic.getName() == null;
        boolean isTitleChange = !isInitialConfirmation && topic.getCurrentStage() == ThesisStage.STAGE_2_TOPIC_CONFIRMED;
        if (!isInitialConfirmation && !isTitleChange) {
            throw new AppException(
                    ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE,
                    "Đề tài không ở giai đoạn hợp lệ để thực hiện thao tác này"
            );
        }

        // Chốt tên và đổi tên dùng chung mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG
        // (Cho phép GVHD chính duyệt khi đang mở hoặc đang trong thời gian gia hạn chấm EXTENDED)
        checkConfirmationDeadlineForTeacherReview(topic.getSemester().getId(), isInitialConfirmation, now);

        history.setStatus(request.getDecision());
        history.setReviewer(currentTeacher);
        history.setReviewedAt(now);

        if (request.getDecision() == TopicTitleChangeStatus.APPROVED) {
            topic.setName(history.getNewName());
            topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
            thesisTopicRepository.save(topic);
        }

        topicTitleHistoryRepository.save(history);

        // Bắn thông báo SSE cho Sinh viên
        notifyStudent(topic, history, request.getDecision());
    }

    // =========================================================
    // 4. SINH VIÊN XEM ĐỀ TÀI & LỊCH SỬ TÊN CỦA MÌNH
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_TOPIC') or hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public StudentTopicOverviewResponse getMyTopicAndHistory(UUID semesterPublicId) {
        Account account = getCurrentAccount();
        Semester semester = findSemester(semesterPublicId);

        Optional<ThesisTopic> topicOpt = thesisTopicRepository
                .findByStudentAccountIdAndSemesterId(account.getId(), semester.getId());

        // Chốt tên và đổi tên dùng chung mốc đề cương, khớp với GET /outline/my-outline
        OutlineDeadlineHelper.DeadlineSnapshot deadline = OutlineDeadlineHelper.resolve(
                deadlineCheckService.getSvNopDeCuongDeadline(semester.getId())
        );

        if (topicOpt.isEmpty()) {
            return topicTitleMapping.toOverviewResponse(null, List.of(), deadline);
        }

        ThesisTopic topic = topicOpt.get();
        List<TopicTitleHistory> histories = topicTitleHistoryRepository
                .findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());

        List<TopicTitleHistoryResponse> historyResponses = histories.stream()
                .map(h -> topicTitleMapping.toResponse(h, false))
                .toList();

        return topicTitleMapping.toOverviewResponse(topic, historyResponses, deadline);
    }

    // =========================================================
    // 5. GIẢNG VIÊN XEM DANH SÁCH YÊU CẦU CẦN XỬ LÝ / THEO DÕI
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasAuthority('REVIEW_TOPIC') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public List<TopicTitleHistoryResponse> getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status) {
        Teacher teacher = getCurrentTeacher();
        Semester semester = findSemester(semesterPublicId);

        List<TopicTitleHistory> histories = topicTitleHistoryRepository
                .findForAdvisorView(teacher.getId(), semester.getPublicId(), status);

        return histories.stream()
                .map(h -> {
                    boolean canReview = h.getThesisTopic() != null
                            && h.getThesisTopic().getLecturer() != null
                            && h.getThesisTopic().getLecturer().getId().equals(teacher.getId());
                    return topicTitleMapping.toResponse(h, canReview);
                })
                .toList();
    }

    // =========================================================
    // 6. GIẢNG VIÊN XEM LỊCH SỬ TÊN CỦA MỘT ĐỀ TÀI CỤ THỂ
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasAuthority('REVIEW_TOPIC') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public List<TopicTitleHistoryResponse> getTopicHistoryForSupervisor(UUID topicPublicId) {
        Teacher teacher = getCurrentTeacher();

        ThesisTopic topic = thesisTopicRepository.findByPublicId(topicPublicId)
                .orElseThrow(() -> new AppException(
                        ErrorCode.THESIS_TOPIC_NOT_FOUND,
                        "Không tìm thấy đề tài đồ án"
                ));

        boolean isMainSupervisor = topic.getLecturer() != null && topic.getLecturer().getId().equals(teacher.getId());
        boolean isCoSupervisor = topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(teacher.getId());

        if (!isMainSupervisor && !isCoSupervisor) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không có quyền truy cập thông tin đề tài này"
            );
        }

        List<TopicTitleHistory> histories = topicTitleHistoryRepository
                .findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());

        return histories.stream()
                .map(h -> topicTitleMapping.toResponse(h, isMainSupervisor))
                .toList();
    }

    // =========================================================
    // 7. SCHEDULED TASK XỬ LÝ HẾT HẠN CHỐT TÊN ĐỀ TÀI
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredTopicConfirmationDeadlines() {
        List<Semester> ongoingSemesters = semesterService.findOngoingSemesterEntities();
        if (ongoingSemesters.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (Semester semester : ongoingSemesters) {
            Optional<SemesterDeadline> deadlineOpt =
                    deadlineCheckService.getSvNopDeCuongDeadline(semester.getId());

            boolean isSubmissionClosed = deadlineOpt
                    .filter(d -> d.getStartDate() != null)
                    .map(d -> !now.isBefore(d.getStartDate())
                            && (d.isEndedAt(now)
                            || d.getStatus() == DeadlineStatus.EXTENDED
                            || d.getStatus() == DeadlineStatus.COMPLETED))
                    .orElse(false);

            if (!isSubmissionClosed) {
                continue;
            }

            // Lấy danh sách ID các đề tài đang có bản ghi PENDING (Ưu tiên cao nhất: Bỏ qua hoàn toàn)
            Set<Long> pendingTopicIds = topicTitleHistoryRepository
                    .findTopicIdsWithStatusInSemester(semester.getId(), TopicTitleChangeStatus.PENDING);

            List<ThesisTopic> stage1Topics = thesisTopicRepository
                    .findStage1TopicsForConfirmationScan(semester.getId());

            for (ThesisTopic topic : stage1Topics) {
                if (pendingTopicIds.contains(topic.getId())) {
                    // GVHD chưa xử lý: Job bỏ qua hoàn toàn để TBM gia hạn nếu cần, sinh viên không bị loại oan
                    continue;
                }

                // Không có tên được xác nhận và không có bản PENDING -> áp dụng hậu quả
                applyNoConfirmedTitleConsequence(topic);
                thesisTopicRepository.save(topic);
                notifyAutoProcessedDeadline(topic);
            }
        }
    }

    // =========================================================
    // HELPER METHODS
    // =========================================================

    private void applyNoConfirmedTitleConsequence(ThesisTopic topic) {
        // Không dùng tên đề tài dự kiến ở đơn đăng ký GVHD: hết hạn mà chưa có tên chính thức thì đình chỉ đồ án trong kỳ
        topic.setStatus(TopicStatus.DISQUALIFIED);
        topic.setDisqualificationReason("Không chốt tên đề tài đúng hạn");
    }

    private void notifyAutoProcessedDeadline(ThesisTopic topic) {
        if (topic.getStudent() == null || topic.getStudent().getAccount() == null) {
            return;
        }
        String message = "Đã hết hạn chốt tên đề tài. Đồ án của bạn đã bị đình chỉ do không chốt tên đề tài đúng hạn.";
        Account studentAccount = topic.getStudent().getAccount();
        notificationService.pushNotification(message, studentAccount);

        if (StringUtils.hasText(studentAccount.getEmail())) {
            String studentName = getStudentName(topic);
            StringBuilder content = new StringBuilder();
            content.append("Xin chào ").append(studentName).append(",\n\n");
            content.append(message).append("\n");
            if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
                content.append("Học kỳ: ").append(topic.getSemester().getName()).append("\n");
            }
            content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết.");
            sendMailAfterCommit(EXPIRED_TITLE_MAIL_TITLE, content.toString(), List.of(studentAccount.getEmail()));
        }
    }

    /**
     * Chốt tên lần đầu và đổi tên đề tài dùng chung mốc đề cương SV_CHINH_SUA_NOP_LAI_DE_CUONG.
     */
    private SemesterDeadline getConfiguredConfirmationDeadline(Long semesterId) {
        Optional<SemesterDeadline> deadlineOpt = deadlineCheckService.getSvNopDeCuongDeadline(semesterId);
        if (deadlineOpt.isEmpty()
                || deadlineOpt.get().getStartDate() == null) {
            throw new AppException(
                    ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND,
                    "Chưa cấu hình thời hạn " + TITLE_DEADLINE_LABEL + " cho học kỳ này"
            );
        }
        return deadlineOpt.get();
    }

    private void checkTopicConfirmationDeadlineOpen(Long semesterId) {
        SemesterDeadline deadline = getConfiguredConfirmationDeadline(semesterId);
        LocalDateTime now = LocalDateTime.now();

        // Đồng bộ với luồng nộp đề cương: chỉ mở cho sinh viên khi ở trong [startDate, endDate] và không ở trạng thái EXTENDED / COMPLETED
        if (now.isBefore(deadline.getStartDate())
                || deadline.isEndedAt(now)
                || deadline.getStatus() == DeadlineStatus.EXTENDED
                || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(
                    ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED,
                    "Thời hạn " + TITLE_DEADLINE_LABEL + " chưa mở hoặc đã kết thúc"
            );
        }
    }

    private void checkConfirmationDeadlineForTeacherReview(Long semesterId, boolean isInitialConfirmation, LocalDateTime now) {
        SemesterDeadline deadline = getConfiguredConfirmationDeadline(semesterId);

        if (now.isBefore(deadline.getStartDate())) {
            throw new AppException(
                    ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED,
                    "Thời hạn " + TITLE_DEADLINE_LABEL + " chưa mở hoặc đã kết thúc"
            );
        }

        if (deadline.isEndedAt(now) || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            String targetAction = isInitialConfirmation ? "tên đề tài" : "yêu cầu đổi tên đề tài";
            throw new AppException(
                    ErrorCode.TOPIC_CONFIRMATION_GRADING_CLOSED,
                    "Đã quá thời hạn giảng viên xác nhận " + targetAction + ", vui lòng liên hệ Trưởng bộ môn gia hạn chấm"
            );
        }
    }

    private Account getCurrentAccount() {
        Account account = authenticationService.getAccountInfo();
        if (account == null || account.getId() == null) {
            throw new AppException(
                    ErrorCode.UNAUTHORIZED,
                    "Không xác định được tài khoản đăng nhập"
            );
        }
        if (!Boolean.TRUE.equals(account.getStatus())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động"
            );
        }
        return account;
    }

    private Teacher getCurrentTeacher() {
        Account account = getCurrentAccount();
        return teacherService.findTeacherByEmail(account.getEmail())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Tài khoản hiện tại không phải là giảng viên"
                ));
    }

    private Semester findOngoingSemester() {
        List<Semester> semesters = semesterService.findOngoingSemesterEntities();
        if (semesters.isEmpty()) {
            throw new AppException(
                    ErrorCode.CURRENT_SEMESTER_NOT_FOUND
            );
        }
        if (semesters.size() > 1) {
            throw new AppException(
                    ErrorCode.SEMESTER_CONFIG_INVALID,
                    "Có nhiều hơn một học kỳ đang diễn ra"
            );
        }
        return semesters.get(0);
    }

    private Semester findSemester(UUID semesterPublicId) {
        if (semesterPublicId == null) {
            return findOngoingSemester();
        }
        return semesterService.getSemesterEntity(semesterPublicId);
    }

    private String normalizeTopicName(String topicName) {
        if (topicName == null || topicName.isBlank()) {
            throw new AppException(
                    ErrorCode.TOPIC_NAME_EMPTY,
                    "Tên đề tài không được để trống"
            );
        }
        String trimmed = topicName.trim();
        if (trimmed.length() > 500) {
            throw new AppException(
                    ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG,
                    "Tên đề tài không được vượt quá 500 ký tự"
            );
        }
        return trimmed;
    }

    private String getStudentName(ThesisTopic topic) {
        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            String name = topicTitleMapping.formatFullName(topic.getStudent().getAccount());
            return name != null ? name : "Sinh viên";
        }
        return "Sinh viên";
    }

    private void notifySupervisor(ThesisTopic topic, String message) {
        if (topic.getLecturer() != null && topic.getLecturer().getAccount() != null) {
            notificationService.pushNotification(message, topic.getLecturer().getAccount());
        }
    }

    private void notifyStudent(ThesisTopic topic, TopicTitleHistory history, TopicTitleChangeStatus decision) {
        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            Account studentAccount = topic.getStudent().getAccount();
            String decisionStr = decision == TopicTitleChangeStatus.APPROVED ? "được phê duyệt" : "bị từ chối";
            String msg = "Yêu cầu tên đề tài \"" + history.getNewName() + "\" của bạn đã " + decisionStr + ".";
            notificationService.pushNotification(msg, studentAccount);

            if (StringUtils.hasText(studentAccount.getEmail())) {
                String studentName = getStudentName(topic);
                StringBuilder content = new StringBuilder();
                content.append("Xin chào ").append(studentName).append(",\n\n");
                content.append(msg).append("\n");
                if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
                    content.append("Học kỳ: ").append(topic.getSemester().getName()).append("\n");
                }
                content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết.");
                sendMailAfterCommit(REVIEW_TITLE_MAIL_TITLE, content.toString(), List.of(studentAccount.getEmail()));
            }
        }
    }

    private void sendTopicTitleRequestMailToSupervisor(
            ThesisTopic topic,
            String oldName,
            String newName,
            boolean isChangeRequest
    ) {
        if (topic.getLecturer() == null
                || topic.getLecturer().getAccount() == null
                || !StringUtils.hasText(topic.getLecturer().getAccount().getEmail())) {
            return;
        }

        Account supervisorAccount = topic.getLecturer().getAccount();
        String supervisorName = topicTitleMapping.formatFullName(supervisorAccount);
        String studentName = getStudentName(topic);
        String studentCode = topic.getStudent() != null ? topic.getStudent().getStudentCode() : null;

        StringBuilder content = new StringBuilder();
        content.append(StringUtils.hasText(supervisorName)
                ? "Kính gửi Thầy/Cô " + supervisorName + ",\n\n"
                : "Kính gửi Thầy/Cô,\n\n");
        content.append("Sinh viên ").append(studentName);
        if (StringUtils.hasText(studentCode)) {
            content.append(" (").append(studentCode).append(")");
        }
        content.append(isChangeRequest
                ? " đã gửi yêu cầu xin đổi tên đề tài chờ Thầy/Cô xem xét"
                : " đã gửi tên đề tài chính thức chờ Thầy/Cô xác nhận");
        if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
            content.append(" trong học kỳ ").append(topic.getSemester().getName());
        }
        content.append(".\n");
        if (isChangeRequest && StringUtils.hasText(oldName)) {
            content.append("Tên đề tài hiện tại: ").append(oldName).append("\n");
            content.append("Tên đề tài đề xuất mới: ").append(newName).append("\n");
        } else if (StringUtils.hasText(newName)) {
            content.append("Tên đề tài đề xuất: ").append(newName).append("\n");
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết và phê duyệt.");

        String mailTitle = isChangeRequest ? CHANGE_TITLE_MAIL_TITLE : INITIAL_TITLE_MAIL_TITLE;
        sendMailAfterCommit(mailTitle, content.toString(), List.of(supervisorAccount.getEmail()));
    }

    private void sendMailAfterCommit(String title, String content, List<String> recipientEmails) {
        if (sendGridMailService == null || recipientEmails == null || recipientEmails.isEmpty()) {
            return;
        }

        Runnable sendMail = () -> CompletableFuture.runAsync(() -> {
            try {
                sendGridMailService.sendBulk(title, content, recipientEmails);
            } catch (Exception e) {
                log.error("Gửi mail thông báo tên đề tài thất bại: {}", e.getMessage());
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
}

