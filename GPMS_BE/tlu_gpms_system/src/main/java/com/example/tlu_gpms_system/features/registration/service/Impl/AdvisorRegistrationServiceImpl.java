package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.repository.StudentRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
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
public class AdvisorRegistrationServiceImpl implements AdvisorRegistrationService {

    private final AdvisorRegistrationRepository registrationRepository;
    private final StudentRegistrationRepository studentRepository;
    private final AuthenticationService authenticationService;
    private final AdvisorRegistrationMapper mapper;
    private final ThesisTopicService thesisTopicService;
    private final AdvisorService advisorService;
    private final SemesterService semesterService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final AdvisorAssignmentLockService advisorAssignmentLockService;
    private final SendGridMailService sendGridMailService;

    private static final String NEW_REGISTRATION_MAIL_TITLE =
            "[TLU GPMS] Thông báo đơn đăng ký giảng viên hướng dẫn mới";

    // Dùng @Lazy cho AdvisorService để tránh vòng lặp phụ thuộc giữa Advisor và Registration
    public AdvisorRegistrationServiceImpl(
            AdvisorRegistrationRepository registrationRepository,
            StudentRegistrationRepository studentRepository,
            AuthenticationService authenticationService,
            AdvisorRegistrationMapper mapper,
            ThesisTopicService thesisTopicService,
            @Lazy AdvisorService advisorService,
            SemesterService semesterService,
            DeadlineCheckService deadlineCheckService,
            NotificationService notificationService,
            AdvisorAssignmentLockService advisorAssignmentLockService,
            SendGridMailService sendGridMailService
    ) {
        this.registrationRepository = registrationRepository;
        this.studentRepository = studentRepository;
        this.authenticationService = authenticationService;
        this.mapper = mapper;
        this.thesisTopicService = thesisTopicService;
        this.advisorService = advisorService;
        this.semesterService = semesterService;
        this.deadlineCheckService = deadlineCheckService;
        this.notificationService = notificationService;
        this.advisorAssignmentLockService = advisorAssignmentLockService;
        this.sendGridMailService = sendGridMailService;
    }


    // Các trạng thái đang chiếm chỉ tiêu của giảng viên.
    // REJECTED không chiếm chỉ tiêu.
    private static final List<RegistrationStatus> OCCUPYING_STATUSES = List.of(
            RegistrationStatus.TEACHER_APPROVED,
            RegistrationStatus.HOD_APPROVED,
            RegistrationStatus.ASSIGNED_BY_HOD
    );

    // =========================================================
    // 1. LẤY ĐƠN ĐĂNG KÝ HIỆN TẠI CỦA SINH VIÊN
    // =========================================================

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public AdvisorRegistrationResponse getCurrentRegistration() {
        Student student = getCurrentStudent();
        Semester semester = findOngoingSemester();
        boolean isLocked = isAssignmentLocked(semester, student);

        List<AdvisorRegistration> history = registrationRepository
                .findHistoryForStudentAndSemester(
                        student.getId(),
                        semester.getId()
                );

        // Khi chưa chốt danh sách, bỏ qua các đơn ASSIGNED_BY_HOD để lấy đúng đơn hợp lệ gần nhất của sinh viên
        AdvisorRegistration latest = history.stream()
                .filter(reg -> isLocked || reg.getStatus() != RegistrationStatus.ASSIGNED_BY_HOD)
                .findFirst()
                .orElse(null);

        if (latest == null) {
            return null;
        }

        AdvisorRegistrationResponse resp = mapper.toResponse(latest);
        // Khi chưa chốt danh sách, đơn HOD_APPROVED vẫn hiển thị với trạng thái TEACHER_APPROVED ("GV đã chấp thuận")
        if (!isLocked && latest.getStatus() == RegistrationStatus.HOD_APPROVED) {
            resp.setStatus(RegistrationStatus.TEACHER_APPROVED.name());
            resp.setStatusDescription(RegistrationStatus.TEACHER_APPROVED.getDescription());
        }
        return resp;
    }

