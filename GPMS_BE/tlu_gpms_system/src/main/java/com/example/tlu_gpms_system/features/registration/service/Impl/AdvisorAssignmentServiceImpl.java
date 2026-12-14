package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.*;
import com.example.tlu_gpms_system.features.registration.dto.response.*;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorAssignmentLock;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorAssignmentMapping;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorAssignmentLockRepository;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorAssignmentServiceImpl implements AdvisorAssignmentService {

    // Tiêu đề email chốt phân công GVHD (nối thêm tên học kỳ)
    private static final String ADVISOR_MAIL_TITLE = "[GPMS] Danh sách phân công GVHD đồ án tốt nghiệp ";

    // Nội dung email gửi GVHD / GV đồng hướng dẫn khi chốt phân công (theo mẫu email của Bộ môn)
    private static String advisorMailBody(String semesterName, String role, List<String> students) {
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < students.size(); i++) {
            list.append(String.format("%d. %s%n", i + 1, students.get(i)));
        }
        return String.format("""
                Bộ môn xin gửi Thầy/Cô danh sách sinh viên Thầy/Cô được phân công %s đồ án tốt nghiệp %s (%d sinh viên):
                %s
                Kính nhờ Thầy/Cô kiểm tra và phản hồi Bộ môn các sai sót, nếu có.
                Ngoài ra, kính nhờ Thầy/Cô hỗ trợ sinh viên hoàn thành đề cương theo kế hoạch thực hiện học phần tốt nghiệp.
                Trân trọng cảm ơn Thầy/Cô.""", role, semesterName, students.size(), list);
    }

    private final AdvisorRegistrationRepository advisorRegistrationRepository;
    private final ThesisTopicService thesisTopicService;
    private final AdvisorService advisorService;
    private final SemesterService semesterService;
    private final TeacherService teacherService;
    private final AuthenticationService authenticationService;
    private final MajorScopeResolver majorScopeResolver;
    private final AdvisorAssignmentMapping advisorAssignmentMapping;
    private final DeadlineCheckService deadlineCheckService;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final NotificationService notificationService;
    private final NotificationMailSender notificationMailSender;
    private final AdvisorAssignmentLockRepository advisorAssignmentLockRepository;
    private final AdvisorAssignmentLockService advisorAssignmentLockService;
    private final MajorRepository majorRepository;

    // Quyền chung của màn phân công GVHD (Trưởng ngành, Admin hoặc tài khoản có quyền ASSIGN_ADVISOR)
    private static final String ASSIGN_ADVISOR_AUTHORITY =
            "hasAuthority('ASSIGN_ADVISOR') or hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')";

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public AdvisorAssignmentWorkspaceResponse getWorkspace(
            String semesterIdStr,
            String majorId,
            String unitType,
            String category,
            String keyword) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        MajorScope scope = majorScopeResolver.current();

        // 1. Lấy toàn bộ đề tài sinh viên trong kỳ thuộc phạm vi ngành của TBM
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        List<ThesisTopic> myTopics = allTopics.stream()
                .filter(t -> t.getStudent() != null
                        && t.getStudent().getMajor() != null
                        && scope.allowsMajorId(t.getStudent().getMajor().getId()))
                .toList();

        // 2. Lấy toàn bộ đơn đăng ký trong kỳ
        List<AdvisorRegistration> allRegs = advisorRegistrationRepository
                .findAllWithDetailsBySemesterId(semester.getId());
        Map<Long, List<AdvisorRegistration>> regsByStudentId = allRegs.stream()
                .filter(r -> r.getStudent() != null)
                .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

        // 3. Phân loại sinh viên vào 3 trạng thái: RECEIVED, UNASSIGNED, APPROVED
        List<StudentAssignmentItemResponse> studentItems = new ArrayList<>();
        int countReceived = 0;
        int countUnassigned = 0;
        int countApproved = 0;

        for (ThesisTopic topic : myTopics) {
            Long studentId = topic.getStudent().getId();
            List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());

            // Đơn được duyệt chính thức (HOD_APPROVED hoặc ASSIGNED_BY_HOD) mới nhất
            AdvisorRegistration approvedReg = studentRegs.stream()
                    .filter(r -> r.getStatus() == RegistrationStatus.HOD_APPROVED
                            || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                    .max(Comparator.comparing(
                            (AdvisorRegistration r) -> r.getProcessedAt() != null ? r.getProcessedAt()
                                    : r.getSubmittedAt(),
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(r -> r.getId() != null ? r.getId() : 0L))
                    .orElse(null);

            // Đơn được giáo viên duyệt sơ bộ (TEACHER_APPROVED) mới nhất
            AdvisorRegistration teacherApprovedReg = studentRegs.stream()
                    .filter(r -> r.getStatus() == RegistrationStatus.TEACHER_APPROVED)
                    .max(Comparator.comparing(
                            (AdvisorRegistration r) -> r.getProcessedAt() != null ? r.getProcessedAt()
                                    : r.getSubmittedAt(),
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(r -> r.getId() != null ? r.getId() : 0L))
                    .orElse(null);

            String displayStatus;
            AdvisorRegistration activeReg;

            if (approvedReg != null) {
                displayStatus = "APPROVED";
                activeReg = approvedReg;
                countApproved++;
            } else if (topic.getLecturer() != null) {
                displayStatus = "APPROVED";
                activeReg = topic.getAdvisorRegistration();
                countApproved++;
            } else if (teacherApprovedReg != null) {
                displayStatus = "RECEIVED";
                activeReg = teacherApprovedReg;
                countReceived++;
            } else {
                displayStatus = "UNASSIGNED";
                activeReg = studentRegs.stream()
                        .max(Comparator.comparing(r -> r.getId() != null ? r.getId() : 0L))
                        .orElse(null);
                countUnassigned++;
            }

            StudentAssignmentItemResponse item = advisorAssignmentMapping.toStudentItem(
                    topic, activeReg, displayStatus, scope);
            studentItems.add(item);
        }

        // Sắp xếp sinh viên: nhóm chưa duyệt (RECEIVED / UNASSIGNED) giữ nguyên thứ tự,
        // nhóm đã phân công (APPROVED) xếp sau, theo assignedAt DESC (mới nhất lên đầu) rồi mã SV.
        // Comparator phải bắc cầu: bản cũ trả 0 khi so SV APPROVED với SV chưa duyệt nhưng lại
        // phân thứ tự giữa 2 SV APPROVED → TimSort ném IllegalArgumentException
        // "Comparison method violates its general contract!" (danh sách >= 32 SV) → API workspace lỗi 500.
        studentItems.sort(Comparator
                .comparing((StudentAssignmentItemResponse item) -> "APPROVED".equals(item.getStatus()))
                .thenComparing((a, b) -> {
                    if (!"APPROVED".equals(a.getStatus())) {
                        return 0;
                    }
                    return Comparator
                            .comparing(StudentAssignmentItemResponse::getAssignedAt,
                                    Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                            .thenComparing(StudentAssignmentItemResponse::getStudentCode,
                                    Comparator.nullsLast(Comparator.<String>naturalOrder()))
                            .compare(a, b);
                }));

        // 4. Lấy danh sách TOÀN BỘ giảng viên có lọc (cột phải)
        List<LecturerAssignmentItemResponse> lecturerItems = getLecturersInternal(
                semester, scope, majorId, unitType, category, keyword);

        // 5. Thông tin trạng thái khóa: đã khóa khi mọi ngành trong phạm vi đều đã chốt
        Set<Long> targetMajorIds = resolveTargetMajorIds(scope, myTopics);
        Map<Long, AdvisorAssignmentLock> lockByMajorId = findLocksByMajorId(semester.getId(), targetMajorIds);
        boolean isLocked = !targetMajorIds.isEmpty() && lockByMajorId.keySet().containsAll(targetMajorIds);
        AdvisorAssignmentLock latestLock = isLocked
                ? lockByMajorId.values().stream()
                        .max(Comparator.comparing(AdvisorAssignmentLock::getLockedAt))
                        .orElse(null)
                : null;
        String lockedByName = latestLock != null && latestLock.getLockedBy() != null
                ? advisorAssignmentMapping.mapAccountName(latestLock.getLockedBy())
                : null;

        return AdvisorAssignmentWorkspaceResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .semesterName(semester.getName())
                .academicYear(semester.getAcademicYear())
                .term(semester.getTerm())
                .isLocked(isLocked)
                .lockedAt(latestLock != null ? latestLock.getLockedAt() : null)
                .lockedByName(lockedByName)
                .counts(AssignmentCountsResponse.builder()
                        .received(countReceived)
                        .unassigned(countUnassigned)
                        .approved(countApproved)
                        .build())
                .students(studentItems)
                .lecturers(lecturerItems)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public List<LecturerAssignmentItemResponse> getLecturers(
            String semesterIdStr,
            String majorId,
            String unitType,
            String category,
            String keyword) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        MajorScope scope = majorScopeResolver.current();
        return getLecturersInternal(semester, scope, majorId, unitType, category, keyword);
    }

    private List<LecturerAssignmentItemResponse> getLecturersInternal(
            Semester semester,
            MajorScope scope,
            String majorId,
            String unitType,
            String category,
            String keyword) {
        List<Teacher> allTeachers = teacherService.getAllActiveTeacherEntities();
        List<SemesterAdvisor> saList = advisorService.getActiveSemesterAdvisors(semester.getId());
        Map<Long, SemesterAdvisor> saByTeacherId = saList.stream()
                .filter(sa -> sa.getTeacher() != null)
                .collect(Collectors.toMap(sa -> sa.getTeacher().getId(), Function.identity(), (a, b) -> a));

        Map<Long, Integer> assignedCountMap = buildAssignedCountMap(semester);

        List<LecturerAssignmentItemResponse> lecturerItems = allTeachers.stream()
                .map(t -> {
                    SemesterAdvisor sa = saByTeacherId.get(t.getId());
                    int assigned = assignedCountMap.getOrDefault(t.getId(), 0);
                    // Lấy giới hạn tối đa trực tiếp từ semester_advisor.max_students, fallback sang
                    // định mức theo chức danh nếu chưa có trong semester_advisor
                    int quota = (sa != null && sa.getMaxStudents() != null)
                            ? sa.getMaxStudents()
                            : (advisorService.resolveQuota(t, semester, null) != null
                                    ? advisorService.resolveQuota(t, semester, null)
                                    : 0);
                    return advisorAssignmentMapping.toLecturerItem(t, quota, assigned, scope);
                })
                .filter(Objects::nonNull)
                .toList();

        return filterLecturerItems(lecturerItems, majorId, unitType, category, keyword);
    }

    /**
     * Tính toán số lượng sinh viên đang được hướng dẫn theo từng giảng viên trong
     * kỳ.
     * Công thức đồng bộ:
     * Suất đã dùng = (Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) +
     * (Số đề tài làm GV phụ co_lecturer_id).
     */
    private Map<Long, Integer> buildAssignedCountMap(Semester semester) {
        Map<Long, Integer> assignedCountMap = new HashMap<>();

        // 1. Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD
        List<Object[]> mainCounts = advisorRegistrationRepository.countAssignedGroupedByLecturer(
                semester.getId(),
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                        RegistrationStatus.ASSIGNED_BY_HOD));
        for (Object[] row : mainCounts) {
            Long lecturerId = (Long) row[0];
            Long count = (Long) row[1];
            if (lecturerId != null && count != null) {
                assignedCountMap.put(lecturerId, count.intValue());
            }
        }

        // 2. Số đề tài làm GV phụ co_lecturer_id
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        for (ThesisTopic t : allTopics) {
            if (t.getCoLecturer() != null) {
                assignedCountMap.merge(t.getCoLecturer().getId(), 1, Integer::sum);
            }
        }

        return assignedCountMap;
    }

    /**
     * Tính số sinh viên hiện đang nhận của 1 giảng viên cụ thể để kiểm tra chỉ tiêu
     * (Quota Check).
     * Công thức đồng bộ:
     * Suất đã dùng = (Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) +
     * (Số đề tài làm GV phụ co_lecturer_id).
     */
    private long countAssignedForLecturer(Long semesterId, Long teacherId) {
        if (semesterId == null || teacherId == null)
            return 0;

        long mainCount = advisorRegistrationRepository.countAssignedByLecturer(
                semesterId,
                teacherId,
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                        RegistrationStatus.ASSIGNED_BY_HOD));

        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);
        long coCount = allTopics.stream()
                .filter(t -> t.getCoLecturer() != null && t.getCoLecturer().getId().equals(teacherId))
                .count();

        return mainCount + coCount;
    }

    private List<LecturerAssignmentItemResponse> filterLecturerItems(
            List<LecturerAssignmentItemResponse> items,
            String majorId,
            String unitType,
            String category,
            String keyword) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        return items.stream()
                .filter(item -> matchKeyword(item, keyword))
                .filter(item -> matchMajor(item, majorId))
                .filter(item -> matchUnitType(item, unitType))
                .filter(item -> matchCategory(item, category))
                .toList();
    }

    private boolean matchKeyword(LecturerAssignmentItemResponse item, String keyword) {
        if (keyword == null || keyword.isBlank())
            return true;
        String kw = keyword.trim().toLowerCase();
        return (item.getFullName() != null && item.getFullName().toLowerCase().contains(kw))
                || (item.getTeacherCode() != null && item.getTeacherCode().toLowerCase().contains(kw))
                || (item.getEmail() != null && item.getEmail().toLowerCase().contains(kw))
                || (item.getDepartment() != null && item.getDepartment().toLowerCase().contains(kw))
                || (item.getOrganization() != null && item.getOrganization().toLowerCase().contains(kw))
                || (item.getMajorName() != null && item.getMajorName().toLowerCase().contains(kw));
    }

    private boolean matchMajor(LecturerAssignmentItemResponse item, String majorId) {
        if (majorId == null || majorId.isBlank() || "all".equalsIgnoreCase(majorId.trim()))
            return true;
        String mId = majorId.trim();
        if (item.getMajorPublicId() != null && item.getMajorPublicId().toString().equalsIgnoreCase(mId)) {
            return true;
        }
        if (item.getMajorId() != null && String.valueOf(item.getMajorId()).equals(mId)) {
            return true;
        }
        if (item.getMajorCode() != null && item.getMajorCode().equalsIgnoreCase(mId)) {
            return true;
        }
        if (item.getMajorName() != null && item.getMajorName().equalsIgnoreCase(mId)) {
            return true;
        }
        return false;
    }

    private boolean matchUnitType(LecturerAssignmentItemResponse item, String unitType) {
        if (unitType == null || unitType.isBlank() || "all".equalsIgnoreCase(unitType.trim()))
            return true;
        String u = unitType.trim();
        boolean isInternal = "INTERNAL".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u)
                || "Trong trường".equalsIgnoreCase(u);
        boolean isExternal = "EXTERNAL".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u)
                || "Ngoài trường".equalsIgnoreCase(u);

        boolean itemIsInternal = "Trường Đại học Thủy lợi".equalsIgnoreCase(item.getOrganization())
                || (item.getEmail() != null && item.getEmail().toLowerCase().endsWith("@tlu.edu.vn"));

        if (isInternal) {
            return itemIsInternal;
        }
        if (isExternal) {
            return !itemIsInternal;
        }
        return true;
    }

    private boolean matchCategory(LecturerAssignmentItemResponse item, String category) {
        if (category == null || category.isBlank() || "all".equalsIgnoreCase(category.trim()))
            return true;
        String c = category.trim();
        if ("internal".equalsIgnoreCase(c) || "TRONG_BO_MON".equalsIgnoreCase(c)
                || "Trong bộ môn".equalsIgnoreCase(c)) {
            return "INTERNAL".equalsIgnoreCase(item.getCategory());
        }
        if ("dept_ext".equalsIgnoreCase(c) || "NGOAI_BO_MON".equalsIgnoreCase(c)
                || "Ngoài bộ môn".equalsIgnoreCase(c)) {
            return "DEPT_EXT".equalsIgnoreCase(item.getCategory());
        }
        if ("univ_ext".equalsIgnoreCase(c) || "external".equalsIgnoreCase(c) || "NGOAI_TRUONG".equalsIgnoreCase(c)
                || "Ngoài trường".equalsIgnoreCase(c)) {
            return "UNIV_EXT".equalsIgnoreCase(item.getCategory());
        }
        return item.getCategory() != null && item.getCategory().equalsIgnoreCase(c);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void approveRegistrations(String semesterIdStr, ApproveRegistrationsRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        if (request == null || request.getRegistrationPublicIds() == null
                || request.getRegistrationPublicIds().isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_LIST_EMPTY);
        }

        List<AdvisorRegistration> regs = advisorRegistrationRepository
                .findAllWithDetailsByPublicIdIn(request.getRegistrationPublicIds());
        if (regs.isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }

        // 1. Kiểm tra tính hợp lệ của từng đơn:
        // - Phải thuộc học kỳ hiện tại
        // - Sinh viên phải thuộc phạm vi ngành phụ trách của TBM
        // - Chỉ những đơn đang ở trạng thái TEACHER_APPROVED mới được phép duyệt
        for (AdvisorRegistration reg : regs) {
            validateRegBelongsToSemester(reg, semester);
            validateStudentEditable(reg.getStudent(), scope, semester);

            if (reg.getStatus() != RegistrationStatus.TEACHER_APPROVED) {
                throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                        String.format(
                                "Đơn đăng ký của sinh viên %s đang ở trạng thái %s, chỉ đơn ở trạng thái 'GV đã chấp thuận' (TEACHER_APPROVED) mới được phép phê duyệt.",
                                reg.getStudent() != null ? reg.getStudent().getStudentCode() : "",
                                reg.getStatus() != null ? reg.getStatus().getDescription() : "không xác định"));
            }

            if (reg.getLecturer() == null) {
                throw new AppException(ErrorCode.ADVISOR_NOT_FOUND,
                        "Đơn đăng ký chưa có thông tin giảng viên hướng dẫn");
            }
        }

        // 2. Kiểm tra quota của giảng viên: Đảm bảo giảng viên được duyệt không bị vượt
        // quá max_students đã quy định của kỳ
        Map<Long, List<AdvisorRegistration>> regsByLecturerId = regs.stream()
                .collect(Collectors.groupingBy(r -> r.getLecturer().getId()));

        List<ThesisTopic> allSemesterTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());

        for (Map.Entry<Long, List<AdvisorRegistration>> entry : regsByLecturerId.entrySet()) {
            Long lecturerId = entry.getKey();
            List<AdvisorRegistration> regsForLecturer = entry.getValue();
            Teacher lecturer = regsForLecturer.get(0).getLecturer();

            SemesterAdvisor sa = semesterAdvisorRepository.findBySemesterIdAndTeacherId(semester.getId(), lecturerId)
                    .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER,
                            String.format("Giảng viên %s chưa được phân công làm GVHD trong học kỳ này",
                                    advisorAssignmentMapping.mapTeacherFullName(lecturer))));

            int quota = (sa.getMaxStudents() != null) ? sa.getMaxStudents() : 0;

            // Số sinh viên ĐÃ ĐƯỢC CHÍNH THỨC PHÊ DUYỆT / PHÂN CÔNG (HOD_APPROVED,
            // ASSIGNED_BY_HOD)
            long officiallyApprovedCount = advisorRegistrationRepository.countAssignedByLecturer(
                    semester.getId(),
                    lecturerId,
                    List.of(RegistrationStatus.HOD_APPROVED, RegistrationStatus.ASSIGNED_BY_HOD));

            // Số đề tài làm GV phụ / đồng hướng dẫn (co_lecturer)
            long coLecturerCount = allSemesterTopics.stream()
                    .filter(t -> t.getCoLecturer() != null && t.getCoLecturer().getId().equals(lecturerId))
                    .count();

            // Tổng số sau khi duyệt các đơn mới
            long newTotalAssigned = officiallyApprovedCount + coLecturerCount + regsForLecturer.size();

            if (newTotalAssigned > quota) {
                throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                        String.format(
                                "Giảng viên %s hiện đã có %d SV được phân công chính thức. Phê duyệt thêm %d đơn sẽ vượt quá chỉ tiêu tối đa (%d SV) trong học kỳ.",
                                advisorAssignmentMapping.mapTeacherFullName(lecturer),
                                (officiallyApprovedCount + coLecturerCount),
                                regsForLecturer.size(),
                                quota));
            }
        }

        // 3. Thực thi phê duyệt đơn lẻ / theo danh sách:
        // - Chuyển trạng thái đơn: TEACHER_APPROVED -> HOD_APPROVED
        // - Cập nhật thông tin GVHD vào đề tài (thesis_topic): gán lecturer_id và
        // advisor_registration_id
        // - Giữ nguyên đề tài tạm thời ở giai đoạn hiện tại (không chuyển sang
        // STAGE_1_ADVISOR_ASSIGNED ở bước này)
        // - Chuyển các đơn PENDING khác của cùng sinh viên sang REJECTED
        List<AdvisorRegistration> pendingRegsToReject = new ArrayList<>();
        List<ThesisTopic> topicsToUpdate = new ArrayList<>();

        for (AdvisorRegistration reg : regs) {
            reg.setStatus(RegistrationStatus.HOD_APPROVED);
            reg.setProcessedAt(LocalDateTime.now());

            Long studentId = reg.getStudent().getId();

            // Cập nhật thesis_topic: gán lecturer_id và advisor_registration_id
            thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), studentId)
                    .ifPresent(topic -> {
                        topic.setLecturer(reg.getLecturer());
                        topic.setAdvisorRegistration(reg);
                        // Giữ nguyên đề tài tạm thời ở giai đoạn hiện tại (chưa chuyển current_stage)
                        topicsToUpdate.add(topic);
                    });

            // Từ chối các đơn PENDING khác của sinh viên này nếu có
            List<AdvisorRegistration> studentAllRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                    semester.getId(), studentId);
            for (AdvisorRegistration otherReg : studentAllRegs) {
                if (!otherReg.getId().equals(reg.getId()) && otherReg.getStatus() == RegistrationStatus.PENDING) {
                    otherReg.setStatus(RegistrationStatus.REJECTED);
                    otherReg.setProcessedAt(LocalDateTime.now());
                    pendingRegsToReject.add(otherReg);
                }
            }
        }

        advisorRegistrationRepository.saveAll(regs);
        if (!pendingRegsToReject.isEmpty()) {
            advisorRegistrationRepository.saveAll(pendingRegsToReject);
        }
        if (!topicsToUpdate.isEmpty()) {
            thesisTopicService.saveAll(topicsToUpdate);
        }

        log.info("TBM đã phê duyệt thành công {} đơn đăng ký GVHD trong kỳ {}", regs.size(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        if (request.getRegistrationPublicIds() == null || request.getRegistrationPublicIds().isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_LIST_EMPTY);
        }

        List<AdvisorRegistration> regs = advisorRegistrationRepository
                .findAllWithDetailsByPublicIdIn(request.getRegistrationPublicIds());
        if (regs.isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }

        // Kiểm tra toàn bộ đơn trước khi ghi: TBM chỉ từ chối đơn GV đã chấp thuận (TEACHER_APPROVED)
        // hoặc đơn TBM đã duyệt nhưng chưa chốt (HOD_APPROVED). Đơn TBM tự phân công dùng chức năng đổi GVHD.
        for (AdvisorRegistration reg : regs) {
            validateRegBelongsToSemester(reg, semester);
            validateStudentEditable(reg.getStudent(), scope, semester);
            if (reg.getStatus() != RegistrationStatus.TEACHER_APPROVED
                    && reg.getStatus() != RegistrationStatus.HOD_APPROVED) {
                throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                        String.format(
                                "Đơn đăng ký của sinh viên %s đang ở trạng thái %s, chỉ đơn 'GV đã chấp thuận' hoặc 'TBM đã duyệt' mới được phép từ chối.",
                                reg.getStudent() != null ? reg.getStudent().getStudentCode() : "",
                                reg.getStatus() != null ? reg.getStatus().getDescription() : "không xác định"));
            }
        }

        for (AdvisorRegistration reg : regs) {
            reg.setStatus(RegistrationStatus.HOD_REJECTED);
            reg.setProcessedAt(LocalDateTime.now());

            thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), reg.getStudent().getId())
                    .ifPresent(topic -> {
                        if (topic.getLecturer() != null && reg.getLecturer() != null
                                && topic.getLecturer().getId().equals(reg.getLecturer().getId())) {
                            topic.setLecturer(null);
                            topic.setAdvisorRegistration(null);
                            // GVHD 2 chỉ tồn tại khi có GVHD chính: gỡ luôn để không chiếm chỉ tiêu của GV phụ
                            topic.setCoLecturer(null);
                            thesisTopicService.save(topic);
                        }
                    });
        }

        advisorRegistrationRepository.saveAll(regs);
        log.info("TBM đã từ chối {} đơn đăng ký GVHD trong kỳ {}", regs.size(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void assignAdvisor(String semesterIdStr, AssignAdvisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        if (request.getStudentPublicIds() == null || request.getStudentPublicIds().isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_LIST_EMPTY);
        }
        // Bỏ UUID sinh viên trùng trong request để không tạo 2 đơn cho cùng 1 sinh viên
        List<UUID> studentPublicIds = distinctIds(request.getStudentPublicIds());

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getTeacherPublicId());
        Teacher teacher = sa.getTeacher();

        // 1. Kiểm tra chỉ tiêu (Quota Check)
        long currentAssigned = countAssignedForLecturer(semester.getId(), teacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        int requestedCount = studentPublicIds.size();

        if (currentAssigned + requestedCount > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên %s hiện đang nhận %d/%d SV, không thể nhận thêm %d SV",
                            advisorAssignmentMapping.mapTeacherFullName(teacher), currentAssigned, quota,
                            requestedCount));
        }

        // 2. Lấy danh sách đề tài sinh viên theo publicIds
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        Map<UUID, ThesisTopic> topicByStudentPublicId = allTopics.stream()
                .filter(t -> t.getStudent() != null)
                .collect(Collectors.toMap(t -> t.getStudent().getPublicId(), t -> t, (a, b) -> a));

        List<AdvisorRegistration> newRegs = new ArrayList<>();
        List<AdvisorRegistration> oldRegsToReject = new ArrayList<>();

        for (UUID studentPublicId : studentPublicIds) {
            ThesisTopic topic = topicByStudentPublicId.get(studentPublicId);
            if (topic == null) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER);
            }
            validateStudentEditable(topic.getStudent(), scope, semester);
            validateNotCoSupervisor(topic, teacher);

            List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                    semester.getId(), topic.getStudent().getId());

            // Chỉ tạo bản ghi mới ASSIGNED_BY_HOD cho sinh viên chưa có đơn nào được duyệt
            boolean alreadyApproved = existingRegs.stream()
                    .anyMatch(r -> r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                            || r.getStatus() == RegistrationStatus.HOD_APPROVED
                            || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                    || topic.getLecturer() != null;

            if (alreadyApproved) {
                throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                        "Sinh viên " + topic.getStudent().getStudentCode()
                                + " đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.");
            }

            // Giữ lại tên đề tài dự kiến từ đơn ban đầu của sinh viên, TRỪ đơn bị GV từ chối (REJECTED):
            // sinh viên chỉ có đơn bị GV từ chối thì đơn TBM gán để trống tên đề tài (STC037).
            // Phải tính trước khi chuyển đơn PENDING sang REJECTED ở dưới.
            String initialTopicName = existingRegs.stream()
                    .filter(r -> r.getStatus() != RegistrationStatus.REJECTED)
                    .map(AdvisorRegistration::getTopicName)
                    .filter(name -> name != null && !name.isBlank())
                    .findFirst()
                    .orElse(topic.getName());

            // Chuyển tất cả các đơn PENDING cũ của SV này sang REJECTED
            for (AdvisorRegistration oldReg : existingRegs) {
                if (oldReg.getStatus() == RegistrationStatus.PENDING) {
                    oldReg.setStatus(RegistrationStatus.REJECTED);
                    oldReg.setProcessedAt(LocalDateTime.now());
                    oldRegsToReject.add(oldReg);
                }
            }

            AdvisorRegistration reg = AdvisorRegistration.builder()
                    .student(topic.getStudent())
                    .lecturer(teacher)
                    .semester(semester)
                    .topicName(initialTopicName)
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();

            newRegs.add(reg);
        }

        if (!oldRegsToReject.isEmpty()) {
            advisorRegistrationRepository.saveAll(oldRegsToReject);
        }

        advisorRegistrationRepository.saveAll(newRegs);
        // Không gán topic.setLecturer trước khi chốt danh sách!

        log.info("TBM đã phân công trực tiếp {} sinh viên cho GVHD {} trong kỳ {}",
                newRegs.size(), teacher.getTeacherCode(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void changeSupervisor(String semesterIdStr, UUID studentPublicId, ChangeSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        // Kiểm tra phạm vi và khóa của sinh viên trước khi thêm giáo viên vào danh sách GVHD của kỳ
        validateStudentEditable(topic.getStudent(), scope, semester);

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getNewTeacherPublicId());
        Teacher newTeacher = sa.getTeacher();
        validateNotCoSupervisor(topic, newTeacher);

        List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                semester.getId(), topic.getStudent().getId());

        // Xác định đơn hiện tại của sinh viên
        AdvisorRegistration currentReg = existingRegs.stream()
                .filter(r -> r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                        || r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                        || r.getStatus() == RegistrationStatus.HOD_APPROVED)
                .findFirst()
                .orElse(null);

        Teacher currentLecturer = currentReg != null ? currentReg.getLecturer() : topic.getLecturer();

        // Nếu giảng viên mới chính là giảng viên hiện tại thì bỏ qua
        if (currentLecturer != null && currentLecturer.getId().equals(newTeacher.getId())) {
            log.info("Giảng viên mới trùng với giảng viên hiện tại, bỏ qua thao tác đổi GVHD");
            return;
        }

        // Kiểm tra chỉ tiêu của GV mới
        long currentAssigned = countAssignedForLecturer(semester.getId(), newTeacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        if (currentAssigned + 1 > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên %s đã đủ chỉ tiêu (%d/%d SV), không thể nhận thêm",
                            advisorAssignmentMapping.mapTeacherFullName(newTeacher), currentAssigned, quota));
        }

        AdvisorRegistration activeReg;
        if (currentReg != null && currentReg.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD) {
            // Trường hợp đơn có trạng thái TBM phân công (ASSIGNED_BY_HOD):
            // Ghi đè trực tiếp lên đơn cũ, không tạo đơn mới và không chuyển sang
            // HOD_REJECTED
            currentReg.setLecturer(newTeacher);
            currentReg.setProcessedAt(LocalDateTime.now());
            activeReg = advisorRegistrationRepository.save(currentReg);
        } else {
            // Trường hợp đơn có trạng thái TBM duyệt (HOD_APPROVED) hoặc GV duyệt
            // (TEACHER_APPROVED):
            // Lưu lịch sử: chuyển đơn cũ sang HOD_REJECTED và TẠO ĐƠN MỚI với trạng thái
            // ASSIGNED_BY_HOD
            if (currentReg != null) {
                currentReg.setStatus(RegistrationStatus.HOD_REJECTED);
                currentReg.setProcessedAt(LocalDateTime.now());
                advisorRegistrationRepository.save(currentReg);
            }

            // Đơn đổi GVHD là đơn mới do TBM tạo, sinh viên không đề xuất đề tài
            // nên để trống tên đề tài dự kiến
            AdvisorRegistration newReg = AdvisorRegistration.builder()
                    .student(topic.getStudent())
                    .lecturer(newTeacher)
                    .semester(semester)
                    .topicName(null)
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();
            activeReg = advisorRegistrationRepository.save(newReg);
        }

        // Chuyển các đơn PENDING khác sang REJECTED nếu có
        for (AdvisorRegistration r : existingRegs) {
            if ((currentReg == null || !r.getId().equals(currentReg.getId()))
                    && r.getStatus() == RegistrationStatus.PENDING) {
                r.setStatus(RegistrationStatus.REJECTED);
                r.setProcessedAt(LocalDateTime.now());
                advisorRegistrationRepository.save(r);
            }
        }

        // Đồng bộ cập nhật vào topic để cả thesis_topic và advisor_registration luôn
        // nhất quán với GV mới nhất
        if (topic.getLecturer() != null || topic.getAdvisorRegistration() != null) {
            topic.setLecturer(newTeacher);
            topic.setAdvisorRegistration(activeReg);
            thesisTopicService.save(topic);
        }

        log.info("TBM đã đổi GVHD 1 cho sinh viên {} từ GV {} sang GV {}",
                topic.getStudent().getStudentCode(),
                currentLecturer != null ? currentLecturer.getTeacherCode() : "chưa có",
                newTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void changeCoSupervisor(String semesterIdStr, UUID studentPublicId, ChangeCoSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        validateStudentEditable(topic.getStudent(), scope, semester);

        // Gỡ bỏ GVHD 2 nếu coTeacherPublicId == null
        if (request.getCoTeacherPublicId() == null) {
            topic.setCoLecturer(null);
            thesisTopicService.save(topic);
            log.info("TBM đã gỡ bỏ GVHD 2 của sinh viên {}", topic.getStudent().getStudentCode());
            return;
        }

        // 1. Chỉ cho phép gán GV phụ khi sinh viên đã có GVHD chính
        List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                semester.getId(), topic.getStudent().getId());
        AdvisorRegistration mainReg = existingRegs.stream()
                .filter(r -> (r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                        || r.getStatus() == RegistrationStatus.HOD_APPROVED
                        || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                        && r.getLecturer() != null)
                .findFirst()
                .orElse(null);

        Teacher mainTeacher = topic.getLecturer() != null ? topic.getLecturer()
                : (mainReg != null ? mainReg.getLecturer() : null);

        if (mainTeacher == null) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR);
        }

        // 2. GV phụ không được trùng với GV chính
        Teacher coTeacher = teacherService.getTeacherEntity(request.getCoTeacherPublicId());
        if (mainTeacher.getId().equals(coTeacher.getId())) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);
        }

        if (topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(coTeacher.getId())) {
            return;
        }

        // 3. Đảm bảo giảng viên phụ thuộc danh sách GVHD của kỳ (semester_advisor) và
        // đang hoạt động
        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getCoTeacherPublicId());

        if (sa.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
        }

        // 4. Kiểm tra chỉ tiêu (Mỗi đề tài làm GV phụ chiếm 1 suất vào max_students của
        // GV đó)
        long currentAssigned = countAssignedForLecturer(semester.getId(), coTeacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        if (currentAssigned + 1 > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên đồng hướng dẫn %s đã đủ chỉ tiêu (%d/%d SV), không thể nhận thêm",
                            advisorAssignmentMapping.mapTeacherFullName(coTeacher), currentAssigned, quota));
        }

        topic.setCoLecturer(coTeacher);
        thesisTopicService.save(topic);
        log.info("TBM đã gán GVHD 2 cho sinh viên {} là GV {}", topic.getStudent().getStudentCode(),
                coTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();
        Account currentAccount = authenticationService.getAccountInfo();

        // Khóa theo từng ngành: chỉ xét sinh viên có ngành thuộc phạm vi của người thao tác
        List<ThesisTopic> scopeTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> isStudentInScope(t.getStudent(), scope))
                .toList();
        Set<Long> targetMajorIds = resolveTargetMajorIds(scope, scopeTopics);
        Map<Long, AdvisorAssignmentLock> existingLocks = findLocksByMajorId(semester.getId(), targetMajorIds);

        if (Boolean.TRUE.equals(request.getIsLocked())) {
            // Chỉ chốt các ngành chưa chốt; mọi ngành trong phạm vi đã chốt thì báo đã khóa
            Set<Long> toLockMajorIds = new HashSet<>(targetMajorIds);
            toLockMajorIds.removeAll(existingLocks.keySet());
            if (!targetMajorIds.isEmpty() && toLockMajorIds.isEmpty()) {
                throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
            }

            // 1. Kiểm tra không còn bất kỳ đơn nào ở trạng thái PENDING
            List<AdvisorRegistration> allRegs = advisorRegistrationRepository
                    .findAllWithDetailsBySemesterId(semester.getId());
            List<AdvisorRegistration> myRegs = allRegs.stream()
                    .filter(r -> r.getStudent() != null && r.getStudent().getMajor() != null
                            && toLockMajorIds.contains(r.getStudent().getMajor().getId()))
                    .toList();

            boolean hasPending = myRegs.stream()
                    .anyMatch(r -> r.getStatus() == RegistrationStatus.PENDING);
            if (hasPending) {
                throw new AppException(ErrorCode.PENDING_REGISTRATIONS_REMAIN);
            }

            // 2. Kiểm tra 100% sinh viên làm đồ án của các ngành sắp chốt phải có GVHD
            List<ThesisTopic> myTopics = scopeTopics.stream()
                    .filter(t -> toLockMajorIds.contains(t.getStudent().getMajor().getId()))
                    .toList();

            if (myTopics.isEmpty()) {
                throw new AppException(ErrorCode.STUDENT_LIST_EMPTY,
                        "Không có sinh viên nào thuộc ngành trong học kỳ này");
            }

            Map<Long, List<AdvisorRegistration>> regsByStudentId = myRegs.stream()
                    .filter(r -> r.getStudent() != null)
                    .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

            for (ThesisTopic topic : myTopics) {
                Long studentId = topic.getStudent().getId();
                List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());
                boolean hasAdvisor = topic.getLecturer() != null
                        || studentRegs.stream().anyMatch(r -> r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                                || r.getStatus() == RegistrationStatus.HOD_APPROVED
                                || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD);
                if (!hasAdvisor) {
                    throw new AppException(ErrorCode.UNASSIGNED_STUDENTS_REMAIN);
                }
            }

            // 3. Thực thi khi chốt:
            // - Chuyển TEACHER_APPROVED -> HOD_APPROVED (giữ ASSIGNED_BY_HOD)
            // - Cập nhật thesis_topic: lecturer_id, advisor_registration_id,
            // co_lecturer_id, current_stage = STAGE_1_ADVISOR_ASSIGNED
            // - Gửi thông báo Notification
            List<AdvisorRegistration> regsToSave = new ArrayList<>();
            List<ThesisTopic> topicsToSave = new ArrayList<>();
            Map<Account, List<String>> teacherMainStudentsMap = new LinkedHashMap<>();
            Map<Account, List<String>> teacherCoStudentsMap = new LinkedHashMap<>();

            for (ThesisTopic topic : myTopics) {
                Long studentId = topic.getStudent().getId();
                List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());

                AdvisorRegistration approvedReg = studentRegs.stream()
                        .filter(r -> r.getStatus() == RegistrationStatus.HOD_APPROVED
                                || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                                || r.getStatus() == RegistrationStatus.TEACHER_APPROVED)
                        .max(Comparator.comparing(
                                (AdvisorRegistration r) -> r.getProcessedAt() != null ? r.getProcessedAt()
                                        : r.getSubmittedAt(),
                                Comparator.nullsFirst(Comparator.naturalOrder()))
                                .thenComparing(r -> r.getId() != null ? r.getId() : 0L))
                        .orElse(null);

                Teacher lecturer = null;
                if (approvedReg != null) {
                    if (approvedReg.getStatus() == RegistrationStatus.TEACHER_APPROVED) {
                        approvedReg.setStatus(RegistrationStatus.HOD_APPROVED);
                        approvedReg.setProcessedAt(LocalDateTime.now());
                        regsToSave.add(approvedReg);
                    }
                    lecturer = approvedReg.getLecturer();
                    topic.setLecturer(lecturer);
                    topic.setAdvisorRegistration(approvedReg);
                    if ((topic.getName() == null || topic.getName().isBlank())
                            && approvedReg.getTopicName() != null && !approvedReg.getTopicName().isBlank()) {
                        topic.setName(approvedReg.getTopicName());
                    }
                } else if (topic.getLecturer() != null) {
                    lecturer = topic.getLecturer();
                }

                // Khi TBM chốt danh sách phân công GVHD, tất cả các đề tài chuyển thẳng lên
                // STAGE_2_TOPIC_CONFIRMED (kể cả có tên đề tài hay chưa có tên đề tài).
                // Đề tài từ STAGE_2 trở lên (nếu mở khóa sửa rồi khóa lại) giữ nguyên để tránh
                // bị lùi giai đoạn.
                if (topic.getCurrentStage() == null
                        || topic.getCurrentStage() == ThesisStage.STAGE_1_REGISTERING_ADVISOR
                        || topic.getCurrentStage() == ThesisStage.STAGE_1_ADVISOR_ASSIGNED) {
                    topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
                }
                topicsToSave.add(topic);

                // Gửi thông báo cho sinh viên
                if (topic.getStudent() != null && topic.getStudent().getAccount() != null && lecturer != null) {
                    String studentMsg = String.format(
                            "Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn đã được phân công GVHD: %s.",
                            semester.getName(),
                            advisorAssignmentMapping.mapTeacherFullName(lecturer));
                    try {
                        notificationService.pushNotification(studentMsg, topic.getStudent().getAccount());
                        notificationMailSender.sendToStudent(topic.getStudent().getAccount(),
                                ADVISOR_MAIL_TITLE + semester.getName(),
                                String.format("""
                                        Danh sách phân công giáo viên hướng dẫn đồ án tốt nghiệp %s đã được Bộ môn chốt.
                                        Giáo viên hướng dẫn của bạn: %s.
                                        Bạn vui lòng liên hệ giáo viên hướng dẫn để trao đổi, thống nhất tên đề tài và xây dựng đề cương theo kế hoạch.""",
                                        semester.getName(), advisorAssignmentMapping.mapTeacherFullName(lecturer)));
                    } catch (Exception e) {
                        log.error("Lỗi khi gửi thông báo cho sinh viên {}: {}", topic.getStudent().getStudentCode(),
                                e.getMessage());
                    }
                }

                String studentName = (topic.getStudent() != null && topic.getStudent().getAccount() != null)
                        ? advisorAssignmentMapping.mapAccountName(topic.getStudent().getAccount())
                        : "";
                String studentCode = topic.getStudent() != null ? topic.getStudent().getStudentCode() : "";
                String studentInfo = studentName + " (" + studentCode + ")";

                if (lecturer != null && lecturer.getAccount() != null) {
                    teacherMainStudentsMap.computeIfAbsent(lecturer.getAccount(), k -> new ArrayList<>())
                            .add(studentInfo);
                }

                if (topic.getCoLecturer() != null && topic.getCoLecturer().getAccount() != null) {
                    teacherCoStudentsMap.computeIfAbsent(topic.getCoLecturer().getAccount(), k -> new ArrayList<>())
                            .add(studentInfo);
                }
            }

            if (!regsToSave.isEmpty()) {
                advisorRegistrationRepository.saveAll(regsToSave);
            }
            if (!topicsToSave.isEmpty()) {
                thesisTopicService.saveAll(topicsToSave);
            }

            // Gửi thông báo gom cho từng GVHD chính
            for (Map.Entry<Account, List<String>> entry : teacherMainStudentsMap.entrySet()) {
                Account teacherAcc = entry.getKey();
                List<String> studentList = entry.getValue();
                String msg = String.format(
                        "Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn được phân công hướng dẫn %d sinh viên: %s.",
                        semester.getName(), studentList.size(), String.join(", ", studentList));
                try {
                    notificationService.pushNotification(msg, teacherAcc);
                    notificationMailSender.sendToTeacher(teacherAcc, ADVISOR_MAIL_TITLE + semester.getName(),
                            advisorMailBody(semester.getName(), "hướng dẫn", studentList));
                } catch (Exception e) {
                    log.error("Lỗi khi gửi thông báo cho GVHD: {}", e.getMessage());
                }
            }

            // Gửi thông báo gom cho từng GV đồng hướng dẫn
            for (Map.Entry<Account, List<String>> entry : teacherCoStudentsMap.entrySet()) {
                Account teacherAcc = entry.getKey();
                List<String> studentList = entry.getValue();
                String msg = String.format(
                        "Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn được phân công đồng hướng dẫn %d sinh viên: %s.",
                        semester.getName(), studentList.size(), String.join(", ", studentList));
                try {
                    notificationService.pushNotification(msg, teacherAcc);
                    notificationMailSender.sendToTeacher(teacherAcc, ADVISOR_MAIL_TITLE + semester.getName(),
                            advisorMailBody(semester.getName(), "đồng hướng dẫn", studentList));
                } catch (Exception e) {
                    log.error("Lỗi khi gửi thông báo cho GV đồng hướng dẫn: {}", e.getMessage());
                }
            }

            // Ghi khóa cho từng ngành vừa chốt
            List<Major> majorsToLock = majorRepository.findAllById(toLockMajorIds);
            LocalDateTime now = LocalDateTime.now();
            List<AdvisorAssignmentLock> newLocks = majorsToLock.stream()
                    .map(major -> AdvisorAssignmentLock.builder()
                            .semester(semester)
                            .major(major)
                            .lockedAt(now)
                            .lockedBy(currentAccount)
                            .build())
                    .toList();
            advisorAssignmentLockRepository.saveAll(newLocks);

            // Đồng bộ cột trạng thái khóa trên Semester
            semester.setIsAdvisorAssignmentLocked(true);
            semester.setAdvisorAssignmentLockedAt(now);
            semester.setAdvisorAssignmentLockedBy(currentAccount);
            semesterService.saveSemesterEntity(semester);
            log.info("TBM đã KHÓA danh sách phân công GVHD kỳ {} cho {} ngành", semester.getName(), newLocks.size());
        } else {
            // Mở khóa: chỉ các ngành trong phạm vi; Admin mở toàn bộ ngành đã chốt của học kỳ
            List<AdvisorAssignmentLock> toUnlock = scope.all()
                    ? advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(semester.getId())
                    : new ArrayList<>(existingLocks.values());
            advisorAssignmentLockRepository.deleteAll(toUnlock);
            if (advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(semester.getId()).isEmpty()) {
                semester.setIsAdvisorAssignmentLocked(false);
                semester.setAdvisorAssignmentLockedAt(null);
                semester.setAdvisorAssignmentLockedBy(null);
                semesterService.saveSemesterEntity(semester);
            }
            log.info("TBM đã MỞ KHÓA danh sách phân công GVHD kỳ {} cho {} ngành", semester.getName(), toUnlock.size());
        }
    }

    /**
     * Ngành cần xét khóa: Trưởng ngành là các ngành mình phụ trách; Admin (mọi ngành) là các ngành
     * có sinh viên làm đồ án trong học kỳ.
     */
    private Set<Long> resolveTargetMajorIds(MajorScope scope, List<ThesisTopic> scopeTopics) {
        if (!scope.all()) {
            return new HashSet<>(scope.majorIds());
        }
        return scopeTopics.stream()
                .filter(t -> t.getStudent() != null && t.getStudent().getMajor() != null)
                .map(t -> t.getStudent().getMajor().getId())
                .collect(Collectors.toSet());
    }

    private Map<Long, AdvisorAssignmentLock> findLocksByMajorId(Long semesterId, Set<Long> majorIds) {
        if (majorIds.isEmpty()) {
            return Map.of();
        }
        return advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(semesterId).stream()
                .filter(l -> l.getMajor() != null && majorIds.contains(l.getMajor().getId()))
                .collect(Collectors.toMap(l -> l.getMajor().getId(), Function.identity(), (a, b) -> a));
    }

    private boolean isStudentInScope(Student student, MajorScope scope) {
        return student != null && student.getMajor() != null && scope.allowsMajorId(student.getMajor().getId());
    }

    /**
     * Sinh viên thuộc phạm vi ngành của người thao tác và ngành của sinh viên chưa chốt danh sách phân công.
     */
    private void validateStudentEditable(Student student, MajorScope scope, Semester semester) {
        validateStudentInScope(student, scope);
        advisorAssignmentLockService.requireNotLocked(semester.getId(), student.getMajor());
    }

    // GVHD chính không được trùng GVHD 2 hiện tại của sinh viên
    private void validateNotCoSupervisor(ThesisTopic topic, Teacher teacher) {
        if (topic != null && teacher != null && topic.getCoLecturer() != null
                && topic.getCoLecturer().getId().equals(teacher.getId())) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);
        }
    }

    private static List<UUID> distinctIds(List<UUID> ids) {
        return ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    private void validateAssignmentPeriod(Semester semester) {
        if (semester == null || semester.getId() == null) {
            return;
        }

        // 1. Kiểm tra thời hạn đăng ký GVHD của sinh viên: Phải được thiết lập và đã
        // kết thúc
        Optional<SemesterDeadline> regDeadlineOpt = deadlineCheckService.getDangKyGvhdDeadline(semester.getId());
        if (regDeadlineOpt.isEmpty() || regDeadlineOpt.get().getStartDate() == null) {
            throw new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                    "Thời hạn 'Đăng kí giáo viên hướng dẫn' chưa được thiết lập cho học kỳ này");
        }

        // Chưa quá hạn (kể cả chưa đặt giờ kết thúc) thì đợt đăng ký chưa kết thúc
        if (deadlineCheckService.isDangKyGvhdOpen(semester)
                || !regDeadlineOpt.get().isEndedAt(LocalDateTime.now())) {
            throw new AppException(ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE);
        }

        // 2. Kiểm tra thời hạn phân công & khóa của TBM (mốc TBM_CHOT_DS_GVHD_DU_KIEN)
        deadlineCheckService.checkTbmChotDsGvhd(semester.getId());
    }

    private void validateRegBelongsToSemester(AdvisorRegistration reg, Semester semester) {
        if (reg == null || reg.getSemester() == null || !reg.getSemester().getId().equals(semester.getId())) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
    }

    private void validateStudentInScope(Student student, MajorScope scope) {
        if (student == null || student.getMajor() == null || !scope.allowsMajorId(student.getMajor().getId())) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void finalizeSupervisors(String semesterIdStr) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        MajorScope scope = majorScopeResolver.current();

        // Còn ngành trong phạm vi chưa chốt -> chốt (kiểm tra đủ điều kiện trong toggleLockAssignment)
        List<ThesisTopic> scopeTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> isStudentInScope(t.getStudent(), scope))
                .toList();
        Set<Long> targetMajorIds = resolveTargetMajorIds(scope, scopeTopics);
        if (targetMajorIds.isEmpty()
                || !findLocksByMajorId(semester.getId(), targetMajorIds).keySet().containsAll(targetMajorIds)) {
            toggleLockAssignment(semesterIdStr, ToggleLockAssignmentRequest.builder().isLocked(true).build());
        }

        // Đảm bảo cờ khóa trên Semester luôn được đồng bộ dù bản ghi AdvisorAssignmentLock đã tồn tại trước đó
        if (!Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())) {
            Account currentAccount = authenticationService.getAccountInfo();
            semester.setIsAdvisorAssignmentLocked(true);
            semester.setAdvisorAssignmentLockedAt(LocalDateTime.now());
            semester.setAdvisorAssignmentLockedBy(currentAccount);
            semesterService.saveSemesterEntity(semester);
        }

        // Đảm bảo sinh viên có đơn được duyệt/phân công đều có đề tài trong bảng thesis_topic.
        // Chỉ xử lý sinh viên thuộc ngành trong phạm vi và ngành đó đã chốt, không đụng tới ngành khác.
        Set<Long> lockedMajorIds = advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(semester.getId())
                .stream()
                .map(l -> l.getMajor().getId())
                .filter(scope::allowsMajorId)
                .collect(Collectors.toSet());
        List<AdvisorRegistration> approvedRegs = advisorRegistrationRepository
                .findAllWithDetailsBySemesterId(semester.getId()).stream()
                .filter(r -> r.getStatus() == RegistrationStatus.HOD_APPROVED
                        || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                .filter(r -> r.getStudent() != null && r.getStudent().getMajor() != null
                        && lockedMajorIds.contains(r.getStudent().getMajor().getId()))
                .toList();

        for (AdvisorRegistration reg : approvedRegs) {
            if (reg.getStudent() != null && reg.getLecturer() != null) {
                Optional<ThesisTopic> optTopic = thesisTopicService.getTopicBySemesterAndStudent(semester.getId(),
                        reg.getStudent().getId());
                if (optTopic.isEmpty()) {
                    ThesisTopic newTopic = ThesisTopic.builder()
                            .student(reg.getStudent())
                            .lecturer(reg.getLecturer())
                            .semester(semester)
                            .advisorRegistration(reg)
                            .name(reg.getTopicName())
                            .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                            .status(TopicStatus.IN_PROGRESS)
                            .build();
                    thesisTopicService.save(newTopic);
                } else {
                    ThesisTopic topic = optTopic.get();
                    boolean changed = false;
                    if (topic.getLecturer() == null || !topic.getLecturer().getId().equals(reg.getLecturer().getId())) {
                        topic.setLecturer(reg.getLecturer());
                        changed = true;
                    }
                    if ((topic.getName() == null || topic.getName().isBlank())
                            && reg.getTopicName() != null && !reg.getTopicName().isBlank()) {
                        topic.setName(reg.getTopicName());
                        changed = true;
                    }
                    if (topic.getAdvisorRegistration() == null) {
                        topic.setAdvisorRegistration(reg);
                        changed = true;
                    }
                    if (topic.getCurrentStage() == null
                            || topic.getCurrentStage() == ThesisStage.STAGE_1_REGISTERING_ADVISOR
                            || topic.getCurrentStage() == ThesisStage.STAGE_1_ADVISOR_ASSIGNED) {
                        topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
                        changed = true;
                    }
                    if (changed) {
                        thesisTopicService.save(topic);
                    }
                }
            }
        }
        log.info("Đã hoàn tất finalize GVHD cho học kỳ {}", semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize(ASSIGN_ADVISOR_AUTHORITY)
    public void assignStudent(AssignStudentRegistrationRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.STUDENT_LIST_EMPTY);
        }
        // Bỏ UUID sinh viên trùng trong request để không tạo 2 đơn cho cùng 1 sinh viên
        List<UUID> studentIds = distinctIds(request.getEffectiveStudentPublicIds());
        if (studentIds.isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_LIST_EMPTY);
        }
        if (request.getTeacherPublicId() == null) {
            throw new AppException(ErrorCode.ADVISOR_NOT_FOUND);
        }

        Semester semester = semesterService.resolveSemesterEntity(request.getSemesterId());
        validateAssignmentPeriod(semester);
        MajorScope scope = majorScopeResolver.current();

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getTeacherPublicId());
        Teacher teacher = sa.getTeacher();

        // 1. Kiểm tra chỉ tiêu (Quota Check)
        long currentAssigned = countAssignedForLecturer(semester.getId(), teacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        int requestedCount = studentIds.size();

        if (currentAssigned + requestedCount > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên %s hiện đang nhận %d/%d SV, không thể nhận thêm %d SV",
                            advisorAssignmentMapping.mapTeacherFullName(teacher), currentAssigned, quota,
                            requestedCount));
        }

        // 2. Lấy danh sách đề tài sinh viên theo publicIds
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        Map<UUID, ThesisTopic> topicByStudentPublicId = allTopics.stream()
                .filter(t -> t.getStudent() != null)
                .collect(Collectors.toMap(t -> t.getStudent().getPublicId(), t -> t, (a, b) -> a));

        List<AdvisorRegistration> newRegs = new ArrayList<>();
        List<AdvisorRegistration> oldRegsToUpdate = new ArrayList<>();

        for (UUID studentPublicId : studentIds) {
            // Chỉ phân công cho sinh viên đã có đề tài (đã được thêm vào học kỳ)
            ThesisTopic topic = topicByStudentPublicId.get(studentPublicId);
            if (topic == null) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER);
            }
            Student student = topic.getStudent();
            validateStudentEditable(student, scope, semester);
            validateNotCoSupervisor(topic, teacher);

            List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                    semester.getId(), student.getId());

            // Chuyển các đơn cũ đã duyệt sang HOD_REJECTED (TBM từ chối đơn cũ để phân công
            // sang GV khác)
            // và đơn PENDING cũ sang REJECTED
            String initialTopicName = null;
            boolean isChangeAdvisor = false;
            for (AdvisorRegistration oldReg : existingRegs) {
                // Không giữ tên đề tài từ đơn bị GV từ chối (REJECTED) (STC037).
                // Kiểm tra trước khi đổi trạng thái đơn PENDING bên dưới.
                if (oldReg.getStatus() != RegistrationStatus.REJECTED
                        && oldReg.getTopicName() != null && !oldReg.getTopicName().isBlank()
                        && initialTopicName == null) {
                    initialTopicName = oldReg.getTopicName();
                }
                if (oldReg.getStatus() == RegistrationStatus.PENDING) {
                    oldReg.setStatus(RegistrationStatus.REJECTED);
                    oldReg.setProcessedAt(LocalDateTime.now());
                    oldRegsToUpdate.add(oldReg);
                } else if (oldReg.getStatus() == RegistrationStatus.TEACHER_APPROVED
                        || oldReg.getStatus() == RegistrationStatus.HOD_APPROVED
                        || oldReg.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD) {
                    oldReg.setStatus(RegistrationStatus.HOD_REJECTED);
                    oldReg.setProcessedAt(LocalDateTime.now());
                    oldRegsToUpdate.add(oldReg);
                    isChangeAdvisor = true;
                }
            }

            if (isChangeAdvisor) {
                // Đơn đổi GVHD là đơn mới do TBM tạo, để trống tên đề tài dự kiến
                initialTopicName = null;
            } else if (initialTopicName == null && topic != null) {
                initialTopicName = topic.getName();
            }

            // INSERT bản ghi mới với trạng thái ASSIGNED_BY_HOD (TBM phân công) thay vì ghi
            // đè
            AdvisorRegistration newReg = AdvisorRegistration.builder()
                    .student(student)
                    .lecturer(teacher)
                    .semester(semester)
                    .topicName(initialTopicName)
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();

            newRegs.add(newReg);

            // Cập nhật topic nếu topic đã có gán GV trước đó
            if (topic != null && topic.getLecturer() != null) {
                topic.setLecturer(teacher);
                topic.setAdvisorRegistration(newReg);
                thesisTopicService.save(topic);
            }
        }

        if (!oldRegsToUpdate.isEmpty()) {
            advisorRegistrationRepository.saveAll(oldRegsToUpdate);
        }
        advisorRegistrationRepository.saveAll(newRegs);

        log.info("TBM đã phân công trực tiếp {} sinh viên cho GVHD {} qua API assign-student",
                newRegs.size(), teacher.getTeacherCode());
    }
}
