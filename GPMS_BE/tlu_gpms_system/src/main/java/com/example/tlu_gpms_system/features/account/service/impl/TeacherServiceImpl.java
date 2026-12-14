package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentRowOutcome;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherColumn;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherExcelReader;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherExcelWriter;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherRowData;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherRowValidator;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TeacherServiceImpl implements TeacherService {

    private final AccountRepository accountRepository;
    private final TeacherRepository teacherRepository;
    private final RoleRepository roleRepository;
    private final MajorService majorService;
    private final SemesterService semesterService;
    private final MajorScopeResolver majorScopeResolver;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AcademicTitleRepository academicTitleRepository;
    private final com.example.tlu_gpms_system.features.outline.service.ThesisTopicService thesisTopicService;
    private final com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService advisorRegistrationService;
    private final AuthenticationService authenticationService;

    @Override
    @Transactional(readOnly = true)
    public List<AcademicTitle> getAcademicTitles() {
        return academicTitleRepository.findAllByOrderBySortOrderAsc();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherResponse getTeacher(UUID publicId) {
        if (publicId == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        Teacher teacher = teacherRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
        return TeacherResponse.fromEntity(teacher);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherResponse getTeacherById(Long id) {
        if (id == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        Teacher teacher = teacherRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
        return TeacherResponse.fromEntity(teacher);
    }

    @Override
    @Transactional(readOnly = true)
    public Teacher getTeacherEntity(UUID publicId) {
        if (publicId == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        return teacherRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Teacher> findTeacherByEmail(String email) {
        return teacherRepository.findByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Teacher> getAllActiveTeacherEntities() {
        return teacherRepository.findAllActiveTeachers();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public MajorResponse getManagedMajor() {
        MajorScope scope = currentWriteScope();
        if (scope.all()) {
            return null;
        }
        return majorService.getAllMajorEntities().stream()
                .filter(scope::allows)
                .findFirst()
                .map(m -> new MajorResponse(m.getPublicId(), m.getCode(), m.getName()))
                .orElse(null);
    }

    // ================================= QUẢN LÝ DANH SÁCH GIẢNG VIÊN (PHÂN TRANG & LỌC) =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public Page<TeacherResponse> getAllTeachers(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned,
            Pageable pageable
    ) {
        if (pageable.getSort().isUnsorted()) {
            pageable = org.springframework.data.domain.PageRequest.of(
                    pageable.getPageNumber(),
                    pageable.getPageSize(),
                    org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")
            );
        }

        MajorScope scope = majorScopeResolver.current();

        Long targetSemesterId = null;
        if (semesterId != null) {
            targetSemesterId = semesterService.getSemesterEntity(semesterId).getId();
        } else {
            Optional<Semester> currentOpt = semesterService.findCurrentSemesterEntity();
            if (currentOpt.isPresent()) {
                targetSemesterId = currentOpt.get().getId();
            }
        }

        String normalizedUnitType = null;
        if (unitType != null && !unitType.isBlank()) {
            String u = unitType.trim();
            if ("INTERNAL".equalsIgnoreCase(u) || "Trong trường".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "INTERNAL";
            } else if ("EXTERNAL".equalsIgnoreCase(u) || "Ngoài trường".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "EXTERNAL";
            }
        }

        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;

        Page<Teacher> page = teacherRepository.findAllTeachers(
                targetSemesterId,
                kw,
                majorId,
                normalizedUnitType,
                isAssigned,
                scope.all(),
                queryMajorIds(scope),
                pageable
        );

        final Set<Long> assignedTeacherIds;
        if (targetSemesterId != null) {
            assignedTeacherIds = semesterAdvisorRepository.findAllBySemesterId(targetSemesterId).stream()
                    .filter(sa -> sa.getStatus() == null || sa.getStatus() == ActiveStatus.ACTIVE)
                    .map(sa -> sa.getTeacher().getId())
                    .collect(Collectors.toSet());
        } else {
            assignedTeacherIds = Collections.emptySet();
        }

        return page.map(t -> TeacherResponse.fromEntity(t, assignedTeacherIds.contains(t.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public List<TeacherResponse> getAllTeachersList(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned
    ) {
        Long targetSemesterId = null;
        if (semesterId != null) {
            targetSemesterId = semesterService.getSemesterEntity(semesterId).getId();
        } else {
            Optional<Semester> currentOpt = semesterService.findCurrentSemesterEntity();
            if (currentOpt.isPresent()) {
                targetSemesterId = currentOpt.get().getId();
            }
        }

        String normalizedUnitType = null;
        if (unitType != null && !unitType.isBlank()) {
            String u = unitType.trim();
            if ("INTERNAL".equalsIgnoreCase(u) || "Trong trường".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "INTERNAL";
            } else if ("EXTERNAL".equalsIgnoreCase(u) || "Ngoài trường".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "EXTERNAL";
            }
        }

        final Set<Long> assignedTeacherIds;
        if (targetSemesterId != null) {
            assignedTeacherIds = semesterAdvisorRepository.findAllBySemesterId(targetSemesterId).stream()
                    .filter(sa -> sa.getStatus() == null || sa.getStatus() == ActiveStatus.ACTIVE)
                    .map(sa -> sa.getTeacher().getId())
                    .collect(Collectors.toSet());
        } else {
            assignedTeacherIds = Collections.emptySet();
        }

        List<Teacher> allTeachers = teacherRepository.findAllActiveTeachers();
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;
        final String finalNormalizedUnitType = normalizedUnitType;

        return allTeachers.stream()
                .filter(t -> {
                    // Lọc theo keyword
                    if (kw != null) {
                        String tc = t.getTeacherCode() != null ? t.getTeacherCode().toLowerCase() : "";
                        String name = "";
                        if (t.getAccount() != null) {
                            String fn = t.getAccount().getFirstName() != null ? t.getAccount().getFirstName() : "";
                            String ln = t.getAccount().getLastName() != null ? t.getAccount().getLastName() : "";
                            name = (fn + " " + ln).trim().toLowerCase();
                        }
                        String email = t.getAccount() != null && t.getAccount().getEmail() != null ? t.getAccount().getEmail().toLowerCase() : "";
                        String phone = t.getAccount() != null && t.getAccount().getPhone() != null ? t.getAccount().getPhone().toLowerCase() : "";
                        String org = t.getOrganization() != null ? t.getOrganization().toLowerCase() : "";
                        String major = t.getMajor() != null && t.getMajor().getName() != null ? t.getMajor().getName().toLowerCase() : "";
                        if (!tc.contains(kw) && !name.contains(kw) && !email.contains(kw) && !phone.contains(kw) && !org.contains(kw) && !major.contains(kw)) {
                            return false;
                        }
                    }

                    // Lọc theo ngành (majorId)
                    if (majorId != null) {
                        if (t.getMajor() == null || !majorId.equals(t.getMajor().getPublicId())) {
                            return false;
                        }
                    }

                    // Lọc theo đơn vị trong trường / ngoài trường
                    if (finalNormalizedUnitType != null) {
                        boolean isInternal = "Trường Đại học Thủy lợi".equalsIgnoreCase(t.getOrganization())
                                || (t.getAccount() != null && t.getAccount().getEmail() != null && t.getAccount().getEmail().toLowerCase().endsWith("@tlu.edu.vn"));
                        if ("INTERNAL".equalsIgnoreCase(finalNormalizedUnitType) && !isInternal) {
                            return false;
                        }
                        if ("EXTERNAL".equalsIgnoreCase(finalNormalizedUnitType) && isInternal) {
                            return false;
                        }
                    }

                    // Lọc theo trạng thái phân công
                    if (isAssigned != null) {
                        boolean assigned = assignedTeacherIds.contains(t.getId());
                        if (isAssigned && !assigned) return false;
                        if (!isAssigned && assigned) return false;
                    }

                    return true;
                })
                .map(t -> TeacherResponse.fromEntity(t, assignedTeacherIds.contains(t.getId())))
                .toList();
    }

    // ================================= EXPORT EXCEL =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    public byte[] exportTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned) {
        return TeacherExcelWriter.write(getAllTeachersList(semesterId, keyword, majorId, unitType, isAssigned));
    }

    // ================================= IMPORT EXCEL =================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherImportResponse importTeachers(MultipartFile file) {
        MajorScope scope = currentWriteScope();
        List<TeacherRowData> rows = TeacherExcelReader.read(file);
        List<RowOutcome> outcomes = processTeacherRows(rows, scope);

        List<TeacherImportRowResult> rowResults = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            rowResults.add(toTeacherRowResult(rows.get(i), outcomes.get(i)));
        }
        return TeacherImportResponse.builder()
                .totalRows(rows.size())
                .successCount(count(outcomes, RowImportStatus.SUCCESS))
                .warningCount(count(outcomes, RowImportStatus.WARNING))
                .errorCount(count(outcomes, RowImportStatus.ERROR))
                .rowResults(rowResults)
                .build();
    }

    // ================================= TẠO THỦ CÔNG =================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherCreationResult createTeacher(TeacherCreationRequest request) {
        if (request.getTeacherCode() == null || request.getTeacherCode().isBlank()) {
            throw new AppException(ErrorCode.TEACHER_CODE_EMPTY);
        }
        // Mã GV đã thuộc về giáo viên khác (khác email) -> chặn ngay.
        // Cùng email (nhập lại chính giáo viên đó) -> để pipeline xử lý: đang hoạt động thì cảnh báo, bị khóa thì kích hoạt lại
        String requestEmail = TextNormalizer.toLowerKey(request.getEmail());
        Optional<Teacher> codeOwner = teacherRepository.findByTeacherCode(request.getTeacherCode().trim());
        if (codeOwner.isPresent()) {
            Account ownerAccount = codeOwner.get().getAccount();
            String ownerEmail = ownerAccount != null ? TextNormalizer.toLowerKey(ownerAccount.getEmail()) : "";
            if (requestEmail.isEmpty() || !requestEmail.equals(ownerEmail)) {
                throw new AppException(ErrorCode.TEACHER_CODE_EXIST);
            }
        }
        MajorScope scope = currentWriteScope();

        // 1. Phân biệt rõ Giảng viên Trong trường (internal) và Ngoài trường (external)
        boolean isInternal = isInternalTeacher(request.getOrganization(), request.getEmail());
        boolean isExternal = !isInternal;

        if (isExternal) {
            // Giảng viên ngoài trường: majorId được phép null (không bắt buộc có ngành).
            // Nếu request truyền lên majorId == null, cho phép lưu bình thường, tuyệt đối không chặn lại.
            // Nếu request lỡ gửi kèm majorId khác null thì tự động set null.
            request.setMajor(null);
            request.setMajorId(null);
            request.setMajorPublicId(null);
        } else {
            // Giảng viên trong trường: bắt buộc phải có majorId hợp lệ
            String rawMajor = request.getEffectiveMajor();
            if ((rawMajor == null || rawMajor.isBlank()) && !scope.all()) {
                Major tbmMajor = majorService.getAllMajorEntities().stream()
                        .filter(scope::allows)
                        .findFirst()
                        .orElse(null);
                if (tbmMajor != null) {
                    rawMajor = tbmMajor.getName();
                }
            }
            if (rawMajor == null || rawMajor.isBlank()) {
                throw new AppException(ErrorCode.MAJOR_EMPTY);
            }
            Major resolvedMajor = resolveMajor(rawMajor);
            if (resolvedMajor == null) {
                throw new AppException(ErrorCode.MAJOR_INVALID);
            }
            if (!scope.all() && !scope.allows(resolvedMajor)) {
                throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
            }
            request.setMajor(resolvedMajor.getName());
            if (request.getOrganization() == null || request.getOrganization().isBlank()) {
                request.setOrganization(TeacherOrganization.TLU_NAME);
            }
        }

        RowOutcome outcome = processTeacherRows(List.of(TeacherRowData.fromRequest(request)), scope).get(0);
        if (outcome.status() == RowImportStatus.ERROR) {
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        if (outcome.status() == RowImportStatus.WARNING) {
            return new TeacherCreationResult(outcome.error().getCode(), outcome.error().getMessage());
        }
        return new TeacherCreationResult(1000, outcome.message());
    }

    // ================================= LẤY GV KHẢ DỤNG =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public List<TeacherResponse> getAvailableTeachers(UUID semesterId, String keyword) {
        Semester semester;
        if (semesterId != null) {
            semester = semesterService.getSemesterEntity(semesterId);
        } else {
            semester = semesterService.findCurrentSemesterEntity()
                    .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        }

        List<Teacher> teachers = teacherRepository.findAvailableTeachersForSemester(semester.getId());

        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        return teachers.stream()
                .filter(t -> {
                    if (kw == null || kw.isEmpty()) {
                        return true;
                    }
                    Account acc = t.getAccount();
                    String fullName = ((acc != null && acc.getFirstName() != null ? acc.getFirstName() : "") + " " +
                            (acc != null && acc.getLastName() != null ? acc.getLastName() : "")).trim().toLowerCase();
                    String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
                    String code = t.getTeacherCode() != null ? t.getTeacherCode().toLowerCase() : "";
                    String org = t.getOrganization() != null ? t.getOrganization().toLowerCase() : "";
                    String major = t.getMajor() != null && t.getMajor().getName() != null ? t.getMajor().getName().toLowerCase() : "";
                    return fullName.contains(kw) || email.contains(kw) || code.contains(kw) || org.contains(kw) || major.contains(kw);
                })
                .map(TeacherResponse::fromEntity)
                .collect(Collectors.toList());
    }

    // ================================= GIÁO VIÊN MỚI KHI IMPORT GVHD =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')")
    public List<String> validateNewTeachers(List<TeacherCreationRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        List<TeacherRowData> rows = toNewTeacherRows(requests);
        PendingTeacherSaves discarded = new PendingTeacherSaves(new ArrayList<>(), new ArrayList<>());
        List<RowOutcome> outcomes = evaluateTeacherRows(rows, currentWriteScope(), true, false, discarded);
        return outcomes.stream()
                .map(outcome -> outcome.status() == RowImportStatus.ERROR ? outcome.errorMessage() : null)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR')")
    public List<Teacher> createNewTeachers(List<TeacherCreationRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        List<TeacherRowData> rows = toNewTeacherRows(requests);
        PendingTeacherSaves pending = new PendingTeacherSaves(new ArrayList<>(), new ArrayList<>());
        List<RowOutcome> outcomes = evaluateTeacherRows(rows, currentWriteScope(), true, true, pending);
        // Kiểm tra lại ngay trước khi ghi: dữ liệu có thể đã đổi sau bước kiểm tra -> ném lỗi để rollback cả lần import
        for (int i = 0; i < outcomes.size(); i++) {
            RowOutcome outcome = outcomes.get(i);
            if (outcome.status() == RowImportStatus.ERROR) {
                throw new AppException(outcome.error(),
                        "Giáo viên " + rows.get(i).getEmail() + ": " + outcome.errorMessage());
            }
        }
        savePending(pending);
        // Chế độ chỉ tạo mới: mỗi dòng hợp lệ sinh đúng 1 giáo viên mới, theo thứ tự dòng
        return List.copyOf(pending.teachers());
    }

    // Chuẩn hóa dữ liệu như thêm thủ công: email @tlu.edu.vn bỏ trống đơn vị -> Trường Đại học Thủy lợi
    private static List<TeacherRowData> toNewTeacherRows(List<TeacherCreationRequest> requests) {
        return requests.stream().map(request -> {
            TeacherRowData row = TeacherRowData.fromRequest(request);
            if (row.getOrganization().isEmpty() && row.getEmail().endsWith("@tlu.edu.vn")) {
                row = row.withOrganization(TeacherOrganization.TLU_NAME);
            }
            return row;
        }).toList();
    }

    // ================================= PIPELINE XỬ LÝ =================================
    private List<RowOutcome> processTeacherRows(List<TeacherRowData> inputRows, MajorScope scope) {
        PendingTeacherSaves pending = new PendingTeacherSaves(new ArrayList<>(), new ArrayList<>());
        List<RowOutcome> outcomes = evaluateTeacherRows(inputRows, scope, false, true, pending);
        savePending(pending);
        return outcomes;
    }

    private void savePending(PendingTeacherSaves pending) {
        if (!pending.accounts().isEmpty()) {
            accountRepository.saveAll(pending.accounts());
        }
        if (!pending.teachers().isEmpty()) {
            teacherRepository.saveAll(pending.teachers());
        }
    }

    /**
     * Kiểm tra từng dòng và gom các entity cần lưu vào pending (chưa ghi DB).
     *
     * @param newOnly     true: chỉ nhận giáo viên chưa có; email đã thuộc giáo viên khác -> lỗi, không sửa giáo viên cũ
     * @param persistRole true: thiếu role LECTURER thì tạo trong DB; false: dùng role tạm (bước chỉ kiểm tra)
     */
    private List<RowOutcome> evaluateTeacherRows(List<TeacherRowData> inputRows, MajorScope scope,
                                                 boolean newOnly, boolean persistRole, PendingTeacherSaves pending) {
        Map<String, Major> majorMap = buildMajorMap(majorService.getAllMajorEntities());

        // Nếu là TBM: tự động gán ngành của TBM nếu dòng dữ liệu để trống ngành
        List<TeacherRowData> rows = inputRows;
        if (!scope.all()) {
            Major tbmMajor = majorMap.values().stream().filter(scope::allows).findFirst().orElse(null);
            if (tbmMajor != null) {
                rows = inputRows.stream().map(row -> {
                    boolean isExternal = row.getEmail().endsWith("@gmail.com");
                    TeacherRowData updated = row;
                    if (!isExternal) {
                        if (updated.getMajor() == null || updated.getMajor().isBlank()) {
                            updated = updated.withMajor(tbmMajor.getName());
                        }
                        if (updated.getOrganization() == null || updated.getOrganization().isBlank()) {
                            updated = updated.withOrganization(TeacherOrganization.TLU_NAME);
                        }
                    }
                    return updated;
                }).toList();
            }
        }



        List<AcademicTitle> allAcademicTitles = academicTitleRepository.findAll();
        Map<Long, AcademicTitle> titleById = allAcademicTitles.stream()
                .filter(t -> t.getId() != null)
                .collect(Collectors.toMap(AcademicTitle::getId, Function.identity(), (a, b) -> a));
        Map<String, AcademicTitle> titleByText = new HashMap<>();
        for (AcademicTitle t : allAcademicTitles) {
            if (t.getCode() != null) titleByText.put(TextNormalizer.toLowerKey(t.getCode()), t);
            if (t.getAbbreviation() != null) {
                titleByText.put(TextNormalizer.toLowerKey(t.getAbbreviation()), t);
                titleByText.put(TextNormalizer.toLowerKey(t.getAbbreviation().replace(".", "")), t);
            }
            if (t.getName() != null) titleByText.put(TextNormalizer.toLowerKey(t.getName()), t);
        }

        // Bước 1: Trống -> Định dạng/Danh mục
        List<Map<TeacherColumn, ErrorCode>> rowErrors = rows.stream()
                .map(row -> TeacherRowValidator.validate(row, majorMap, titleByText))
                .toList();

        // Bước 1b: Kiểm tra quyền TBM (phạm vi ngành): TBM chỉ được import GV thuộc ngành của mình!
        if (!scope.all()) {
            for (int i = 0; i < rows.size(); i++) {
                Map<TeacherColumn, ErrorCode> errors = rowErrors.get(i);
                if (errors.containsKey(TeacherColumn.MAJOR) || errors.containsKey(TeacherColumn.ORGANIZATION)) {
                    continue;
                }
                TeacherRowData row = rows.get(i);
                boolean isExternal = row.getEmail().endsWith("@gmail.com");
                if (isExternal) {
                    // Giảng viên ngoài trường: TBM được phép thêm/import, không giới hạn theo ngành
                    continue;
                }
                Major major = majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
                if (major == null || !scope.allows(major)) {
                    errors.put(TeacherColumn.MAJOR, ErrorCode.MAJOR_NOT_IN_SCOPE);
                }
            }
        }

        markDuplicates(rows, rowErrors, TeacherColumn.TEACHER_CODE, TeacherRowData::getTeacherCode,
                ErrorCode.TEACHER_CODE_DUPLICATED_IN_FILE);
        markDuplicates(rows, rowErrors, TeacherColumn.EMAIL, TeacherRowData::getEmail,
                ErrorCode.EMAIL_DUPLICATED_IN_FILE);
        markDuplicates(rows, rowErrors, TeacherColumn.PHONE, TeacherRowData::getPhone,
                ErrorCode.PHONE_DUPLICATED_IN_FILE);

        Set<String> emails = new HashSet<>();
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).isEmpty()) {
                emails.add(rows.get(i).getEmail());
                phones.add(rows.get(i).getPhone());
            }
        }

        // Bước 2: đối chiếu DB, query theo batch
        Map<String, Account> accountByEmail = new HashMap<>();
        Map<Long, Teacher> teacherByAccountId = new HashMap<>();
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        Role lecturerRole = null;
        if (!emails.isEmpty()) {
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> accountByEmail.put(TextNormalizer.toLowerKey(account.getEmail()), account));
            Set<Long> accountIds = accountByEmail.values().stream().map(Account::getId).collect(Collectors.toSet());
            if (!accountIds.isEmpty()) {
                teacherRepository.findAllByAccountIdIn(accountIds)
                        .forEach(teacher -> teacherByAccountId.put(teacher.getAccount().getId(), teacher));
            }
            accountsByPhone = groupAccountsByPhone(phones);
            lecturerRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.LECTURER.name())
                    .orElseGet(() -> {
                        Role r = new Role();
                        r.setName(com.example.tlu_gpms_system.common.enums.Role.LECTURER.name());
                        r.setDescription("Giáo viên");
                        return persistRole ? roleRepository.save(r) : r;
                    });
        }

        List<RowOutcome> outcomes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            TeacherRowData row = rows.get(i);
            Map<TeacherColumn, ErrorCode> errors = rowErrors.get(i);
            if (!errors.isEmpty()) {
                outcomes.add(rowError(errors, TeacherColumn::getLabel));
                continue;
            }
            Account account = accountByEmail.get(row.getEmail());
            Teacher teacher = account != null ? teacherByAccountId.get(account.getId()) : null;
            if (newOnly && teacher != null) {
                // Chỉ tạo mới: không đi vào nhánh kích hoạt lại / cập nhật để không sửa giáo viên đang có
                outcomes.add(RowOutcome.duplicated(List.of("Email")));
                continue;
            }
            outcomes.add(reconcileTeacher(row, majorMap, account, teacher, accountsByPhone, lecturerRole, pending, titleById, titleByText));
        }
        return outcomes;
    }

    private RowOutcome reconcileTeacher(TeacherRowData row, Map<String, Major> majorMap,
                                        Account account, Teacher teacher,
                                        Map<String, List<Account>> accountsByPhone, Role lecturerRole,
                                        PendingTeacherSaves pending,
                                        Map<Long, AcademicTitle> titleById,
                                        Map<String, AcademicTitle> titleByText) {
        boolean isExternal = row.getEmail().endsWith("@gmail.com");
        Major resolvedMajor = isExternal ? null : majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
        String canonicalOrg = isExternal ? row.getOrganization() : TeacherOrganization.canonicalize(row.getOrganization());
        AcademicTitle resolvedTitle = resolveAcademicTitle(row, titleById, titleByText);

        boolean sameTeacher = teacher != null && account != null
                && teacher.getAccount().getId().equals(account.getId())
                && TextNormalizer.normalize(account.getFirstName()).equalsIgnoreCase(row.getFirstName())
                && TextNormalizer.normalize(account.getLastName()).equalsIgnoreCase(row.getLastName());

        if (!sameTeacher) {
            // TH2: Trùng định danh với tài khoản khác
            List<String> duplicatedFields = new ArrayList<>();
            if (row.getTeacherCode() != null && !row.getTeacherCode().isBlank() && teacherRepository.existsByTeacherCode(row.getTeacherCode())) {
                duplicatedFields.add("Mã giảng viên");
            }
            if (account != null) {
                duplicatedFields.add("Email");
            }
            if (isPhoneTakenByOther(row.getPhone(), null, accountsByPhone)) {
                duplicatedFields.add("Số điện thoại");
            }
            if (!duplicatedFields.isEmpty()) {
                return RowOutcome.duplicated(duplicatedFields);
            }

            // TH1: Giáo viên mới hoàn toàn
            Account newAccount = Account.builder()
                    .email(row.getEmail())
                    .firstName(row.getFirstName())
                    .lastName(row.getLastName())
                    .phone(row.getPhone())
                    .status(true)
                    .roles(new HashSet<>(Set.of(lecturerRole)))
                    .build();
            Teacher newTeacher = Teacher.builder()
                    .teacherCode(row.getTeacherCode() != null && !row.getTeacherCode().isBlank() ? row.getTeacherCode() : null)
                    .organization(canonicalOrg)
                    .major(resolvedMajor)
                    .academicTitle(resolvedTitle)
                    .account(newAccount)
                    .build();
            pending.accounts().add(newAccount);
            pending.teachers().add(newTeacher);
            return RowOutcome.saved("Thêm giáo viên thành công");
        }

        // TH4: Giáo viên đang hoạt động sẵn -> Báo Vàng
        if (Boolean.TRUE.equals(account.getStatus())) {
            if (resolvedTitle != null && !Objects.equals(teacher.getAcademicTitle(), resolvedTitle)) {
                teacher.setAcademicTitle(resolvedTitle);
                pending.teachers().add(teacher);
            }
            return RowOutcome.warning(ErrorCode.TEACHER_ALREADY_ACTIVE);
        }

        // TH5: Kích hoạt lại giáo viên
        if (isPhoneTakenByOther(row.getPhone(), account.getId(), accountsByPhone)) {
            return RowOutcome.duplicated(List.of("Số điện thoại"));
        }
        // Kiểm tra trùng mã GV TRƯỚC khi sửa entity: account/teacher đang được JPA quản lý, sửa rồi mới
        // báo lỗi dòng thì khi import (không rollback) thay đổi vẫn được ghi xuống DB
        boolean codeChanged = row.getTeacherCode() != null && !row.getTeacherCode().isBlank()
                && !Objects.equals(teacher.getTeacherCode(), row.getTeacherCode());
        if (codeChanged && teacherRepository.existsByTeacherCodeAndIdNot(row.getTeacherCode(), teacher.getId())) {
            return RowOutcome.duplicated(List.of("Mã giảng viên"));
        }

        account.setStatus(true);

        List<String> changedFields = new ArrayList<>();
        if (codeChanged) {
            teacher.setTeacherCode(row.getTeacherCode());
            changedFields.add("Mã giảng viên");
        }
        if (!Objects.equals(account.getPhone(), row.getPhone())) {
            account.setPhone(row.getPhone());
            changedFields.add("Số điện thoại");
        }
        if (!Objects.equals(teacher.getOrganization(), canonicalOrg)) {
            teacher.setOrganization(canonicalOrg);
            changedFields.add("Đơn vị công tác");
        }
        Long oldMajorId = teacher.getMajor() != null ? teacher.getMajor().getId() : null;
        Long newMajorId = resolvedMajor != null ? resolvedMajor.getId() : null;
        if (!Objects.equals(oldMajorId, newMajorId)) {
            teacher.setMajor(resolvedMajor);
            changedFields.add("Ngành");
        }
        if (resolvedTitle != null && !Objects.equals(teacher.getAcademicTitle(), resolvedTitle)) {
            teacher.setAcademicTitle(resolvedTitle);
            changedFields.add("Học hàm, học vị");
        }
        if (row.getMaxStudents() != null) {
            Optional<Semester> currentSem = semesterService.findCurrentSemesterEntity();
            if (currentSem.isPresent()) {
                Optional<com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor> saOpt =
                        semesterAdvisorRepository.findBySemesterIdAndTeacherId(currentSem.get().getId(), teacher.getId());
                if (saOpt.isPresent()) {
                    com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor sa = saOpt.get();
                    if (!Objects.equals(sa.getMaxStudents(), row.getMaxStudents())) {
                        sa.setMaxStudents(row.getMaxStudents());
                        semesterAdvisorRepository.save(sa);
                        changedFields.add("Hạn mức");
                    }
                }
            }
        }

        pending.accounts().add(account);
        pending.teachers().add(teacher);

        String message = changedFields.isEmpty()
                ? "Đã kích hoạt lại tài khoản giáo viên"
                : "Đã kích hoạt lại và cập nhật: " + String.join(", ", changedFields);
        return RowOutcome.saved(message);
    }

    private AcademicTitle resolveAcademicTitle(
            TeacherRowData row,
            Map<Long, AcademicTitle> titleById,
            Map<String, AcademicTitle> titleByText
    ) {
        if (row.getAcademicTitleId() != null) {
            AcademicTitle t = titleById.get(row.getAcademicTitleId());
            if (t != null) return t;
        }
        String raw = row.getAcademicTitle();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = TextNormalizer.toLowerKey(raw.trim());
        AcademicTitle direct = titleByText.get(key);
        if (direct != null) return direct;

        if (key.contains("pgs") || key.contains("pho giao su")) {
            AcademicTitle t = titleByText.get("pgs.ts.");
            if (t != null) return t;
        }
        if (key.contains("gs") || key.contains("giao su")) {
            AcademicTitle t = titleByText.get("gs.ts.");
            if (t != null) return t;
        }
        if (key.contains("ts") || key.contains("tien si") || key.contains("tien sy")) {
            AcademicTitle t = titleByText.get("ts.");
            if (t != null) return t;
        }
        if (key.contains("ths") || key.contains("thac si") || key.contains("thac sy")) {
            AcademicTitle t = titleByText.get("ths.");
            if (t != null) return t;
        }
        return null;
    }

    private MajorScope currentWriteScope() {
        MajorScope scope = majorScopeResolver.current();
        if (scope.isEmpty()) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
        return scope;
    }

    private static Collection<Long> queryMajorIds(MajorScope scope) {
        return scope.all() || scope.majorIds().isEmpty() ? List.of(-1L) : scope.majorIds();
    }

    private static boolean isPhoneTakenByOther(String phone, Long currentAccountId,
                                                Map<String, List<Account>> accountsByPhone) {
        List<Account> accounts = accountsByPhone.getOrDefault(phone, List.of());
        return accounts.stream().anyMatch(acc -> !acc.getId().equals(currentAccountId));
    }

    // Chỉ gọi khi có dòng hợp lệ, nên phones luôn có ít nhất 1 phần tử (thêm cùng lúc với email)
    private Map<String, List<Account>> groupAccountsByPhone(Set<String> phones) {
        return accountRepository.findAllByPhoneIn(phones).stream()
                .collect(Collectors.groupingBy(Account::getPhone));
    }

    private static Map<String, Major> buildMajorMap(List<Major> majors) {
        Map<String, Major> map = new HashMap<>();
        majors.forEach(major -> map.put(TextNormalizer.toLowerKey(major.getName()), major));
        majors.stream()
                .filter(major -> major.getCode() != null && !major.getCode().isBlank())
                .forEach(major -> map.putIfAbsent(TextNormalizer.toLowerKey(major.getCode()), major));
        return map;
    }

    private <R, C extends Enum<C>> void markDuplicates(List<R> rows, List<Map<C, ErrorCode>> rowErrors,
                                                       C column, Function<R, String> getter, ErrorCode duplicateError) {
        List<String> keys = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            keys.add(rowErrors.get(i).containsKey(column) ? null : TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
        }
        DuplicateUtils.findDuplicateIndexes(keys).forEach(i -> rowErrors.get(i).put(column, duplicateError));
    }

    private static RowOutcome rowError(Map<TeacherColumn, ErrorCode> errors, Function<TeacherColumn, String> labelExtractor) {
        if (errors.containsValue(ErrorCode.MAJOR_NOT_IN_SCOPE)) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.MAJOR_NOT_IN_SCOPE, List.of(), null);
        }
        if (errors.size() == 1) {
            return new RowOutcome(RowImportStatus.ERROR, errors.values().iterator().next(), List.of(), null);
        }
        List<String> fieldLabels = errors.keySet().stream().map(labelExtractor).toList();
        return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ROW_INFO_INVALID, fieldLabels, null);
    }

    private TeacherImportRowResult toTeacherRowResult(TeacherRowData row, RowOutcome outcome) {
        return TeacherImportRowResult.builder()
                .rowNumber(row.getRowNumber())
                .firstName(blankToNull(row.getFirstName()))
                .lastName(blankToNull(row.getLastName()))
                .email(blankToNull(row.getEmail()))
                .phone(blankToNull(row.getPhone()))
                .organization(blankToNull(row.getOrganization()))
                .majorName(blankToNull(row.getMajor()))
                .status(outcome.status())
                .message(outcome.error() == null ? outcome.message() : outcome.errorMessage())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public void updateTeacher(String id, TeacherUpdateRequest request) {
        Teacher teacher = findTeacherByIdentifier(id);
        Account account = teacher.getAccount();
        MajorScope scope = currentWriteScope();

        String effectiveOrg = (request.getOrganization() != null && !request.getOrganization().isBlank())
                ? request.getOrganization().trim()
                : (teacher.getOrganization() != null ? teacher.getOrganization().trim() : "");

        String effectiveEmail = (request.getEmail() != null && !request.getEmail().isBlank())
                ? request.getEmail().trim().toLowerCase()
                : (account.getEmail() != null ? account.getEmail().trim().toLowerCase() : "");

        boolean isInternal = isInternalTeacher(effectiveOrg, effectiveEmail);
        boolean isExternal = !isInternal;

        // Kiểm tra phạm vi theo ngành HIỆN TẠI của giáo viên trong DB, không theo đơn vị công tác gửi lên:
        // nếu không, gửi tên trường khác sẽ biến giáo viên ngành khác thành ngoài trường để bỏ qua kiểm tra.
        // Giáo viên chưa có ngành (ngoài trường) dùng chung cho mọi Trưởng ngành.
        if (!scope.all() && teacher.getMajor() != null && !scope.allows(teacher.getMajor())) {
            throw new AppException(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);
        }

        // 1. Cập nhật teacherCode nếu có
        if (request.getTeacherCode() != null && !request.getTeacherCode().isBlank()) {
            String newCode = request.getTeacherCode().trim();
            if (!newCode.equalsIgnoreCase(teacher.getTeacherCode())) {
                if (teacherRepository.existsByTeacherCodeAndIdNot(newCode, teacher.getId())) {
                    throw new AppException(ErrorCode.TEACHER_CODE_EXIST);
                }
                teacher.setTeacherCode(newCode);
            }
        }

        // 2. Họ và tên
        if (request.getName() != null && !request.getName().isBlank()) {
            String[] parts = com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorTitleHelper.splitName(
                    com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorTitleHelper.removeAcademicTitle(request.getName()),
                    account.getEmail());
            if (request.getFirstName() == null || request.getFirstName().isBlank()) {
                account.setFirstName(parts[0]);
            }
            if (request.getLastName() == null || request.getLastName().isBlank()) {
                account.setLastName(parts[1]);
            }
        }
        if (request.getFirstName() != null) {
            account.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null) {
            account.setLastName(request.getLastName().trim());
        }

        // 3. Email
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String newEmail = request.getEmail().trim().toLowerCase();
            if (!newEmail.equalsIgnoreCase(account.getEmail())) {
                if (!newEmail.endsWith("@tlu.edu.vn") && !newEmail.endsWith("@gmail.com")) {
                    throw new AppException(ErrorCode.TEACHER_EMAIL_DOMAIN_INVALID);
                }
                if (accountRepository.existsByEmail(newEmail)) {
                    throw new AppException(ErrorCode.EMAIL_EXIST);
                }
                account.setEmail(newEmail);
            }
        }

        // 4. Số điện thoại
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            String newPhone = request.getPhone().trim();
            if (!newPhone.equals(account.getPhone())) {
                accountRepository.findByPhone(newPhone).ifPresent(other -> {
                    if (!other.getId().equals(account.getId())) {
                        throw new AppException(ErrorCode.ACCOUNT_DUPLICATED, "Số điện thoại đã tồn tại trong hệ thống");
                    }
                });
                account.setPhone(newPhone);
            }
        }

        // 5. Học hàm / học vị
        if (request.getAcademicTitleId() != null) {
            AcademicTitle title = academicTitleRepository.findById(request.getAcademicTitleId())
                    .orElseThrow(() -> new AppException(ErrorCode.ACADEMIC_TITLE_INVALID));
            teacher.setAcademicTitle(title);
        } else if (request.getAcademicTitle() != null && !request.getAcademicTitle().isBlank()) {
            AcademicTitle title = findAcademicTitleByText(request.getAcademicTitle());
            if (title != null) {
                teacher.setAcademicTitle(title);
            }
        }

        // 6. Đơn vị công tác
        if (request.getOrganization() != null && !request.getOrganization().isBlank()) {
            teacher.setOrganization(isExternal ? request.getOrganization().trim() : TeacherOrganization.canonicalize(request.getOrganization().trim()));
        } else if (isInternal && (teacher.getOrganization() == null || teacher.getOrganization().isBlank())) {
            teacher.setOrganization(TeacherOrganization.TLU_NAME);
        }

        // 7. Ngành (major)
        if (isExternal) {
            // Giảng viên ngoài trường: majorId là null (không bắt buộc có ngành).
            // Nếu request truyền lên majorId == null, cho phép lưu bình thường, tuyệt đối không chặn lại.
            // Nếu lỡ gửi kèm majorId khác null thì tự động set null.
            teacher.setMajor(null);
        } else {
            // Giảng viên trong trường: bắt buộc phải có majorId hợp lệ
            String rawMajor = request.getEffectiveMajor();
            if (rawMajor != null && !rawMajor.isBlank()) {
                Major resolvedMajor = resolveMajor(rawMajor);
                if (resolvedMajor == null) {
                    throw new AppException(ErrorCode.MAJOR_INVALID);
                }
                if (!scope.all() && !scope.allows(resolvedMajor)) {
                    throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
                }
                teacher.setMajor(resolvedMajor);
            } else {
                // Request không gửi majorId hoặc gửi majorId = null / rỗng
                if (teacher.getMajor() == null) {
                    throw new AppException(ErrorCode.MAJOR_EMPTY);
                }
                // Nếu client cố tình gửi trường majorId/major là rỗng ("") để xoá ngành của GV trong trường
                if ((request.getMajorId() != null && request.getMajorId().isBlank())
                        || (request.getMajor() != null && request.getMajor().isBlank())
                        || (request.getMajorName() != null && request.getMajorName().isBlank())) {
                    throw new AppException(ErrorCode.MAJOR_EMPTY);
                }
                // Phạm vi ngành hiện tại của giáo viên đã được kiểm tra ở đầu hàm (TEACHER_MANAGED_BY_OTHER_MAJOR)
            }
        }

        accountRepository.save(account);
        teacherRepository.save(teacher);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public void deleteTeacher(String id) {
        Teacher teacher = findTeacherByIdentifier(id);

        MajorScope scope = currentWriteScope();
        if (!scope.all() && teacher.getMajor() != null && !scope.allows(teacher.getMajor())) {
            throw new AppException(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);
        }

        // 1. Kiểm tra ràng buộc đề tài (ThesisTopic)
        if (thesisTopicService.hasTopicsWithTeacher(teacher.getId())) {
            throw new AppException(ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS);
        }

        // 2. Kiểm tra ràng buộc đơn đăng ký GVHD (AdvisorRegistration)
        if (advisorRegistrationService.hasRegistrationsWithLecturer(teacher.getId())) {
            throw new AppException(ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS);
        }

        // 3. Xóa các phân công GVHD nếu có và xóa teacher + account
        try {
            semesterAdvisorRepository.deleteAllByTeacherId(teacher.getId());
            Account account = teacher.getAccount();
            teacherRepository.delete(teacher);
            if (account != null) {
                accountRepository.delete(account);
            }
        } catch (Exception e) {
            log.warn("Không thể xóa cứng giáo viên {}, chuyển sang vô hiệu hóa tài khoản: {}", teacher.getId(), e.getMessage());
            if (teacher.getAccount() != null) {
                teacher.getAccount().setStatus(false);
                accountRepository.save(teacher.getAccount());
            }
        }
    }

    private Teacher findTeacherByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        String idStr = identifier.trim();
        try {
            Long id = Long.parseLong(idStr);
            Optional<Teacher> opt = teacherRepository.findById(id);
            if (opt.isPresent()) return opt.get();
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID uuid = UUID.fromString(idStr);
            Optional<Teacher> opt = teacherRepository.findByPublicId(uuid);
            if (opt.isPresent()) return opt.get();
        } catch (IllegalArgumentException ignored) {
        }
        return teacherRepository.findByTeacherCode(idStr)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private Major resolveMajor(String majorId) {
        if (majorId == null || majorId.isBlank()) return null;
        String mStr = majorId.trim();
        try {
            Long mId = Long.parseLong(mStr);
            return majorService.getAllMajorEntities().stream()
                    .filter(m -> m.getId().equals(mId))
                    .findFirst()
                    .orElse(null);
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID.fromString(mStr);
            return majorService.getMajorEntity(mStr);
        } catch (Exception ignored) {
        }
        return majorService.getAllMajorEntities().stream()
                .filter(m -> m.getName().equalsIgnoreCase(mStr) || m.getCode().equalsIgnoreCase(mStr))
                .findFirst()
                .orElse(null);
    }

    private boolean isInternalTeacher(String organization, String email) {
        if (organization != null && !organization.isBlank()) {
            String orgTrim = organization.trim();
            return TeacherOrganization.isTluName(orgTrim)
                    || orgTrim.toLowerCase().contains("thủy lợi")
                    || orgTrim.toLowerCase().contains("thuy loi");
        }
        if (email != null && !email.isBlank()) {
            return email.trim().toLowerCase().endsWith("@tlu.edu.vn");
        }
        return false;
    }

    // Nơi gọi (updateTeacher) đã bảo đảm text không rỗng
    private AcademicTitle findAcademicTitleByText(String text) {
        String t = text.trim();
        Optional<AcademicTitle> directOpt = academicTitleRepository.findByText(t);
        if (directOpt.isPresent()) {
            return directOpt.get();
        }

        String cat = com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorTitleHelper.normalizeTitleCategory(t);
        if (cat != null) {
            Optional<AcademicTitle> catOpt = academicTitleRepository.findByAbbreviation(cat);
            if (catOpt.isPresent()) {
                return catOpt.get();
            }
        }

        String key = TextNormalizer.toLowerKey(t);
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

    private String blankToNull(String value) {
        return (value == null || value.isEmpty()) ? null : value;
    }

    private int count(List<RowOutcome> outcomes, RowImportStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }

    private record PendingTeacherSaves(List<Account> accounts, List<Teacher> teachers) {
    }

    private record RowOutcome(RowImportStatus status, ErrorCode error, List<String> fields, String message) {

        static RowOutcome saved(String message) {
            return new RowOutcome(RowImportStatus.SUCCESS, null, List.of(), message);
        }

        static RowOutcome warning(ErrorCode warning) {
            return new RowOutcome(RowImportStatus.WARNING, warning, List.of(), null);
        }

        static RowOutcome duplicated(List<String> duplicatedFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ACCOUNT_DUPLICATED, duplicatedFields, null);
        }

        String errorMessage() {
            return switch (error) {
                case ACCOUNT_DUPLICATED -> String.join(", ", fields) + " trùng với tài khoản đã tồn tại trong hệ thống";
                case ROW_INFO_INVALID -> String.join(", ", fields.subList(0, fields.size() - 1))
                        + " và " + fields.get(fields.size() - 1) + " không hợp lệ, vui lòng kiểm tra lại";
                default -> error.getMessage();
            };
        }
    }

    // Giáo viên tự xem thông tin của mình: mã GV, học hàm học vị, họ tên, email, SĐT, đơn vị công tác, Bộ môn, Khoa
    // Có LECTURER: giáo viên mới tạo chỉ có role LECTURER (chưa vào danh sách GVHD) vẫn phải xem được hồ sơ
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('HEAD_OF_MAJOR', 'SECRETARY', 'CHAIRPERSON', 'COUNCIL_MEMBER', 'SUPERVISOR', 'LECTURER', 'EXAMINER', 'COMMENTING_LECTURER')")
    public TeacherMyInfoResponse getMyInfo() {
        Account account = authenticationService.getAccountInfo();
        return teacherRepository.findMyInfo(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    // Giáo viên / TBM tự sửa Họ, Tên, Số điện thoại (không cho tự đổi email)
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAnyRole('HEAD_OF_MAJOR', 'SECRETARY', 'CHAIRPERSON', 'COUNCIL_MEMBER', 'SUPERVISOR', 'LECTURER', 'EXAMINER', 'COMMENTING_LECTURER')")
    public TeacherCreationResult updateMyInfo(TeacherMyInfoUpdateRequest request) {
        Account account = authenticationService.getAccountInfo();
        // Tài khoản có role giáo viên nhưng chưa có hồ sơ giáo viên -> không cho sửa
        if (!teacherRepository.existsByAccount_Id(account.getId())) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        String firstName = TextNormalizer.normalize(request.getFirstName());
        String lastName = TextNormalizer.normalize(request.getLastName());
        String phone = TextNormalizer.normalize(request.getPhone());

        // Cùng quy tắc định dạng với import giáo viên; nhiều trường lỗi -> gộp tên trường vào 1 message
        // (dùng chung cách gộp message với sinh viên: StudentRowOutcome)
        Map<TeacherColumn, ErrorCode> errors = TeacherRowValidator.validateProfile(firstName, lastName, phone);
        if (!errors.isEmpty()) {
            StudentRowOutcome outcome = StudentRowOutcome.rowError(errors, TeacherColumn::getLabel);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        boolean phoneTakenByOther = accountRepository.findAllByPhoneIn(Set.of(phone)).stream()
                .anyMatch(other -> !other.getId().equals(account.getId()));
        if (phoneTakenByOther) {
            StudentRowOutcome outcome = StudentRowOutcome.duplicated(List.of(TeacherColumn.PHONE.getLabel()));
            throw new AppException(outcome.error(), outcome.errorMessage());
        }

        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(account.getFirstName()).equals(firstName)) {
            changedFields.add(TeacherColumn.FIRST_NAME.getLabel());
        }
        if (!TextNormalizer.normalize(account.getLastName()).equals(lastName)) {
            changedFields.add(TeacherColumn.LAST_NAME.getLabel());
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(phone)) {
            changedFields.add(TeacherColumn.PHONE.getLabel());
        }
        if (changedFields.isEmpty()) {
            return new TeacherCreationResult(ErrorCode.TEACHER_UPDATE_NO_CHANGE.getCode(),
                    ErrorCode.TEACHER_UPDATE_NO_CHANGE.getMessage());
        }

        account.setFirstName(firstName);
        account.setLastName(lastName);
        account.setPhone(phone);
        accountRepository.save(account);
        return new TeacherCreationResult(1000, "Đã cập nhật: " + String.join(", ", changedFields));
    }
}