    // =========================================================
    // 2. LẤY LỊCH SỬ ĐĂNG KÝ THEO HỌC KỲ
    // =========================================================

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public List<AdvisorRegistrationResponse> getRegistrationHistory(
            UUID semesterPublicId) {
        Student student = getCurrentStudent();
        Semester semester = findSemester(semesterPublicId);
        boolean isLocked = isAssignmentLocked(semester, student);

        List<AdvisorRegistration> history = registrationRepository
                .findHistoryForStudentAndSemester(
                        student.getId(),
                        semester.getId()
                );

        return history.stream()
                // TH2: Khi chưa chốt danh sách, KHÔNG hiển thị đơn do TBM gán (ASSIGNED_BY_HOD)
                .filter(reg -> isLocked || reg.getStatus() != RegistrationStatus.ASSIGNED_BY_HOD)
                .map(reg -> {
                    AdvisorRegistrationResponse resp = mapper.toResponse(reg);
                    // TH1: Khi chưa chốt danh sách, đơn HOD_APPROVED vẫn hiển thị với trạng thái TEACHER_APPROVED ("GV đã chấp thuận")
                    if (!isLocked && reg.getStatus() == RegistrationStatus.HOD_APPROVED) {
                        resp.setStatus(RegistrationStatus.TEACHER_APPROVED.name());
                        resp.setStatusDescription(RegistrationStatus.TEACHER_APPROVED.getDescription());
                    }
                    return resp;
                })
                .toList();
    }

    // =========================================================
    // 3. LẤY DANH SÁCH GIẢNG VIÊN CÒN CHỈ TIÊU
    // =========================================================


