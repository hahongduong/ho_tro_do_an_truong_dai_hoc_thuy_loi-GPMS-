package com.example.tlu_gpms_system.features.report.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.file.DocumentFileValidator;
import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismPrecheckResult;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismReportExtractorService;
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
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import com.example.tlu_gpms_system.features.report.dto.response.PlagiarismPrecheckResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportHistoryResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.mapper.ThesisReportMapping;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportHistoryRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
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

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThesisReportServiceImpl implements ThesisReportService {

    private static final String DISQUALIFY_REASON_REPORT = "Không hoàn thành phê duyệt báo cáo đúng hạn";
    private static final String PROGRESS_REPORT_MAIL_TITLE =
            "[TLU GPMS] Thông báo phiếu theo dõi tiến độ đồ án";
    private static final String FINAL_REPORT_SUBMITTED_MAIL_TITLE =
            "[TLU GPMS] Thông báo sinh viên nộp báo cáo hoàn thiện (Final Report)";
    private static final String FINAL_REPORT_REVIEWED_MAIL_TITLE =
            "[TLU GPMS] Thông báo kết quả thẩm định báo cáo hoàn thiện (Final Report)";
    private static final String FINAL_REPORT_EXPIRED_MAIL_TITLE =
            "[TLU GPMS] Thông báo đình chỉ đồ án do quá hạn nộp báo cáo Final";

    private final ThesisProgressReportRepository thesisProgressReportRepository;
    private final ThesisFinalReportRepository thesisFinalReportRepository;
    private final ThesisFinalReportHistoryRepository thesisFinalReportHistoryRepository;
    private final ThesisReportMapping thesisReportMapping;
    private final ThesisTopicService thesisTopicService;
    private final AuthenticationService authenticationService;
    private final TeacherService teacherService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final CloudinaryFunction cloudinaryFunction;
    private final PlagiarismReportExtractorService plagiarismReportExtractorService;
    private final SendGridMailService sendGridMailService;

    // =========================================================
    // 1. GVHD CHÍNH NỘP PHIẾU THEO DÕI TIẾN ĐỘ (PHA 1)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('SUBMIT_PROGRESS_FORM') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public void submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote) {
        if (topicPublicId == null) {
            throw new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND);
        }

        Teacher currentTeacher = getCurrentTeacher();
        ThesisTopic topic = thesisTopicService.getTopicByPublicId(topicPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));

        // Chỉ GVHD chính được nộp phiếu theo dõi tiến độ; đồng GVHD chỉ có quyền xem
        if (isCoSupervisorOnly(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền nộp phiếu theo dõi tiến độ"
            );
        }
        if (!isMainSupervisor(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không phải giảng viên hướng dẫn chính của đề tài này"
            );
        }

        validateTopicAndSemesterActive(topic, "Học kỳ không còn trong thời gian nộp phiếu theo dõi tiến độ");

        if (topic.getCurrentStage() != ThesisStage.STAGE_3_OUTLINE_APPROVED) {
            throw new AppException(ErrorCode.REPORT_STAGE_INVALID);
        }

        LocalDateTime now = LocalDateTime.now();
        SemesterDeadline deadline = findReportDeadline(topic.getSemester().getId(), null);
        validateProgressReportWindowOpen(deadline, now);

        DocumentFileValidator.validateDocumentFile(
                file,
                ErrorCode.REPORT_FILE_EMPTY,
                ErrorCode.REPORT_FILE_INVALID_FORMAT,
                ErrorCode.REPORT_FILE_TOO_LARGE
        );

        String fileUrl = cloudinaryFunction.uploadFile(file);

        ThesisProgressReport progressReport = thesisProgressReportRepository.findByThesisTopicId(topic.getId())
                .orElseGet(() -> ThesisProgressReport.builder()
                        .thesisTopic(topic)
                        .build());

        progressReport.setSupervisor(currentTeacher);
        progressReport.setProgressFile(fileUrl);
        progressReport.setSupervisorNote(normalizeOptionalText(supervisorNote));
        progressReport.setSubmittedAt(now);
        thesisProgressReportRepository.save(progressReport);

        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            notificationService.pushNotification(
                    "GVHD đã nộp phiếu theo dõi tiến độ.",
                    topic.getStudent().getAccount()
            );
            sendStudentReportMail(
                    topic,
                    PROGRESS_REPORT_MAIL_TITLE,
                    "Giảng viên hướng dẫn đã nộp/cập nhật phiếu theo dõi tiến độ cho đồ án của bạn.",
                    null,
                    progressReport.getSupervisorNote()
            );
        }
    }

    // =========================================================
    // 2. SINH VIÊN NỘP / NỘP LẠI BÁO CÁO FINAL (PHA 2)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public void submitFinalReport(MultipartFile file) {
        DocumentFileValidator.validateDocumentFile(
                file,
                ErrorCode.REPORT_FILE_EMPTY,
                ErrorCode.REPORT_FILE_INVALID_FORMAT,
                ErrorCode.REPORT_FILE_TOO_LARGE
        );

        Account account = getCurrentAccount();
        Semester semester = findOngoingSemester();

        ThesisTopic topic = thesisTopicService
                .getTopicByStudentAccountIdAndSemesterId(account.getId(), semester.getId())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"
                ));

        validateTopicEligibleForReportSubmission(topic);

        ThesisFinalReport existingReport = thesisFinalReportRepository.findByThesisTopicId(topic.getId())
                .orElse(null);

        if (existingReport != null
                && (existingReport.getStatus() == FinalReportStatus.APPROVED
                || existingReport.getStatus() == FinalReportStatus.REJECTED)) {
            throw new AppException(ErrorCode.FINAL_REPORT_ALREADY_FINALIZED);
        }

        LocalDateTime now = LocalDateTime.now();
        SemesterDeadline deadline = findReportDeadline(semester.getId(), existingReport);
        validateStudentSubmissionWindowOpen(deadline, now);

        String fileUrl = cloudinaryFunction.uploadFile(file);

        ThesisFinalReport targetReport = existingReport != null
                ? existingReport
                : ThesisFinalReport.builder()
                        .thesisTopic(topic)
                        .supervisor(topic.getLecturer())
                        .deadline(deadline)
                        .build();

        if (targetReport.getSupervisor() == null) {
            targetReport.setSupervisor(topic.getLecturer());
        }
        if (targetReport.getDeadline() == null) {
            targetReport.setDeadline(deadline);
        }

        boolean isPendingBefore = targetReport.getStatus() == FinalReportStatus.PENDING;

        // Nếu nộp lần đầu (status == null) hoặc nộp lại sau khi bị yêu cầu sửa (status == REQUEST_CHANGES),
        // reset kết quả thẩm định cũ trên bản ghi báo cáo chính (lịch sử lượt cũ đã lưu trong ThesisFinalReportHistory)
        if (!isPendingBefore) {
            targetReport.setPlagiarismRate(null);
            targetReport.setPlagiarismFile(null);
            targetReport.setSupervisorFeedback(null);
            targetReport.setReviewedAt(null);
        }

        targetReport.setFinalReportFile(fileUrl);
        targetReport.setStatus(FinalReportStatus.PENDING);
        targetReport.setSubmittedAt(now);
        ThesisFinalReport persistedReport = thesisFinalReportRepository.save(targetReport);
        ThesisFinalReport historyReport = persistedReport != null ? persistedReport : targetReport;

        // Nếu nộp lại khi đơn đang PENDING -> cập nhật ngay trên bản ghi lịch sử PENDING hiện tại
        // Nếu nộp lần đầu hoặc nộp lại sau REQUEST_CHANGES -> tạo bản ghi lịch sử mới
        if (isPendingBefore && historyReport.getId() != null) {
            Optional<ThesisFinalReportHistory> pendingHistoryOpt = thesisFinalReportHistoryRepository
                    .findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                            historyReport.getId(),
                            FinalReportStatus.PENDING
                    );
            if (pendingHistoryOpt.isPresent()) {
                ThesisFinalReportHistory pendingHistory = pendingHistoryOpt.get();
                pendingHistory.setFinalHistoryFile(fileUrl);
                pendingHistory.setSubmittedAt(now);
                thesisFinalReportHistoryRepository.save(pendingHistory);
            } else {
                ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                        .finalReport(historyReport)
                        .finalHistoryFile(fileUrl)
                        .status(FinalReportStatus.PENDING)
                        .submittedAt(now)
                        .build();
                thesisFinalReportHistoryRepository.save(history);
            }
        } else {
            ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                    .finalReport(historyReport)
                    .finalHistoryFile(fileUrl)
                    .status(FinalReportStatus.PENDING)
                    .submittedAt(now)
                    .build();
            thesisFinalReportHistoryRepository.save(history);
        }

        if (topic.getLecturer() != null && topic.getLecturer().getAccount() != null) {
            notificationService.pushNotification(
                    "Sinh viên " + getStudentName(topic) + " đã nộp báo cáo hoàn thiện (Final Report).",
                    topic.getLecturer().getAccount()
            );
            sendFinalReportSubmittedMailToSupervisor(topic);
        }
    }

    // =========================================================
    // 3. GVHD CHÍNH KIỂM TRA ĐẠO VĂN & THẨM ĐỊNH BÁO CÁO (PHA 3)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_REPORT') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public void reviewFinalReport(
            UUID finalReportPublicId,
            Double plagiarismRate,
            MultipartFile plagiarismFile,
            FinalReportStatus decision,
            String feedback
    ) {
        if (decision == null) {
            throw new AppException(ErrorCode.FINAL_REPORT_DECISION_NULL);
        }
        if (plagiarismRate == null) {
            throw new AppException(ErrorCode.PLAGIARISM_RATE_REQUIRED);
        }
        if (plagiarismRate.isNaN() || plagiarismRate.isInfinite() || plagiarismRate < 0.0 || plagiarismRate > 100.0) {
            throw new AppException(ErrorCode.PLAGIARISM_RATE_INVALID);
        }
        if (decision == FinalReportStatus.APPROVED && plagiarismRate > 35.0) {
            throw new AppException(ErrorCode.PLAGIARISM_RATE_EXCEEDED);
        }
        DocumentFileValidator.validateDocumentFile(
                plagiarismFile,
                ErrorCode.REPORT_FILE_EMPTY,
                ErrorCode.REPORT_FILE_INVALID_FORMAT,
                ErrorCode.REPORT_FILE_TOO_LARGE
        );

        Teacher currentTeacher = getCurrentTeacher();
        ThesisFinalReport report = findFinalReportByPublicId(finalReportPublicId);
        ThesisTopic topic = report.getThesisTopic();

        // Chỉ GVHD chính được thẩm định báo cáo; đồng GVHD chỉ có quyền xem
        if (isCoSupervisorOnly(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo"
            );
        }
        if (!isMainSupervisor(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không phải giảng viên hướng dẫn chính của đề tài này"
            );
        }

        validateTopicAndSemesterActive(topic, "Học kỳ không còn trong thời gian thẩm định báo cáo");

        if (report.getStatus() != FinalReportStatus.PENDING) {
            throw new AppException(ErrorCode.FINAL_REPORT_NOT_PENDING);
        }

        LocalDateTime now = LocalDateTime.now();
        SemesterDeadline deadline = getConfiguredReportDeadline(topic.getSemester().getId(), report);
        validateReviewDecisionAndDeadline(deadline, decision, now);

        // Điều kiện tiên quyết: GVHD phải đã nộp Phiếu theo dõi tiến độ trước khi ra quyết định
        if (!thesisProgressReportRepository.existsByThesisTopicId(topic.getId())) {
            throw new AppException(ErrorCode.PROGRESS_REPORT_NOT_SUBMITTED);
        }

        // Tự động bóc tách và đối chiếu file PDF báo cáo kiểm tra trùng lặp
        String expectedStudentCode = (topic.getStudent() != null) ? topic.getStudent().getStudentCode() : null;
        if (expectedStudentCode == null || expectedStudentCode.isBlank()) {
            throw new AppException(ErrorCode.EXPECTED_STUDENT_ID_REQUIRED);
        }

        try {
            plagiarismReportExtractorService.verifyAndValidateStrict(
                    plagiarismFile,
                    plagiarismRate,
                    expectedStudentCode
            );
        } catch (IOException e) {
            log.error("Lỗi khi đọc file PDF báo cáo kiểm tra trùng lặp: ", e);
            throw new AppException(ErrorCode.REPORT_FILE_INVALID_FORMAT);
        }

        String plagiarismUrl = cloudinaryFunction.uploadFile(plagiarismFile);
        String trimmedFeedback = normalizeOptionalText(feedback);

        // Cập nhật bản ghi lịch sử PENDING gần nhất
        thesisFinalReportHistoryRepository
                .findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(report.getId(), FinalReportStatus.PENDING)
                .ifPresent(history -> {
                    history.setPlagiarismRate(plagiarismRate);
                    history.setPlagiarismHistoryFile(plagiarismUrl);
                    history.setSupervisorFeedback(trimmedFeedback);
                    history.setStatus(decision);
                    history.setReviewedAt(now);
                    thesisFinalReportHistoryRepository.save(history);
                });

        report.setPlagiarismRate(plagiarismRate);
        report.setPlagiarismFile(plagiarismUrl);
        report.setSupervisorFeedback(trimmedFeedback);
        report.setStatus(decision);
        report.setReviewedAt(now);
        thesisFinalReportRepository.save(report);

        applyTopicOutcomeForReview(topic, decision);
        notifyStudentReviewOutcome(topic, decision, plagiarismRate, trimmedFeedback);
    }

    @Override
    @PreAuthorize("hasAuthority('REVIEW_REPORT') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public PlagiarismPrecheckResponse precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile) {
        DocumentFileValidator.validateDocumentFile(
                plagiarismFile,
                ErrorCode.REPORT_FILE_EMPTY,
                ErrorCode.REPORT_FILE_INVALID_FORMAT,
                ErrorCode.REPORT_FILE_TOO_LARGE
        );

        Teacher currentTeacher = getCurrentTeacher();
        ThesisFinalReport report = findFinalReportByPublicId(finalReportPublicId);
        ThesisTopic topic = report.getThesisTopic();

        // Cùng điều kiện với bước thẩm định: chỉ GVHD chính, báo cáo đang chờ thẩm định
        if (isCoSupervisorOnly(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo"
            );
        }
        if (!isMainSupervisor(topic, currentTeacher)) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không phải giảng viên hướng dẫn chính của đề tài này"
            );
        }
        if (report.getStatus() != FinalReportStatus.PENDING) {
            throw new AppException(ErrorCode.FINAL_REPORT_NOT_PENDING);
        }

        String expectedStudentCode = (topic.getStudent() != null) ? topic.getStudent().getStudentCode() : null;
        if (expectedStudentCode == null || expectedStudentCode.isBlank()) {
            throw new AppException(ErrorCode.EXPECTED_STUDENT_ID_REQUIRED);
        }

        PlagiarismPrecheckResult result;
        try {
            result = plagiarismReportExtractorService.precheck(plagiarismFile, expectedStudentCode);
        } catch (IOException e) {
            log.error("Lỗi khi đọc file PDF báo cáo kiểm tra trùng lặp (precheck): ", e);
            throw new AppException(ErrorCode.REPORT_FILE_INVALID_FORMAT);
        }

        return PlagiarismPrecheckResponse.builder()
                .studentIdStatus(result.studentIdStatus())
                .documentName(result.report().documentName())
                .similarityScore(result.report().similarityScore())
                .build();
    }

    // =========================================================
    // 4. CÁC HÀM TRUY VẤN (READ-ONLY)
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public ThesisFinalReportResponse getMyFinalReport(UUID semesterPublicId) {
        Account account = getCurrentAccount();
        Semester semester = findSemester(semesterPublicId);
        OutlineDeadlineHelper.DeadlineSnapshot deadline = resolveReportDeadlineSnapshot(semester.getId());

        Optional<ThesisTopic> topicOpt = thesisTopicService
                .getTopicByStudentAccountIdAndSemesterId(account.getId(), semester.getId());
        if (topicOpt.isEmpty()) {
            return thesisReportMapping.toResponseFromTopic(null, null, false, false, deadline);
        }

        ThesisTopic topic = topicOpt.get();
        ThesisProgressReportResponse progressResponse = thesisProgressReportRepository
                .findByThesisTopicId(topic.getId())
                .map(thesisReportMapping::toProgressReportResponse)
                .orElse(null);

        Optional<ThesisFinalReport> reportOpt = thesisFinalReportRepository.findByThesisTopicId(topic.getId());
        if (reportOpt.isEmpty()) {
            return thesisReportMapping.toResponseFromTopic(topic, progressResponse, false, false, deadline);
        }

        ThesisFinalReport report = reportOpt.get();
        List<ThesisFinalReportHistoryResponse> histories = loadReportHistories(report.getId());
        return thesisReportMapping.toResponse(report, progressResponse, histories, false, false, deadline);
    }

    @Override
    @PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public ThesisProgressReportResponse getMyProgressReport(UUID semesterPublicId) {
        Account account = getCurrentAccount();
        Semester semester = findSemester(semesterPublicId);

        Optional<ThesisTopic> topicOpt = thesisTopicService
                .getTopicByStudentAccountIdAndSemesterId(account.getId(), semester.getId());
        if (topicOpt.isEmpty()) {
            return null;
        }

        return thesisProgressReportRepository.findByThesisTopicId(topicOpt.get().getId())
                .map(thesisReportMapping::toProgressReportResponse)
                .orElse(null);
    }

    @Override
    @PreAuthorize("hasAuthority('VIEW_REPORT') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public List<ThesisFinalReportResponse> getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status) {
        Teacher teacher = getCurrentTeacher();
        Semester semester = findSemester(semesterPublicId);
        OutlineDeadlineHelper.DeadlineSnapshot deadline = resolveReportDeadlineSnapshot(semester.getId());

        List<ThesisTopic> supervisorTopics = thesisTopicService
                .getTopicsForSupervisorInSemester(teacher.getId(), semester.getPublicId());
        if (supervisorTopics.isEmpty()) {
            return List.of();
        }

        List<Long> topicIds = supervisorTopics.stream().map(ThesisTopic::getId).toList();
        Map<Long, ThesisFinalReport> reportByTopicId = thesisFinalReportRepository.findAllByThesisTopicIdIn(topicIds)
                .stream()
                .collect(Collectors.toMap(
                        r -> r.getThesisTopic().getId(),
                        Function.identity(),
                        (first, second) -> first
                ));
        Map<Long, ThesisProgressReport> progressByTopicId = thesisProgressReportRepository
                .findAllByThesisTopicIdIn(topicIds)
                .stream()
                .collect(Collectors.toMap(
                        p -> p.getThesisTopic().getId(),
                        Function.identity(),
                        (first, second) -> first
                ));

        return supervisorTopics.stream()
                .filter(topic -> {
                    ThesisFinalReport report = reportByTopicId.get(topic.getId());
                    if (status != null) {
                        return report != null && report.getStatus() == status;
                    }
                    return report != null
                            || (topic.getCurrentStage() != null
                            && topic.getCurrentStage().getOrder() >= ThesisStage.STAGE_3_OUTLINE_APPROVED.getOrder());
                })
                .sorted(Comparator
                        .comparing(
                                (ThesisTopic topic) -> {
                                    ThesisFinalReport r = reportByTopicId.get(topic.getId());
                                    return r != null ? r.getSubmittedAt() : null;
                                },
                                Comparator.nullsLast(Comparator.reverseOrder())
                        )
                        .thenComparing(ThesisTopic::getId, Comparator.reverseOrder()))
                .map(topic -> {
                    ThesisFinalReport report = reportByTopicId.get(topic.getId());
                    ThesisProgressReportResponse progressResponse = thesisReportMapping
                            .toProgressReportResponse(progressByTopicId.get(topic.getId()));
                    boolean isMain = isMainSupervisor(topic, teacher);

                    if (report == null) {
                        return thesisReportMapping.toResponseFromTopic(topic, progressResponse, isMain, isMain, deadline);
                    }
                    return thesisReportMapping.toResponse(report, progressResponse, null, isMain, isMain, deadline);
                })
                .toList();
    }

    @Override
    @PreAuthorize("hasAnyRole('STUDENT', 'SUPERVISOR') or hasAnyAuthority('VIEW_TOPIC', 'SUBMIT_REPORT', 'VIEW_REPORT')")
    @Transactional(readOnly = true)
    public ThesisFinalReportResponse getFinalReportDetail(UUID finalReportPublicId) {
        Account account = getCurrentAccount();
        ThesisFinalReport report = findFinalReportByPublicId(finalReportPublicId);
        ThesisTopic topic = report.getThesisTopic();

        boolean isOwningStudent = topic != null
                && topic.getStudent() != null
                && topic.getStudent().getAccount() != null
                && topic.getStudent().getAccount().getId().equals(account.getId());

        Optional<Teacher> teacherOpt = isOwningStudent
                ? Optional.empty()
                : teacherService.findTeacherByEmail(account.getEmail());

        boolean isMainSupervisor = teacherOpt.isPresent() && isMainSupervisor(topic, teacherOpt.get());
        boolean isCoSupervisor = teacherOpt.isPresent() && isCoSupervisor(topic, teacherOpt.get());

        if (!isOwningStudent && !isMainSupervisor && !isCoSupervisor) {
            throw new AppException(ErrorCode.FORBIDDEN, "Bạn không có quyền truy cập thông tin báo cáo này");
        }

        ThesisProgressReportResponse progressResponse = topic != null
                ? thesisProgressReportRepository.findByThesisTopicId(topic.getId())
                        .map(thesisReportMapping::toProgressReportResponse)
                        .orElse(null)
                : null;
        List<ThesisFinalReportHistoryResponse> histories = loadReportHistories(report.getId());
        OutlineDeadlineHelper.DeadlineSnapshot deadline = topic != null && topic.getSemester() != null
                ? resolveReportDeadlineSnapshot(topic.getSemester().getId())
                : null;

        return thesisReportMapping.toResponse(
                report,
                progressResponse,
                histories,
                isMainSupervisor,
                isMainSupervisor,
                deadline
        );
    }

    // =========================================================
    // 5. JOB TỰ ĐỘNG QUÉT HẾT HẠN NỘP BÁO CÁO FINAL (PHA 4)
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Double> findPlagiarismRates(Collection<Long> topicIds) {
        if (topicIds == null || topicIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Double> result = new HashMap<>();
        for (ThesisFinalReport r : thesisFinalReportRepository.findAllByThesisTopicIdIn(topicIds)) {
            if (r.getPlagiarismRate() != null) {
                result.put(r.getThesisTopic().getId(), r.getPlagiarismRate());
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> findFinalReportFiles(Collection<Long> topicIds) {
        if (topicIds == null || topicIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> result = new HashMap<>();
        for (ThesisFinalReport r : thesisFinalReportRepository.findAllByThesisTopicIdIn(topicIds)) {
            if (r.getFinalReportFile() != null) {
                result.put(r.getThesisTopic().getId(), r.getFinalReportFile());
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredReportSubmissionDeadlines() {
        List<Semester> ongoingSemesters = semesterService.findOngoingSemesterEntities();
        if (ongoingSemesters.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (Semester semester : ongoingSemesters) {
            Optional<SemesterDeadline> deadlineOpt = deadlineCheckService
                    .getNopBaoCaoVaPhieuTheoDoiDeadline(semester.getId());
            if (!isStudentSubmissionClosed(deadlineOpt, now)) {
                continue;
            }

            List<ThesisTopic> stage3Topics = thesisTopicService.getStage3TopicsForReportScan(semester.getId());
            if (stage3Topics.isEmpty()) {
                continue;
            }

            List<Long> topicIds = stage3Topics.stream().map(ThesisTopic::getId).toList();
            Map<Long, ThesisFinalReport> reportByTopicId = thesisFinalReportRepository
                    .findAllByThesisTopicIdIn(topicIds)
                    .stream()
                    .collect(Collectors.toMap(
                            r -> r.getThesisTopic().getId(),
                            Function.identity(),
                            (first, second) -> first
                    ));

            for (ThesisTopic topic : stage3Topics) {
                ThesisFinalReport report = reportByTopicId.get(topic.getId());

                // Ưu tiên 1: SV đã nộp đúng hạn đang chờ GVHD chấm (PENDING) -> bỏ qua hoàn toàn (kể cả chưa có phiếu tiến độ)
                if (report != null
                        && (report.getStatus() == FinalReportStatus.PENDING
                        || report.getStatus() == FinalReportStatus.APPROVED)) {
                    continue;
                }

                // Ưu tiên 2: Chưa nộp (report == null hoặc status == null) hoặc đang REQUEST_CHANGES -> đình chỉ đồ án
                if (report != null && report.getStatus() == FinalReportStatus.REQUEST_CHANGES) {
                    report.setStatus(FinalReportStatus.REJECTED);
                    thesisFinalReportRepository.save(report);
                }

                topic.setStatus(TopicStatus.DISQUALIFIED);
                topic.setDisqualificationReason(DISQUALIFY_REASON_REPORT);
                thesisTopicService.save(topic);

                if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
                    String expiredMessage =
                            "Đã hết hạn nộp báo cáo Final. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt báo cáo đúng hạn.";
                    notificationService.pushNotification(
                            expiredMessage,
                            topic.getStudent().getAccount()
                    );
                    sendStudentReportMail(topic, FINAL_REPORT_EXPIRED_MAIL_TITLE, expiredMessage, null, null);
                }
            }
        }
    }

    // =========================================================
    // HELPER METHODS
    // =========================================================

    private void validateTopicEligibleForReportSubmission(ThesisTopic topic) {
        if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        }
        if (topic.getCurrentStage() == null
                || topic.getCurrentStage().getOrder() < ThesisStage.STAGE_3_OUTLINE_APPROVED.getOrder()) {
            throw new AppException(ErrorCode.REPORT_STAGE_INVALID);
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

    private SemesterDeadline getConfiguredReportDeadline(Long semesterId, ThesisFinalReport report) {
        SemesterDeadline deadline = findReportDeadline(semesterId, report);
        if (deadline == null || deadline.getStartDate() == null) {
            throw new AppException(ErrorCode.REPORT_DEADLINE_NOT_FOUND);
        }
        return deadline;
    }

    // Mốc nộp báo cáo gắn với báo cáo, chưa có thì lấy mốc của học kỳ; có thể null (chưa thiết lập)
    private SemesterDeadline findReportDeadline(Long semesterId, ThesisFinalReport report) {
        SemesterDeadline deadline = report != null ? report.getDeadline() : null;
        if (deadline == null) {
            deadline = deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(semesterId).orElse(null);
        }
        return deadline;
    }

    // GVHD nộp phiếu theo dõi: không kiểm tra giờ bắt đầu; chỉ chặn khi đã quá giờ kết thúc (nếu có) hoặc mốc đã đóng
    private void validateProgressReportWindowOpen(SemesterDeadline deadline, LocalDateTime now) {
        if (deadline == null) {
            return;
        }
        if (deadline.isEndedAt(now)
                || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED);
        }
    }

    // Sinh viên nộp báo cáo: không kiểm tra giờ bắt đầu; chỉ chặn khi đã quá giờ kết thúc (nếu có)
    // hoặc mốc đang gia hạn chấm (EXTENDED) / đã đóng (COMPLETED)
    private void validateStudentSubmissionWindowOpen(SemesterDeadline deadline, LocalDateTime now) {
        if (deadline == null) {
            return;
        }
        if (deadline.isEndedAt(now)
                || deadline.getStatus() == DeadlineStatus.EXTENDED
                || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED);
        }
    }

    private void validateReviewDecisionAndDeadline(
            SemesterDeadline deadline,
            FinalReportStatus decision,
            LocalDateTime now
    ) {
        if (now.isBefore(deadline.getStartDate())) {
            throw new AppException(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED);
        }
        if (deadline.isEndedAt(now) || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            throw new AppException(ErrorCode.FINAL_REPORT_GRADING_CLOSED);
        }

        if (deadline.getStatus() == DeadlineStatus.EXTENDED) {
            if (decision != FinalReportStatus.APPROVED && decision != FinalReportStatus.REJECTED) {
                throw new AppException(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD);
            }
        } else {
            if (decision != FinalReportStatus.APPROVED && decision != FinalReportStatus.REQUEST_CHANGES) {
                throw new AppException(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD);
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

    private void applyTopicOutcomeForReview(ThesisTopic topic, FinalReportStatus decision) {
        if (decision == FinalReportStatus.APPROVED) {
            topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED);
            thesisTopicService.save(topic);
        } else if (decision == FinalReportStatus.REJECTED) {
            topic.setStatus(TopicStatus.DISQUALIFIED);
            topic.setDisqualificationReason(DISQUALIFY_REASON_REPORT);
            thesisTopicService.save(topic);
        }
    }

    private void notifyStudentReviewOutcome(
            ThesisTopic topic,
            FinalReportStatus decision,
            Double plagiarismRate,
            String feedback
    ) {
        if (topic.getStudent() == null || topic.getStudent().getAccount() == null) {
            return;
        }

        String baseMessage = switch (decision) {
            case APPROVED -> "Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT.";
            case REQUEST_CHANGES ->
                    "Báo cáo Final của bạn cần chỉnh sửa theo góp ý của GVHD. Vui lòng sửa và nộp lại trước hạn.";
            case REJECTED ->
                    "Báo cáo Final của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này.";
            case PENDING -> null;
        };

        if (baseMessage != null) {
            String rateText = String.format(Locale.ROOT, "%.2f%%", plagiarismRate);
            StringBuilder message = new StringBuilder(baseMessage)
                    .append(" Tỷ lệ đạo văn: ").append(rateText).append(".");
            if (feedback != null && !feedback.isBlank()) {
                message.append(" Nhận xét: ").append(feedback);
            }
            notificationService.pushNotification(message.toString(), topic.getStudent().getAccount());
            sendStudentReportMail(topic, FINAL_REPORT_REVIEWED_MAIL_TITLE, baseMessage, rateText, feedback);
        }
    }

    private void sendFinalReportSubmittedMailToSupervisor(ThesisTopic topic) {
        if (topic == null
                || topic.getLecturer() == null
                || topic.getLecturer().getAccount() == null
                || !StringUtils.hasText(topic.getLecturer().getAccount().getEmail())) {
            return;
        }

        Account supervisorAccount = topic.getLecturer().getAccount();
        String supervisorName = thesisReportMapping.formatFullName(supervisorAccount);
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
        content.append(" đã nộp báo cáo hoàn thiện (Final Report) chờ Thầy/Cô kiểm tra và thẩm định");
        if (topic.getSemester() != null && StringUtils.hasText(topic.getSemester().getName())) {
            content.append(" trong học kỳ ").append(topic.getSemester().getName());
        }
        content.append(".\n");
        if (StringUtils.hasText(topic.getName())) {
            content.append("Tên đề tài: ").append(topic.getName()).append("\n");
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết và thẩm định báo cáo.");

        sendMailAfterCommit(FINAL_REPORT_SUBMITTED_MAIL_TITLE, content.toString(), List.of(supervisorAccount.getEmail()));
    }

    private void sendStudentReportMail(
            ThesisTopic topic,
            String mailTitle,
            String bodyMessage,
            String plagiarismRateText,
            String noteOrFeedback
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
        if (StringUtils.hasText(topic.getName())) {
            content.append("Tên đề tài: ").append(topic.getName()).append("\n");
        }
        if (StringUtils.hasText(plagiarismRateText)) {
            content.append("Tỷ lệ đạo văn: ").append(plagiarismRateText).append("\n");
        }
        if (StringUtils.hasText(noteOrFeedback)) {
            content.append("Nhận xét/Ghi chú: ").append(noteOrFeedback).append("\n");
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
                log.error("Gửi mail thông báo báo cáo đồ án thất bại: {}", e.getMessage());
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

    private OutlineDeadlineHelper.DeadlineSnapshot resolveReportDeadlineSnapshot(Long semesterId) {
        return OutlineDeadlineHelper.resolve(
                deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(semesterId)
        );
    }

    private ThesisFinalReport findFinalReportByPublicId(UUID finalReportPublicId) {
        return thesisFinalReportRepository.findByPublicId(finalReportPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND));
    }

    private List<ThesisFinalReportHistoryResponse> loadReportHistories(Long finalReportId) {
        return thesisFinalReportHistoryRepository
                .findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(finalReportId)
                .stream()
                .map(thesisReportMapping::toHistoryResponse)
                .toList();
    }

    private String normalizeOptionalText(String text) {
        return (text == null || text.isBlank()) ? null : text.trim();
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
            String name = thesisReportMapping.formatFullName(topic.getStudent().getAccount());
            return name != null ? name : "Sinh viên";
        }
        return "Sinh viên";
    }
}

