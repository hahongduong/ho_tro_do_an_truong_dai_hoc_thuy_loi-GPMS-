package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TeacherAdvisorRegistrationServiceImpl
        implements TeacherAdvisorRegistrationService {

    private final AuthenticationService authenticationService;
    private final TeacherService teacherService;
    private final AdvisorRegistrationRepository registrationRepository;
    private final AdvisorService advisorService;
    private final AdvisorRegistrationMapper mapper;
    private final NotificationService notificationService;
    private final DeadlineCheckService deadlineCheckService;
    private final SemesterService semesterService;
    private final ThesisTopicService thesisTopicService;
    private final AdvisorAssignmentLockService advisorAssignmentLockService;
    private final SendGridMailService sendGridMailService;

    private static final String REGISTRATION_RESULT_MAIL_TITLE =
            "[TLU GPMS] Thông báo kết quả đơn đăng ký giảng viên hướng dẫn";

    // Các trạng thái đang chiếm quota.
    private static final List<RegistrationStatus> OCCUPYING_STATUSES =
            List.of(
                    RegistrationStatus.TEACHER_APPROVED,
                    RegistrationStatus.HOD_APPROVED,
                    RegistrationStatus.ASSIGNED_BY_HOD
            );

    // =========================================================
    // 1. LẤY GIẢNG VIÊN ĐANG ĐĂNG NHẬP
    // =========================================================

    private Teacher getCurrentTeacher() {
        Account account = authenticationService.getAccountInfo();
        if (account == null) {
            throw new AppException(
                    ErrorCode.UNAUTHORIZED,
                    "Không tìm thấy thông tin tài khoản đăng nhập"
            );
        }
        if (!Boolean.TRUE.equals(account.getStatus())) {
            throw new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
        }
        return teacherService.findTeacherByEmail(account.getEmail())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Tài khoản hiện tại không phải là giảng viên"
                ));
    }

    // =========================================================
    // 2. LẤY ĐƠN VÀ KIỂM TRA QUYỀN TRUY CẬP
    // =========================================================

    private AdvisorRegistration getRegistration(
            UUID publicId,
            Long teacherId
    ) {

        return registrationRepository.findByPublicIdAndLecturerId(
                publicId,
                teacherId
        ).orElseThrow(() -> new AppException(
                ErrorCode.REGISTRATION_NOT_FOUND,
                "Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"
        ));
    }

    // =========================================================
    // 3. KIỂM TRA TRẠNG THÁI ĐƠN
    // =========================================================

    private void checkPending(AdvisorRegistration registration) {

        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw new AppException(
                    ErrorCode.REGISTRATION_STATUS_INVALID,
                    "Đơn đăng ký này đã được xử lý trước đó"
            );
        }
    }

    // =========================================================
    // 4. KIỂM TRA QUOTA CỦA GIẢNG VIÊN
    // =========================================================

    /**
     * Kiểm tra giảng viên còn chỉ tiêu để duyệt đơn hiện tại hay không.
     *
     * @return true nếu sau khi duyệt đơn này giảng viên sẽ đạt đủ chỉ tiêu tối đa (maxStudents)
     */
    private boolean checkQuotaAndCheckIfFullAfterApprove(
            AdvisorRegistration registration,
            Teacher teacher
    ) {

        // Bước 1: Tìm quota của giảng viên trong học kỳ tương ứng
        // thông qua AdvisorService.
        SemesterAdvisor semesterAdvisor = advisorService
                .findSemesterAdvisorByTeacherPublicId(
                        registration.getSemester().getId(),
                        teacher.getPublicId()
                )
                .orElseThrow(() -> new AppException(
                        ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER,
                        "Giảng viên chưa được phân bổ quota trong học kỳ này"
                ));

        // Bước 2: Kiểm tra quota có đang hoạt động không.
        if (semesterAdvisor.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Quota hướng dẫn của giảng viên hiện không hoạt động"
            );
        }

        // Bước 3: Kiểm tra số suất tối đa đã được cấu hình chưa.
        Integer maxStudents = semesterAdvisor.getMaxStudents();

        if (maxStudents == null || maxStudents <= 0) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ"
            );
        }

        // Bước 4: Đếm số suất đang chiếm quota (đơn chính loại trừ đơn hiện tại + đồng hướng dẫn).
        long occupiedSlots = registrationRepository
                .countOccupiedSlotsExcludingRegistration(
                        registration.getSemester().getId(),
                        teacher.getId(),
                        OCCUPYING_STATUSES,
                        registration.getId()
                ) + countCoLecturerTopics(registration.getSemester().getId(), teacher.getId());

        // Bước 5: Kiểm tra số lượng đã đạt quota tối đa chưa.
        if (occupiedSlots >= maxStudents) {
            throw new AppException(
                    ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    "Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn"
            );
        }

        // Bước 6: Trả về true nếu duyệt xong đơn này là vừa chạm chỉ tiêu tối đa.
        return (occupiedSlots + 1) >= maxStudents;
    }

    private long countCoLecturerTopics(Long semesterId, Long teacherId) {
        if (semesterId == null || teacherId == null) {
            return 0L;
        }
        List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);
        if (topics == null) {
            return 0L;
        }
        return topics.stream()
                .filter(t -> t != null
                        && t.getCoLecturer() != null
                        && teacherId.equals(t.getCoLecturer().getId()))
                .count();
    }

    // =========================================================
    // 5. LẤY DANH SÁCH ĐƠN ĐĂNG KÝ GỬI ĐẾN GIẢNG VIÊN
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public TeacherAdvisorRegistrationListResponse getAllRegistrations(
            UUID semesterPublicId,
            RegistrationStatus status,
            String keyword
    ) {

        Teacher teacher = getCurrentTeacher();

        // Lấy danh sách đơn theo học kỳ, trạng thái và keyword.
        List<AdvisorRegistration> registrations =
                registrationRepository.findByTeacherAndSemesterAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        status,
                        keyword
                );

        // Đếm số lượng đơn đang chờ duyệt.
        long pendingCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                        teacher.getId(),
                        semesterPublicId,
                        RegistrationStatus.PENDING
                );

        // Đếm số lượng đơn đã được duyệt (gồm GV đã duyệt và TBM đã duyệt).
        long approvedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                        teacher.getId(),
                        semesterPublicId,
                        List.of(
                                RegistrationStatus.TEACHER_APPROVED,
                                RegistrationStatus.HOD_APPROVED
                        )
                );

        // Đếm số lượng đơn đã bị từ chối (gồm GV từ chối và TBM từ chối).
        long rejectedCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                        teacher.getId(),
                        semesterPublicId,
                        List.of(
                                RegistrationStatus.REJECTED,
                                RegistrationStatus.HOD_REJECTED
                        )
                );

        // Tổng số đơn.
        long totalCount =
                registrationRepository.countByLecturer_IdAndSemester_PublicId(
                        teacher.getId(),
                        semesterPublicId
                );

        // Chuyển danh sách entity thành response DTO.
        List<AdvisorRegistrationResponse> registrationResponses =
                registrations.stream()
                        .map(mapper::toResponse)
                        .collect(Collectors.toList());

        return TeacherAdvisorRegistrationListResponse.builder()
                .registrations(registrationResponses)
                .pendingCount(pendingCount)
                .approvedCount(approvedCount)
                .rejectedCount(rejectedCount)
                .totalCount(totalCount)
                .build();
    }

    // =========================================================
    // 6. XEM CHI TIẾT ĐƠN ĐĂNG KÝ
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public AdvisorRegistrationResponse getRegistrationDetail(UUID publicId) {

        Teacher teacher = getCurrentTeacher();

        AdvisorRegistration registration =
                getRegistration(publicId, teacher.getId());

        return mapper.toResponse(registration);
    }

    // =========================================================
    // 7. DUYỆT ĐƠN ĐĂNG KÝ
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse approveRegistration(UUID publicId) {

        // Bước 1: Lấy thông tin giảng viên đang đăng nhập.
        Teacher teacher = getCurrentTeacher();

        // Bước 2: Tìm đơn đăng ký thuộc giảng viên hiện tại.
        AdvisorRegistration registration =
                getRegistration(publicId, teacher.getId());

        // Bước 3: Kiểm tra đơn phải đang chờ duyệt.
        checkPending(registration);

        // Bước 4: Kiểm tra thời hạn xử lý đơn đăng ký GVHD.
        checkRegistrationDeadline(registration);

        // Bước 5: Kiểm tra tài khoản sinh viên nhận thông báo.
        if (registration.getStudent() == null
                || registration.getStudent().getAccount() == null) {
            throw new AppException(
                    ErrorCode.STUDENT_NOT_FOUND,
                    "Không tìm thấy tài khoản sinh viên để gửi thông báo"
            );
        }
        Account studentAccount = registration.getStudent().getAccount();

        // Bước 6: Kiểm tra quota trước khi duyệt và xác định xem duyệt xong có chạm hạn mức tối đa không.
        boolean isFullAfterApprove = checkQuotaAndCheckIfFullAfterApprove(registration, teacher);

        // Bước 7: Cập nhật trạng thái đơn.
        LocalDateTime now = LocalDateTime.now();
        registration.setStatus(RegistrationStatus.TEACHER_APPROVED);
        registration.setProcessedAt(now);

        // Bước 8: Lưu dữ liệu.
        AdvisorRegistration saved = registrationRepository.save(registration);

        // Bước 9: Gửi thông báo cho sinh viên có đơn được duyệt.
        String teacherName = formatTeacherName(teacher);
        String message = teacherName != null
                ? "Đơn đăng ký giảng viên hướng dẫn của bạn đã được " + teacherName
                + " chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức."
                : "Đơn đăng ký giảng viên hướng dẫn của bạn đã được giảng viên chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức.";
        notificationService.pushNotification(message, studentAccount);
        sendReviewResultMailToStudent(saved, studentAccount, message);

        // Bước 10: Nếu giảng viên vừa đủ chỉ tiêu sau khi duyệt, tự động từ chối các đơn PENDING còn lại và gửi thông báo.
        if (isFullAfterApprove) {
            autoRejectRemainingPendingForLecturer(
                    registration.getSemester().getId(),
                    teacher,
                    saved.getId(),
                    now
            );
        }

        // Bước 11: Trả kết quả.
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 8. TỪ CHỐI ĐƠN ĐĂNG KÝ VÀ GỬI THÔNG BÁO
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REVIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse rejectRegistration(UUID publicId) {

        // Bước 1: Lấy thông tin giảng viên đang đăng nhập.
        Teacher teacher = getCurrentTeacher();

        // Bước 2: Tìm đơn đăng ký thuộc giảng viên hiện tại.
        AdvisorRegistration registration = getRegistration(
                publicId,
                teacher.getId()
        );

        // Bước 3: Kiểm tra đơn phải đang chờ duyệt.
        checkPending(registration);

        // Bước 4: Kiểm tra thời hạn xử lý đơn đăng ký GVHD.
        checkRegistrationDeadline(registration);

        // Bước 5: Lấy tài khoản sinh viên nhận thông báo.
        if (registration.getStudent() == null
                || registration.getStudent().getAccount() == null) {

            throw new AppException(
                    ErrorCode.STUDENT_NOT_FOUND,
                    "Không tìm thấy tài khoản sinh viên để gửi thông báo"
            );
        }

        Account studentAccount = registration.getStudent().getAccount();

        // Bước 6: Cập nhật trạng thái đơn thành REJECTED.
        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setProcessedAt(LocalDateTime.now());

        // Bước 7: Lưu đơn đăng ký.
        AdvisorRegistration saved = registrationRepository.save(registration);

        // Bước 8: Tạo và gửi thông báo cho sinh viên.
        String message = "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối. "
                + "Vui lòng kiểm tra thông tin đơn đăng ký.";

        notificationService.pushNotification(message, studentAccount);
        sendReviewResultMailToStudent(saved, studentAccount, buildRejectMailMessage(teacher, message));

        // Bước 9: Trả kết quả.
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 9. KIỂM TRA THỜI HẠN XỬ LÝ ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    private void checkRegistrationDeadline(AdvisorRegistration registration) {

        if (registration.getSemester() == null
                || registration.getSemester().getStatus() != SemesterStatus.ONGOING) {

            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Học kỳ không còn trong thời gian xử lý đơn đăng ký GVHD"
            );
        }

        // Khóa phân công tính theo ngành của sinh viên nộp đơn
        Long studentMajorId = registration.getStudent() != null && registration.getStudent().getMajor() != null
                ? registration.getStudent().getMajor().getId()
                : null;
        if (advisorAssignmentLockService.isLocked(registration.getSemester().getId(), studentMajorId)) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }

        Optional<SemesterDeadline> deadlineOptional =
                deadlineCheckService.getDangKyGvhdDeadline(registration.getSemester().getId());

        LocalDateTime now = LocalDateTime.now();

        boolean isDeadlineOpen = deadlineOptional
                .filter(d -> d.getStartDate() != null)
                .map(d -> d.isOpenAt(now))
                .orElseGet(() -> deadlineCheckService.isDangKyGvhdOpen(registration.getSemester()));

        if (!isDeadlineOpen) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Đã hết thời hạn xử lý đơn đăng ký GVHD"
            );
        }
    }

    @Override
    @PreAuthorize("hasAuthority('VIEW_ADVISOR_REQUEST') or hasRole('SUPERVISOR')")
    @Transactional(readOnly = true)
    public AdvisorRegistrationDeadlineResponse getRegistrationDeadline(UUID semesterPublicId) {

        // 1. Tìm học kỳ thông qua SemesterService
        Semester semester = semesterService.getSemesterEntity(semesterPublicId);

        // 2. Lấy mốc thời hạn đăng ký GVHD thông qua DeadlineCheckService
        Optional<SemesterDeadline> deadlineOptional =
                deadlineCheckService.getDangKyGvhdDeadline(semester.getId());

        // 3. Không có deadline
        if (deadlineOptional.isEmpty()) {
            return AdvisorRegistrationDeadlineResponse.builder()
                    .semesterPublicId(semester.getPublicId())
                    .name(null)
                    .startDate(null)
                    .endDate(null)
                    .isActive(null)
                    .status("NOT_CONFIGURED")
                    .build();
        }

        SemesterDeadline selectedDeadline = deadlineOptional.get();
        LocalDateTime now = LocalDateTime.now();

        // 4. Xác định trạng thái deadline
        boolean isActive = selectedDeadline.getStartDate() != null;
        String status;

        if (!isActive) {
            status = "INACTIVE";
        } else if (now.isBefore(selectedDeadline.getStartDate())) {
            status = "NOT_STARTED";
        } else if (selectedDeadline.isEndedAt(now)) {
            status = "CLOSED";
        } else {
            status = "OPEN";
        }

        String name = selectedDeadline.getTemplate() != null
                ? selectedDeadline.getTemplate().getName()
                : null;

        // 5. Trả kết quả
        return AdvisorRegistrationDeadlineResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .name(name)
                .startDate(selectedDeadline.getStartDate())
                .endDate(selectedDeadline.getEndDate())
                .isActive(isActive)
                .status(status)
                .build();
    }

    // =========================================================
    // 10. TỰ ĐỘNG TỪ CHỐI ĐƠN PENDING KHI ĐỦ QUOTA HOẶC HẾT HẠN
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredAdvisorRegistrationDeadlines() {
        List<Semester> ongoingSemesters = semesterService.findOngoingSemesterEntities();
        if (ongoingSemesters == null || ongoingSemesters.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (Semester semester : ongoingSemesters) {
            Optional<SemesterDeadline> deadlineOptional =
                    deadlineCheckService.getDangKyGvhdDeadline(semester.getId());

            boolean isExpired = deadlineOptional
                    .map(d -> d.isEndedAt(now))
                    .orElse(false);

            if (!isExpired) {
                continue;
            }

            List<AdvisorRegistration> pendingRegistrations =
                    registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                            semester.getId(),
                            RegistrationStatus.PENDING
                    );

            if (pendingRegistrations == null || pendingRegistrations.isEmpty()) {
                continue;
            }

            autoRejectRegistrations(
                    pendingRegistrations,
                    now,
                    reg -> "Thời hạn đăng ký giảng viên hướng dẫn đã kết thúc. "
                            + "Đơn đăng ký của bạn đã được hệ thống tự động chuyển sang trạng thái bị từ chối."
            );
        }
    }

    private void autoRejectRemainingPendingForLecturer(
            Long semesterId,
            Teacher teacher,
            Long approvedRegistrationId,
            LocalDateTime processedAt
    ) {
        if (semesterId == null || teacher == null || teacher.getId() == null) {
            return;
        }

        List<AdvisorRegistration> pendingRegistrations =
                registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                        semesterId,
                        teacher.getId(),
                        RegistrationStatus.PENDING
                );

        if (pendingRegistrations == null || pendingRegistrations.isEmpty()) {
            return;
        }

        List<AdvisorRegistration> remainingPending = pendingRegistrations.stream()
                .filter(reg -> reg.getId() == null || !reg.getId().equals(approvedRegistrationId))
                .toList();

        if (remainingPending.isEmpty()) {
            return;
        }

        String teacherName = formatTeacherName(teacher);
        String message = teacherName != null
                ? "Đơn đăng ký giảng viên hướng dẫn gửi tới " + teacherName
                + " đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ."
                : "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";

        autoRejectRegistrations(remainingPending, processedAt, reg -> message);

        List<String> recipientEmails = remainingPending.stream()
                .filter(reg -> reg.getStudent() != null && reg.getStudent().getAccount() != null)
                .map(reg -> reg.getStudent().getAccount().getEmail())
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        sendMailAfterCommit(REGISTRATION_RESULT_MAIL_TITLE, message, recipientEmails);
    }

    private void autoRejectRegistrations(
            List<AdvisorRegistration> pendingRegistrations,
            LocalDateTime processedAt,
            Function<AdvisorRegistration, String> messageBuilder
    ) {
        for (AdvisorRegistration pendingReg : pendingRegistrations) {
            pendingReg.setStatus(RegistrationStatus.REJECTED);
            pendingReg.setProcessedAt(processedAt);
        }

        registrationRepository.saveAll(pendingRegistrations);

        for (AdvisorRegistration pendingReg : pendingRegistrations) {
            if (pendingReg.getStudent() == null || pendingReg.getStudent().getAccount() == null) {
                continue;
            }
            try {
                notificationService.pushNotification(
                        messageBuilder.apply(pendingReg),
                        pendingReg.getStudent().getAccount()
                );
            } catch (Exception e) {
                log.error("Lỗi khi gửi thông báo từ chối tự động cho đơn {}: {}",
                        pendingReg.getPublicId(), e.getMessage());
            }
        }
    }

    private String buildRejectMailMessage(Teacher teacher, String fallbackMessage) {
        String teacherName = formatTeacherName(teacher);
        if (teacherName == null) {
            return fallbackMessage;
        }
        return "Đơn đăng ký giảng viên hướng dẫn gửi tới " + teacherName
                + " đã bị từ chối. Vui lòng kiểm tra thông tin đơn đăng ký trên hệ thống.";
    }

    private void sendReviewResultMailToStudent(
            AdvisorRegistration registration,
            Account studentAccount,
            String resultMessage
    ) {
        if (studentAccount == null || !StringUtils.hasText(studentAccount.getEmail())) {
            return;
        }

        String studentName = formatAccountName(studentAccount);
        StringBuilder content = new StringBuilder();
        content.append(studentName != null ? "Xin chào " + studentName + ",\n\n" : "Xin chào,\n\n");
        content.append(resultMessage).append("\n");
        if (registration != null) {
            if (registration.getSemester() != null && StringUtils.hasText(registration.getSemester().getName())) {
                content.append("Học kỳ: ").append(registration.getSemester().getName()).append("\n");
            }
            if (StringUtils.hasText(registration.getTopicName())) {
                content.append("Tên đề tài dự kiến: ").append(registration.getTopicName()).append("\n");
            }
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết.");

        sendMailAfterCommit(REGISTRATION_RESULT_MAIL_TITLE, content.toString(), List.of(studentAccount.getEmail()));
    }

    private void sendMailAfterCommit(String title, String content, List<String> recipientEmails) {
        if (sendGridMailService == null || recipientEmails == null || recipientEmails.isEmpty()) {
            return;
        }

        Runnable sendMail = () -> CompletableFuture.runAsync(() -> {
            try {
                sendGridMailService.sendBulk(title, content, recipientEmails);
            } catch (Exception e) {
                log.error("Gửi mail thông báo kết quả đơn đăng ký GVHD cho {} người nhận thất bại: {}",
                        recipientEmails.size(), e.getMessage());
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

    private String formatAccountName(Account account) {
        if (account == null) {
            return null;
        }
        String first = account.getFirstName() == null ? "" : account.getFirstName().trim();
        String last = account.getLastName() == null ? "" : account.getLastName().trim();
        String fullName = (first + " " + last).trim();
        return fullName.isEmpty() ? null : fullName;
    }

    private String formatTeacherName(Teacher teacher) {
        if (teacher == null) {
            return null;
        }
        return formatAccountName(teacher.getAccount());
    }
}