    @Override
    @PreAuthorize("hasAuthority('REGISTER_ADVISOR') or hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public List<AvailableAdvisorResponse> getAvailableAdvisors(
            UUID semesterPublicId) {
        // 1. Lấy học kỳ đang diễn ra.
        Semester semester = findOngoingSemester();
        // 2. Kiểm tra học kỳ được yêu cầu.
        if (semesterPublicId == null
                || !semester.getPublicId().equals(semesterPublicId)) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Chỉ được xem danh sách giảng viên của học kỳ hiện tại"
            );
        }

        // 3. Lấy danh sách GVHD đang hoạt động trong học kỳ.
        List<SemesterAdvisor> assignments =
                advisorService.getActiveSemesterAdvisors(semester.getId());
        // 4. Thống kê số đơn PENDING theo từng giảng viên.
        List<Object[]> pendingResults =
                registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                        semester.getId(),
                        RegistrationStatus.PENDING
                );

        // Lưu số đơn PENDING theo ID giảng viên.
        Map<Long, Long> pendingCountMap = new HashMap<>();
        for (Object[] row : pendingResults) {
            Long teacherId = ((Number) row[0]).longValue();
            Long pendingCount = ((Number) row[1]).longValue();
            pendingCountMap.put(teacherId, pendingCount);
        }
        // 5. Thống kê số đề tài đồng hướng dẫn (coLecturer) trong học kỳ theo giảng viên.
        Map<Long, Long> coLecturerCountMap = getCoLecturerCountMap(semester.getId());
        // 6. Tạo danh sách kết quả.
        List<AvailableAdvisorResponse> result = new ArrayList<>();
        for (SemesterAdvisor sa : assignments) {
            // Bỏ qua giảng viên không có thông tin tài khoản
            // hoặc tài khoản giảng viên đang bị khóa.
            if (sa.getTeacher() == null
                    || sa.getTeacher().getAccount() == null
                    || !Boolean.TRUE.equals(
                    sa.getTeacher().getAccount().getStatus()
            )) {
                continue;
            }
            Long teacherId = sa.getTeacher().getId();
            // 7. Đếm số suất đang chiếm chỉ tiêu (đơn chính + đồng hướng dẫn).
            long occupied = registrationRepository.countOccupiedSlots(
                    semester.getId(),
                    teacherId,
                    OCCUPYING_STATUSES
            ) + coLecturerCountMap.getOrDefault(teacherId, 0L);
            // 8. Lấy số đơn đang chờ duyệt.
            // Nếu giảng viên chưa có đơn PENDING thì mặc định bằng 0.
            long pendingCount = pendingCountMap.getOrDefault(
                    teacherId,
                    0L
            );

            // 9. Nếu maxStudents chưa được cấu hình,
            // xem như giảng viên chưa có chỉ tiêu nhận đăng ký.
            int max = sa.getMaxStudents() == null ? 0 : sa.getMaxStudents();
            // 10. Chỉ hiển thị giảng viên còn chỉ tiêu.
            if (occupied < max) {
                result.add(
                        mapper.toAvailableAdvisorResponse(
                                sa,
                                occupied,
                                pendingCount
                        )
                );
            }
        }
        return result;
    }



    // =========================================================
    // 4. SINH VIÊN TẠO ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REGISTER_ADVISOR') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse submit(
            SubmitAdvisorRegistrationRequest request) {
        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();
        // Bước 2: Kiểm tra tài khoản sinh viên.
        checkStudentCanRegister(student);
        // Bước 3: Lấy học kỳ đang diễn ra.
        Semester semester = findOngoingSemester();
        // Kiểm tra TBM đã chốt danh sách phân công GVHD của học kỳ chưa.
        if (isAssignmentLocked(semester, student)) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }
        // Bước 4: Kiểm tra điều kiện đăng ký GVHD.
        checkStudentEligibleForAdvisorRegistration(student, semester);
        // Bước 5: Tìm mốc thời hạn đăng ký GVHD đang mở.
        SemesterDeadline deadline = findOpenAdvisorRegistrationDeadline(semester);
        // Bước 6: Lấy đơn đăng ký mới nhất trong học kỳ.
        AdvisorRegistration latestRegistration =
                findLatestRegistration(student, semester);
        // Bước 7: Chỉ được tạo đơn mới nếu chưa có đơn
        // hoặc đơn gần nhất đã bị từ chối.
        if (latestRegistration != null
                && latestRegistration.getStatus() != RegistrationStatus.REJECTED) {
            throw new AppException(
                    ErrorCode.RESOURCE_ALREADY_EXISTS,
                    "Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới"
            );
        }
        // Bước 8: Tìm giảng viên theo teacherPublicId.
        SemesterAdvisor sa = findSemesterAdvisor(
                semester.getId(),
                request.getTeacherPublicId()
        );
        // Bước 9: Kiểm tra giảng viên được phép nhận đăng ký.
        checkAdvisor(sa, semester);
        // Bước 10: Kiểm tra chỉ tiêu giảng viên.
        checkCapacity(sa, null);
        // Bước 11: Chuẩn hóa tên đề tài (không bắt buộc nhập).
        String topicName = normalizeTopicName(request.getTopicName());
        // Bước 12: Tạo đơn đăng ký.
        AdvisorRegistration registration = AdvisorRegistration.builder()
                .student(student)
                .semester(semester)
                .deadline(deadline)
                .lecturer(sa.getTeacher())
                .topicName(topicName)
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build();
        // Bước 13: Lưu đơn và gửi mail thông báo cho giảng viên hướng dẫn.
        AdvisorRegistration saved = registrationRepository.save(registration);
        sendNewRegistrationMailToLecturer(sa.getTeacher(), student, semester, topicName);
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 5. SINH VIÊN CẬP NHẬT ĐƠN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @PreAuthorize("hasAuthority('REGISTER_ADVISOR') or hasRole('STUDENT')")
    @Transactional(rollbackFor = Exception.class)
    public AdvisorRegistrationResponse update(
            UpdateAdvisorRegistrationRequest request) {
        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();
        // Bước 2: Kiểm tra tài khoản sinh viên.
        checkStudentCanRegister(student);
        // Bước 3: Lấy học kỳ đang diễn ra.
        Semester semester = findOngoingSemester();
        // Kiểm tra TBM đã chốt danh sách phân công GVHD của học kỳ chưa.
        if (isAssignmentLocked(semester, student)) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }
        // Bước 4: Đảm bảo request gửi đúng học kỳ hiện tại.
        if (request.getSemesterPublicId() == null
                || !request.getSemesterPublicId().equals(semester.getPublicId())) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Học kỳ đăng ký không hợp lệ hoặc không còn là học kỳ hiện tại"
            );
        }
        // Bước 5: Lấy đơn đăng ký mới nhất.
        AdvisorRegistration registration =
                findLatestRegistration(student, semester);
        // Bước 6: Kiểm tra sinh viên đã có đơn chưa.
        if (registration == null) {
            throw new AppException(
                    ErrorCode.REGISTRATION_NOT_FOUND,
                    "Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại"
            );
        }
        // Bước 7: Chỉ cho phép cập nhật đơn PENDING.
        if (registration.getStatus() != RegistrationStatus.PENDING) {
            throw new AppException(
                    ErrorCode.REGISTRATION_STATUS_INVALID,
                    "Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt"
            );
        }
        // Bước 8: Kiểm tra Deadline của đơn.
        checkDeadline(registration);
        // Bước 9: Tìm giảng viên theo teacherPublicId.
        SemesterAdvisor sa = findSemesterAdvisor(
                semester.getId(),
                request.getTeacherPublicId()
        );
        // Bước 10: Kiểm tra giảng viên.
        checkAdvisor(sa, semester);
        // Bước 11: Kiểm tra tên đề tài.
        String topicName = normalizeTopicName(request.getTopicName());
        // Bước 12: Kiểm tra chỉ tiêu.
        // Loại trừ đơn đang cập nhật để không tính trùng chính nó.
        checkCapacity(sa, registration.getId());
        // Bước 13: Cập nhật thông tin đơn.
        // Chỉ lưu Teacher vào trường lecturer.
        Long previousLecturerId = registration.getLecturer() != null ? registration.getLecturer().getId() : null;
        Teacher newLecturer = sa.getTeacher();
        boolean lecturerChanged = newLecturer != null
                && (previousLecturerId == null || !previousLecturerId.equals(newLecturer.getId()));
        registration.setLecturer(newLecturer);
        registration.setTopicName(topicName);
        // Bước 14: Lưu đơn; nếu sinh viên đổi sang giảng viên khác thì gửi mail đến giảng viên mới.
        AdvisorRegistration saved = registrationRepository.save(registration);
        if (lecturerChanged) {
            sendNewRegistrationMailToLecturer(newLecturer, student, semester, topicName);
        }
        return mapper.toResponse(saved);
    }

    // =========================================================
    // 6. LẤY SINH VIÊN ĐANG ĐĂNG NHẬP
    // =========================================================

    private Student getCurrentStudent() {
        Account account = authenticationService.getAccountInfo();
        if (account == null || account.getId() == null) {
            throw new AppException(
                    ErrorCode.UNAUTHORIZED,
                    "Không xác định được tài khoản đăng nhập"
            );
        }
        return studentRepository.findByAccountId(account.getId())
                .orElseThrow(() -> new AppException(
                        ErrorCode.FORBIDDEN,
                        "Tài khoản hiện tại không thuộc sinh viên"
                ));
    }

    // =========================================================
    // 7. KIỂM TRA ĐIỀU KIỆN ĐĂNG KÝ CỦA SINH VIÊN
    // =========================================================

    // Danh sách phân công GVHD đã chốt cho ngành của sinh viên trong học kỳ chưa
    private boolean isAssignmentLocked(Semester semester, Student student) {
        Long majorId = student != null && student.getMajor() != null ? student.getMajor().getId() : null;
        if (advisorAssignmentLockService.isLocked(semester.getId(), majorId)) {
            return true;
        }
        // Fallback an toàn khi student.getMajor() == null hoặc dữ liệu cũ chỉ set cờ trên Semester
        return majorId == null && Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());
    }

    private void checkStudentCanRegister(Student student) {
        if (student == null) {
            throw new AppException(ErrorCode.STUDENT_NOT_FOUND);
        }

        if (student.getAccount() == null
                || !Boolean.TRUE.equals(student.getAccount().getStatus())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Tài khoản sinh viên đang bị khóa hoặc không hoạt động"
            );
        }
    }

    // Kiểm tra sinh viên có đủ điều kiện đăng ký GVHD trong học kỳ hay không.
    private void checkStudentEligibleForAdvisorRegistration(
            Student student,
            Semester semester
    ) {

        Optional<ThesisTopic> topicOptional =
                thesisTopicService.getTopicByStudentIdAndSemesterId(
                        student.getId(),
                        semester.getId()
                );

        // Không có ThesisTopic nghĩa là sinh viên
        // không nằm trong danh sách làm đồ án của học kỳ này.
        if (topicOptional.isEmpty()) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"
            );
        }
        ThesisTopic thesisTopic = topicOptional.get();
        // Chỉ cho phép đăng ký GVHD khi đang ở giai đoạn đăng ký GVHD.
        if (thesisTopic.getCurrentStage()
                != ThesisStage.STAGE_1_REGISTERING_ADVISOR) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Bạn không ở giai đoạn đăng ký giảng viên hướng dẫn"
            );
        }
        // Chỉ cho phép sinh viên có đồ án đang được thực hiện.
        if (thesisTopic.getStatus() != TopicStatus.IN_PROGRESS) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Đồ án của bạn không ở trạng thái được phép đăng ký GVHD"
            );
        }
    }

    // =========================================================
