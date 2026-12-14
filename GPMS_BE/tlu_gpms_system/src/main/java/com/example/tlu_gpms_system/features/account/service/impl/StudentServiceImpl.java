package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportRowResult;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.enums.StudentListStatus;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.StudentService;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentAccountExcelWriter;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentColumn;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentExcelReader;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentExcelWriter;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentRowData;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentRowValidator;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentQueryHelper;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentQueryHelper.StatusFilter;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentRowChecks;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentRowOutcome;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentTopicRules;
import com.example.tlu_gpms_system.features.account.service.helper.student.StudentTopicRules.TopicAction;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
@RequiredArgsConstructor
public class StudentServiceImpl implements StudentService {

    // Whitelist sort cho danh sách sinh viên: key FE gửi lên -> đường dẫn JPQL (alias t., s., a., m. trong StudentRepository).
    // Sort theo field ngoài danh sách sẽ làm Spring ghép sai ORDER BY (lỗi 500) nên phải chặn ở đây.
    // Chỉ gồm các cột có trên bảng danh sách (email nằm trong popup chi tiết nên không sort)
    // Họ tên sắp theo Tên rồi đến Họ, đúng thói quen tra danh sách tiếng Việt
    private static final Map<String, List<String>> STUDENT_SORT_FIELDS = Map.of(
            "studentCode", List.of("s.studentCode"),
            "name", List.of("a.lastName", "a.firstName"),
            "majorName", List.of("m.name"),
            "className", List.of("s.className"),
            "batch", List.of("s.batch"));
    // Mặc định: sinh viên mới được thêm vào học kỳ lên trước
    private static final Sort STUDENT_DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "t.id");
    // Chốt thêm t.id để phân trang ổn định khi nhiều dòng trùng giá trị sort (cùng lớp, cùng khóa...)
    private static final Sort.Order STUDENT_SORT_TIE_BREAKER = Sort.Order.desc("t.id");

    // Whitelist sort cho màn hình Admin quản lý tài khoản sinh viên (alias s., a., m. trong STUDENT_ACCOUNT_FILTER)
    private static final Map<String, List<String>> STUDENT_ACCOUNT_SORT_FIELDS = Map.of(
            "studentCode", List.of("s.studentCode"),
            "name", List.of("a.lastName", "a.firstName"),
            "email", List.of("a.email"),
            "majorName", List.of("m.name"),
            "className", List.of("s.className"),
            "batch", List.of("s.batch"),
            "accountStatus", List.of("a.status"));
    // Mặc định: sinh viên mới được tạo lên trước
    private static final Sort STUDENT_ACCOUNT_DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "s.id");
    private static final Sort.Order STUDENT_ACCOUNT_SORT_TIE_BREAKER = Sort.Order.desc("s.id");

    private final StudentRepository studentRepository;
    private final AccountRepository accountRepository;
    private final MajorService majorService;
    private final RoleRepository roleRepository;
    private final MajorScopeResolver majorScopeResolver;
    private final SemesterService semesterService;
    private final ThesisTopicService thesisTopicService;
    private final NotificationService notificationService;
    private final AuthenticationService authenticationService;
    private final SendGridMailService sendGridMailService;

    private static final String ELIGIBLE_NOTIFICATION =
            "Bạn đã đủ điều kiện thực hiện Đồ án tốt nghiệp trong học kỳ này.";
    // Nội dung email theo mẫu chung của GPMS: lời chào, nội dung, hướng dẫn, chữ ký
    private static final String ELIGIBLE_MAIL_CONTENT = """
            Chào bạn,

            %s

            Bạn vui lòng đăng nhập hệ thống GPMS để xem chi tiết và thực hiện các bước tiếp theo.

            Trân trọng,
            Hệ thống Quản lý Đồ án tốt nghiệp (GPMS) - Trường Đại học Thủy Lợi
            (Email gửi tự động, vui lòng không trả lời email này.)""".formatted(ELIGIBLE_NOTIFICATION);
    private static final String ELIGIBLE_MAIL_TITLE = "[GPMS] Thông báo đủ điều kiện thực hiện ĐATN";

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public Page<StudentResponse> getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId,
                                                String status, Pageable pageable) {
        StatusFilter statusFilter = StudentQueryHelper.parseStatusFilter(status);
        Pageable whitelisted = StudentQueryHelper.toWhitelistedPageable(pageable, STUDENT_SORT_FIELDS,
                STUDENT_DEFAULT_SORT, STUDENT_SORT_TIE_BREAKER);
        // FE không chọn kỳ -> lấy kỳ hiện tại; chưa có kỳ hiện tại thì không có sinh viên nào để hiển thị
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return Page.empty(whitelisted);
        }
        // Trưởng ngành được xem sinh viên mọi ngành nên không áp phạm vi ngành (chỉ import / sửa / xóa mới giới hạn ngành)
        return findStudentList(targetSemesterId, keyword, batch, majorId, statusFilter, whitelisted);
    }

    // "Đã gửi đơn đăng ký GVHD" chỉ có ở cột hiển thị (không phải ThesisStage) nên lọc thẳng theo mã StudentListStatus
    private Page<StudentResponse> findStudentList(UUID semesterId, String keyword, String batch, UUID majorId,
                                                  StatusFilter statusFilter, Pageable pageable) {
        String normalizedKeyword = StudentQueryHelper.blankToNull(TextNormalizer.normalize(keyword));
        String normalizedBatch = StudentQueryHelper.blankToNull(TextNormalizer.toUpperKey(batch));
        if (statusFilter.advisorRequested()) {
            return studentRepository.searchStudents(semesterId, normalizedKeyword, normalizedBatch, majorId,
                    StudentListStatus.STAGE_1_ADVISOR_REQUESTED.name(), pageable);
        }
        return studentRepository.findAllStudents(semesterId, normalizedKeyword, normalizedBatch, majorId,
                statusFilter.stage(), statusFilter.topicStatus(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('EXPORT_STUDENT')")
    public byte[] exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status,
                                 Sort sort) {
        StatusFilter statusFilter = StudentQueryHelper.parseStatusFilter(status);
        Sort whitelisted = StudentQueryHelper.toWhitelistedSort(sort, STUDENT_SORT_FIELDS, STUDENT_DEFAULT_SORT,
                STUDENT_SORT_TIE_BREAKER);
        // Cùng quy ước với danh sách: không chọn kỳ -> kỳ hiện tại; chưa có kỳ hiện tại -> file chỉ có dòng tiêu đề
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return StudentExcelWriter.write(List.of());
        }
        // Trưởng ngành được xuất sinh viên mọi ngành nên không áp phạm vi ngành (giống getAllStudents).
        // Không phân trang -> Spring Data không chạy câu count
        List<StudentResponse> students = findStudentList(targetSemesterId, keyword, batch, majorId, statusFilter,
                Pageable.unpaged(whitelisted)).getContent();
        return StudentExcelWriter.write(students);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public StudentDetailResponse getStudentDetail(String publicId) {
        UUID id = StudentQueryHelper.parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        // Trưởng ngành được xem chi tiết sinh viên mọi ngành (giống danh sách), chỉ sửa / xóa mới giới hạn ngành
        return studentRepository.findStudentDetail(id)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('STUDENT')")
    public StudentMyInfoResponse getMyInfo() {
        Account account = authenticationService.getAccountInfo();
        // Chưa có học kỳ hiện tại -> semesterId null, query vẫn trả hồ sơ, 3 trường đề tài null
        UUID currentSemesterId = semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        return studentRepository.findMyInfo(account.getId(), currentSemesterId)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('STUDENT')")
    public StudentCreationResult updateMyInfo(StudentMyInfoUpdateRequest request) {
        Account account = authenticationService.getAccountInfo();
        String firstName = TextNormalizer.normalize(request.getFirstName());
        String lastName = TextNormalizer.normalize(request.getLastName());
        String phone = TextNormalizer.normalize(request.getPhone());

        // Cùng quy tắc định dạng với form của TBM; nhiều trường lỗi -> gộp tên trường vào 1 message
        Map<StudentColumn, ErrorCode> errors = StudentRowValidator.validateProfile(firstName, lastName, phone);
        if (!errors.isEmpty()) {
            StudentRowOutcome outcome = StudentRowOutcome.rowError(errors, StudentColumn::getLabel);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        if (StudentRowChecks.isPhoneTakenByOther(phone, account, groupAccountsByPhone(Set.of(phone)))) {
            StudentRowOutcome outcome = StudentRowOutcome.duplicated(List.of("Số điện thoại"));
            throw new AppException(outcome.error(), outcome.errorMessage());
        }

        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(account.getFirstName()).equals(firstName)) {
            changedFields.add("Họ");
        }
        if (!TextNormalizer.normalize(account.getLastName()).equals(lastName)) {
            changedFields.add("Tên");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(phone)) {
            changedFields.add("Số điện thoại");
        }
        if (changedFields.isEmpty()) {
            return new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                    ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage());
        }

        account.setFirstName(firstName);
        account.setLastName(lastName);
        account.setPhone(phone);
        accountRepository.save(account);
        return new StudentCreationResult(1000, "Đã cập nhật: " + String.join(", ", changedFields));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentImportResponse importStudents(MultipartFile file) {
        List<StudentRowData> rows = StudentExcelReader.read(file);
        return toImportResponse(rows, processStudentRows(rows));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentImportResponse createStudents(List<StudentCreationRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_LIST_EMPTY);
        }
        // TBM chỉ phụ trách 1 ngành (major.head_account_id unique) -> BE tự điền ngành đó, bỏ qua ngành FE gửi lên.
        // Người có quyền mọi ngành (ACCESS_ALL_MAJORS) không có ngành phụ trách -> vẫn dùng ngành trong request
        String headMajorName = findHeadMajor().map(Major::getName).orElse(null);
        // Mỗi phần tử coi như 1 dòng Excel, số dòng = vị trí trong danh sách (bắt đầu từ 1)
        List<StudentRowData> rows = new ArrayList<>(requests.size());
        for (int i = 0; i < requests.size(); i++) {
            StudentCreationRequest request = requests.get(i);
            if (request != null && headMajorName != null) {
                request.setMajor(headMajorName);
            }
            rows.add(StudentRowData.fromRequest(request, i + 1));
        }
        return toImportResponse(rows, processStudentRows(rows));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public MajorResponse getMyMajor() {
        Major major = findHeadMajor().orElseThrow(() -> new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE));
        return new MajorResponse(major.getPublicId(), major.getCode(), major.getName());
    }

    // Ngành người dùng hiện tại làm trưởng. Scope rỗng -> MAJOR_NOT_IN_SCOPE; quyền mọi ngành -> rỗng
    private Optional<Major> findHeadMajor() {
        MajorScope scope = currentWriteScope();
        if (scope.all()) {
            return Optional.empty();
        }
        return majorService.getAllMajorEntities().stream()
                .filter(scope::allows)
                .findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public List<String> getBatches(UUID semesterId, UUID majorId) {
        // Trưởng ngành được xem sinh viên mọi ngành nên dropdown khóa cũng không áp phạm vi ngành (giống danh sách).
        // Cùng quy ước với danh sách sinh viên: không chọn kỳ -> kỳ hiện tại; chưa có kỳ hiện tại -> rỗng
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return List.of();
        }
        return studentRepository.findBatchesInSemester(targetSemesterId, majorId);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_ACCOUNT')")
    public Page<StudentAccountResponse> getAllStudentAccounts(String keyword, String batch, UUID majorId,
                                                              Boolean status, Pageable pageable) {
        Pageable whitelisted = StudentQueryHelper.toWhitelistedPageable(pageable, STUDENT_ACCOUNT_SORT_FIELDS,
                STUDENT_ACCOUNT_DEFAULT_SORT, STUDENT_ACCOUNT_SORT_TIE_BREAKER);
        return studentRepository.findAllStudentAccounts(
                StudentQueryHelper.blankToNull(TextNormalizer.normalize(keyword)),
                StudentQueryHelper.blankToNull(TextNormalizer.toUpperKey(batch)), majorId, status, whitelisted);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_ACCOUNT')")
    public byte[] exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort) {
        Sort whitelisted = StudentQueryHelper.toWhitelistedSort(sort, STUDENT_ACCOUNT_SORT_FIELDS,
                STUDENT_ACCOUNT_DEFAULT_SORT, STUDENT_ACCOUNT_SORT_TIE_BREAKER);
        // Cùng query với getAllStudentAccounts. Không phân trang -> Spring Data không chạy câu count
        List<StudentAccountResponse> students = studentRepository.findAllStudentAccounts(
                StudentQueryHelper.blankToNull(TextNormalizer.normalize(keyword)),
                StudentQueryHelper.blankToNull(TextNormalizer.toUpperKey(batch)), majorId, status,
                Pageable.unpaged(whitelisted)).getContent();
        return StudentAccountExcelWriter.write(students);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('CREATE_ACCOUNT')")
    public String createStudentAccount(StudentCreationRequest request) {
        StudentRowOutcome outcome = processAccountRows(List.of(StudentRowData.fromRequest(request))).get(0);
        if (outcome.status() == RowImportStatus.ERROR) {
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        return outcome.message();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('CREATE_ACCOUNT')")
    public StudentImportResponse importStudentAccounts(MultipartFile file) {
        List<StudentRowData> rows = StudentExcelReader.read(file);
        return toImportResponse(rows, processAccountRows(rows));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('UPDATE_ACCOUNT')")
    public StudentCreationResult updateStudentAccount(String publicId, StudentAccountUpdateRequest request) {
        UUID id = StudentQueryHelper.parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        // Admin thao tác trên mọi ngành nên không áp phạm vi ngành, không theo học kỳ (khác updateStudent của TBM)
        Student student = studentRepository.findWithAccountByPublicId(id)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        Account account = student.getAccount();

        // Kiểm tra định dạng giống hệt lúc thêm sinh viên, kể cả ngành mới phải có trong danh mục
        Map<String, Major> majorMap = StudentRowChecks.buildMajorMap(majorService.getAllMajorEntities());
        StudentRowData row = StudentRowData.fromRequest(request);
        Map<StudentColumn, ErrorCode> errors = StudentRowValidator.validate(row, majorMap);
        if (!errors.isEmpty()) {
            StudentRowOutcome outcome = StudentRowOutcome.rowError(errors, StudentColumn::getLabel);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        Major major = majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
        ensureNotTakenByOthers(row, student, account);

        List<String> changedFields = collectChangedFields(row, student, account);
        boolean majorChanged = !major.getId().equals(student.getMajor().getId());
        if (majorChanged) {
            changedFields.add("Ngành");
        }
        // null = Admin không đụng tới trạng thái
        boolean statusChanged = request.getAccountStatus() != null
                && request.getAccountStatus() != Boolean.TRUE.equals(account.getStatus());
        if (statusChanged) {
            changedFields.add("Trạng thái tài khoản");
        }
        if (changedFields.isEmpty()) {
            return new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                    ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage());
        }
        // Đang làm đồ án (đề tài chưa hoàn thành, chưa bị đình chỉ / hủy ở bất kỳ kỳ nào) thì không được đổi ngành
        if (majorChanged && thesisTopicService.getTopicsByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), List.of()).stream()
                .anyMatch(StudentTopicRules::isActive)) {
            throw new AppException(ErrorCode.STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR);
        }

        applyRow(row, student, account);
        student.setMajor(major);
        // Khóa thì token đang dùng cũng mất hiệu lực vì getAccountInfo() chỉ nhận tài khoản status = true
        if (statusChanged) {
            account.setStatus(request.getAccountStatus());
        }
        accountRepository.save(account);
        studentRepository.save(student);
        return new StudentCreationResult(1000, "Đã cập nhật: " + String.join(", ", changedFields));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_ACCOUNT')")
    public StudentDetailResponse getStudentAccountDetail(String publicId) {
        UUID id = StudentQueryHelper.parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        // Dùng chung query với popup chi tiết sinh viên, chỉ khác quyền: màn hình Admin dùng VIEW_ACCOUNT như danh sách tài khoản
        return studentRepository.findStudentDetail(id)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('DELETE_ACCOUNT')")
    public String deleteStudentAccount(String publicId) {
        UUID id = StudentQueryHelper.parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        // Admin thao tác trên mọi ngành nên không áp phạm vi ngành, không theo học kỳ (khác deleteStudent của TBM)
        Student student = studentRepository.findWithAccountByPublicId(id)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        Account account = student.getAccount();

        boolean hasThesisTopic = !thesisTopicService.getTopicsByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), List.of())
                .isEmpty();
        // Đã có thesis_topic ở bất kỳ kỳ nào -> giữ hồ sơ làm lịch sử, chỉ khóa đăng nhập.
        // Token đang dùng cũng mất hiệu lực vì getAccountInfo() chỉ nhận tài khoản status = true
        if (hasThesisTopic) {
            if (Boolean.FALSE.equals(account.getStatus())) {
                return "Sinh viên đã có dữ liệu đồ án, tài khoản đã bị khóa từ trước";
            }
            account.setStatus(false);
            accountRepository.save(account);
            return "Sinh viên đã có dữ liệu đồ án nên không thể xóa, tài khoản đã bị khóa đăng nhập";
        }
        // Chưa từng có đồ án -> xóa hẳn hồ sơ và tài khoản (thông báo trước vì khóa ngoại tới account)
        notificationService.deleteAllOfAccount(account.getId());
        studentRepository.delete(student);
        accountRepository.delete(account);
        return "Xóa tài khoản sinh viên thành công";
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public List<String> getAllBatches() {
        return studentRepository.findAllBatches();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentCreationResult updateStudent(String publicId, StudentUpdateRequest request) {
        MajorScope scope = currentWriteScope();
        Student student = findStudentInScope(publicId, scope);
        Account account = student.getAccount();

        // Kiểm tra định dạng giống hệt lúc thêm sinh viên. Ngành không sửa ở form này nên dùng ngành hiện tại
        Map<String, Major> majorMap = StudentRowChecks.buildMajorMap(majorService.getAllMajorEntities());
        StudentRowData row = StudentRowData.fromRequest(request, student.getMajor().getName());
        Map<StudentColumn, ErrorCode> errors = StudentRowValidator.validate(row, majorMap);
        if (!errors.isEmpty()) {
            StudentRowOutcome outcome = StudentRowOutcome.rowError(errors, StudentColumn::getLabel);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }

        ensureNotTakenByOthers(row, student, account);
        List<String> changedFields = collectChangedFields(row, student, account);
        if (changedFields.isEmpty()) {
            return new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                    ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage());
        }

        applyRow(row, student, account);
        accountRepository.save(account);
        studentRepository.save(student);
        return new StudentCreationResult(1000, "Đã cập nhật: " + String.join(", ", changedFields));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public String deleteStudent(String publicId, UUID semesterId) {
        MajorScope scope = currentWriteScope();
        Student student = findStudentInScope(publicId, scope);
        if (semesterId == null) {
            throw new AppException(ErrorCode.SEMESTER_REQUIRED);
        }
        Semester semester = semesterService.getSemesterEntity(semesterId);
        if (semester.calculateStatus() == SemesterStatus.COMPLETED) {
            throw new AppException(ErrorCode.SEMESTER_COMPLETED_CANNOT_DELETE);
        }

        List<ThesisTopic> topics = thesisTopicService.getTopicsByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), List.of());
        ThesisTopic topicInSemester = topics.stream()
                .filter(topic -> topic.getSemester().getId().equals(semester.getId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));
        // Chỉ xóa được khi TBM vừa import nhầm: chưa có GVHD, đề tài hay đơn đăng ký GVHD nào (kể cả đơn bị từ chối)
        if (!StudentTopicRules.isUntouched(topicInSemester)
                || thesisTopicService.hasAdvisorRegistration(student.getId(), semester.getId())) {
            throw new AppException(ErrorCode.STUDENT_CANNOT_BE_DELETED);
        }
        thesisTopicService.delete(topicInSemester);

        Account account = student.getAccount();
        // Còn đồ án ở kỳ khác (lịch sử) -> giữ hồ sơ, gỡ khỏi kỳ này và khóa đăng nhập.
        // Token đang dùng cũng mất hiệu lực vì getAccountInfo() chỉ nhận tài khoản status = true.
        // Import lại vào học kỳ sẽ mở khóa (xem reconcileStudent)
        if (topics.size() > 1) {
            account.setStatus(false);
            accountRepository.save(account);
            return "Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập";
        }
        // Không còn kỳ nào -> xóa hẳn hồ sơ và tài khoản (thông báo trước vì khóa ngoại tới account)
        notificationService.deleteAllOfAccount(account.getId());
        studentRepository.delete(student);
        accountRepository.delete(account);
        return "Xóa sinh viên thành công";
    }

    // Không có sinh viên -> 3008; có nhưng thuộc ngành ngoài phạm vi -> 3032
    // (Trưởng ngành xem được sinh viên mọi ngành nên không cần che sinh viên ngành khác)
    private Student findStudentInScope(String publicId, MajorScope scope) {
        UUID id = StudentQueryHelper.parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        Student student = studentRepository.findWithAccountByPublicId(id)
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        if (!scope.allows(student.getMajor())) {
            throw new AppException(ErrorCode.STUDENT_NOT_IN_MAJOR_SCOPE);
        }
        return student;
    }

    // Form sửa: mã SV / email / SĐT mới không được thuộc sinh viên / tài khoản khác
    private void ensureNotTakenByOthers(StudentRowData row, Student student, Account account) {
        List<String> duplicatedFields = new ArrayList<>();
        if (studentRepository.findAllByStudentCodeIn(Set.of(row.getStudentCode())).stream()
                .anyMatch(other -> !other.getId().equals(student.getId()))) {
            duplicatedFields.add("Mã sinh viên");
        }
        if (accountRepository.findAllByEmailIn(Set.of(row.getEmail())).stream()
                .anyMatch(other -> !other.getId().equals(account.getId()))) {
            duplicatedFields.add("Email");
        }
        if (StudentRowChecks.isPhoneTakenByOther(row.getPhone(), account,
                groupAccountsByPhone(Set.of(row.getPhone())))) {
            duplicatedFields.add("Số điện thoại");
        }
        if (!duplicatedFields.isEmpty()) {
            StudentRowOutcome outcome = StudentRowOutcome.duplicated(duplicatedFields);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
    }

    // Form sửa: liệt kê 7 trường thay đổi (trừ Ngành) theo thứ tự cột của form
    private List<String> collectChangedFields(StudentRowData row, Student student, Account account) {
        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(student.getStudentCode()).equals(row.getStudentCode())) {
            changedFields.add("Mã sinh viên");
        }
        if (!TextNormalizer.normalize(account.getFirstName()).equals(row.getFirstName())) {
            changedFields.add("Họ");
        }
        if (!TextNormalizer.normalize(account.getLastName()).equals(row.getLastName())) {
            changedFields.add("Tên");
        }
        if (!TextNormalizer.toLowerKey(account.getEmail()).equals(row.getEmail())) {
            changedFields.add("Email");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(row.getPhone())) {
            changedFields.add("Số điện thoại");
        }
        if (!TextNormalizer.toUpperKey(student.getBatch()).equals(row.getBatch())) {
            changedFields.add("Khóa");
        }
        // Lớp so sánh phân biệt hoa thường để sửa được lỗi viết hoa
        if (!TextNormalizer.normalize(student.getClassName()).equals(row.getClassName())) {
            changedFields.add("Lớp");
        }
        return changedFields;
    }

    // Form sửa: ghi 7 trường (trừ Ngành) vào hồ sơ + tài khoản
    private void applyRow(StudentRowData row, Student student, Account account) {
        account.setFirstName(row.getFirstName());
        account.setLastName(row.getLastName());
        account.setEmail(row.getEmail());
        account.setPhone(row.getPhone());
        student.setStudentCode(row.getStudentCode());
        student.setBatch(row.getBatch());
        student.setClassName(row.getClassName());
    }

    private StudentImportResponse toImportResponse(List<StudentRowData> rows, List<StudentRowOutcome> outcomes) {
        List<StudentImportRowResult> rowResults = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            rowResults.add(StudentRowChecks.toRowResult(rows.get(i), outcomes.get(i)));
        }
        return StudentImportResponse.builder()
                .totalRows(rows.size())
                .successCount(StudentRowOutcome.count(outcomes, RowImportStatus.SUCCESS))
                .warningCount(StudentRowOutcome.count(outcomes, RowImportStatus.WARNING))
                .errorCount(StudentRowOutcome.count(outcomes, RowImportStatus.ERROR))
                .rowResults(rowResults)
                .build();
    }

    // Luồng riêng của Admin: chỉ tạo tài khoản mới, không học kỳ, không thesis_topic, không phạm vi ngành.
    // Mã SV / email / SĐT đã có trong DB -> lỗi trùng (Admin muốn đổi thông tin thì dùng form sửa)
    private List<StudentRowOutcome> processAccountRows(List<StudentRowData> rows) {
        // Query 1: danh mục ngành
        Map<String, Major> majorMap = StudentRowChecks.buildMajorMap(majorService.getAllMajorEntities());

        // Bước 1: Trống -> Định dạng/Danh mục -> Trùng trong file
        List<Map<StudentColumn, ErrorCode>> rowErrors = rows.stream()
                .map(row -> StudentRowValidator.validate(row, majorMap))
                .toList();
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.STUDENT_CODE, StudentRowData::getStudentCode,
                ErrorCode.STUDENT_CODE_DUPLICATED_IN_FILE);
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.EMAIL, StudentRowData::getEmail,
                ErrorCode.EMAIL_DUPLICATED_IN_FILE);
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.PHONE, StudentRowData::getPhone,
                ErrorCode.PHONE_DUPLICATED_IN_FILE);

        Set<String> studentCodes = new HashSet<>();
        Set<String> emails = new HashSet<>();
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).isEmpty()) {
                studentCodes.add(rows.get(i).getStudentCode());
                emails.add(rows.get(i).getEmail());
                phones.add(rows.get(i).getPhone());
            }
        }

        // Bước 2: đối chiếu DB, chỉ query 1 lần cho cả file
        Set<String> existingCodes = new HashSet<>();
        Set<String> existingEmails = new HashSet<>();
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        Role studentRole = null;
        if (!studentCodes.isEmpty()) {
            // Query 2, Query 3, Query 4
            studentRepository.findAllByStudentCodeIn(studentCodes)
                    .forEach(student -> existingCodes.add(student.getStudentCode()));
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> existingEmails.add(TextNormalizer.toLowerKey(account.getEmail())));
            accountsByPhone = groupAccountsByPhone(phones);
            studentRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.STUDENT.name())
                    .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_EXIST));
        }

        List<Account> newAccounts = new ArrayList<>();
        List<Student> newStudents = new ArrayList<>();
        List<StudentRowOutcome> outcomes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            StudentRowData row = rows.get(i);
            Map<StudentColumn, ErrorCode> errors = rowErrors.get(i);
            if (!errors.isEmpty()) {
                outcomes.add(StudentRowOutcome.rowError(errors, StudentColumn::getLabel));
                continue;
            }
            List<String> duplicatedFields = new ArrayList<>();
            if (existingCodes.contains(row.getStudentCode())) {
                duplicatedFields.add("Mã sinh viên");
            }
            if (existingEmails.contains(row.getEmail())) {
                duplicatedFields.add("Email");
            }
            if (StudentRowChecks.isPhoneTakenByOther(row.getPhone(), null, accountsByPhone)) {
                duplicatedFields.add("Số điện thoại");
            }
            if (!duplicatedFields.isEmpty()) {
                outcomes.add(StudentRowOutcome.duplicated(duplicatedFields));
                continue;
            }
            Student newStudent = newStudent(row, majorMap.get(TextNormalizer.toLowerKey(row.getMajor())), studentRole);
            newAccounts.add(newStudent.getAccount());
            newStudents.add(newStudent);
            outcomes.add(StudentRowOutcome.saved("Tạo tài khoản sinh viên thành công"));
        }

        if (!newAccounts.isEmpty()) {
            accountRepository.saveAll(newAccounts);
            studentRepository.saveAll(newStudents);
        }
        return outcomes;
    }

    // Tài khoản (đang hoạt động, role STUDENT) + hồ sơ sinh viên mới, chưa lưu
    private Student newStudent(StudentRowData row, Major major, Role studentRole) {
        Account newAccount = Account.builder()
                .email(row.getEmail())
                .firstName(row.getFirstName())
                .lastName(row.getLastName())
                .phone(row.getPhone())
                .status(true)
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
        return Student.builder()
                .studentCode(row.getStudentCode())
                .batch(row.getBatch())
                .className(row.getClassName())
                .major(major)
                .account(newAccount)
                .build();
    }

    // Phân loại toàn bộ các dòng trên bộ nhớ, cuối cùng mới lưu các dòng hợp lệ
    private List<StudentRowOutcome> processStudentRows(List<StudentRowData> rows) {
        // Query 1: phạm vi ngành của người import
        MajorScope scope = currentWriteScope();
        // Query 2: học kỳ hiện tại (không có thì chặn cả lô)
        Semester semester = targetSemester();
        // Query 3: danh mục ngành
        Map<String, Major> majorMap = StudentRowChecks.buildMajorMap(majorService.getAllMajorEntities());

        // Bước 1: Trống -> Định dạng/Danh mục -> Phạm vi ngành -> Trùng trong file
        List<Map<StudentColumn, ErrorCode>> rowErrors = rows.stream()
                .map(row -> StudentRowValidator.validate(row, majorMap))
                .toList();
        StudentRowChecks.markOutOfScope(rows, rowErrors, StudentColumn.MAJOR, StudentRowData::getMajor, majorMap, scope);
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.STUDENT_CODE, StudentRowData::getStudentCode,
                ErrorCode.STUDENT_CODE_DUPLICATED_IN_FILE);
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.EMAIL, StudentRowData::getEmail,
                ErrorCode.EMAIL_DUPLICATED_IN_FILE);
        StudentRowChecks.markDuplicates(rows, rowErrors, StudentColumn.PHONE, StudentRowData::getPhone,
                ErrorCode.PHONE_DUPLICATED_IN_FILE);

        Set<String> studentCodes = new HashSet<>();
        Set<String> emails = new HashSet<>();
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).isEmpty()) {
                studentCodes.add(rows.get(i).getStudentCode());
                emails.add(rows.get(i).getEmail());
                phones.add(rows.get(i).getPhone());
            }
        }

        // Bước 2: đối chiếu DB, chỉ query 1 lần cho cả file
        Map<String, Student> studentByCode = new HashMap<>();
        Map<String, Account> accountByEmail = new HashMap<>();
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        Map<Long, List<ThesisTopic>> topicsByStudent = Map.of();
        Role studentRole = null;
        if (!studentCodes.isEmpty()) {
            // Query 4, Query 5
            studentRepository.findAllByStudentCodeIn(studentCodes)
                    .forEach(student -> studentByCode.put(student.getStudentCode(), student));
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> accountByEmail.put(TextNormalizer.toLowerKey(account.getEmail()), account));
            // Query 6: tài khoản đang giữ các SĐT trong file
            accountsByPhone = groupAccountsByPhone(phones);
            // Query 7: đề tài ở mọi học kỳ của các sinh viên đã có
            topicsByStudent = thesisTopicService.getTopicsByStudentIds(
                    studentByCode.values().stream().map(Student::getId).toList());
            studentRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.STUDENT.name())
                    .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_EXIST));
        }

        PendingSaves pending = new PendingSaves(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        List<StudentRowOutcome> outcomes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            StudentRowData row = rows.get(i);
            Map<StudentColumn, ErrorCode> errors = rowErrors.get(i);
            if (!errors.isEmpty()) {
                outcomes.add(StudentRowOutcome.rowError(errors, StudentColumn::getLabel));
                continue;
            }
            Major major = majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
            outcomes.add(reconcileStudent(row, major,
                    studentByCode.get(row.getStudentCode()),
                    accountByEmail.get(row.getEmail()),
                    accountsByPhone, topicsByStudent, studentRole, semester, pending));
        }

        // Lưu sinh viên trước để đề tài mới tham chiếu được id sinh viên
        if (!pending.accounts().isEmpty()) {
            accountRepository.saveAll(pending.accounts());
            studentRepository.saveAll(pending.students());
        }
        thesisTopicService.saveAll(pending.topics());
        notifyEligibleStudents(pending.eligibleAccounts());
        return outcomes;
    }

    // Sinh viên vừa được thêm / khôi phục vào học kỳ: thông báo SSE (lưu cùng transaction) và gửi mail sau khi commit
    private void notifyEligibleStudents(List<Account> accounts) {
        if (accounts.isEmpty()) {
            return;
        }
        accounts.forEach(account -> notificationService.pushNotification(ELIGIBLE_NOTIFICATION, account));

        List<String> emails = accounts.stream().map(Account::getEmail).toList();
        String content = ELIGIBLE_MAIL_CONTENT;
        // Gửi mail ở luồng khác để API không phải chờ SendGrid; lỗi gửi mail không ảnh hưởng dữ liệu đã lưu
        Runnable sendMail = () -> CompletableFuture.runAsync(() -> {
            try {
                sendGridMailService.sendBulk(ELIGIBLE_MAIL_TITLE, content, emails);
            } catch (Exception e) {
                log.error("Gửi mail báo đủ điều kiện làm đồ án cho {} sinh viên thất bại: {}",
                        emails.size(), e.getMessage());
            }
        });
        // Chỉ gửi khi transaction commit thành công: rollback thì sinh viên không nhận mail "ma"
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

    // Đối chiếu 1 dòng với DB: hồ sơ sinh viên (TH1 mới / TH2-3 trùng / TH4 đã có) rồi đến đề tài trong học kỳ
    private StudentRowOutcome reconcileStudent(StudentRowData row, Major major, Student student, Account account,
                                        Map<String, List<Account>> accountsByPhone,
                                        Map<Long, List<ThesisTopic>> topicsByStudent, Role studentRole,
                                        Semester semester, PendingSaves pending) {
        // Sinh viên đã có được nhập lại: mã SV và email thuộc cùng 1 tài khoản, khớp thông tin bất biến -> TH4
        boolean sameStudent = student != null && account != null
                && student.getAccount().getId().equals(account.getId())
                && TextNormalizer.normalize(account.getFirstName()).equals(row.getFirstName())
                && TextNormalizer.normalize(account.getLastName()).equals(row.getLastName())
                && TextNormalizer.normalize(student.getBatch()).equalsIgnoreCase(row.getBatch())
                && student.getMajor().getId().equals(major.getId());

        if (!sameStudent) {
            // TH2, TH3: mã SV / email / SĐT trùng với tài khoản đã có -> báo đúng các trường bị trùng
            List<String> duplicatedFields = new ArrayList<>();
            if (student != null) {
                duplicatedFields.add("Mã sinh viên");
            }
            if (account != null) {
                duplicatedFields.add("Email");
            }
            if (StudentRowChecks.isPhoneTakenByOther(row.getPhone(), null, accountsByPhone)) {
                duplicatedFields.add("Số điện thoại");
            }
            if (!duplicatedFields.isEmpty()) {
                return StudentRowOutcome.duplicated(duplicatedFields);
            }

            // TH1: sinh viên hoàn toàn mới -> tạo tài khoản, hồ sơ và đề tài trong học kỳ
            Student newStudent = newStudent(row, major, studentRole);
            pending.accounts().add(newStudent.getAccount());
            pending.students().add(newStudent);
            pending.topics().add(StudentTopicRules.newTopic(newStudent, semester));
            pending.eligibleAccounts().add(newStudent.getAccount());
            return StudentRowOutcome.saved("Thêm sinh viên thành công");
        }

        // TH4: sinh viên đã có -> đối chiếu đề tài trong học kỳ trước, bị chặn / cảnh báo thì không cập nhật hồ sơ
        List<ThesisTopic> topics = topicsByStudent.getOrDefault(student.getId(), List.of());
        ThesisTopic topicInSemester = topics.stream()
                .filter(topic -> topic.getSemester().getId().equals(semester.getId()))
                .findFirst()
                .orElse(null);
        TopicAction topicAction;
        if (topicInSemester != null) {
            if (topicInSemester.getStatus() == TopicStatus.COMPLETED) {
                return StudentRowOutcome.warning(ErrorCode.STUDENT_THESIS_COMPLETED_IN_SEMESTER);
            }
            // Bị đình chỉ / đã hủy trong cùng kỳ -> khôi phục; còn lại đang làm trong kỳ -> giữ nguyên
            topicAction = StudentTopicRules.isStopped(topicInSemester) ? TopicAction.RESTORE : TopicAction.KEEP;
        } else if (topics.stream().anyMatch(topic -> topic.getStatus() == TopicStatus.COMPLETED)) {
            return StudentRowOutcome.error(ErrorCode.STUDENT_THESIS_ALREADY_COMPLETED);
        } else if (topics.stream().anyMatch(topic -> !StudentTopicRules.isStopped(topic))) {
            return StudentRowOutcome.error(ErrorCode.STUDENT_THESIS_IN_OTHER_SEMESTER);
        } else {
            // Chưa từng làm, hoặc các kỳ trước đều bị đình chỉ / hủy -> làm lại từ Giai đoạn 1 ở kỳ này
            topicAction = TopicAction.CREATE;
        }

        // Thông tin được phép thay đổi khi nhập lại
        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(student.getClassName()).equalsIgnoreCase(row.getClassName())) {
            changedFields.add("Lớp");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(row.getPhone())) {
            changedFields.add("Số điện thoại");
        }

        // Đã có trong kỳ và không đổi gì thì cảnh báo
        if (topicAction == TopicAction.KEEP && changedFields.isEmpty()) {
            return StudentRowOutcome.warning(ErrorCode.STUDENT_NO_CHANGE);
        }
        // SĐT sắp ghi vào tài khoản không được thuộc tài khoản khác
        if (!changedFields.isEmpty() && StudentRowChecks.isPhoneTakenByOther(row.getPhone(), account, accountsByPhone)) {
            return StudentRowOutcome.duplicated(List.of("Số điện thoại"));
        }

        // Được thêm lại / khôi phục trong kỳ -> mở khóa tài khoản đã bị khóa khi xóa khỏi kỳ (deleteStudent)
        boolean unlock = topicAction != TopicAction.KEEP && !Boolean.TRUE.equals(account.getStatus());
        if (!changedFields.isEmpty() || unlock) {
            account.setPhone(row.getPhone());
            if (unlock) {
                account.setStatus(true);
            }
            student.setClassName(row.getClassName());
            pending.accounts().add(account);
            pending.students().add(student);
        }
        if (topicAction == TopicAction.CREATE) {
            pending.topics().add(StudentTopicRules.newTopic(student, semester));
        } else if (topicAction == TopicAction.RESTORE) {
            // Giữ nguyên giai đoạn, GVHD, đề tài: sinh viên làm tiếp đúng chỗ đang dở
            topicInSemester.setStatus(TopicStatus.IN_PROGRESS);
            topicInSemester.setDisqualificationReason(null);
            pending.topics().add(topicInSemester);
        }
        // Được thêm mới / khôi phục vào học kỳ thì báo sinh viên; chỉ cập nhật Lớp, SĐT (KEEP) thì không
        if (topicAction != TopicAction.KEEP) {
            pending.eligibleAccounts().add(account);
        }
        return StudentRowOutcome.saved(StudentTopicRules.savedMessage(topicAction, changedFields));
    }

    // Sinh viên luôn được thêm vào học kỳ hiện tại (BE tự xác định, FE không gửi học kỳ)
    private Semester targetSemester() {
        Semester semester = semesterService.findCurrentSemesterEntity()
                .orElseThrow(() -> new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND));
        // Tính theo ngày hiện tại thay vì cột status (cột chỉ được cập nhật khi đồng bộ học kỳ)
        if (semester.calculateStatus() == SemesterStatus.COMPLETED) {
            throw new AppException(ErrorCode.SEMESTER_ALREADY_COMPLETED);
        }
        return semester;
    }

    // Key là SĐT đã chuẩn hóa. Dùng List vì dữ liệu cũ (trước khi có luật này) có thể đã trùng SĐT giữa nhiều tài khoản
    private Map<String, List<Account>> groupAccountsByPhone(Set<String> phones) {
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        accountRepository.findAllByPhoneIn(phones).forEach(account -> accountsByPhone
                .computeIfAbsent(TextNormalizer.normalize(account.getPhone()), key -> new ArrayList<>())
                .add(account));
        return accountsByPhone;
    }

    // Trưởng ngành đã bị gỡ khỏi ngành (scope rỗng): chặn cả lô, không truy vấn thêm
    private MajorScope currentWriteScope() {
        MajorScope scope = majorScopeResolver.current();
        if (scope.isEmpty()) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
        return scope;
    }

    // Các bản ghi gom lại để lưu 1 lần cuối lô
    // eligibleAccounts: tài khoản sinh viên vừa được thêm / khôi phục vào học kỳ, cần gửi thông báo và mail
    private record PendingSaves(List<Account> accounts, List<Student> students, List<ThesisTopic> topics,
                                List<Account> eligibleAccounts) {
    }
}
