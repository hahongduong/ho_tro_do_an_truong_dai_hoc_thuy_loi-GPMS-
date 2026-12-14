package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.mapper.AdvisorMapping;
import com.example.tlu_gpms_system.features.advisor.repository.AdvisorTitleQuotaRepository;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorExcelReader;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorExcelWriter;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorRowData;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorTitleHelper;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service Implementation xử lý toàn bộ logic nghiệp vụ cho module Giảng viên
 * hướng dẫn (Advisor).
 * <p>
 * Cung cấp 6 chức năng chính tương ứng với các API quản lý GVHD:
 * <ul>
 * <li>Phân công giảng viên hướng dẫn thủ công vào học kỳ</li>
 * <li>Import danh sách giảng viên hướng dẫn từ file Excel (.xlsx)</li>
 * <li>Lấy danh sách giảng viên đã được phân công trong học kỳ</li>
 * <li>Lấy cấu hình định mức (quota) số sinh viên hướng dẫn theo học hàm / học
 * vị</li>
 * <li>Lưu cấu hình định mức hướng dẫn và tự động đồng bộ cho các GVHD trong
 * kỳ</li>
 * <li>Cập nhật số lượng sinh viên tối đa cho từng giảng viên cụ thể</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorServiceImpl implements AdvisorService {

    private final SemesterRepository semesterRepository;
    private final TeacherRepository teacherRepository;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AuthenticationService authenticationService;
    private final NotificationService notificationService;
    private final NotificationMailSender notificationMailSender;
    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final AdvisorTitleQuotaRepository advisorTitleQuotaRepository;
    private final AcademicTitleRepository academicTitleRepository;
    private final AdvisorMapping advisorMapping;
    private final MajorRepository majorRepository;
    private final MajorScopeResolver majorScopeResolver;
    private final ThesisTopicService thesisTopicService;
    private final AdvisorRegistrationService advisorRegistrationService;
    private final AdvisorAssignmentLockService advisorAssignmentLockService;
    private final TeacherService teacherService;

    // Lý do lỗi import GVHD khi email thuộc tài khoản không phải giáo viên
    private static final String NOT_TEACHER_ACCOUNT = "Tài khoản không phải giáo viên, không được import";

    /**
     * Phân công danh sách giảng viên làm Giảng viên hướng dẫn (GVHD) cho một học
     * kỳ.
     * <p>
     * <b>Quyền truy cập:</b> ADMIN, HEAD_OF_DEPARTMENT (Trưởng khoa), HEAD_OF_MAJOR
     * (Trưởng bộ môn).
     *
     * @param semesterId ID học kỳ (hỗ trợ cả ID dạng số và UUID publicId)
     * @param request    Đối tượng chứa danh sách teacherIds và
     *                   maxStudentsPerTeacher (tùy chọn)
     * @throws AppException nếu request rỗng, học kỳ không tìm thấy, học kỳ không ở
     *                      trạng thái ONGOING,
     *                      hoặc giảng viên không tồn tại / tài khoản bị vô hiệu hóa
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public void assignAdvisors(String semesterId, AssignAdvisorsRequest request) {
        if (request == null || request.getTeacherIds() == null || request.getTeacherIds().isEmpty()) {
            throw new AppException(ErrorCode.TEACHER_LIST_EMPTY);
        }

        Account currentAccount = authenticationService.getAccountInfo();
        Semester semester = findSemester(semesterId);
        validateSemesterEditable(semester);
        validateAdvisorListNotLocked(semester);

        List<Long> teacherIds = request.getTeacherIds();
        List<Teacher> teachers = teacherRepository.findAllById(teacherIds);

        long distinctRequestedCount = teacherIds.stream().distinct().count();
        if (teachers.size() != distinctRequestedCount) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }

        for (Teacher teacher : teachers) {
            Account account = teacher.getAccount();
            if (account == null || !Boolean.TRUE.equals(account.getStatus())) {
                throw new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
            }
            if (!hasTeacherRole(account)) {
                throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
            }
        }

        // Cho phép phân công cả giảng viên khác ngành/liên ngành vào danh sách GVHD của
        // học kỳ

        Integer requestedMax = (request.getMaxStudentsPerTeacher() != null && request.getMaxStudentsPerTeacher() > 0)
                ? request.getMaxStudentsPerTeacher()
                : null;

        List<SemesterAdvisor> existingAdvisors = semesterAdvisorRepository
                .findBySemesterIdAndTeacherIdIn(semester.getId(), teacherIds);

        Map<Long, SemesterAdvisor> existingMap = existingAdvisors.stream()
                .collect(Collectors.toMap(sa -> sa.getTeacher().getId(), Function.identity(), (first, second) -> second));

        List<SemesterAdvisor> toSave = new ArrayList<>();
        List<Account> accountsToUpdate = new ArrayList<>();
        for (Teacher teacher : teachers) {
            Account teacherAccount = teacher.getAccount();
            if (promoteLecturerToSupervisor(teacherAccount)) {
                accountsToUpdate.add(teacherAccount);
            }
            SemesterAdvisor advisor = existingMap.get(teacher.getId());
            Integer maxStudents;
            if (advisor != null && requestedMax == null && advisor.getMaxStudents() != null) {
                // Không nhập hạn mức: giữ hạn mức đang có của GVHD, không đặt lại về mặc định
                maxStudents = advisor.getMaxStudents();
            } else {
                maxStudents = resolveQuota(teacher, semester, requestedMax);
            }
            if (advisor != null && maxStudents != null) {
                // Không hạ hạn mức xuống dưới số sinh viên giảng viên đang hướng dẫn trong kỳ
                int currentStudents = getCurrentStudentCount(semester, teacher.getId(), Map.of());
                if (maxStudents < currentStudents) {
                    throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                            String.format(
                                    "Không thể giảm hạn mức xuống %d vì giảng viên %s hiện đang hướng dẫn %d sinh viên",
                                    maxStudents, advisorMapping.mapTeacherFullNameWithTitle(teacher), currentStudents));
                }
            }
            if (advisor != null) {
                advisor.setMaxStudents(maxStudents);
                advisor.setStatus(ActiveStatus.ACTIVE);
                advisor.setAssignedBy(currentAccount);
            } else {
                advisor = SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .maxStudents(maxStudents)
                        .status(ActiveStatus.ACTIVE)
                        .assignedBy(currentAccount)
                        .build();
            }
            toSave.add(advisor);
        }

        if (!accountsToUpdate.isEmpty()) {
            accountRepository.saveAll(accountsToUpdate);
        }
        semesterAdvisorRepository.saveAll(toSave);

        for (Teacher teacher : teachers) {
            notifyAssignedAdvisor(semester, teacher);
        }
        mailAssignedAdvisors(semester, teachers);

        log.info("Cấu hình GVHD thủ công thành công: người thực hiện = {} ({}), học kỳ = {} (id={}), số lượng GV = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester.getName(), semester.getId(),
                teachers.size());
    }

    /**
     * Import danh sách Giảng viên hướng dẫn vào học kỳ từ file Excel (.xlsx).
     *
     * @param semesterId ID học kỳ
     * @param file       File Excel chứa danh sách giảng viên (.xlsx)
     * @return Đối tượng {@link TeacherImportResponse} chứa thống kê và danh sách
     *         lỗi từng dòng
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherImportResponse importAdvisorsExcel(String semesterId, MultipartFile file) {
        Account currentAccount = authenticationService.getAccountInfo();
        Semester semester = findSemester(semesterId);
        validateSemesterEditable(semester);
        validateAdvisorListNotLocked(semester);

        List<AdvisorRowData> rows = AdvisorExcelReader.read(file);
        int totalRows = rows.size();
        int skippedCount = 0;
        List<TeacherImportRowResult> errors = new ArrayList<>();

        // ===== Bước 1: kiểm tra toàn bộ các dòng, KHÔNG ghi DB =====
        // Dòng hợp lệ, theo thứ tự dòng trong file. teacher == null: giáo viên mới, tạo ở bước 2
        List<ImportCandidate> candidates = new ArrayList<>();
        Set<String> seenEmails = new HashSet<>();
        for (AdvisorRowData row : rows) {
            String email = row.getEmail() != null ? row.getEmail().trim() : "";
            if (email.isEmpty() || !email.matches(AdvisorTitleHelper.EMAIL_PATTERN)) {
                errors.add(buildImportError(row.getRowNumber(), email, "Email không đúng định dạng"));
                continue;
            }

            // Học hàm / Học vị là trường bắt buộc
            String rawTitle = row.getAcademicTitle() != null ? row.getAcademicTitle().trim() : "";
            if (rawTitle.isEmpty()) {
                String rawFullName = row.getFullName() != null ? row.getFullName().trim() : "";
                rawTitle = AdvisorTitleHelper.extractAcademicTitle(rawFullName);
                if (rawTitle == null) {
                    rawTitle = "";
                }
            }
            if (rawTitle.isEmpty()) {
                errors.add(buildImportError(row.getRowNumber(), email, ErrorCode.ACADEMIC_TITLE_EMPTY.getMessage()));
                continue;
            }
            AcademicTitle academicTitleEntity = findAcademicTitleByText(rawTitle);
            if (academicTitleEntity == null) {
                errors.add(buildImportError(row.getRowNumber(), email, ErrorCode.ACADEMIC_TITLE_INVALID.getMessage()));
                continue;
            }

            // Cùng email xuất hiện nhiều lần: chỉ xử lý dòng đầu, các dòng sau bỏ qua
            if (!seenEmails.add(email.toLowerCase(Locale.ROOT))) {
                skippedCount++;
                log.info("Dòng {}: email trùng dòng trước trong file, bỏ qua", row.getRowNumber());
                continue;
            }

            Optional<Teacher> teacherOpt = teacherRepository.findByEmail(email);
            if (teacherOpt.isEmpty()) {
                if (accountRepository.findByEmail(email).isPresent()) {
                    // Email đã thuộc tài khoản không phải giáo viên (sinh viên, quản trị...): không import
                    errors.add(buildImportError(row.getRowNumber(), email, NOT_TEACHER_ACCOUNT));
                    continue;
                }
                // Giáo viên mới: tạo ở bước 2 nếu qua kiểm tra
                candidates.add(new ImportCandidate(row, academicTitleEntity, null, toNewTeacherRequest(row, rawTitle)));
                continue;
            }

            Teacher teacher = teacherOpt.get();
            String teacherError = validateExistingImportTeacher(teacher);
            if (teacherError != null) {
                errors.add(buildImportError(row.getRowNumber(), email, teacherError));
                continue;
            }
            if (semesterAdvisorRepository.findBySemesterIdAndTeacherId(semester.getId(), teacher.getId()).isPresent()) {
                // Bỏ qua dòng: không đổi role, mã GV hay học hàm của giáo viên
                skippedCount++;
                log.info("Giảng viên id={} đã có trong danh sách HD kì {}, bỏ qua", teacher.getId(), semester.getName());
                continue;
            }
            candidates.add(new ImportCandidate(row, academicTitleEntity, teacher, null));
        }

        // Giáo viên chưa có trong hệ thống: kiểm tra theo đúng quy tắc của trang Giảng viên
        List<ImportCandidate> newCandidates = candidates.stream().filter(c -> c.teacher() == null).toList();
        Set<ImportCandidate> invalidNew = new HashSet<>();
        if (!newCandidates.isEmpty()) {
            List<String> newTeacherErrors = teacherService.validateNewTeachers(
                    newCandidates.stream().map(ImportCandidate::newTeacherRequest).toList());
            for (int i = 0; i < newCandidates.size(); i++) {
                String reason = newTeacherErrors.get(i);
                if (reason != null) {
                    ImportCandidate candidate = newCandidates.get(i);
                    invalidNew.add(candidate);
                    errors.add(buildImportError(candidate.row().getRowNumber(), candidate.row().getEmail().trim(),
                            "Giáo viên chưa có trong hệ thống, không thể tạo mới: " + reason));
                }
            }
        }
        candidates = candidates.stream().filter(c -> !invalidNew.contains(c)).toList();
        errors.sort(Comparator.comparingInt(TeacherImportRowResult::getRowNumber));

        // ===== Bước 2: ghi DB các dòng hợp lệ =====
        // Cùng transaction của method: lỗi bất kỳ ở bước này (DB, trùng dữ liệu phát sinh) -> rollback toàn bộ,
        // không còn giáo viên mới tạo dở hay GVHD thêm dở. Vì vậy KHÔNG bắt lỗi từng dòng ở đây.
        List<ImportCandidate> toCreate = candidates.stream().filter(c -> c.teacher() == null).toList();
        Map<ImportCandidate, Teacher> createdTeachers = new HashMap<>();
        if (!toCreate.isEmpty()) {
            List<Teacher> created = teacherService.createNewTeachers(
                    toCreate.stream().map(ImportCandidate::newTeacherRequest).toList());
            for (int i = 0; i < toCreate.size(); i++) {
                createdTeachers.put(toCreate.get(i), created.get(i));
            }
            log.info("Import GVHD: tạo mới {} giáo viên chưa có trong hệ thống", created.size());
        }

        int successCount = 0;
        // GV import thành công: gửi email phân công 1 lần sau vòng lặp
        List<Teacher> assignedTeachers = new ArrayList<>();
        for (ImportCandidate candidate : candidates) {
            Teacher teacher = candidate.teacher() != null ? candidate.teacher() : createdTeachers.get(candidate);
            applyImportTeacherUpdates(candidate.row(), teacher, candidate.academicTitle());

            Integer quota = resolveQuota(teacher, semester, candidate.row().getMaxStudents());
            SemesterAdvisor advisor = SemesterAdvisor.builder()
                    .semester(semester)
                    .teacher(teacher)
                    .maxStudents(quota)
                    .status(ActiveStatus.ACTIVE)
                    .assignedBy(currentAccount)
                    .build();
            semesterAdvisorRepository.save(advisor);
            successCount++;
            // notifyAssignedAdvisor tự bắt lỗi gửi thông báo, không làm hỏng lần import
            notifyAssignedAdvisor(semester, teacher);
            assignedTeachers.add(teacher);
        }
        mailAssignedAdvisors(semester, assignedTeachers);

        int failedCount = errors.size();
        log.info(
                "Import GVHD từ Excel hoàn tất: người thực hiện id={}, học kỳ = {} (id={}), tổng dòng = {}, thành công = {}, bỏ qua = {}, thất bại = {}",
                currentAccount.getId(), semester.getName(), semester.getId(), totalRows,
                successCount, skippedCount, failedCount);

        return TeacherImportResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .skippedCount(skippedCount)
                .failedCount(failedCount)
                .errors(errors)
                .build();
    }

    /**
     * Một dòng Excel đã qua bước kiểm tra.
     * teacher != null: giáo viên đã có; teacher == null: giáo viên mới, tạo từ newTeacherRequest ở bước ghi.
     * Dùng class thường (không phải record) để equals/hashCode so sánh theo tham chiếu: mỗi dòng là một đối tượng riêng.
     */
    private static final class ImportCandidate {
        private final AdvisorRowData row;
        private final AcademicTitle academicTitle;
        private final Teacher teacher;
        private final TeacherCreationRequest newTeacherRequest;

        private ImportCandidate(AdvisorRowData row, AcademicTitle academicTitle, Teacher teacher,
                                TeacherCreationRequest newTeacherRequest) {
            this.row = row;
            this.academicTitle = academicTitle;
            this.teacher = teacher;
            this.newTeacherRequest = newTeacherRequest;
        }

        AdvisorRowData row() {
            return row;
        }

        AcademicTitle academicTitle() {
            return academicTitle;
        }

        Teacher teacher() {
            return teacher;
        }

        TeacherCreationRequest newTeacherRequest() {
            return newTeacherRequest;
        }
    }

    // Dữ liệu tạo giáo viên mới từ dòng Excel GVHD (Họ = họ đệm, Tên = tên, đã bỏ học hàm khỏi họ tên)
    private static TeacherCreationRequest toNewTeacherRequest(AdvisorRowData row, String academicTitle) {
        return TeacherCreationRequest.builder()
                .teacherCode(row.getTeacherCode())
                .firstName(row.getFirstName())
                .lastName(row.getLastName())
                .academicTitle(academicTitle)
                .email(row.getEmail().trim())
                .phone(row.getPhone())
                .organization(row.getOrganization())
                .major(row.getMajor())
                .maxStudents(row.getMaxStudents())
                .build();
    }

    /**
     * Kiểm tra giáo viên đã có trong hệ thống trước khi thêm vào danh sách GVHD của học kỳ.
     * Tài khoản đang khóa vẫn hợp lệ: được mở khóa ở bước ghi (applyImportTeacherUpdates).
     * Chỉ kiểm tra, không sửa dữ liệu; trả lý do lỗi hoặc null nếu hợp lệ.
     */
    private String validateExistingImportTeacher(Teacher teacher) {
        Account account = teacher.getAccount();
        if (account == null) {
            return ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage();
        }
        if (!hasTeacherRole(account)) {
            return NOT_TEACHER_ACCOUNT;
        }
        return null;
    }

    /**
     * Cập nhật giáo viên khi dòng Excel thực sự được thêm vào danh sách GVHD của học kỳ:
     * mở khóa tài khoản đang khóa, đổi role LECTURER thành SUPERVISOR, bổ sung mã GV nếu đang trống,
     * cập nhật học hàm / học vị.
     */
    private void applyImportTeacherUpdates(AdvisorRowData row, Teacher teacher, AcademicTitle academicTitleEntity) {
        Account account = teacher.getAccount();
        boolean reactivated = !Boolean.TRUE.equals(account.getStatus());
        if (reactivated) {
            account.setStatus(true);
            log.info("Import GVHD: mở khóa tài khoản giáo viên id={}", teacher.getId());
        }
        if (promoteLecturerToSupervisor(account) || reactivated) {
            accountRepository.save(account);
        }

        String rowCode = row.getTeacherCode() != null ? row.getTeacherCode().trim() : "";
        boolean updated = false;
        if (!rowCode.isEmpty() && (teacher.getTeacherCode() == null || teacher.getTeacherCode().isBlank())) {
            if (!teacherRepository.existsByTeacherCode(rowCode)) {
                teacher.setTeacherCode(rowCode);
                updated = true;
            }
        }
        if (academicTitleEntity != null && (teacher.getAcademicTitle() == null
                || !academicTitleEntity.getId().equals(teacher.getAcademicTitle().getId()))) {
            teacher.setAcademicTitle(academicTitleEntity);
            updated = true;
        }
        if (updated) {
            teacherRepository.save(teacher);
        }
    }

    private TeacherImportRowResult buildImportError(int rowNumber, String email, String reason) {
        return TeacherImportRowResult.builder()
                .rowNumber(rowNumber)
                .email(email)
                .reason(reason)
                .build();
    }

    /**
     * Lấy danh sách giảng viên đã được phân công làm GVHD trong học kỳ kèm thông
     * tin chi tiết và hạn mức.
     *
     * @param semesterId ID học kỳ
     * @param keyword    Từ khóa tìm kiếm (tùy chọn)
     * @return Danh sách DTO {@link SemesterAdvisorResponse}
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER') or hasRole('STUDENT')")
    public List<SemesterAdvisorResponse> getAssignedAdvisors(String semesterId, String keyword) {
        Semester semester = findSemester(semesterId);
        List<SemesterAdvisor> advisors = semesterAdvisorRepository
                .findAllActiveWithTeacherDetailsBySemesterId(semester.getId());
        if (advisors.isEmpty()) {
            advisors = semesterAdvisorRepository.findAllBySemesterId(semester.getId());
        }
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        Map<Long, Long> assignedTopicCounts = new HashMap<>();
        for (ThesisTopic t : topics) {
            if (t.getStudent() != null && t.getLecturer() != null && t.getLecturer().getId() != null) {
                assignedTopicCounts.merge(t.getLecturer().getId(), 1L, Long::sum);
            }
        }

        return advisors.stream()
                .filter(sa -> matchesTeacherKeyword(sa.getTeacher(), kw))
                .map(sa -> {
                    SemesterAdvisorResponse resp = advisorMapping.toResponse(sa);
                    Long teacherId = sa.getTeacher() != null ? sa.getTeacher().getId() : null;
                    resp.setCurrentStudents(getCurrentStudentCount(semester, teacherId, assignedTopicCounts));
                    resp.setPendingRegistrations((int) advisorRegistrationService
                            .countPendingRegistrationsByLecturer(semester.getId(), teacherId));
                    return resp;
                })
                .toList();
    }

    /**
     * Tính số lượng sinh viên đang được giảng viên hướng dẫn trong học kỳ theo công
     * thức đồng nhất:
     * Suất đã dùng = (Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) +
     * (Số đề tài làm GV phụ co_lecturer_id).
     */
    private int getCurrentStudentCount(Semester semester, Long teacherId, Map<Long, Long> assignedTopicCounts) {
        if (semester == null || teacherId == null) {
            return 0;
        }
        long mainCount = advisorRegistrationService.countUsedQuotaByLecturer(semester.getId(), teacherId);
        List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        long coCount = (topics != null) ? topics.stream()
                .filter(t -> t.getCoLecturer() != null && teacherId.equals(t.getCoLecturer().getId()))
                .count() : 0L;
        return (int) (mainCount + coCount);
    }

    // Nơi gọi (resolveTargetMajor) đã bảo đảm majorIdStr không rỗng
    private Major findMajor(String majorIdStr) {
        try {
            Long id = Long.parseLong(majorIdStr.trim());
            return majorRepository.findById(id).orElse(null);
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID publicId = UUID.fromString(majorIdStr.trim());
            return majorRepository.findByPublicId(publicId).orElse(null);
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    private Major resolveTargetMajor(String majorIdParam) {
        MajorScope scope = majorScopeResolver.current();
        if (majorIdParam != null && !majorIdParam.isBlank()) {
            Major major = findMajor(majorIdParam);
            if (major == null) {
                throw new AppException(ErrorCode.MAJOR_NOT_FOUND);
            }
            if (!scope.allows(major)) {
                throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
            }
            return major;
        }

        if (!scope.all()) {
            if (scope.isEmpty()) {
                throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
            }
            Long majorId = scope.majorIds().iterator().next();
            return majorRepository.findById(majorId)
                    .orElseThrow(() -> new AppException(ErrorCode.MAJOR_NOT_FOUND));
        }

        return null;
    }

    /**
     * Lấy danh sách cấu hình định mức sinh viên hướng dẫn theo học hàm / học vị cho
     * học kỳ.
     *
     * @param semesterId ID học kỳ (hoặc "current" / null để lấy mặc định)
     * @return Danh sách DTO {@link AdvisorTitleQuotaDTO}
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')")
    public List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId) {
        return getAdvisorTitleQuotas(semesterId, null);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')")
    public List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId, String majorIdParam) {
        Semester sem = findSemesterSafely(semesterId);
        Major targetMajor = resolveTargetMajor(majorIdParam);
        return findTitleQuotas(sem, targetMajor);
    }

    /**
     * Tra bảng hạn mức theo chức danh của ngành (fallback dần về cấu hình chung), KHÔNG kiểm tra
     * phạm vi ngành của người gọi. Chỉ dùng nội bộ để tính hạn mức mặc định cho một giảng viên;
     * API trả cấu hình cho người dùng phải đi qua {@link #getAdvisorTitleQuotas(String, String)}.
     */
    private List<AdvisorTitleQuotaDTO> findTitleQuotas(Semester sem, Major targetMajor) {
        List<AdvisorTitleQuota> entities = Collections.emptyList();
        if (targetMajor != null) {
            if (sem != null) {
                entities = advisorTitleQuotaRepository.findBySemesterIdAndMajorId(sem.getId(), targetMajor.getId());
            }
            if (entities.isEmpty()) {
                entities = advisorTitleQuotaRepository.findBySemesterIsNullAndMajorId(targetMajor.getId());
            }
        }

        if (entities.isEmpty() && sem != null) {
            entities = advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(sem.getId());
        }

        if (entities.isEmpty()) {
            entities = advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull();
        }

        if (entities.isEmpty() && sem != null) {
            entities = advisorTitleQuotaRepository.findBySemesterId(sem.getId());
        }

        if (entities.isEmpty()) {
            entities = advisorTitleQuotaRepository.findBySemesterIsNull();
        }

        if (!entities.isEmpty()) {
            return advisorMapping.toListQuotaDTO(entities);
        }

        return defaultTitleQuotas();
    }

    /**
     * Lưu hoặc cập nhật danh sách cấu hình định mức hướng dẫn theo học hàm / học vị
     * cho học kỳ,
     * đồng thời tự động đồng bộ lại hạn mức cho các giảng viên đã được phân công
     * trong kỳ.
     *
     * @param semesterId ID học kỳ (hoặc null nếu cấu hình mặc định)
     * @param dtoList    Danh sách DTO định mức cần lưu
     * @return Danh sách DTO định mức sau khi lưu
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, List<AdvisorTitleQuotaDTO> dtoList) {
        return saveAdvisorTitleQuotas(semesterId, null, dtoList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, String majorIdParam,
            List<AdvisorTitleQuotaDTO> dtoList) {
        if (dtoList == null || dtoList.isEmpty()) {
            return getAdvisorTitleQuotas(semesterId, majorIdParam);
        }

        Semester semester = findSemesterSafely(semesterId);
        if (semester != null && semester.getStatus() == SemesterStatus.COMPLETED) {
            throw new AppException(ErrorCode.SEMESTER_COMPLETED_QUOTA_NOT_EDITABLE);
        }
        Major targetMajor = resolveTargetMajor(majorIdParam);

        List<AcademicTitle> allAcademicTitles = Collections.emptyList();
        try {
            allAcademicTitles = academicTitleRepository.findAll();
        } catch (Exception ignored) {
        }
        Map<Long, AcademicTitle> titleById = new HashMap<>();
        Map<String, AcademicTitle> titleByCode = new HashMap<>();
        Map<String, AcademicTitle> titleByAbbr = new HashMap<>();
        for (AcademicTitle t : allAcademicTitles) {
            if (t.getId() != null)
                titleById.put(t.getId(), t);
            if (t.getCode() != null)
                titleByCode.put(t.getCode().toUpperCase(), t);
            if (t.getAbbreviation() != null)
                titleByAbbr.put(t.getAbbreviation(), t);
        }

        // Hạn mức (cả Trong trường và Ngoài trường) áp dụng chung cho mọi ngành:
        // ghi vào cấu hình chung (major = null) và cấu hình riêng của từng ngành.
        List<Major> scopes = new ArrayList<>();
        scopes.add(null);
        scopes.addAll(majorRepository.findAll());

        Long targetMajorId = targetMajor != null ? targetMajor.getId() : null;
        List<AdvisorTitleQuotaDTO> result = null;
        for (Major scopeMajor : scopes) {
            List<AdvisorTitleQuota> saved = upsertTitleQuotas(semester, scopeMajor, dtoList,
                    titleById, titleByCode, titleByAbbr);
            Long scopeMajorId = scopeMajor != null ? scopeMajor.getId() : null;
            if (Objects.equals(scopeMajorId, targetMajorId)) {
                result = advisorMapping.toListQuotaDTO(saved);
            }
        }

        // Cấu hình mọi ngành giống nhau → đồng bộ lại hạn mức cho toàn bộ GVHD trong kỳ
        syncAdvisorsQuota(semester, result);

        return result;
    }

    /**
     * Ghi (thêm mới hoặc cập nhật) bảng hạn mức theo chức danh cho một phạm vi ngành
     * ({@code targetMajor = null} là cấu hình chung).
     *
     * @return Danh sách entity đã lưu
     */
    private List<AdvisorTitleQuota> upsertTitleQuotas(Semester semester, Major targetMajor,
            List<AdvisorTitleQuotaDTO> dtoList, Map<Long, AcademicTitle> titleById,
            Map<String, AcademicTitle> titleByCode, Map<String, AcademicTitle> titleByAbbr) {
        List<AdvisorTitleQuota> existing;
        if (targetMajor != null) {
            existing = semester != null
                    ? advisorTitleQuotaRepository.findBySemesterIdAndMajorId(semester.getId(), targetMajor.getId())
                    : advisorTitleQuotaRepository.findBySemesterIsNullAndMajorId(targetMajor.getId());
        } else {
            existing = semester != null
                    ? advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(semester.getId())
                    : advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull();
        }

        Map<String, AdvisorTitleQuota> existingMap = new HashMap<>();
        Map<Long, AdvisorTitleQuota> existingByTitleId = new HashMap<>();
        for (AdvisorTitleQuota q : existing) {
            String cat = AdvisorTitleHelper.normalizeTitleCategory(q.getAcademicTitle());
            if (cat != null) {
                existingMap.put(cat, q);
            }
            if (q.getAcademicTitleRef() != null && q.getAcademicTitleRef().getId() != null) {
                existingByTitleId.put(q.getAcademicTitleRef().getId(), q);
            }
        }

        List<AdvisorTitleQuota> toSave = new ArrayList<>();
        for (AdvisorTitleQuotaDTO dto : dtoList) {
            String category = AdvisorTitleHelper.normalizeTitleCategory(
                    dto.getAcademicTitle() != null ? dto.getAcademicTitle() : dto.getTitleCode());
            AcademicTitle ref = null;
            if (dto.getAcademicTitleId() != null) {
                ref = titleById.get(dto.getAcademicTitleId());
            }
            if (ref == null && dto.getTitleCode() != null) {
                ref = titleByCode.get(dto.getTitleCode().toUpperCase());
            }
            if (ref == null && category != null) {
                ref = titleByAbbr.get(category);
            }
            if (ref != null && category == null) {
                category = AdvisorTitleHelper.normalizeTitleCategory(ref.getAbbreviation());
            }

            AdvisorTitleQuota entity = null;
            if (dto.getAcademicTitleId() != null) {
                entity = existingByTitleId.get(dto.getAcademicTitleId());
            }
            if (entity == null && category != null) {
                entity = existingMap.get(category);
            }
            if (entity == null && dto.getId() != null) {
                entity = existing.stream().filter(e -> dto.getId().equals(e.getId())).findFirst().orElse(null);
            }

            String finalCode = dto.getTitleCode() != null ? dto.getTitleCode()
                    : (ref != null ? ref.getCode() : AdvisorTitleHelper.defaultTitleCode(category));
            String finalName = dto.getTitleName() != null ? dto.getTitleName()
                    : (ref != null ? ref.getName() : AdvisorTitleHelper.defaultTitleName(category));
            String finalAbbr = dto.getAcademicTitle() != null ? dto.getAcademicTitle()
                    : (ref != null ? ref.getAbbreviation() : (category != null ? category : "ThS."));

            if (entity != null) {
                entity.setInternalQuota(dto.getInternalQuota());
                entity.setExternalQuota(dto.getExternalQuota());
                if (finalName != null)
                    entity.setTitleName(finalName);
                if (finalAbbr != null)
                    entity.setAcademicTitle(finalAbbr);
                if (finalCode != null)
                    entity.setTitleCode(finalCode);
                if (ref != null)
                    entity.setAcademicTitleRef(ref);
                if (targetMajor != null)
                    entity.setMajor(targetMajor);
            } else {
                entity = AdvisorTitleQuota.builder()
                        .semester(semester)
                        .major(targetMajor)
                        .academicTitleRef(ref)
                        .titleCode(finalCode != null ? finalCode : "MASTER")
                        .titleName(finalName != null ? finalName : "Thạc sĩ")
                        .academicTitle(finalAbbr != null ? finalAbbr : "ThS.")
                        .internalQuota(dto.getInternalQuota())
                        .externalQuota(dto.getExternalQuota())
                        .build();
            }
            toSave.add(entity);
        }

        advisorTitleQuotaRepository.saveAll(toSave);
        return toSave;
    }

    /**
     * Tự động đồng bộ lại hạn mức mới cho các giảng viên đã được phân công trong
     * học kỳ.
     */
    /**
     * Tự động đồng bộ lại hạn mức mới cho các giảng viên đã được phân công trong
     * học kỳ,
     * áp dụng cho cả giảng viên trong ngành, liên ngành và ngoài ngành.
     * Ràng buộc: Không giảm hạn mức xuống dưới số lượng sinh viên thực tế đang
     * hướng dẫn.
     */
    private void syncAdvisorsQuota(Semester semester, List<AdvisorTitleQuotaDTO> savedDtos) {
        Semester targetSemester = semester != null
                ? semester
                : semesterRepository.findFirstByStatus(SemesterStatus.ONGOING).orElse(null);

        if (targetSemester == null) {
            return;
        }

        List<SemesterAdvisor> advisors = semesterAdvisorRepository.findAllBySemesterId(targetSemester.getId());
        if (advisors.isEmpty()) {
            return;
        }

        List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(targetSemester.getId());
        Map<Long, Long> assignedTopicCounts = new HashMap<>();
        for (ThesisTopic t : topics) {
            if (t.getStudent() != null && t.getLecturer() != null && t.getLecturer().getId() != null) {
                assignedTopicCounts.merge(t.getLecturer().getId(), 1L, Long::sum);
            }
        }

        List<SemesterAdvisor> toUpdate = new ArrayList<>();
        for (SemesterAdvisor sa : advisors) {
            Teacher teacher = sa.getTeacher();
            if (teacher == null)
                continue;

            try {
                // Hạn mức theo chức danh luôn có giá trị (rơi về hạn mức mặc định khi không khớp)
                int newQuota = resolveQuotaWithQuotas(teacher, savedDtos);

                int currentStudents = getCurrentStudentCount(targetSemester, teacher.getId(), assignedTopicCounts);

                // Logic ràng buộc: Nếu newQuota < currentStudents thì chặn không giảm hạn mức
                // của GV đó
                if (newQuota < currentStudents) {
                    log.warn(
                            "Giảng viên {} hiện đang hướng dẫn {} sinh viên (vượt hạn mức mới {}), giữ nguyên hạn mức cũ {}",
                            advisorMapping.mapTeacherFullNameWithTitle(teacher), currentStudents, newQuota,
                            sa.getMaxStudents());
                    continue;
                }

                sa.setMaxStudents(newQuota);
                toUpdate.add(sa);
            } catch (Exception e) {
                log.warn("Lỗi khi đồng bộ quota cho GVHD {}: {}", sa.getId(), e.getMessage());
            }
        }
        if (!toUpdate.isEmpty()) {
            semesterAdvisorRepository.saveAll(toUpdate);
            log.info("Đã đồng bộ hạn mức mới cho {} GVHD trong kỳ {}",
                    toUpdate.size(), targetSemester.getName());
        }
    }

    /**
     * Tạo danh sách cấu hình định mức mẫu khi cơ sở dữ liệu chưa có bất kỳ cấu hình
     * nào.
     */
    private List<AdvisorTitleQuotaDTO> defaultTitleQuotas() {
        try {
            List<AcademicTitle> titles = academicTitleRepository.findAllByOrderBySortOrderAsc();
            if (titles != null && !titles.isEmpty()) {
                return titles.stream().map(t -> AdvisorTitleQuotaDTO.builder()
                        .academicTitleId(t.getId())
                        .titleCode(t.getCode())
                        .titleName(t.getName())
                        .academicTitle(t.getAbbreviation())
                        .internalQuota(null)
                        .externalQuota(null)
                        .build()).toList();
            }
        } catch (Exception ignored) {
        }
        return List.of(
                AdvisorTitleQuotaDTO.builder().titleCode("MASTER").titleName("Thạc sĩ").academicTitle("ThS.")
                        .internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("DOCTOR").titleName("Tiến sĩ").academicTitle("TS.")
                        .internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("ASSOCIATE_PROFESSOR").titleName("Phó Giáo sư")
                        .academicTitle("PGS.TS.").internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("PROFESSOR").titleName("Giáo sư").academicTitle("GS.TS.")
                        .internalQuota(null).externalQuota(null).build());
    }

    /**
     * Xác định số lượng sinh viên hướng dẫn tối đa cho giảng viên trong học kỳ.
     */
    @Override
    public Integer resolveQuota(Teacher teacher, Semester semester, Integer requestedQuota) {
        if (requestedQuota != null && requestedQuota >= 0) {
            return requestedQuota;
        }
        // Không đi qua getAdvisorTitleQuotas(): hàm đó kiểm tra phạm vi ngành của TBM, nên GV thuộc
        // ngành khác (vd. màn phân công liệt kê toàn bộ GV) sẽ ném MAJOR_NOT_IN_SCOPE (403) và làm hỏng
        // cả API. Ở đây chỉ đọc hạn mức mặc định theo ngành của chính GV.
        Major teacherMajor = teacher != null ? teacher.getMajor() : null;
        List<AdvisorTitleQuotaDTO> quotas = findTitleQuotas(semester, teacherMajor);
        return resolveQuotaWithQuotas(teacher, quotas);
    }

    /**
     * Khớp thông tin chức danh của giảng viên với bảng danh sách hạn mức để lấy ra
     * số lượng sinh viên tối đa (hạn mức nhập tay đã được xử lý ở {@link #resolveQuota}).
     */
    private Integer resolveQuotaWithQuotas(Teacher teacher, List<AdvisorTitleQuotaDTO> quotas) {
        if (teacher == null) {
            return null;
        }

        boolean isInternal = AdvisorTitleHelper.isInternalTeacher(teacher);
        if (quotas == null || quotas.isEmpty()) {
            return getDefaultQuotaByTitle(teacher, isInternal);
        }

        if (teacher.getAcademicTitle() != null && teacher.getAcademicTitle().getId() != null) {
            Long titleId = teacher.getAcademicTitle().getId();
            for (AdvisorTitleQuotaDTO q : quotas) {
                if (titleId.equals(q.getAcademicTitleId())) {
                    Integer qVal = isInternal ? q.getInternalQuota() : q.getExternalQuota();
                    if (qVal != null && qVal > 0) {
                        return qVal;
                    }
                }
            }
        }

        String rawTitle = teacher.getAcademicTitleString();
        if (rawTitle == null || rawTitle.isBlank()) {
            if (teacher.getAccount() != null) {
                String fullName = ((teacher.getAccount().getFirstName() != null ? teacher.getAccount().getFirstName()
                        : "") + " " +
                        (teacher.getAccount().getLastName() != null ? teacher.getAccount().getLastName() : "")).trim();
                rawTitle = AdvisorTitleHelper.extractAcademicTitle(fullName);
            }
        }

        String category = AdvisorTitleHelper.normalizeTitleCategory(rawTitle);
        if (category != null) {
            for (AdvisorTitleQuotaDTO q : quotas) {
                String qCategory = AdvisorTitleHelper
                        .normalizeTitleCategory(q.getAcademicTitle() != null ? q.getAcademicTitle() : q.getTitleCode());
                if (Objects.equals(qCategory, category)) {
                    Integer qVal = isInternal ? q.getInternalQuota() : q.getExternalQuota();
                    if (qVal != null && qVal > 0) {
                        return qVal;
                    }
                }
            }
        }

        return getDefaultQuotaByTitle(teacher, isInternal);
    }

    private Integer getDefaultQuotaByTitle(Teacher teacher, boolean isInternal) {
        String rawTitle = teacher != null ? teacher.getAcademicTitleString() : null;
        if ((rawTitle == null || rawTitle.isBlank()) && teacher != null && teacher.getAccount() != null) {
            String fullName = ((teacher.getAccount().getFirstName() != null ? teacher.getAccount().getFirstName() : "")
                    + " "
                    + (teacher.getAccount().getLastName() != null ? teacher.getAccount().getLastName() : "")).trim();
            rawTitle = AdvisorTitleHelper.extractAcademicTitle(fullName);
        }
        String category = AdvisorTitleHelper.normalizeTitleCategory(rawTitle);
        if ("GS.TS.".equals(category)) {
            return isInternal ? 10 : 6;
        } else if ("PGS.TS.".equals(category)) {
            return isInternal ? 8 : 5;
        } else if ("TS.".equals(category)) {
            return isInternal ? 7 : 4;
        } else {
            return isInternal ? 5 : 3;
        }
    }

    /**
     * Tìm kiếm thực thể {@link AcademicTitle} trong cơ sở dữ liệu dựa trên chuỗi
     * văn bản (tên hoặc viết tắt). Nơi gọi đã bảo đảm text không rỗng.
     */
    private AcademicTitle findAcademicTitleByText(String text) {
        String t = text.trim();
        Optional<AcademicTitle> directOpt = academicTitleRepository.findByText(t);
        if (directOpt.isPresent()) {
            return directOpt.get();
        }

        String cat = AdvisorTitleHelper.normalizeTitleCategory(t);
        if (cat != null) {
            Optional<AcademicTitle> catOpt = academicTitleRepository.findByAbbreviation(cat);
            if (catOpt.isPresent()) {
                return catOpt.get();
            }
        }

        String key = com.example.tlu_gpms_system.common.utils.excel.TextNormalizer.toLowerKey(t);
        if (key.contains("pgs") || key.contains("pho giao su")) {
            return academicTitleRepository.findByAbbreviation("PGS.TS.")
                    .orElseGet(() -> academicTitleRepository.findByCode("ASSOCIATE_PROFESSOR").orElse(null));
        }
        if (key.contains("gs") || key.contains("giao su")) {
            return academicTitleRepository.findByAbbreviation("GS.TS.")
                    .orElseGet(() -> academicTitleRepository.findByCode("PROFESSOR").orElse(null));
        }
        if (key.contains("ts") || key.contains("tien si") || key.contains("tien sy")) {
            return academicTitleRepository.findByAbbreviation("TS.")
                    .orElseGet(() -> academicTitleRepository.findByCode("DOCTOR").orElse(null));
        }
        if (key.contains("ths") || key.contains("thac si") || key.contains("thac sy")) {
            return academicTitleRepository.findByAbbreviation("ThS.")
                    .orElseGet(() -> academicTitleRepository.findByCode("MASTER").orElse(null));
        }
        return null;
    }

    /**
     * Đổi role LECTURER thành SUPERVISOR cho tài khoản giảng viên.
     * <p>
     * Chỉ sửa collection {@code roles} của entity để Hibernate tự ghi bảng user_role khi flush.
     * KHÔNG chạy native UPDATE/DELETE song song: nếu vừa sửa user_role bằng SQL vừa sửa collection,
     * Hibernate sẽ INSERT lại dòng (user_id, SUPERVISOR) đã có → trùng khóa chính → lỗi 500.
     * Việc lưu account do nơi gọi đảm nhiệm khi hàm trả về true.
     *
     * @return true nếu tài khoản có thay đổi role
     */
    private boolean promoteLecturerToSupervisor(Account account) {
        return switchRole(account,
                com.example.tlu_gpms_system.common.enums.Role.LECTURER.name(),
                com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name(),
                "Giảng viên hướng dẫn");
    }

    /**
     * Bỏ role {@code fromRole} và bảo đảm tài khoản có role {@code toRole}, chỉ thao tác trên collection.
     *
     * @return true nếu collection roles có thay đổi
     */
    // Nơi gọi đã kiểm tra tài khoản tồn tại (đang hoạt động) trước khi đổi role
    private boolean switchRole(Account account, String fromRole, String toRole, String toRoleDescription) {
        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        Set<Role> roles = account.getRoles();
        boolean changed = roles.removeIf(r -> fromRole.equalsIgnoreCase(r.getName()));
        boolean hasTarget = roles.stream().anyMatch(r -> toRole.equalsIgnoreCase(r.getName()));
        if (!hasTarget) {
            Role target = roleRepository.findById(toRole)
                    .orElseGet(() -> {
                        Role r = new Role();
                        r.setName(toRole);
                        r.setDescription(toRoleDescription);
                        return roleRepository.save(r);
                    });
            roles.add(target);
            changed = true;
        }
        return changed;
    }

    /**
     * Set lại role từ SUPERVISOR về lại LECTURER khi xóa GVHD khỏi kỳ
     * (cùng cơ chế với {@link #promoteLecturerToSupervisor(Account)}).
     */
    private void demoteSupervisorToLecturer(Account account) {
        if (switchRole(account,
                com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name(),
                com.example.tlu_gpms_system.common.enums.Role.LECTURER.name(),
                "Giáo viên")) {
            accountRepository.save(account);
        }
    }

    /**
     * Tìm kiếm thực thể học kỳ theo chuỗi định danh đầu vào (ID số hoặc UUID hoặc
     * "current").
     * Tự động fallback về học kỳ hiện tại nếu không truyền hoặc truyền "current".
     */
    private Semester findSemester(String semesterIdStr) {
        if (semesterIdStr == null || semesterIdStr.isBlank() || "current".equalsIgnoreCase(semesterIdStr)) {
            return semesterRepository.findSemesterByDate(LocalDate.now())
                    .or(() -> semesterRepository.findFirstByStatus(SemesterStatus.ONGOING))
                    .orElseThrow(() -> new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND));
        }
        try {
            Long id = Long.parseLong(semesterIdStr);
            Optional<Semester> semesterOpt = semesterRepository.findById(id);
            if (semesterOpt.isPresent()) {
                return semesterOpt.get();
            }
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID publicId = UUID.fromString(semesterIdStr);
            Optional<Semester> semesterOpt = semesterRepository.findByPublicId(publicId);
            if (semesterOpt.isPresent()) {
                return semesterOpt.get();
            }
        } catch (IllegalArgumentException ignored) {
        }
        // Mã học kỳ không tồn tại: báo lỗi, không tự chuyển sang học kỳ hiện tại (tránh thao tác nhầm kỳ)
        throw new AppException(ErrorCode.SEMESTER_NOT_FOUND);
    }

    /**
     * Tìm học kỳ cho các API cho phép bỏ trống học kỳ:
     * - null / rỗng: trả null (cấu hình mặc định, không gắn học kỳ)
     * - "current": học kỳ hiện tại, không có học kỳ hiện tại thì trả null
     * - mã học kỳ không tồn tại: ném SEMESTER_NOT_FOUND
     */
    private Semester findSemesterSafely(String semesterId) {
        if (semesterId == null || semesterId.isBlank()) {
            return null;
        }
        if ("current".equalsIgnoreCase(semesterId.trim())) {
            return semesterRepository.findSemesterByDate(LocalDate.now())
                    .or(() -> semesterRepository.findFirstByStatus(SemesterStatus.ONGOING))
                    .orElse(null);
        }
        return findSemester(semesterId.trim());
    }

    /**
     * Xác thực học kỳ có đang ở trạng thái cho phép chỉnh sửa danh sách GVHD hay
     * không (phải ONGOING).
     */
    private void validateSemesterEditable(Semester semester) {
        if (semester.getStatus() != SemesterStatus.ONGOING) {
            throw new AppException(ErrorCode.SEMESTER_NOT_EDITABLE);
        }
    }

    /**
     * Gửi thông báo đẩy đến tài khoản của giảng viên khi được phân công làm GVHD.
     */
    private void notifyAssignedAdvisor(Semester semester, Teacher teacher) {
        try {
            String notificationMessage = String.format("Thầy/Cô đã được phân công giáo viên hướng dẫn %s",
                    semester.getName());
            notificationService.pushNotification(notificationMessage, teacher.getAccount());
        } catch (Exception e) {
            String email = (teacher != null && teacher.getAccount() != null) ? teacher.getAccount().getEmail() : "N/A";
            log.warn("Không gửi được thông báo tới giảng viên {}: {}", email, e.getMessage());
        }
    }

    /**
     * Gửi email phân công GVHD: mọi giảng viên cùng nhận một nội dung nên gửi 1 lần hàng loạt (SendGrid).
     */
    private void mailAssignedAdvisors(Semester semester, List<Teacher> teachers) {
        List<Account> accounts = teachers.stream()
                .filter(t -> t != null && t.getAccount() != null)
                .map(Teacher::getAccount)
                .toList();
        notificationMailSender.sendBulkToTeachers(accounts,
                "[GPMS] Phân công giáo viên hướng dẫn ĐATN " + semester.getName(),
                String.format("""
                        Bộ môn trân trọng thông báo Thầy/Cô đã được phân công là giáo viên hướng dẫn đồ án tốt nghiệp %s.
                        Sinh viên sẽ đăng ký giáo viên hướng dẫn trên hệ thống GPMS. Kính nhờ Thầy/Cô theo dõi và duyệt các đăng ký hướng dẫn của sinh viên.
                        Trân trọng cảm ơn Thầy/Cô.""", semester.getName()));
    }

    /**
     * Kiểm tra xem thông tin giảng viên có chứa từ khóa tìm kiếm hay không.
     */
    private boolean matchesTeacherKeyword(Teacher teacher, String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return true;
        }
        if (teacher == null) {
            return false;
        }
        Account acc = teacher.getAccount();
        String fullName = ((acc != null && acc.getFirstName() != null ? acc.getFirstName() : "") + " " +
                (acc != null && acc.getLastName() != null ? acc.getLastName() : "")).trim().toLowerCase();
        String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
        String code = teacher.getTeacherCode() != null ? teacher.getTeacherCode().toLowerCase() : "";
        String org = teacher.getOrganization() != null ? teacher.getOrganization().toLowerCase() : "";
        String major = teacher.getMajor() != null && teacher.getMajor().getName() != null
                ? teacher.getMajor().getName().toLowerCase()
                : "";
        return fullName.contains(keyword) || email.contains(keyword) || code.contains(keyword) || org.contains(keyword)
                || major.contains(keyword);
    }

    /**
     * Cập nhật hạn mức số sinh viên hướng dẫn tối đa cho một giảng viên cụ thể
     * trong học kỳ.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public SemesterAdvisorResponse updateAdvisorQuota(String semesterId, String teacherOrAdvisorId,
            Integer maxStudents) {
        Account currentAccount = authenticationService.getAccountInfo();
        if (teacherOrAdvisorId == null || teacherOrAdvisorId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Semester semester = findSemesterSafely(semesterId);
        // Endpoint /advisors/{teacherId}/quota truyền teacherId → ưu tiên tra theo teacher.id
        SemesterAdvisor advisor = findSemesterAdvisor(semester != null ? semester.getId() : null,
                teacherOrAdvisorId.trim(), true);
        if (advisor == null) {
            throw new AppException(ErrorCode.ADVISOR_NOT_FOUND);
        }

        if (semester == null) {
            semester = advisor.getSemester();
        }
        validateSemesterEditable(semester);

        // Kiểm tra ràng buộc số lượng SV: Không thể giảm hạn mức xuống dưới số lượng SV
        // thực tế đang nhận
        Teacher teacher = advisor.getTeacher();
        int currentStudents = 0;
        if (teacher != null && maxStudents != null && semester != null) {
            List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
            Map<Long, Long> assignedTopicCounts = new HashMap<>();
            for (ThesisTopic t : topics) {
                if (t.getStudent() != null && t.getLecturer() != null && t.getLecturer().getId() != null) {
                    assignedTopicCounts.merge(t.getLecturer().getId(), 1L, Long::sum);
                }
            }
            currentStudents = getCurrentStudentCount(semester, teacher.getId(), assignedTopicCounts);
            if (maxStudents < currentStudents) {
                throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                        String.format(
                                "Không thể giảm hạn mức xuống %d vì giảng viên %s hiện đang hướng dẫn %d sinh viên",
                                maxStudents, advisorMapping.mapTeacherFullNameWithTitle(teacher), currentStudents));
            }
        }

        advisor.setMaxStudents(maxStudents);
        advisor.setAssignedBy(currentAccount);
        advisor = semesterAdvisorRepository.save(advisor);

        // Khi TBM giảm max_students xuống bằng hoặc thấp hơn số suất đã dùng (GV đã đủ chỉ tiêu),
        // hệ thống tự động từ chối các đơn PENDING còn lại và thông báo cho sinh viên
        // (doc/work_flow/GD1_DKy_PCong_GVHD.md mục 3.2)
        if (teacher != null && semester != null && maxStudents != null && maxStudents <= currentStudents) {
            advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(semester.getId(), teacher.getId());
        }

        log.info(
                "Cập nhật hạn mức GVHD thành công: người thực hiện = {} ({}), học kỳ = {} (id={}), giảng viên = {} (id={}), hạn mức mới = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester != null ? semester.getName() : "N/A",
                semester != null ? semester.getId() : null,
                advisor.getTeacher() != null && advisor.getTeacher().getAccount() != null
                        ? advisor.getTeacher().getAccount().getEmail()
                        : "N/A",
                advisor.getTeacher() != null ? advisor.getTeacher().getId() : null,
                maxStudents);

        return advisorMapping.toResponse(advisor);
    }

    /**
     * Tìm kiếm bản ghi phân công {@link SemesterAdvisor} linh hoạt từ nhiều định
     * dạng định danh khác nhau.
     *
     * @param byTeacherId true khi endpoint truyền {teacherId}: ID số CHỈ được hiểu là teacher.id trong học kỳ.
     *                    false khi endpoint truyền {advisorId}: ID số CHỈ được hiểu là semester_advisor.id.
     *                    Không thử loại ID còn lại vì teacher.id của GV này có thể trùng số với id bản ghi
     *                    phân công của GV khác → cập nhật / xóa nhầm người.
     */
    private SemesterAdvisor findSemesterAdvisor(Long semesterId, String teacherOrAdvisorId, boolean byTeacherId) {
        Long targetSemId = semesterId;
        if (targetSemId == null) {
            targetSemId = semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)
                    .map(Semester::getId)
                    .orElse(null);
        }

        // 1. ID số: teacher.id hoặc semester_advisor.id tùy endpoint
        Long numericId = parseLongOrNull(teacherOrAdvisorId);
        if (numericId != null) {
            if (byTeacherId) {
                return targetSemId != null
                        ? semesterAdvisorRepository.findBySemesterIdAndTeacherId(targetSemId, numericId).orElse(null)
                        : null;
            }
            return semesterAdvisorRepository.findById(numericId)
                    .filter(sa -> semesterId == null || sa.getSemester().getId().equals(semesterId))
                    .orElse(null);
        }

        // 2. Thử parse UUID
        try {
            UUID uuid = UUID.fromString(teacherOrAdvisorId);
            Optional<SemesterAdvisor> saOpt = semesterAdvisorRepository.findByPublicId(uuid);
            if (saOpt.isPresent() && (semesterId == null || saOpt.get().getSemester().getId().equals(semesterId))) {
                return saOpt.get();
            }
            Optional<Teacher> teacherOpt = teacherRepository.findByPublicId(uuid);
            if (teacherOpt.isPresent() && targetSemId != null) {
                return semesterAdvisorRepository.findBySemesterIdAndTeacherId(targetSemId, teacherOpt.get().getId())
                        .orElse(null);
            }
        } catch (IllegalArgumentException ignored) {
        }

        // 3. Thử tìm theo mã giảng viên teacherCode hoặc email
        Optional<Teacher> teacherOpt = teacherRepository.findByTeacherCode(teacherOrAdvisorId);
        if (teacherOpt.isEmpty()) {
            teacherOpt = teacherRepository.findByEmail(teacherOrAdvisorId);
        }
        if (teacherOpt.isPresent() && targetSemId != null) {
            return semesterAdvisorRepository.findBySemesterIdAndTeacherId(targetSemId, teacherOpt.get().getId())
                    .orElse(null);
        }

        return null;
    }

    /**
     * Giáo viên được nhận hướng dẫn: tài khoản đang hoạt động, có role giáo viên (không chỉ là sinh viên).
     * Đổi role LECTURER thành SUPERVISOR giống khi TBM thêm giáo viên vào danh sách GVHD.
     */
    private void validateTeacherCanSupervise(Teacher teacher) {
        Account account = teacher != null ? teacher.getAccount() : null;
        if (account == null || !Boolean.TRUE.equals(account.getStatus())) {
            throw new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
        }
        if (!hasTeacherRole(account)) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        if (promoteLecturerToSupervisor(account)) {
            accountRepository.save(account);
        }
    }

    private static Long parseLongOrNull(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Danh sách GVHD của học kỳ đã khóa với người thao tác: ngành do Trưởng ngành phụ trách đã chốt
     * danh sách phân công. Admin (mọi ngành) không gắn với ngành nào nên không bị chặn.
     */
    private void validateAdvisorListNotLocked(Semester semester) {
        if (advisorAssignmentLockService.isLockedForCurrentScope(semester.getId())) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }
    }

    /**
     * Kiểm tra xem tài khoản có vai trò giảng viên / cán bộ trong hệ thống hay
     * không.
     */
    private boolean hasTeacherRole(Account account) {
        if (account == null || account.getRoles() == null || account.getRoles().isEmpty()) {
            return false;
        }
        return account.getRoles().stream()
                .anyMatch(r -> !"STUDENT".equalsIgnoreCase(r.getName()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SemesterAdvisor> getActiveSemesterAdvisors(Long semesterId) {
        if (semesterId == null) {
            return List.of();
        }
        return semesterAdvisorRepository.findAllActiveWithTeacherDetailsBySemesterId(semesterId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SemesterAdvisor> findSemesterAdvisorByTeacherPublicId(Long semesterId, UUID teacherPublicId) {
        if (semesterId == null || teacherPublicId == null) {
            return Optional.empty();
        }
        return semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(semesterId, teacherPublicId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SemesterAdvisor ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId) {
        if (semesterId == null || teacherPublicId == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Optional<SemesterAdvisor> saOpt = semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(semesterId,
                teacherPublicId);
        if (saOpt.isPresent()) {
            SemesterAdvisor sa = saOpt.get();
            validateTeacherCanSupervise(sa.getTeacher());
            if (sa.getStatus() == ActiveStatus.INACTIVE) {
                sa.setStatus(ActiveStatus.ACTIVE);
                return semesterAdvisorRepository.save(sa);
            }
            return sa;
        }

        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        Teacher teacher = teacherRepository.findByPublicId(teacherPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
        validateTeacherCanSupervise(teacher);

        Account currentAccount = authenticationService.getAccountInfo();
        Integer defaultQuota = resolveQuota(teacher, semester, null);

        SemesterAdvisor newSa = SemesterAdvisor.builder()
                .semester(semester)
                .teacher(teacher)
                .maxStudents(defaultQuota != null ? defaultQuota : 0)
                .status(ActiveStatus.ACTIVE)
                .assignedBy(currentAccount)
                .build();

        return semesterAdvisorRepository.save(newSa);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public void removeAdvisor(String semesterId, String teacherOrAdvisorId) {
        Account currentAccount = authenticationService.getAccountInfo();
        if (teacherOrAdvisorId == null || teacherOrAdvisorId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Semester semester = findSemesterSafely(semesterId);
        // Endpoint /semesters/{semesterId}/advisors/{teacherId} và /api/advisors/{teacherId} truyền teacherId:
        // ID số chỉ hiểu là teacher.id (không có học kỳ thì dùng học kỳ đang diễn ra)
        SemesterAdvisor advisor = findSemesterAdvisor(semester != null ? semester.getId() : null,
                teacherOrAdvisorId.trim(), true);
        deleteAdvisor(currentAccount, semester, advisor);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')")
    public void removeAdvisorById(String advisorId) {
        Account currentAccount = authenticationService.getAccountInfo();
        if (advisorId == null || advisorId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        // Alias /semesters/advisors/{advisorId}: ID số chỉ hiểu là semester_advisor.id
        SemesterAdvisor advisor = findSemesterAdvisor(null, advisorId.trim(), false);
        deleteAdvisor(currentAccount, null, advisor);
    }

    private void deleteAdvisor(Account currentAccount, Semester requestedSemester, SemesterAdvisor advisor) {
        if (advisor == null) {
            throw new AppException(ErrorCode.ADVISOR_NOT_FOUND);
        }

        Semester semester = requestedSemester != null ? requestedSemester : advisor.getSemester();
        if (semester == null) {
            throw new AppException(ErrorCode.SEMESTER_NOT_FOUND);
        }

        validateAdvisorListNotLocked(semester);
        validateSemesterEditable(semester);

        Teacher teacher = advisor.getTeacher();
        Long teacherId = teacher != null ? teacher.getId() : null;

        if (teacherId != null) {
            // 1. Kiểm tra trong thesis_topic: GV có đang được phân công đề tài nào trong kỳ
            // không
            List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
            boolean hasTopic = topics.stream()
                    .anyMatch(t -> (t.getLecturer() != null && t.getLecturer().getId().equals(teacherId))
                            || (t.getCoLecturer() != null && t.getCoLecturer().getId().equals(teacherId)));
            if (hasTopic) {
                throw new AppException(ErrorCode.ADVISOR_HAS_STUDENTS,
                        String.format(
                                "Không thể loại bỏ giảng viên %s khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn",
                                advisorMapping.mapTeacherFullNameWithTitle(teacher)));
            }

            // 2. Kiểm tra trong advisor_registration: tách đơn đã nhận (chiếm chỉ tiêu) và đơn đang
            // chờ GV duyệt (PENDING) để báo rõ lý do. Cột "Đã nhận" trên giao diện không tính đơn
            // PENDING, nên nếu gộp chung, TBM thấy GV nhận 0 SV mà vẫn bị chặn không rõ vì sao.
            String teacherName = advisorMapping.mapTeacherFullNameWithTitle(teacher);
            long usedRegs = advisorRegistrationService.countUsedQuotaByLecturer(semester.getId(), teacherId);
            if (usedRegs > 0) {
                throw new AppException(ErrorCode.ADVISOR_HAS_STUDENTS,
                        String.format("Không thể loại bỏ giảng viên %s khỏi học kỳ vì đang nhận hướng dẫn %d sinh viên",
                                teacherName, usedRegs));
            }
            long pendingRegs = advisorRegistrationService.countPendingRegistrationsByLecturer(semester.getId(),
                    teacherId);
            if (pendingRegs > 0) {
                throw new AppException(ErrorCode.ADVISOR_HAS_STUDENTS,
                        String.format("Không thể loại bỏ giảng viên %s khỏi học kỳ vì còn %d đơn đăng ký của sinh viên "
                                + "đang chờ giảng viên duyệt. Giảng viên cần duyệt hoặc từ chối các đơn này trước.",
                                teacherName, pendingRegs));
            }
        }

        semesterAdvisorRepository.delete(advisor);

        if (teacher != null && teacher.getAccount() != null) {
            demoteSupervisorToLecturer(teacher.getAccount());
        }

        log.info("Người dùng {} ({}) đã loại bỏ GVHD {} (id={}) khỏi học kỳ {} (id={})",
                currentAccount.getEmail(), currentAccount.getId(),
                teacher != null ? teacher.getTeacherCode() : "N/A",
                teacherId,
                semester.getName(), semester.getId());
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public byte[] exportSupervisors(String semesterId, String keyword, String department, String unitType,
            String status) {
        List<SemesterAdvisorResponse> list = getAssignedAdvisors(semesterId, keyword);
        if (department != null && !department.isBlank() && !"all".equalsIgnoreCase(department)) {
            String deptLower = department.trim().toLowerCase();
            list = list.stream().filter(item -> {
                String d1 = item.getMajorName() != null ? item.getMajorName().toLowerCase() : "";
                String d2 = item.getOrganization() != null ? item.getOrganization().toLowerCase() : "";
                return d1.contains(deptLower) || d2.contains(deptLower);
            }).toList();
        }
        if (unitType != null && !unitType.isBlank() && !"all".equalsIgnoreCase(unitType)) {
            list = list.stream().filter(item -> unitType.equalsIgnoreCase(item.getUnitType())).toList();
        }
        if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status)) {
            list = list.stream().filter(item -> status.equalsIgnoreCase(item.getStatus())).toList();
        }
        return AdvisorExcelWriter.write(list);
    }
}