// 8. TÌM HỌC KỲ THEO PUBLIC ID
// =========================================================

    private Semester findSemester(UUID publicId) {
        return semesterService.getSemesterEntity(publicId);
    }

    // =========================================================
// 9. TÌM HỌC KỲ ĐANG DIỄN RA
// =========================================================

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

    // =========================================================
    // 10. TÌM ĐƠN ĐĂNG KÝ MỚI NHẤT
    // =========================================================

    private AdvisorRegistration findLatestRegistration(
            Student student,
            Semester semester) {
        List<AdvisorRegistration> registrations =
                registrationRepository.findHistoryForStudentAndSemester(
                        student.getId(),
                        semester.getId()
                );
        if (registrations.isEmpty()) {
            return null;
        }
        // Repository cần sắp xếp đơn mới nhất lên đầu.
        return registrations.get(0);
    }

    // =========================================================
    // 11. TÌM GIẢNG VIÊN ĐƯỢC PHÂN CÔNG TRONG HỌC KỲ
    // =========================================================

    private SemesterAdvisor findSemesterAdvisor(
            Long semesterId,
            UUID teacherPublicId) {
        if (teacherPublicId == null) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Chưa chọn giảng viên hướng dẫn"
            );
        }
        return advisorService
                .findSemesterAdvisorByTeacherPublicId(
                        semesterId,
                        teacherPublicId
                )
                .orElseThrow(() -> new AppException(
                        ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER,
                        "Giảng viên chưa được phân công hướng dẫn trong học kỳ này"
                ));
    }

    // =========================================================
    // 12. KIỂM TRA GIẢNG VIÊN
    // =========================================================

    private void checkAdvisor(
            SemesterAdvisor sa,
            Semester semester) {
        // Kiểm tra giảng viên thuộc học kỳ hiện tại.
        if (sa.getSemester() == null
                || !sa.getSemester().getId().equals(semester.getId())) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Giảng viên không thuộc danh sách GVHD của học kỳ hiện tại"
            );
        }
        // Kiểm tra trạng thái phân công.
        if (sa.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Giảng viên hiện không được phép nhận đăng ký trong học kỳ này"
            );
        }
        // Kiểm tra giảng viên và tài khoản giảng viên.
        if (sa.getTeacher() == null
                || sa.getTeacher().getAccount() == null
                || !Boolean.TRUE.equals(
                sa.getTeacher().getAccount().getStatus()
        )) {
            throw new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
        }
    }

    // =========================================================
    // 13. TÌM DEADLINE ĐĂNG KÝ GVHD ĐANG MỞ
    // =========================================================

    private SemesterDeadline findOpenAdvisorRegistrationDeadline(Semester semester) {
        Optional<SemesterDeadline> deadlineOptional = deadlineCheckService.getDangKyGvhdDeadline(semester.getId());
        if (deadlineOptional.isEmpty()
                || deadlineOptional.get().getStartDate() == null) {
            throw new AppException(
                    ErrorCode.RESOURCE_NOT_FOUND,
                    "Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này"
            );
        }
        SemesterDeadline deadline = deadlineOptional.get();
        if (!isSemesterDeadlineOpen(deadline, LocalDateTime.now())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"
            );
        }
        return deadline;
    }

    // =========================================================
    // 14. KIỂM TRA DEADLINE CỦA ĐƠN KHI CẬP NHẬT
    // =========================================================

    private void checkDeadline(AdvisorRegistration registration) {
        SemesterDeadline deadline = registration.getDeadline();
        if (deadline == null && registration.getSemester() != null) {
            deadline = deadlineCheckService
                    .getDangKyGvhdDeadline(registration.getSemester().getId())
                    .orElse(null);
        }
        if (deadline == null || !isSemesterDeadlineOpen(deadline, LocalDateTime.now())) {
            throw new AppException(
                    ErrorCode.FORBIDDEN,
                    "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"
            );
        }
    }

    private boolean isSemesterDeadlineOpen(SemesterDeadline deadline, LocalDateTime now) {
        return deadline != null && deadline.isOpenAt(now);
    }

    // =========================================================
    // 15. KIỂM TRA CHỈ TIÊU GIẢNG VIÊN
    // =========================================================

    private void checkCapacity(
            SemesterAdvisor sa,
            Long currentRegistrationId) {
        long occupied;
        if (currentRegistrationId == null) {
            // Tạo đơn mới: đếm tất cả đơn đang chiếm chỉ tiêu.
            occupied = registrationRepository.countOccupiedSlots(
                    sa.getSemester().getId(),
                    sa.getTeacher().getId(),
                    OCCUPYING_STATUSES
            );
        } else {
            // Cập nhật đơn: loại trừ chính đơn đang cập nhật.
            occupied = registrationRepository
                    .countOccupiedSlotsExcludingRegistration(
                            sa.getSemester().getId(),
                            sa.getTeacher().getId(),
                            OCCUPYING_STATUSES,
                            currentRegistrationId
                    );
        }
        // Cộng thêm số đề tài mà giảng viên làm đồng hướng dẫn (coLecturer) trong học kỳ.
        occupied += getCoLecturerCountMap(sa.getSemester().getId())
                .getOrDefault(sa.getTeacher().getId(), 0L);
        int max = sa.getMaxStudents() == null ? 0 : sa.getMaxStudents();
        if (occupied >= max) {
            throw new AppException(
                    ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"
            );
        }
    }

    // Đếm số lượng đề tài mà từng giảng viên làm đồng hướng dẫn (coLecturer) trong học kỳ
    private Map<Long, Long> getCoLecturerCountMap(Long semesterId) {
        Map<Long, Long> coLecturerCountMap = new HashMap<>();
        if (semesterId == null) {
            return coLecturerCountMap;
        }
        List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);
        if (topics == null) {
            return coLecturerCountMap;
        }
        for (ThesisTopic topic : topics) {
            if (topic != null
                    && topic.getCoLecturer() != null
                    && topic.getCoLecturer().getId() != null) {
                coLecturerCountMap.merge(topic.getCoLecturer().getId(), 1L, Long::sum);
            }
        }
        return coLecturerCountMap;
    }

    // =========================================================
    // 16. LẤY TỔNG QUAN ĐĂNG KÝ GVHD
    // =========================================================

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public RegistrationOverviewResponse getRegistrationOverview(UUID semesterPublicId) {
        // Bước 1: Lấy sinh viên đang đăng nhập.
        Student student = getCurrentStudent();
        // Bước 2: Tìm học kỳ được chọn.
        Semester semester = findSemester(semesterPublicId);
        // Bước 3: Lấy đề tài chính thức của sinh viên trong học kỳ.
        Optional<ThesisTopic> topicOptional =
                thesisTopicService.getTopicByStudentIdAndSemesterId(
                        student.getId(),
                        semester.getId()
                );
        // Chỉ bóc tách thông tin GVHD và đề tài khi TBM đã chốt danh sách phân công.
        boolean isAssignmentLocked = isAssignmentLocked(semester, student);
        String mentorName = null;
        String coMentorName = null;
        String topicName = null;
        if (isAssignmentLocked && topicOptional.isPresent()) {
            ThesisTopic thesisTopic = topicOptional.get();
            // GVHD chính thức lấy từ ThesisTopic.lecturer và ThesisTopic.coLecturer (nếu có).
            mentorName = formatTeacherName(thesisTopic.getLecturer());
            coMentorName = formatTeacherName(thesisTopic.getCoLecturer());
            // Tên đề tài ưu tiên lấy từ ThesisTopic.name (đã chốt ở GĐ2);
            // nếu chưa chốt chính thức thì fallback sang tên đề tài của đơn đăng ký đã được duyệt.
            topicName = resolveOverviewTopicName(thesisTopic, student, semester);
        }
        // Bước 4: Lấy mốc thời hạn đăng ký GVHD của học kỳ qua DeadlineCheckService.
        Optional<SemesterDeadline> deadlineOptional =
                deadlineCheckService.getDangKyGvhdDeadline(semester.getId());
        // Bước 5: Không có deadline được cấu hình.
        if (deadlineOptional.isEmpty()
                || (deadlineOptional.get().getStartDate() == null
                && deadlineOptional.get().getEndDate() == null)) {
            return RegistrationOverviewResponse.builder()
                    .semesterPublicId(semester.getPublicId())
                    .mentorName(mentorName)
                    .coMentorName(coMentorName)
                    .topicName(topicName)
                    .deadlineName(null)
                    .deadlineStartDate(null)
                    .deadlineEndDate(null)
                    .deadlineActive(null)
                    .deadlineStatus("NOT_CONFIGURED")
                    .isAssignmentLocked(isAssignmentLocked)
                    .build();
        }
        SemesterDeadline selectedDeadline = deadlineOptional.get();
        LocalDateTime now = LocalDateTime.now();
        // Bước 6: Xác định trạng thái deadline.
        String deadlineStatus;
        boolean isActive = selectedDeadline.getStartDate() != null;
        if (!isActive) {
            deadlineStatus = "INACTIVE";
        } else if (now.isBefore(selectedDeadline.getStartDate())) {
            deadlineStatus = "NOT_STARTED";
        } else if (selectedDeadline.isEndedAt(now)) {
            deadlineStatus = "CLOSED";
        } else {
            deadlineStatus = "OPEN";
        }
        String deadlineName = selectedDeadline.getTemplate() != null
                ? selectedDeadline.getTemplate().getName()
                : null;
        // Bước 7: Trả kết quả.
        return RegistrationOverviewResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .mentorName(mentorName)
                .coMentorName(coMentorName)
                .topicName(topicName)
                .deadlineName(deadlineName)
                .deadlineStartDate(selectedDeadline.getStartDate())
                .deadlineEndDate(selectedDeadline.getEndDate())
                .deadlineActive(isActive)
                .deadlineStatus(deadlineStatus)
                .isAssignmentLocked(isAssignmentLocked)
                .build();
    }

    /**
     * Xác định tên đề tài hiển thị trên tổng quan đăng ký GVHD của sinh viên:
     * ưu tiên tên chính thức trên {@link ThesisTopic} (chốt ở GĐ2),
     * nếu trống thì fallback sang đơn đăng ký đã gắn hoặc đơn HOD_APPROVED / ASSIGNED_BY_HOD trong kỳ.
     */
    private String resolveOverviewTopicName(
            ThesisTopic thesisTopic,
            Student student,
            Semester semester) {
        if (StringUtils.hasText(thesisTopic.getName())) {
            return thesisTopic.getName();
        }
        AdvisorRegistration linkedReg = thesisTopic.getAdvisorRegistration();
        if (linkedReg != null
                && linkedReg.getStatus() != RegistrationStatus.REJECTED
                && StringUtils.hasText(linkedReg.getTopicName())) {
            return linkedReg.getTopicName();
        }
        List<AdvisorRegistration> registrations = registrationRepository
                .findHistoryForStudentAndSemester(student.getId(), semester.getId());
        if (registrations == null || registrations.isEmpty()) {
            return null;
        }
        return registrations.stream()
                .filter(reg -> reg.getStatus() == RegistrationStatus.HOD_APPROVED
                        || reg.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                .map(AdvisorRegistration::getTopicName)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }


    // =========================================================
    // 17. CHUẨN HÓA TÊN ĐỀ TÀI
    // =========================================================

    /**
     * - Null, chuỗi rỗng hoặc chỉ chứa khoảng trắng: trả về null.
     * - Có nội dung: loại bỏ khoảng trắng ở đầu và cuối.
     * - Dài hơn 500 ký tự: trả về lỗi.
     */
    private String normalizeTopicName(String topicName) {
        // Không bắt buộc sinh viên phải nhập tên đề tài.
        if (topicName == null || topicName.isBlank()) {
            return null;
        }
        String normalizedTopicName = topicName.trim();
        if (normalizedTopicName.length() > 500) {
            throw new AppException(
                    ErrorCode.INVALID_REQUEST,
                    "Tên đề tài không được vượt quá 500 ký tự"
            );
        }
        return normalizedTopicName;
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId) {
        if (semesterId == null || lecturerId == null) {
            return 0;
        }
        List<com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus> activeStatuses = List.of(
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.PENDING,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.TEACHER_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.HOD_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.ASSIGNED_BY_HOD
        );
        return registrationRepository.countAssignedByLecturer(semesterId, lecturerId, activeStatuses);
    }

    @Override
    @Transactional(readOnly = true)
    public long countPendingRegistrationsByLecturer(Long semesterId, Long lecturerId) {
        if (semesterId == null || lecturerId == null) {
            return 0;
        }
        return registrationRepository.countAssignedByLecturer(semesterId, lecturerId,
                List.of(RegistrationStatus.PENDING));
    }

    @Override
    @Transactional(readOnly = true)
    public long countUsedQuotaByLecturer(Long semesterId, Long lecturerId) {
        if (semesterId == null || lecturerId == null) {
            return 0;
        }
        List<com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus> statuses = List.of(
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.TEACHER_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.HOD_APPROVED,
                com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.ASSIGNED_BY_HOD
        );
        return registrationRepository.countAssignedByLecturer(semesterId, lecturerId, statuses);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasRegistrationsWithLecturer(Long lecturerId) {
        if (lecturerId == null) {
            return false;
        }
        return registrationRepository.existsByLecturerId(lecturerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId) {
        if (semesterId == null || lecturerId == null) {
            return;
        }

        List<AdvisorRegistration> pendingRegistrations =
                registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                        semesterId,
                        lecturerId,
                        RegistrationStatus.PENDING
                );

        if (pendingRegistrations == null || pendingRegistrations.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        Teacher teacher = pendingRegistrations.get(0).getLecturer();
        String teacherName = formatTeacherName(teacher);
        String message = teacherName != null
                ? "Đơn đăng ký giảng viên hướng dẫn gửi tới " + teacherName
                + " đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ."
                : "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ.";

        for (AdvisorRegistration pendingReg : pendingRegistrations) {
            pendingReg.setStatus(RegistrationStatus.REJECTED);
            pendingReg.setProcessedAt(now);
        }

        registrationRepository.saveAll(pendingRegistrations);

        for (AdvisorRegistration pendingReg : pendingRegistrations) {
            if (pendingReg.getStudent() == null || pendingReg.getStudent().getAccount() == null) {
                continue;
            }
            try {
                notificationService.pushNotification(message, pendingReg.getStudent().getAccount());
            } catch (Exception e) {
                log.error("Lỗi khi gửi thông báo từ chối tự động cho đơn {}: {}",
                        pendingReg.getPublicId(), e.getMessage());
            }
        }
    }

    private void sendNewRegistrationMailToLecturer(
            Teacher lecturer,
            Student student,
            Semester semester,
            String topicName
    ) {
        if (sendGridMailService == null
                || lecturer == null
                || lecturer.getAccount() == null
                || !StringUtils.hasText(lecturer.getAccount().getEmail())) {
            return;
        }

        String lecturerEmail = lecturer.getAccount().getEmail();
        String lecturerName = formatTeacherName(lecturer);
        String studentName = student != null ? formatAccountName(student.getAccount()) : null;
        String studentCode = student != null ? student.getStudentCode() : null;

        StringBuilder content = new StringBuilder();
        content.append(lecturerName != null ? "Kính gửi Thầy/Cô " + lecturerName + ",\n\n" : "Kính gửi Thầy/Cô,\n\n");
        content.append("Sinh viên ");
        if (studentName != null && StringUtils.hasText(studentCode)) {
            content.append(studentName).append(" (").append(studentCode).append(")");
        } else if (studentName != null) {
            content.append(studentName);
        } else if (StringUtils.hasText(studentCode)) {
            content.append(studentCode);
        } else {
            content.append("trong hệ thống");
        }
        content.append(" vừa gửi đơn đăng ký giảng viên hướng dẫn tới Thầy/Cô");
        if (semester != null && StringUtils.hasText(semester.getName())) {
            content.append(" trong học kỳ ").append(semester.getName());
        }
        content.append(".\n");
        if (StringUtils.hasText(topicName)) {
            content.append("Tên đề tài dự kiến: ").append(topicName).append("\n");
        }
        content.append("\nVui lòng đăng nhập hệ thống TLU GPMS để xem chi tiết và phản hồi đơn đăng ký.");

        String mailContent = content.toString();
        Runnable sendMail = () -> CompletableFuture.runAsync(() -> {
            try {
                sendGridMailService.sendBulk(NEW_REGISTRATION_MAIL_TITLE, mailContent, List.of(lecturerEmail));
            } catch (Exception e) {
                log.error("Gửi mail thông báo đơn đăng ký GVHD mới thất bại: {}", e.getMessage());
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