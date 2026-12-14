package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class StudentServiceImplTest {

    private static final List<String> EXCEL_HEADERS = List.of(
            "Mã sinh viên", "Họ", "Tên", "Email", "Số điện thoại", "Khóa", "Lớp", "Ngành");
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Mock
    private StudentRepository studentRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private MajorService majorService;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private MajorScopeResolver majorScopeResolver;
    @Mock
    private SemesterService semesterService;
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private StudentServiceImpl studentService;

    private Major majorKtpm;
    private Major majorCntt;
    private Semester ongoingSemester;
    private Semester completedSemester;
    private Semester otherSemester;
    private Role studentRole;

    @BeforeEach
    void setUp() {
        majorKtpm = Major.builder()
                .id(1L)
                .publicId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .code("KTPM")
                .name("Kỹ thuật phần mềm")
                .build();
        majorCntt = Major.builder()
                .id(2L)
                .publicId(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .code("CNTT")
                .name("Công nghệ thông tin")
                .build();

        LocalDate today = LocalDate.now();
        ongoingSemester = Semester.builder()
                .id(10L)
                .publicId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"))
                .name("Học kỳ 1 năm học 2025-2026")
                .startDate(today.minusMonths(1))
                .endDate(today.plusMonths(3))
                .build();
        completedSemester = Semester.builder()
                .id(11L)
                .publicId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"))
                .name("Học kỳ 2 năm học 2024-2025")
                .startDate(today.minusMonths(6))
                .endDate(today.minusDays(1))
                .build();
        otherSemester = Semester.builder()
                .id(12L)
                .publicId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"))
                .name("Học kỳ 2 năm học 2025-2026")
                .startDate(today.plusMonths(4))
                .endDate(today.plusMonths(8))
                .build();

        studentRole = new Role();
        studentRole.setName("STUDENT");
    }

    // ===== getAllStudents =====

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức, batch K64, majoring in Kỹ thuật phần mềm, has confirmed the thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  Lê   Trung Đức \"\n" +
                    "batch = \" k64 \"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = \"STAGE_2_TOPIC_CONFIRMED\"\n" +
                    "pageable = page 0, size 15, sorted by name in ascending order",
            returns = "The returned list contains 1 student named \"Lê Trung Đức\". The first page is displayed with 15 records per page, sorted by First Name and Last Name in ascending order")
    void UTC001_getAllStudents_validFiltersAndSort_returnMatchingStudents() {
        StudentResponse student = StudentResponse.builder()
                .publicId(UUID.randomUUID())
                .studentCode("2251172345")
                .name("Lê Trung Đức")
                .className("64KTPM1")
                .batch("K64")
                .majorName("Kỹ thuật phần mềm")
                .status("STAGE_2_TOPIC_CONFIRMED")
                .statusLabel("Đã chốt tên đề tài")
                .accountStatus(true)
                .build();
        Pageable inputPageable = PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "name"));
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), eq("Lê Trung Đức"), eq("K64"),
                eq(majorKtpm.getPublicId()), eq(ThesisStage.STAGE_2_TOPIC_CONFIRMED), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(student)));

        Page<StudentResponse> result = studentService.getAllStudents(
                ongoingSemester.getPublicId(), "  Lê   Trung Đức ", " k64 ",
                majorKtpm.getPublicId(), "STAGE_2_TOPIC_CONFIRMED", inputPageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Lê Trung Đức");
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), eq("Lê Trung Đức"), eq("K64"),
                eq(majorKtpm.getPublicId()), eq(ThesisStage.STAGE_2_TOPIC_CONFIRMED), isNull(),
                pageableCaptor.capture());
        Pageable actualPageable = pageableCaptor.getValue();
        assertThat(actualPageable.getPageNumber()).isEqualTo(0);
        assertThat(actualPageable.getPageSize()).isEqualTo(15);
        assertThat(actualPageable.getSort().toList()).containsExactly(
                Sort.Order.asc("a.lastName"),
                Sort.Order.asc("a.firstName"),
                Sort.Order.desc("t.id"));
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllStudents", type = Type.NORMAL,
            precondition = "The current semester is Học kỳ 1 năm học 2025-2026 and it has 1 student whose thesis is disqualified",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"DISQUALIFIED\"\n" +
                    "pageable = page 0, size 10",
            returns = "The current semester is used automatically; the list is filtered by disqualified status and contains 1 student, 10 records per page, most recently added students first")
    void UTC002_getAllStudents_nullSemesterWithDisqualifiedFilter_useCurrentSemester() {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172346")
                .name("Nguyễn Minh Anh")
                .status("DISQUALIFIED")
                .accountStatus(true)
                .build();
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(ongoingSemester));
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), eq(TopicStatus.DISQUALIFIED), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(student)));

        Page<StudentResponse> result = studentService.getAllStudents(
                null, null, null, null, "DISQUALIFIED", PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getStudentCode()).isEqualTo("2251172346");
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), eq(TopicStatus.DISQUALIFIED), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageableCaptor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("t.id"));
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllStudents", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026 there is 1 student whose thesis has been cancelled",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"cancelled\"\n" +
                    "pageable = page 0, size 20",
            returns = "The list is filtered by cancelled status and contains 1 student, 20 records per page")
    void UTC003_getAllStudents_cancelledStatus_filterByTopicStatus() {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172347")
                .name("Trần Quốc Bảo")
                .status("CANCELLED")
                .accountStatus(true)
                .build();
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), eq(TopicStatus.CANCELLED), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(student)));

        Page<StudentResponse> result = studentService.getAllStudents(
                ongoingSemester.getPublicId(), null, null, null, "cancelled", PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getStatus()).isEqualTo("CANCELLED");
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), eq(TopicStatus.CANCELLED), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "The system has no current semester",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 15",
            returns = "The returned list is empty and keeps the first-page setting of 15 records per page")
    void UTC004_getAllStudents_noCurrentSemester_returnEmptyPage() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        Page<StudentResponse> result = studentService.getAllStudents(
                null, null, null, null, null, PageRequest.of(0, 15));

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getPageable().getPageNumber()).isEqualTo(0);
        assertThat(result.getPageable().getPageSize()).isEqualTo(15);
        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 has no students yet",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"   \"\n" +
                    "batch = \"\"\n" +
                    "majorId = null\n" +
                    "status = \"  \"\n" +
                    "pageable = page 0, size 15",
            returns = "No filtering by keyword, batch or status (values containing only spaces are treated as empty). The list is empty; the first page is displayed with 15 records per page, most recently added students first")
    void UTC005_getAllStudents_blankFilters_treatAsNullAndUseDefaultSort() {
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), isNull(), any(Pageable.class)))
                .willReturn(Page.empty());

        Page<StudentResponse> result = studentService.getAllStudents(
                ongoingSemester.getPublicId(), "   ", "", null, "  ", PageRequest.of(0, 15));

        assertThat(result.getContent()).isEmpty();
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), isNull(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(15);
        assertThat(pageableCaptor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("t.id"));
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC006", method = "getAllStudents", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"INVALID_STATUS\"\n" +
                    "pageable = page 0, size 15",
            exception = "Trạng thái lọc không hợp lệ")
    void UTC006_getAllStudents_invalidStatusFilter_throwAppException() {
        assertThatThrownBy(() -> studentService.getAllStudents(
                ongoingSemester.getPublicId(), null, null, null, "INVALID_STATUS", PageRequest.of(0, 15)))
                .isInstanceOf(AppException.class)
                .hasMessage("Trạng thái lọc không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_STATUS_FILTER_INVALID);
        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
    }

    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC007", method = "getAllStudents", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 15, sorted by email in ascending order",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC007_getAllStudents_invalidSortField_throwAppException() {
        Pageable invalidSortPageable = PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "email"));

        assertThatThrownBy(() -> studentService.getAllStudents(
                ongoingSemester.getPublicId(), null, null, null, null, invalidSortPageable))
                .isInstanceOf(AppException.class)
                .hasMessage("Trường sắp xếp không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
    }

    // ===== exportStudents =====

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC008", method = "exportStudents", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026 there is 1 student Lê Trung Đức, student code 2251172345, with an active account",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  Lê Trung \"\n" +
                    "batch = \"k64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = \"STAGE_1_REGISTERING_ADVISOR\"\n" +
                    "sort = sorted by studentCode in ascending order",
            returns = "An Excel file with sheet \"Danh sách sinh viên\" is exported, containing the header row and 1 data row for student \"2251172345\" with status \"Đang hoạt động\", sorted by student code in ascending order")
    void UTC008_exportStudents_validFiltersAndData_returnExcelWithRows() throws IOException {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172345")
                .name("Lê Trung Đức")
                .className("64KTPM1")
                .batch("K64")
                .majorName("Kỹ thuật phần mềm")
                .statusLabel("Chưa đăng ký GVHD")
                .accountStatus(true)
                .build();
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), eq("Lê Trung"), eq("K64"),
                eq(majorKtpm.getPublicId()), eq(ThesisStage.STAGE_1_REGISTERING_ADVISOR), isNull(),
                any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(student)));

        byte[] excelBytes = studentService.exportStudents(
                ongoingSemester.getPublicId(), "  Lê Trung ", "k64",
                majorKtpm.getPublicId(), "STAGE_1_REGISTERING_ADVISOR",
                Sort.by(Sort.Direction.ASC, "studentCode"));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), eq("Lê Trung"), eq("K64"),
                eq(majorKtpm.getPublicId()), eq(ThesisStage.STAGE_1_REGISTERING_ADVISOR), isNull(),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().isUnpaged()).isTrue();
        assertThat(pageableCaptor.getValue().getSort().toList()).containsExactly(
                Sort.Order.asc("s.studentCode"), Sort.Order.desc("t.id"));

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            Sheet sheet = wb.getSheet("Danh sách sinh viên");
            assertThat(sheet).isNotNull();
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Mã sinh viên");
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("2251172345");
            assertThat(sheet.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Lê Trung Đức");
            assertThat(sheet.getRow(1).getCell(10).getStringCellValue()).isEqualTo("Đang hoạt động");
        }
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC009", method = "exportStudents", type = Type.NORMAL,
            precondition = "The current semester is Học kỳ 1 năm học 2025-2026 and it has 1 student whose account is locked",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = unsorted",
            returns = "The current semester and the default order are used; the exported Excel file has 1 student row with status \"Bị khóa\"")
    void UTC009_exportStudents_nullSemesterUnsorted_useCurrentSemesterAndDefaultSort() throws IOException {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172346")
                .name("Phạm Minh Hải")
                .accountStatus(false)
                .build();
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(ongoingSemester));
        given(studentRepository.findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(student)));

        byte[] excelBytes = studentService.exportStudents(null, null, null, null, null, Sort.unsorted());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(
                eq(ongoingSemester.getPublicId()), isNull(), isNull(), isNull(),
                isNull(), isNull(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().isUnpaged()).isTrue();
        assertThat(pageableCaptor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("t.id"));

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            Sheet sheet = wb.getSheet("Danh sách sinh viên");
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            assertThat(sheet.getRow(1).getCell(10).getStringCellValue()).isEqualTo("Bị khóa");
        }
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC010", method = "exportStudents", type = Type.BOUNDARY,
            precondition = "The system has no current semester",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = unsorted",
            returns = "An Excel file with sheet \"Danh sách sinh viên\" is exported containing only the header row, with no student data rows")
    void UTC010_exportStudents_noCurrentSemester_returnHeaderOnlyExcel() throws IOException {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        byte[] excelBytes = studentService.exportStudents(null, null, null, null, null, Sort.unsorted());

        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            Sheet sheet = wb.getSheet("Danh sách sinh viên");
            assertThat(sheet).isNotNull();
            assertThat(sheet.getLastRowNum()).isEqualTo(0);
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Mã sinh viên");
        }
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC011", method = "exportStudents", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = \"SAI_TRANG_THAI\"\n" +
                    "sort = unsorted",
            exception = "Trạng thái lọc không hợp lệ")
    void UTC011_exportStudents_invalidStatus_throwAppException() {
        assertThatThrownBy(() -> studentService.exportStudents(
                ongoingSemester.getPublicId(), null, null, null, "SAI_TRANG_THAI", Sort.unsorted()))
                .isInstanceOf(AppException.class)
                .hasMessage("Trạng thái lọc không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_STATUS_FILTER_INVALID);
        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
    }

    // exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC012", method = "exportStudents", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = sorted by email in ascending order",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC012_exportStudents_invalidSortField_throwAppException() {
        assertThatThrownBy(() -> studentService.exportStudents(
                ongoingSemester.getPublicId(), null, null, null, null, Sort.by(Sort.Direction.ASC, "email")))
                .isInstanceOf(AppException.class)
                .hasMessage("Trường sắp xếp không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        verify(studentRepository, never()).findAllStudents(any(), any(), any(), any(), any(), any(), any());
    }

    // ===== getStudentDetail =====

    // getStudentDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "getStudentDetail", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already exists in the system",
            input = "publicId = student Lê Trung Đức",
            returns = "The detailed information of student Lê Trung Đức is returned (student code, full name, email, phone number, major, class, batch)")
    void UTC013_getStudentDetail_existingStudent_returnDetail() {
        UUID studentPublicId = UUID.randomUUID();
        StudentDetailResponse detail = StudentDetailResponse.builder()
                .publicId(studentPublicId)
                .studentCode("2251172345")
                .name("Lê Trung Đức")
                .email("duc.lt@gmail.com")
                .phone("0912345678")
                .majorName("Kỹ thuật phần mềm")
                .className("64KTPM1")
                .batch("K64")
                .accountStatus(true)
                .build();
        given(studentRepository.findStudentDetail(eq(studentPublicId))).willReturn(Optional.of(detail));

        StudentDetailResponse result = studentService.getStudentDetail(studentPublicId.toString());

        assertThat(result).isSameAs(detail);
        verify(studentRepository).findStudentDetail(eq(studentPublicId));
    }

    // getStudentDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "getStudentDetail", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Sinh viên không tồn tại")
    void UTC014_getStudentDetail_invalidUuid_throwAppException() {
        assertThatThrownBy(() -> studentService.getStudentDetail("abc"))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(studentRepository, never()).findStudentDetail(any());
    }

    // getStudentDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "getStudentDetail", type = Type.ABNORMAL,
            precondition = "No student matches the requested identifier",
            input = "publicId = non-existent student identifier",
            exception = "Sinh viên không tồn tại")
    void UTC015_getStudentDetail_notFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(studentRepository.findStudentDetail(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.getStudentDetail(missingId.toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(studentRepository).findStudentDetail(eq(missingId));
    }

    // ===== importStudents =====

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC016", method = "importStudents", type = Type.NORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing; the catalog contains the major Kỹ thuật phần mềm (code KTPM); the system has the Sinh viên role; student 2251172345 does not exist yet",
            input = "file = .xlsx file with 1 new student row: student code \"2251172345\", first name \"Lê Trung\", last name \"Đức\", email \"DUC.LT@gmail.com\", phone \"0912345678\", batch \"k64\", class \"64KTPM1\", major \"KTPM\"",
            returns = "1/1 row imported successfully (0 warnings, 0 errors); a new active account with the Sinh viên role, a student profile in the major Kỹ thuật phần mềm and a Stage 1 thesis topic in the current semester are created",
            log = "Thêm sinh viên thành công")
    void UTC016_importStudents_validNewStudent_createAccountStudentAndTopic() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "DUC.LT@gmail.com", "0912345678", "k64", "64KTPM1", "KTPM")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of()))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(1);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults()).hasSize(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm sinh viên thành công");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Account>> accountsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ThesisTopic>> topicsCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accountsCaptor.capture());
        verify(studentRepository).saveAll(studentsCaptor.capture());
        verify(thesisTopicService).saveAll(topicsCaptor.capture());

        Account savedAccount = accountsCaptor.getValue().get(0);
        assertThat(savedAccount.getEmail()).isEqualTo("duc.lt@gmail.com");
        assertThat(savedAccount.getFirstName()).isEqualTo("Lê Trung");
        assertThat(savedAccount.getLastName()).isEqualTo("Đức");
        assertThat(savedAccount.getPhone()).isEqualTo("0912345678");
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(studentRole);

        Student savedStudent = studentsCaptor.getValue().get(0);
        assertThat(savedStudent.getStudentCode()).isEqualTo("2251172345");
        assertThat(savedStudent.getBatch()).isEqualTo("K64");
        assertThat(savedStudent.getClassName()).isEqualTo("64KTPM1");
        assertThat(savedStudent.getMajor()).isSameAs(majorKtpm);

        ThesisTopic savedTopic = topicsCaptor.getValue().get(0);
        assertThat(savedTopic.getStudent()).isSameAs(savedStudent);
        assertThat(savedTopic.getSemester()).isSameAs(ongoingSemester);
        assertThat(savedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(savedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC017", method = "importStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345) already exists with a locked account, and the thesis topic from a previous semester was cancelled; the current semester is ongoing and the major Kỹ thuật phần mềm is within the operator's scope",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with the new class \"64KTPM2\" and the new phone number \"0988888888\"",
            returns = "1/1 row imported successfully; the account is unlocked, class \"64KTPM2\" and phone number \"0988888888\" are updated, and a new thesis topic is created in the current semester",
            log = "Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp, Số điện thoại")
    void UTC017_importStudents_existingStoppedInPreviousSemester_unlockUpdateAndCreateTopic() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", false);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic cancelledOldTopic = ThesisTopic.builder()
                .id(300L).student(student).semester(completedSemester).status(TopicStatus.CANCELLED).build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0988888888", "K64", "64KTPM2", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0988888888")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(cancelledOldTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp, Số điện thoại");
        assertThat(account.getStatus()).isTrue();
        assertThat(account.getPhone()).isEqualTo("0988888888");
        assertThat(student.getClassName()).isEqualTo("64KTPM2");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ThesisTopic>> topicsCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(eq(List.of(account)));
        verify(studentRepository).saveAll(eq(List.of(student)));
        verify(thesisTopicService).saveAll(topicsCaptor.capture());
        assertThat(topicsCaptor.getValue()).hasSize(1);
        assertThat(topicsCaptor.getValue().get(0).getSemester()).isSameAs(ongoingSemester);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC018", method = "importStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345) has a disqualified thesis topic in Học kỳ 1 năm học 2025-2026 and the account is locked",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with the same class and phone number",
            returns = "1/1 row imported successfully; the thesis topic is restored to in progress, the disqualification reason is cleared and the account is unlocked",
            log = "Đã khôi phục đồ án của sinh viên trong học kỳ")
    void UTC018_importStudents_disqualifiedInCurrentSemester_restoreTopicAndUnlock() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", false);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic disqualifiedTopic = ThesisTopic.builder()
                .id(301L)
                .student(student)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.DISQUALIFIED)
                .disqualificationReason("Không nộp đề cương đúng hạn")
                .build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(disqualifiedTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Đã khôi phục đồ án của sinh viên trong học kỳ");
        assertThat(disqualifiedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(disqualifiedTopic.getDisqualificationReason()).isNull();
        assertThat(account.getStatus()).isTrue();
        verify(accountRepository).saveAll(eq(List.of(account)));
        verify(studentRepository).saveAll(eq(List.of(student)));
        verify(thesisTopicService).saveAll(eq(List.of(disqualifiedTopic)));
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC019", method = "importStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345) is working on the thesis in Học kỳ 1 năm học 2025-2026",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with the class changed to \"64KTPM2\" and the phone number changed to \"0977777777\"",
            returns = "1/1 row imported successfully; the new class and phone number are updated and the ongoing thesis topic is kept",
            log = "Đã cập nhật: Lớp, Số điện thoại")
    void UTC019_importStudents_existingInCurrentSemesterChangedClassAndPhone_updateProfileKeepTopic() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeTopic = ThesisTopic.builder()
                .id(302L).student(student).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0977777777", "K64", "64KTPM2", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0977777777")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Đã cập nhật: Lớp, Số điện thoại");
        assertThat(student.getClassName()).isEqualTo("64KTPM2");
        assertThat(account.getPhone()).isEqualTo("0977777777");
        verify(accountRepository).saveAll(eq(List.of(account)));
        verify(studentRepository).saveAll(eq(List.of(student)));
        verify(thesisTopicService).saveAll(eq(List.of()));
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC020", method = "importStudents", type = Type.NORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; student 2251172346 is already in the current semester; student 2251172345 does not exist yet",
            input = "file = .xlsx file with 4 rows: row 2 new valid student 2251172345; row 3 student 2251172346 with unchanged information; row 4 email \"an.nv@tlu.edu.vn\" with a wrong domain; row 5 major Công nghệ thông tin outside the operator's scope",
            returns = "All 4 rows are processed: 1 success, 1 warning, 2 errors; only the 1 valid new student is saved",
            log = "Row 2: \"Thêm sinh viên thành công\"; Row 3: \"Sinh viên đã có trong học kỳ, thông tin không thay đổi\"; Row 4: \"Email sinh viên phải có đuôi @gmail.com\"; Row 5: \"Bạn không có quyền thao tác trên ngành này\"")
    void UTC020_importStudents_mixedRows_saveValidOnlyAndReportAllStatuses() throws IOException {
        Account existingAccount = buildAccount(101L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345679", true);
        Student existingStudent = buildStudent(201L, "2251172346", "K64", "64KTPM1", majorKtpm, existingAccount);
        ThesisTopic existingTopic = ThesisTopic.builder()
                .id(303L).student(existingStudent).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Nguyễn Văn", "An", "an.nv@gmail.com", "0912345678", "K64", "64KTPM1", "Kỹ thuật phần mềm"),
                List.of("2251172346", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345679", "K64", "64KTPM1", "Kỹ thuật phần mềm"),
                List.of("2251172347", "Trần Minh", "Bình", "an.nv@tlu.edu.vn", "0912345670", "K64", "64KTPM1", "Kỹ thuật phần mềm"),
                List.of("2251172348", "Phạm Gia", "Huy", "huy.pg@gmail.com", "0912345671", "K64", "64CNTT1", "Công nghệ thông tin")));

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345", "2251172346"))))
                .willReturn(List.of(existingStudent));
        given(accountRepository.findAllByEmailIn(eq(Set.of("an.nv@gmail.com", "duc.lt@gmail.com"))))
                .willReturn(List.of(existingAccount));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678", "0912345679"))))
                .willReturn(List.of(existingAccount));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(201L))))
                .willReturn(Map.of(201L, List.of(existingTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(4);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isEqualTo(1);
        assertThat(response.getErrorCount()).isEqualTo(2);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm sinh viên thành công");
        assertThat(response.getRowResults().get(1).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(response.getRowResults().get(1).getMessage())
                .isEqualTo("Sinh viên đã có trong học kỳ, thông tin không thay đổi");
        assertThat(response.getRowResults().get(2).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(2).getMessage())
                .isEqualTo("Email sinh viên phải có đuôi @gmail.com");
        assertThat(response.getRowResults().get(3).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(3).getMessage())
                .isEqualTo("Bạn không có quyền thao tác trên ngành này");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Account>> accountsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentsCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ThesisTopic>> topicsCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accountsCaptor.capture());
        verify(studentRepository).saveAll(studentsCaptor.capture());
        verify(thesisTopicService).saveAll(topicsCaptor.capture());
        assertThat(accountsCaptor.getValue()).hasSize(1);
        assertThat(studentsCaptor.getValue()).hasSize(1);
        assertThat(studentsCaptor.getValue().get(0).getStudentCode()).isEqualTo("2251172345");
        assertThat(topicsCaptor.getValue()).hasSize(1);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC021", method = "importStudents", type = Type.BOUNDARY,
            precondition = "The operator has access to all majors; Học kỳ 1 năm học 2025-2026 is ongoing; student 2251172345 does not exist yet",
            input = "file = .xlsx file with 1 completely blank row between the header row and the valid row of student 2251172345",
            returns = "The blank row is skipped; only the 1 valid data row is processed and saved successfully (displayed row number is 3)",
            log = "Thêm sinh viên thành công")
    void UTC021_importStudents_fileWithBlankGhostRow_skipBlankRow() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of(" ", "", "", "", "", "", "", ""),
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.allMajors(), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of()))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(1);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getRowNumber()).isEqualTo(3);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm sinh viên thành công");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentCaptor = ArgumentCaptor.forClass(List.class);
        verify(studentRepository).saveAll(studentCaptor.capture());
        assertThat(studentCaptor.getValue()).hasSize(1);
        assertThat(studentCaptor.getValue().get(0).getStudentCode()).isEqualTo("2251172345");
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC022", method = "importStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345, class 64KTPM1) is working on the thesis in Học kỳ 1 năm học 2025-2026",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with class \"64ktpm1\" (only upper/lower case differs) and all other information unchanged",
            returns = "No changes are saved; 1 warning, 0 successes and 0 errors are returned",
            log = "Sinh viên đã có trong học kỳ, thông tin không thay đổi")
    void UTC022_importStudents_existingInCurrentSemesterNoChange_returnWarning() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeTopic = ThesisTopic.builder()
                .id(304L).student(student).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64ktpm1", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getWarningCount()).isEqualTo(1);
        assertThat(response.getSuccessCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Sinh viên đã có trong học kỳ, thông tin không thay đổi");
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
        verify(thesisTopicService).saveAll(eq(List.of()));
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC023", method = "importStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345) has completed the thesis in Học kỳ 1 năm học 2025-2026",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with the class changed to \"64KTPM2\" and the phone number changed to \"0988888888\"",
            returns = "The profile is not updated; the row is returned as 1 warning",
            log = "Sinh viên đã hoàn thành đồ án trong học kỳ này")
    void UTC023_importStudents_completedInCurrentSemester_returnWarning() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic completedInCurrent = ThesisTopic.builder()
                .id(305L).student(student).semester(ongoingSemester).status(TopicStatus.COMPLETED).build();

        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0988888888", "K64", "64KTPM2", "Kỹ thuật phần mềm")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0988888888")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(completedInCurrent)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getWarningCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Sinh viên đã hoàn thành đồ án trong học kỳ này");
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC024", method = "importStudents", type = Type.ABNORMAL,
            input = "file = empty file (0 bytes)",
            exception = "File import không được để trống")
    void UTC024_importStudents_emptyFile_throwAppException() {
        MultipartFile emptyFile = new MockMultipartFile("file", "students.xlsx", XLSX_CONTENT_TYPE, new byte[0]);

        assertThatThrownBy(() -> studentService.importStudents(emptyFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File import không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_EMPTY);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC025", method = "importStudents", type = Type.ABNORMAL,
            input = "file = file \"students.docx\" (not in .xlsx format)",
            exception = "File import phải có định dạng .xlsx")
    void UTC025_importStudents_invalidExtension_throwAppException() {
        MultipartFile wrongExt = new MockMultipartFile("file", "students.docx", "application/octet-stream", "abc".getBytes());

        assertThatThrownBy(() -> studentService.importStudents(wrongExt))
                .isInstanceOf(AppException.class)
                .hasMessage("File import phải có định dạng .xlsx")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_INVALID_FORMAT);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC026", method = "importStudents", type = Type.ABNORMAL,
            input = "file = .xlsx file whose header row does not match the template",
            exception = "Dòng tiêu đề không đúng với file mẫu")
    void UTC026_importStudents_invalidHeader_throwAppException() throws IOException {
        MultipartFile badHeader = buildExcelWithHeaders(
                List.of("MSSV", "Họ", "Tên", "Email", "SĐT", "Khóa", "Lớp", "Ngành"),
                List.of(List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));

        assertThatThrownBy(() -> studentService.importStudents(badHeader))
                .isInstanceOf(AppException.class)
                .hasMessage("Dòng tiêu đề không đúng với file mẫu")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_HEADER_INVALID);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC027", method = "importStudents", type = Type.ABNORMAL,
            input = "file = .xlsx file with a correct header row but a merged cell in the data area",
            exception = "File import không được chứa ô bị gộp")
    void UTC027_importStudents_mergedCells_throwAppException() throws IOException {
        MultipartFile mergedFile;
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            writeRowCells(sheet.createRow(0), EXCEL_HEADERS);
            writeRowCells(sheet.createRow(1),
                    List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM"));
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 1));
            wb.write(out);
            mergedFile = new MockMultipartFile("file", "students.xlsx", XLSX_CONTENT_TYPE, out.toByteArray());
        }

        assertThatThrownBy(() -> studentService.importStudents(mergedFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File import không được chứa ô bị gộp")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_MERGED_CELLS);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC028", method = "importStudents", type = Type.ABNORMAL,
            input = "file = .xlsx file containing only the header row and no data rows",
            exception = "File import không có dòng dữ liệu nào")
    void UTC028_importStudents_headerOnlyNoData_throwAppException() throws IOException {
        MultipartFile noDataFile = buildStudentExcel(List.of());

        assertThatThrownBy(() -> studentService.importStudents(noDataFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File import không có dòng dữ liệu nào")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_NO_DATA);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC029", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The operator has been removed from all managed majors",
            input = "file = .xlsx file with 1 valid row for student 2251172345",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC029_importStudents_emptyMajorScope_throwAppException() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertThatThrownBy(() -> studentService.importStudents(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(semesterService, never()).findCurrentSemesterEntity();
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC030", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm but the system has no current semester",
            input = "file = .xlsx file with 1 valid row for student 2251172345",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC030_importStudents_noCurrentSemester_throwAppException() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.importStudents(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC031", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The current semester has passed its end date",
            input = "file = .xlsx file with 1 valid row for student 2251172345",
            exception = "Học kỳ đã kết thúc, không thể thêm sinh viên")
    void UTC031_importStudents_currentSemesterCompleted_throwAppException() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(completedSemester));

        assertThatThrownBy(() -> studentService.importStudents(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ đã kết thúc, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_ALREADY_COMPLETED);
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC032", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing",
            input = "file = .xlsx file with 2 rows having the same student code \"2251172345\"",
            returns = "No student is saved; both rows are reported as errors (0 successes, 2 errors)",
            log = "Mã sinh viên bị trùng với dòng khác trong file")
    void UTC032_importStudents_duplicateStudentCodeInFile_markBothRowsError() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM"),
                List.of("2251172345", "Nguyễn Văn", "An", "an.nv@gmail.com", "0912345679", "K64", "64KTPM1", "KTPM")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(2);
        assertThat(response.getRowResults())
                .allSatisfy(row -> {
                    assertThat(row.getStatus()).isEqualTo(RowImportStatus.ERROR);
                    assertThat(row.getMessage()).isEqualTo("Mã sinh viên bị trùng với dòng khác trong file");
                });
        verify(studentRepository, never()).findAllByStudentCodeIn(any());
        verify(accountRepository, never()).saveAll(any());
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC033", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing",
            input = "file = .xlsx file with 1 row that has both an invalid Email \"duc@tlu.edu.vn\" and an invalid Số điện thoại \"12345\"",
            returns = "No student is saved; the row is reported as 1 error with a combined message listing the invalid fields",
            log = "Email và Số điện thoại không hợp lệ, vui lòng kiểm tra lại")
    void UTC033_importStudents_multipleInvalidFieldsInRow_returnCombinedErrorMessage() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc@tlu.edu.vn", "12345", "K64", "64KTPM1", "KTPM")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Email và Số điện thoại không hợp lệ, vui lòng kiểm tra lại");
        verify(accountRepository, never()).saveAll(any());
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC034", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The system already has student Lê Trung Đức with student code 2251172345 and email duc.lt@gmail.com",
            input = "file = .xlsx file with 1 row having the same student code \"2251172345\" and email \"duc.lt@gmail.com\" but a different first name \"Nguyễn Văn\"",
            returns = "The student is not saved; the row reports that the Mã sinh viên and Email duplicate an existing account",
            log = "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC034_importStudents_sameCodeAndEmailDifferentName_reportDuplicatedFields() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Nguyễn Văn", "Đức", "duc.lt@gmail.com", "0999999999", "K64", "64KTPM1", "KTPM")));

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0999999999")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L)))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC035", method = "importStudents", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức (2251172345) completed the thesis in a previous semester",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 into the current semester",
            returns = "The student is not added to the new semester; the row reports an error that the thesis was already completed in a previous semester",
            log = "Sinh viên đã hoàn thành đồ án ở học kỳ trước, không thể thêm vào học kỳ mới")
    void UTC035_importStudents_completedInPreviousSemester_reportRowError() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic completedOldTopic = ThesisTopic.builder()
                .id(306L).student(student).semester(completedSemester).status(TopicStatus.COMPLETED).build();
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(completedOldTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Sinh viên đã hoàn thành đồ án ở học kỳ trước, không thể thêm vào học kỳ mới");
        verify(thesisTopicService).saveAll(eq(List.of()));
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC036", method = "importStudents", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức (2251172345) is working on the thesis in another semester",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 into the current semester",
            returns = "The student is not added to the current semester; the row reports an error that the student is working on a thesis in another semester",
            log = "Sinh viên đang làm đồ án ở học kỳ khác")
    void UTC036_importStudents_activeInOtherSemester_reportRowError() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeOtherTopic = ThesisTopic.builder()
                .id(307L).student(student).semester(otherSemester).status(TopicStatus.IN_PROGRESS).build();
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeOtherTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Sinh viên đang làm đồ án ở học kỳ khác");
        verify(thesisTopicService).saveAll(eq(List.of()));
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC037", method = "importStudents", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức (2251172345) is working on the thesis in the current semester; phone number 0977777777 belongs to another account",
            input = "file = .xlsx file with 1 row re-importing student 2251172345 with the phone number changed to \"0977777777\"",
            returns = "The profile is not updated; the row reports a duplicated phone number",
            log = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC037_importStudents_reimportPhoneTakenByOther_reportDuplicatedPhone() throws IOException {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Account otherAccount = buildAccount(199L, "other@gmail.com", "Nguyễn Văn", "Khác", "0977777777", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeTopic = ThesisTopic.builder()
                .id(308L).student(student).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0977777777", "K64", "64KTPM1", "KTPM")));

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0977777777")))).willReturn(List.of(otherAccount));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudents(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    // importStudents(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC038", method = "importStudents", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing; the Sinh viên role has not been set up in the system",
            input = "file = .xlsx file with 1 valid row for new student 2251172345",
            exception = "Role không tồn tại")
    void UTC038_importStudents_studentRoleMissing_throwAppException() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of()))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.importStudents(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Role không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ROLE_NOT_EXIST);
    }

    // ===== createStudent =====

    // createStudent(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "createStudent", type = Type.NORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing; student 2251172345 does not exist yet",
            input = "request = {studentCode: \"2251172345\", firstName: \"Lê Trung\", lastName: \"Đức\", email: \"duc.lt@gmail.com\", phone: \"0912345678\", batch: \"K64\", className: \"64KTPM1\", major: \"Kỹ thuật phần mềm\"}",
            returns = "The account, student profile and thesis topic in the current semester are created successfully (result code 1000)",
            log = "Thêm sinh viên thành công")
    void UTC039_createStudent_validNewRequest_saveAndReturnSuccess() {
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of()))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentCreationResult result = studentService.createStudent(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm sinh viên thành công");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Account>> accountCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ThesisTopic>> topicCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accountCaptor.capture());
        verify(studentRepository).saveAll(studentCaptor.capture());
        verify(thesisTopicService).saveAll(topicCaptor.capture());

        Account savedAccount = accountCaptor.getValue().get(0);
        assertThat(savedAccount.getEmail()).isEqualTo("duc.lt@gmail.com");
        assertThat(savedAccount.getFirstName()).isEqualTo("Lê Trung");
        assertThat(savedAccount.getLastName()).isEqualTo("Đức");
        assertThat(savedAccount.getPhone()).isEqualTo("0912345678");
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(studentRole);

        Student savedStudent = studentCaptor.getValue().get(0);
        assertThat(savedStudent.getStudentCode()).isEqualTo("2251172345");
        assertThat(savedStudent.getBatch()).isEqualTo("K64");
        assertThat(savedStudent.getClassName()).isEqualTo("64KTPM1");
        assertThat(savedStudent.getMajor()).isSameAs(majorKtpm);

        ThesisTopic savedTopic = topicCaptor.getValue().get(0);
        assertThat(savedTopic.getStudent()).isSameAs(savedStudent);
        assertThat(savedTopic.getSemester()).isSameAs(ongoingSemester);
    }

    // createStudent(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "createStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức (2251172345) is already in Học kỳ 1 năm học 2025-2026 with exactly matching information",
            input = "request = {studentCode: \"2251172345\", email: \"duc.lt@gmail.com\", major: \"Kỹ thuật phần mềm\", other fields unchanged}",
            returns = "No changes are saved; a warning is returned (result code 1101)",
            log = "Sinh viên đã có trong học kỳ, thông tin không thay đổi")
    void UTC040_createStudent_existingNoChange_returnWarningResult() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeTopic = ThesisTopic.builder()
                .id(309L).student(student).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");

        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeTopic)));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentCreationResult result = studentService.createStudent(request);

        assertThat(result.getCode()).isEqualTo(1101);
        assertThat(result.getMessage()).isEqualTo("Sinh viên đã có trong học kỳ, thông tin không thay đổi");
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
        verify(thesisTopicService).saveAll(eq(List.of()));
    }

    // createStudent(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "createStudent", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing",
            input = "request = {email: \"duc.lt@tlu.edu.vn\", other fields valid}",
            exception = "Email sinh viên phải có đuôi @gmail.com")
    void UTC041_createStudent_invalidEmailDomain_throwAppException() {
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        request.setEmail("duc.lt@tlu.edu.vn");
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);

        assertThatThrownBy(() -> studentService.createStudent(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Email sinh viên phải có đuôi @gmail.com")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_EMAIL_DOMAIN_INVALID);
        verify(accountRepository, never()).saveAll(any());
    }

    // createStudent(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC042", method = "createStudent", type = Type.ABNORMAL,
            precondition = "The operator only manages the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is ongoing",
            input = "request = {major: \"Công nghệ thông tin\", other fields valid}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC042_createStudent_majorOutOfScope_throwAppException() {
        StudentCreationRequest request = validCreationRequest("Công nghệ thông tin");
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);

        assertThatThrownBy(() -> studentService.createStudent(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(accountRepository, never()).saveAll(any());
    }

    // createStudent(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Phone number 0912345678 already belongs to another account; Học kỳ 1 năm học 2025-2026 is ongoing",
            input = "request = {phone: \"0912345678\", other fields valid}",
            exception = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC043_createStudent_phoneDuplicatedWithOtherAccount_throwAppException() {
        Account otherAccount = buildAccount(199L, "other@gmail.com", "Trần Văn", "Khác", "0912345678", true);
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        stubImportBase(MajorScope.of(Set.of(majorKtpm.getId())), ongoingSemester);
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(otherAccount));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of()))).willReturn(Map.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        assertThatThrownBy(() -> studentService.createStudent(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).saveAll(any());
    }

    // ===== getBatches =====

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC044", method = "getBatches", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026, the major Kỹ thuật phần mềm has students of batches K63 and K64",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "The returned batch list contains K63 and K64")
    void UTC044_getBatches_withSemesterAndMajor_returnBatches() {
        given(studentRepository.findBatchesInSemester(eq(ongoingSemester.getPublicId()), eq(majorKtpm.getPublicId())))
                .willReturn(List.of("K63", "K64"));

        List<String> result = studentService.getBatches(ongoingSemester.getPublicId(), majorKtpm.getPublicId());

        assertThat(result).containsExactly("K63", "K64");
        verify(studentRepository).findBatchesInSemester(eq(ongoingSemester.getPublicId()), eq(majorKtpm.getPublicId()));
    }

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC045", method = "getBatches", type = Type.NORMAL,
            precondition = "The current semester is Học kỳ 1 năm học 2025-2026 and it has students of batch K64",
            input = "semesterId = null\n" +
                    "majorId = null",
            returns = "The current semester is used automatically and the returned batch list contains K64")
    void UTC045_getBatches_nullSemester_useCurrentSemester() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(ongoingSemester));
        given(studentRepository.findBatchesInSemester(eq(ongoingSemester.getPublicId()), isNull()))
                .willReturn(List.of("K64"));

        List<String> result = studentService.getBatches(null, null);

        assertThat(result).containsExactly("K64");
        verify(studentRepository).findBatchesInSemester(eq(ongoingSemester.getPublicId()), isNull());
    }

    // getBatches(UUID semesterId, UUID majorId)
    @Test
    @UnitTestCase(id = "UTC046", method = "getBatches", type = Type.BOUNDARY,
            precondition = "The system has no current semester",
            input = "semesterId = null\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "An empty list is returned")
    void UTC046_getBatches_noCurrentSemester_returnEmptyList() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        List<String> result = studentService.getBatches(null, majorKtpm.getPublicId());

        assertThat(result).isEmpty();
        verify(studentRepository, never()).findBatchesInSemester(any(), any());
    }

    // ===== getAllStudentAccounts =====

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC047", method = "getAllStudentAccounts", type = Type.NORMAL,
            precondition = "The student account Lê Trung Đức (duc.lt@gmail.com), batch K64, major Kỹ thuật phần mềm, is active",
            input = "keyword = \"  duc.lt@gmail.com \"\n" +
                    "batch = \" k64 \"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = true\n" +
                    "pageable = page 0, size 20, sorted by email in ascending order",
            returns = "The returned list contains 1 student account with email \"duc.lt@gmail.com\", 20 records per page, sorted by email in ascending order")
    void UTC047_getAllStudentAccounts_validFiltersAndSort_returnAccounts() {
        StudentAccountResponse accountResp = StudentAccountResponse.builder()
                .publicId(UUID.randomUUID())
                .studentCode("2251172345")
                .name("Lê Trung Đức")
                .email("duc.lt@gmail.com")
                .batch("K64")
                .majorName("Kỹ thuật phần mềm")
                .accountStatus(true)
                .build();
        Pageable pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "email"));
        given(studentRepository.findAllStudentAccounts(
                eq("duc.lt@gmail.com"), eq("K64"), eq(majorKtpm.getPublicId()), eq(true), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(accountResp)));

        Page<StudentAccountResponse> result = studentService.getAllStudentAccounts(
                "  duc.lt@gmail.com ", " k64 ", majorKtpm.getPublicId(), true, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getEmail()).isEqualTo("duc.lt@gmail.com");
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudentAccounts(
                eq("duc.lt@gmail.com"), eq("K64"), eq(majorKtpm.getPublicId()), eq(true), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort().toList()).containsExactly(
                Sort.Order.asc("a.email"), Sort.Order.desc("s.id"));
    }

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC048", method = "getAllStudentAccounts", type = Type.BOUNDARY,
            precondition = "The system has no student accounts yet",
            input = "keyword = \"   \"\n" +
                    "batch = \"\"\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 15",
            returns = "No filtering by keyword or batch; the list is empty, the first page is displayed with 15 records per page, most recently created accounts first")
    void UTC048_getAllStudentAccounts_blankFiltersUnsorted_useDefaultSort() {
        given(studentRepository.findAllStudentAccounts(isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .willReturn(Page.empty());

        Page<StudentAccountResponse> result = studentService.getAllStudentAccounts(
                "   ", "", null, null, PageRequest.of(0, 15));

        assertThat(result.getContent()).isEmpty();
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudentAccounts(isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
        assertThat(captor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("s.id"));
    }

    // getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC049", method = "getAllStudentAccounts", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 15, sorted by topicName in ascending order",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC049_getAllStudentAccounts_invalidSortField_throwAppException() {
        Pageable invalidPageable = PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "topicName"));

        assertThatThrownBy(() -> studentService.getAllStudentAccounts(null, null, null, null, invalidPageable))
                .isInstanceOf(AppException.class)
                .hasMessage("Trường sắp xếp không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        verify(studentRepository, never()).findAllStudentAccounts(any(), any(), any(), any(), any());
    }

    // ===== exportStudentAccounts =====

    // exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC050", method = "exportStudentAccounts", type = Type.NORMAL,
            precondition = "The system has 2 student accounts: 1 active and 1 locked",
            input = "keyword = \"  Lê \"\n" +
                    "batch = \"k64\"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "status = null\n" +
                    "sort = sorted by accountStatus in descending order",
            returns = "An Excel file with sheet \"Tài khoản sinh viên\" is exported, containing the header row and 2 account rows labelled \"Hoạt động\" and \"Không hoạt động\", sorted by account status in descending order")
    void UTC050_exportStudentAccounts_validData_returnExcelWithRows() throws IOException {
        StudentAccountResponse active = StudentAccountResponse.builder()
                .studentCode("2251172345").name("Lê Trung Đức").email("duc.lt@gmail.com")
                .className("64KTPM1").batch("K64").majorName("Kỹ thuật phần mềm").accountStatus(true).build();
        StudentAccountResponse locked = StudentAccountResponse.builder()
                .studentCode("2251172346").name("Lê Minh Quân").email("quan.lm@gmail.com")
                .className("64KTPM1").batch("K64").majorName("Kỹ thuật phần mềm").accountStatus(false).build();
        given(studentRepository.findAllStudentAccounts(
                eq("Lê"), eq("K64"), eq(majorKtpm.getPublicId()), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(active, locked)));

        byte[] bytes = studentService.exportStudentAccounts(
                "  Lê ", "k64", majorKtpm.getPublicId(), null, Sort.by(Sort.Direction.DESC, "accountStatus"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudentAccounts(
                eq("Lê"), eq("K64"), eq(majorKtpm.getPublicId()), isNull(), captor.capture());
        assertThat(captor.getValue().isUnpaged()).isTrue();
        assertThat(captor.getValue().getSort().toList()).containsExactly(
                Sort.Order.desc("a.status"), Sort.Order.desc("s.id"));

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Tài khoản sinh viên");
            assertThat(sheet).isNotNull();
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Mã sinh viên");
            assertThat(sheet.getLastRowNum()).isEqualTo(2);
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("2251172345");
            assertThat(sheet.getRow(1).getCell(7).getStringCellValue()).isEqualTo("Hoạt động");
            assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("2251172346");
            assertThat(sheet.getRow(2).getCell(7).getStringCellValue()).isEqualTo("Không hoạt động");
        }
    }

    // exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC051", method = "exportStudentAccounts", type = Type.BOUNDARY,
            precondition = "There are no locked student accounts in the system",
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = false\n" +
                    "sort = unsorted",
            returns = "An Excel file with sheet \"Tài khoản sinh viên\" is exported containing only the header row, with no data rows")
    void UTC051_exportStudentAccounts_emptyResult_returnHeaderOnlyExcel() throws IOException {
        given(studentRepository.findAllStudentAccounts(isNull(), isNull(), isNull(), eq(false), any(Pageable.class)))
                .willReturn(Page.empty());

        byte[] bytes = studentService.exportStudentAccounts(null, null, null, false, Sort.unsorted());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudentAccounts(isNull(), isNull(), isNull(), eq(false), captor.capture());
        assertThat(captor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("s.id"));
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Tài khoản sinh viên");
            assertThat(sheet).isNotNull();
            assertThat(sheet.getLastRowNum()).isEqualTo(0);
        }
    }

    // exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort)
    @Test
    @UnitTestCase(id = "UTC052", method = "exportStudentAccounts", type = Type.ABNORMAL,
            input = "keyword = null\n" +
                    "batch = null\n" +
                    "majorId = null\n" +
                    "status = null\n" +
                    "sort = sorted by invalidField in ascending order",
            exception = "Trường sắp xếp không hợp lệ")
    void UTC052_exportStudentAccounts_invalidSortField_throwAppException() {
        assertThatThrownBy(() -> studentService.exportStudentAccounts(
                null, null, null, null, Sort.by(Sort.Direction.ASC, "invalidField")))
                .isInstanceOf(AppException.class)
                .hasMessage("Trường sắp xếp không hợp lệ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        verify(studentRepository, never()).findAllStudentAccounts(any(), any(), any(), any(), any());
    }

    // ===== createStudentAccount =====

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC053", method = "createStudentAccount", type = Type.NORMAL,
            precondition = "The catalog contains the major Kỹ thuật phần mềm; the system has the Sinh viên role; the student code, email and phone number are not used yet",
            input = "request = {studentCode: \"2251172345\", firstName: \"Lê Trung\", lastName: \"Đức\", email: \"duc.lt@gmail.com\", phone: \"0912345678\", batch: \"K64\", className: \"64KTPM1\", major: \"Kỹ thuật phần mềm\"}",
            returns = "An account (active, Sinh viên role) and a student profile are created successfully; no semester thesis topic is created",
            log = "Tạo tài khoản sinh viên thành công")
    void UTC053_createStudentAccount_validRequest_saveAccountAndStudentOnly() {
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        String message = studentService.createStudentAccount(request);

        assertThat(message).isEqualTo("Tạo tài khoản sinh viên thành công");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Account>> accountCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accountCaptor.capture());
        verify(studentRepository).saveAll(studentCaptor.capture());
        Account savedAccount = accountCaptor.getValue().get(0);
        assertThat(savedAccount.getEmail()).isEqualTo("duc.lt@gmail.com");
        assertThat(savedAccount.getFirstName()).isEqualTo("Lê Trung");
        assertThat(savedAccount.getLastName()).isEqualTo("Đức");
        assertThat(savedAccount.getPhone()).isEqualTo("0912345678");
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(studentRole);

        Student savedStudent = studentCaptor.getValue().get(0);
        assertThat(savedStudent.getStudentCode()).isEqualTo("2251172345");
        assertThat(savedStudent.getBatch()).isEqualTo("K64");
        assertThat(savedStudent.getClassName()).isEqualTo("64KTPM1");
        assertThat(savedStudent.getMajor()).isSameAs(majorKtpm);
        verify(thesisTopicService, never()).saveAll(any());
        verify(majorScopeResolver, never()).current();
    }

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC054", method = "createStudentAccount", type = Type.ABNORMAL,
            precondition = "The catalog contains the major Kỹ thuật phần mềm",
            input = "request = {studentCode: \"\", other fields valid}",
            exception = "Mã sinh viên không được để trống")
    void UTC054_createStudentAccount_emptyStudentCode_throwAppException() {
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        request.setStudentCode("");
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));

        assertThatThrownBy(() -> studentService.createStudentAccount(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_CODE_EMPTY);
        verify(accountRepository, never()).saveAll(any());
    }

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC055", method = "createStudentAccount", type = Type.ABNORMAL,
            precondition = "Student code 2251172345, email duc.lt@gmail.com and phone number 0912345678 already exist in the system",
            input = "request = {studentCode: \"2251172345\", email: \"duc.lt@gmail.com\", phone: \"0912345678\", other fields valid}",
            exception = "Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC055_createStudentAccount_allUniqueFieldsDuplicated_throwAppException() {
        Account existingAccount = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student existingStudent = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, existingAccount);
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");

        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(existingStudent));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(existingAccount));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(existingAccount));
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        assertThatThrownBy(() -> studentService.createStudentAccount(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).saveAll(any());
    }

    // createStudentAccount(StudentCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC056", method = "createStudentAccount", type = Type.ABNORMAL,
            precondition = "The catalog contains the major Kỹ thuật phần mềm; student 2251172345 does not exist yet; the system has no Sinh viên role",
            input = "request = {studentCode: \"2251172345\", email: \"duc.lt@gmail.com\", phone: \"0912345678\", other fields valid}",
            exception = "Role không tồn tại")
    void UTC056_createStudentAccount_roleNotFound_throwAppException() {
        StudentCreationRequest request = validCreationRequest("Kỹ thuật phần mềm");
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.createStudentAccount(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Role không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ROLE_NOT_EXIST);
    }

    // ===== importStudentAccounts =====

    // importStudentAccounts(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC057", method = "importStudentAccounts", type = Type.NORMAL,
            precondition = "The catalog contains the majors Kỹ thuật phần mềm and Công nghệ thông tin; the system has the Sinh viên role; the 2 students in the file do not exist yet",
            input = "file = .xlsx file with 2 valid new student account rows (2251172345 and 2251172346)",
            returns = "2/2 rows imported successfully (0 warnings, 0 errors); both accounts and student profiles are saved",
            log = "Tạo tài khoản sinh viên thành công")
    void UTC057_importStudentAccounts_allValidRows_saveAllAccounts() throws IOException {
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "Kỹ thuật phần mềm"),
                List.of("2251172346", "Nguyễn Văn", "An", "an.nv@gmail.com", "0912345679", "K64", "64CNTT1", "Công nghệ thông tin")));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345", "2251172346")))).willReturn(List.of());
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com", "an.nv@gmail.com")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678", "0912345679")))).willReturn(List.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudentAccounts(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(response.getWarningCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults()).allSatisfy(row ->
                assertThat(row.getMessage()).isEqualTo("Tạo tài khoản sinh viên thành công"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Account>> accountCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accountCaptor.capture());
        verify(studentRepository).saveAll(studentCaptor.capture());
        assertThat(accountCaptor.getValue()).hasSize(2);
        assertThat(studentCaptor.getValue())
                .extracting(Student::getStudentCode)
                .containsExactly("2251172345", "2251172346");
    }

    // importStudentAccounts(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC058", method = "importStudentAccounts", type = Type.NORMAL,
            precondition = "The system already has student code 2251172346; student 2251172345 does not exist yet",
            input = "file = .xlsx file with 4 rows: row 2 new valid student; row 3 student code 2251172346 already in the system; rows 4 and 5 share the email \"dup@gmail.com\" within the file",
            returns = "4 rows are processed: 1 success, 0 warnings, 3 errors; only 1 valid account is saved",
            log = "Row 2: \"Tạo tài khoản sinh viên thành công\"; Row 3: \"Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống\"; Rows 4 and 5: \"Email bị trùng với dòng khác trong file\"")
    void UTC058_importStudentAccounts_mixedValidAndDuplicates_saveOnlyValidRow() throws IOException {
        Account existingAccount = buildAccount(101L, "old@gmail.com", "Trần Văn", "Cũ", "0900000001", true);
        Student existingStudent = buildStudent(201L, "2251172346", "K64", "64KTPM1", majorKtpm, existingAccount);
        MultipartFile file = buildStudentExcel(List.of(
                List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM"),
                List.of("2251172346", "Nguyễn Văn", "An", "an.nv@gmail.com", "0912345679", "K64", "64KTPM1", "KTPM"),
                List.of("2251172347", "Phạm Minh", "Bình", "dup@gmail.com", "0912345670", "K64", "64KTPM1", "KTPM"),
                List.of("2251172348", "Đỗ Gia", "Huy", "dup@gmail.com", "0912345671", "K64", "64KTPM1", "KTPM")));

        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345", "2251172346"))))
                .willReturn(List.of(existingStudent));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com", "an.nv@gmail.com"))))
                .willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678", "0912345679"))))
                .willReturn(List.of());
        given(roleRepository.findById(eq("STUDENT"))).willReturn(Optional.of(studentRole));

        StudentImportResponse response = studentService.importStudentAccounts(file);

        assertThat(response.getTotalRows()).isEqualTo(4);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(3);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Tạo tài khoản sinh viên thành công");
        assertThat(response.getRowResults().get(1).getMessage())
                .isEqualTo("Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(response.getRowResults().get(2).getMessage())
                .isEqualTo("Email bị trùng với dòng khác trong file");
        assertThat(response.getRowResults().get(3).getMessage())
                .isEqualTo("Email bị trùng với dòng khác trong file");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Student>> studentCaptor = ArgumentCaptor.forClass(List.class);
        verify(studentRepository).saveAll(studentCaptor.capture());
        assertThat(studentCaptor.getValue()).hasSize(1);
        assertThat(studentCaptor.getValue().get(0).getStudentCode()).isEqualTo("2251172345");
    }

    // importStudentAccounts(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC059", method = "importStudentAccounts", type = Type.ABNORMAL,
            input = "file = .xlsx file with an incorrect header row",
            exception = "Dòng tiêu đề không đúng với file mẫu")
    void UTC059_importStudentAccounts_invalidHeader_throwAppException() throws IOException {
        MultipartFile badFile = buildExcelWithHeaders(
                List.of("Sai", "Họ", "Tên", "Email", "SĐT", "Khóa", "Lớp", "Ngành"),
                List.of(List.of("2251172345", "Lê Trung", "Đức", "duc.lt@gmail.com", "0912345678", "K64", "64KTPM1", "KTPM")));

        assertThatThrownBy(() -> studentService.importStudentAccounts(badFile))
                .isInstanceOf(AppException.class)
                .hasMessage("Dòng tiêu đề không đúng với file mẫu")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FILE_HEADER_INVALID);
    }

    // ===== updateStudentAccount =====

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC060", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức belongs to the major Kỹ thuật phần mềm, the account is active, and the previous thesis is completed (no thesis in progress)",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {phone: \"0988888888\", major: \"Công nghệ thông tin\", accountStatus: false, other fields unchanged}",
            returns = "The phone number is updated, the major is changed to Công nghệ thông tin and the account is locked successfully (result code 1000)",
            log = "Đã cập nhật: Số điện thoại, Ngành, Trạng thái tài khoản")
    void UTC060_updateStudentAccount_changePhoneMajorAndStatus_saveChanges() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic completedTopic = ThesisTopic.builder()
                .id(310L).student(student).semester(completedSemester).status(TopicStatus.COMPLETED).build();
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Công nghệ thông tin", false);
        request.setPhone("0988888888");

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0988888888")))).willReturn(List.of());
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(completedTopic)));

        StudentCreationResult result = studentService.updateStudentAccount(student.getPublicId().toString(), request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Số điện thoại, Ngành, Trạng thái tài khoản");
        assertThat(account.getPhone()).isEqualTo("0988888888");
        assertThat(account.getStatus()).isFalse();
        assertThat(student.getMajor()).isSameAs(majorCntt);
        verify(accountRepository).save(eq(account));
        verify(studentRepository).save(eq(student));
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC061", method = "updateStudentAccount", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức currently has class \"64ktpm1\" and an active account",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {className: \"64KTPM1\", accountStatus: null, other fields unchanged}",
            returns = "The upper/lower case change of the class name is recorded, the account status is kept and the changes are saved successfully (result code 1000)",
            log = "Đã cập nhật: Lớp")
    void UTC061_updateStudentAccount_changeClassCaseOnly_saveChanges() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64ktpm1", majorKtpm, account);
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Kỹ thuật phần mềm", null);
        request.setClassName("64KTPM1");

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        StudentCreationResult result = studentService.updateStudentAccount(student.getPublicId().toString(), request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Lớp");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(account.getStatus()).isTrue();
        verify(accountRepository).save(eq(account));
        verify(studentRepository).save(eq(student));
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC062", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức exists with information exactly matching the submitted data",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {accountStatus: null, other fields identical to the current data}",
            returns = "No changes are saved; a warning is returned (result code 1103)",
            log = "Thông tin sinh viên không thay đổi")
    void UTC062_updateStudentAccount_noChanges_returnWarning() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Kỹ thuật phần mềm", null);

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        StudentCreationResult result = studentService.updateStudentAccount(student.getPublicId().toString(), request);

        assertThat(result.getCode()).isEqualTo(1103);
        assertThat(result.getMessage()).isEqualTo("Thông tin sinh viên không thay đổi");
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC063", method = "updateStudentAccount", type = Type.ABNORMAL,
            input = "publicId = \"abc\"\n" +
                    "request = {studentCode: \"2251172345\", other fields valid}",
            exception = "Sinh viên không tồn tại")
    void UTC063_updateStudentAccount_invalidPublicId_throwAppException() {
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Kỹ thuật phần mềm", true);

        assertThatThrownBy(() -> studentService.updateStudentAccount("abc", request))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(studentRepository, never()).findWithAccountByPublicId(any());
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC064", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "No student matches the identifier",
            input = "publicId = non-existent student identifier\n" +
                    "request = {studentCode: \"2251172345\", other fields valid}",
            exception = "Sinh viên không tồn tại")
    void UTC064_updateStudentAccount_studentNotFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Kỹ thuật phần mềm", true);
        given(studentRepository.findWithAccountByPublicId(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.updateStudentAccount(missingId.toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC065", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức exists; the catalog has no major named \"Ngành không tồn tại\"",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {major: \"Ngành không tồn tại\", other fields valid}",
            exception = "Ngành học không tồn tại trong hệ thống")
    void UTC065_updateStudentAccount_majorInvalid_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Ngành không tồn tại", null);

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));

        assertThatThrownBy(() -> studentService.updateStudentAccount(student.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_INVALID);
        verify(studentRepository, never()).save(any());
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC066", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức exists; email \"other@gmail.com\" already belongs to another account",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {email: \"other@gmail.com\", other fields valid}",
            exception = "Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC066_updateStudentAccount_emailTakenByOther_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Account otherAccount = buildAccount(199L, "other@gmail.com", "Nguyễn Văn", "Khác", "0900000099", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Kỹ thuật phần mềm", null);
        request.setEmail("other@gmail.com");

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("other@gmail.com")))).willReturn(List.of(otherAccount));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        assertThatThrownBy(() -> studentService.updateStudentAccount(student.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Email trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(studentRepository, never()).save(any());
    }

    // updateStudentAccount(String publicId, StudentAccountUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC067", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức belongs to the major Kỹ thuật phần mềm and is working on the thesis",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {major: \"Công nghệ thông tin\", other fields unchanged}",
            exception = "Sinh viên đang làm đồ án, không thể đổi ngành")
    void UTC067_updateStudentAccount_changeMajorWhileThesisActive_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic activeTopic = ThesisTopic.builder()
                .id(311L).student(student).semester(ongoingSemester).status(TopicStatus.IN_PROGRESS).build();
        StudentAccountUpdateRequest request = validAccountUpdateRequest("Công nghệ thông tin", null);

        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(activeTopic)));

        assertThatThrownBy(() -> studentService.updateStudentAccount(student.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên đang làm đồ án, không thể đổi ngành")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR);
        verify(studentRepository, never()).save(any());
    }

    // ===== getStudentAccountDetail =====

    // getStudentAccountDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC068", method = "getStudentAccountDetail", type = Type.NORMAL,
            precondition = "Student account Lê Trung Đức already exists in the system",
            input = "publicId = student Lê Trung Đức",
            returns = "The detailed account information of student Lê Trung Đức is returned")
    void UTC068_getStudentAccountDetail_existingStudent_returnDetail() {
        UUID studentPublicId = UUID.randomUUID();
        StudentDetailResponse detail = StudentDetailResponse.builder()
                .publicId(studentPublicId)
                .studentCode("2251172345")
                .name("Lê Trung Đức")
                .email("duc.lt@gmail.com")
                .build();
        given(studentRepository.findStudentDetail(eq(studentPublicId))).willReturn(Optional.of(detail));

        StudentDetailResponse result = studentService.getStudentAccountDetail(studentPublicId.toString());

        assertThat(result).isSameAs(detail);
        verify(studentRepository).findStudentDetail(eq(studentPublicId));
    }

    // getStudentAccountDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC069", method = "getStudentAccountDetail", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            exception = "Sinh viên không tồn tại")
    void UTC069_getStudentAccountDetail_invalidUuid_throwAppException() {
        assertThatThrownBy(() -> studentService.getStudentAccountDetail("abc"))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(studentRepository, never()).findStudentDetail(any());
    }

    // getStudentAccountDetail(String publicId)
    @Test
    @UnitTestCase(id = "UTC070", method = "getStudentAccountDetail", type = Type.ABNORMAL,
            precondition = "No student matches the identifier",
            input = "publicId = non-existent student identifier",
            exception = "Sinh viên không tồn tại")
    void UTC070_getStudentAccountDetail_notFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(studentRepository.findStudentDetail(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.getStudentAccountDetail(missingId.toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // ===== deleteStudentAccount =====

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC071", method = "deleteStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức exists and has never had thesis data in any semester",
            input = "publicId = student Lê Trung Đức",
            returns = "All notifications of the account are deleted, and the student profile and account are permanently deleted",
            log = "Xóa tài khoản sinh viên thành công")
    void UTC071_deleteStudentAccount_noThesisTopic_hardDeleteAll() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L)))).willReturn(Map.of());

        String message = studentService.deleteStudentAccount(student.getPublicId().toString());

        assertThat(message).isEqualTo("Xóa tài khoản sinh viên thành công");
        verify(notificationService).deleteAllOfAccount(eq(100L));
        verify(studentRepository).delete(eq(student));
        verify(accountRepository).delete(eq(account));
    }

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC072", method = "deleteStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has thesis data and the account is active",
            input = "publicId = student Lê Trung Đức",
            returns = "The student profile is kept and the account is locked from logging in",
            log = "Sinh viên đã có dữ liệu đồ án nên không thể xóa, tài khoản đã bị khóa đăng nhập")
    void UTC072_deleteStudentAccount_hasThesisAndActive_lockAccount() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic topic = ThesisTopic.builder().id(312L).student(student).semester(ongoingSemester).build();
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L)))).willReturn(Map.of(200L, List.of(topic)));

        String message = studentService.deleteStudentAccount(student.getPublicId().toString());

        assertThat(message).isEqualTo("Sinh viên đã có dữ liệu đồ án nên không thể xóa, tài khoản đã bị khóa đăng nhập");
        assertThat(account.getStatus()).isFalse();
        verify(accountRepository).save(eq(account));
        verify(studentRepository, never()).delete(any());
        verify(accountRepository, never()).delete(any());
    }

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC073", method = "deleteStudentAccount", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has thesis data and the account was locked before",
            input = "publicId = student Lê Trung Đức",
            returns = "The profile is not deleted and the account is not updated again",
            log = "Sinh viên đã có dữ liệu đồ án, tài khoản đã bị khóa từ trước")
    void UTC073_deleteStudentAccount_hasThesisAndAlreadyLocked_returnAlreadyLockedMessage() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", false);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic topic = ThesisTopic.builder().id(313L).student(student).semester(ongoingSemester).build();
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L)))).willReturn(Map.of(200L, List.of(topic)));

        String message = studentService.deleteStudentAccount(student.getPublicId().toString());

        assertThat(message).isEqualTo("Sinh viên đã có dữ liệu đồ án, tài khoản đã bị khóa từ trước");
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).delete(any());
    }

    // deleteStudentAccount(String publicId)
    @Test
    @UnitTestCase(id = "UTC074", method = "deleteStudentAccount", type = Type.ABNORMAL,
            precondition = "No student matches the identifier",
            input = "publicId = non-existent student identifier",
            exception = "Sinh viên không tồn tại")
    void UTC074_deleteStudentAccount_notFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(studentRepository.findWithAccountByPublicId(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.deleteStudentAccount(missingId.toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // ===== getAllBatches =====

    // getAllBatches()
    @Test
    @UnitTestCase(id = "UTC075", method = "getAllBatches", type = Type.NORMAL,
            precondition = "The system has students of batches K63 and K64",
            input = "N/A",
            returns = "The returned batch list contains K63 and K64")
    void UTC075_getAllBatches_hasData_returnAllBatches() {
        given(studentRepository.findAllBatches()).willReturn(List.of("K63", "K64"));

        List<String> result = studentService.getAllBatches();

        assertThat(result).containsExactly("K63", "K64");
        verify(studentRepository).findAllBatches();
    }

    // getAllBatches()
    @Test
    @UnitTestCase(id = "UTC076", method = "getAllBatches", type = Type.BOUNDARY,
            precondition = "The system has no students yet",
            input = "N/A",
            returns = "An empty list is returned")
    void UTC076_getAllBatches_noData_returnEmptyList() {
        given(studentRepository.findAllBatches()).willReturn(List.of());

        List<String> result = studentService.getAllBatches();

        assertThat(result).isEmpty();
        verify(studentRepository).findAllBatches();
    }

    // ===== updateStudent =====

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC077", method = "updateStudent", type = Type.NORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; student Lê Trung Đức belongs to the major Kỹ thuật phần mềm",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {firstName: \"Lê Minh\", className: \"64KTPM2\", other fields unchanged}",
            returns = "The first name \"Lê Minh\" and class \"64KTPM2\" are updated successfully (result code 1000)",
            log = "Đã cập nhật: Họ, Lớp")
    void UTC077_updateStudent_validChangesInScope_saveAndReturnSuccess() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentUpdateRequest request = validStudentUpdateRequest();
        request.setFirstName("Lê Minh");
        request.setClassName("64KTPM2");

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        StudentCreationResult result = studentService.updateStudent(student.getPublicId().toString(), request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Họ, Lớp");
        assertThat(account.getFirstName()).isEqualTo("Lê Minh");
        assertThat(student.getClassName()).isEqualTo("64KTPM2");
        verify(accountRepository).save(eq(account));
        verify(studentRepository).save(eq(student));
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC078", method = "updateStudent", type = Type.NORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; student Lê Trung Đức has data matching the request",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {all fields identical to the current information}",
            returns = "No changes are saved; a warning is returned (result code 1103)",
            log = "Thông tin sinh viên không thay đổi")
    void UTC078_updateStudent_noChanges_returnWarning() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentUpdateRequest request = validStudentUpdateRequest();

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251172345")))).willReturn(List.of(student));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        StudentCreationResult result = studentService.updateStudent(student.getPublicId().toString(), request);

        assertThat(result.getCode()).isEqualTo(1103);
        assertThat(result.getMessage()).isEqualTo("Thông tin sinh viên không thay đổi");
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC079", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "The operator has been removed from all managed majors",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {studentCode: \"2251172345\", other fields valid}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC079_updateStudent_emptyScope_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertThatThrownBy(() -> studentService.updateStudent(UUID.randomUUID().toString(), validStudentUpdateRequest()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC080", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; no student matches the identifier",
            input = "publicId = non-existent student identifier\n" +
                    "request = {studentCode: \"2251172345\", other fields valid}",
            exception = "Sinh viên không tồn tại")
    void UTC080_updateStudent_studentNotFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.updateStudent(missingId.toString(), validStudentUpdateRequest()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC081", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "The operator only manages the major Kỹ thuật phần mềm; the student belongs to the major Công nghệ thông tin",
            input = "publicId = student of the major Công nghệ thông tin\n" +
                    "request = {studentCode: \"2251172345\", other fields valid}",
            exception = "Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách")
    void UTC081_updateStudent_studentOutOfScope_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student studentCntt = buildStudent(200L, "2251172345", "K64", "64CNTT1", majorCntt, account);
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(studentCntt.getPublicId())))
                .willReturn(Optional.of(studentCntt));

        assertThatThrownBy(() -> studentService.updateStudent(
                studentCntt.getPublicId().toString(), validStudentUpdateRequest()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_IN_MAJOR_SCOPE);
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC082", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; student Lê Trung Đức belongs to this major",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {batch: \"64\", other fields valid}",
            exception = "Khóa học không đúng định dạng (VD: K64)")
    void UTC082_updateStudent_invalidBatch_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        StudentUpdateRequest request = validStudentUpdateRequest();
        request.setBatch("64");

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));

        assertThatThrownBy(() -> studentService.updateStudent(student.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Khóa học không đúng định dạng (VD: K64)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.BATCH_INVALID);
        verify(studentRepository, never()).save(any());
    }

    // updateStudent(String publicId, StudentUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC083", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope; student code \"2251179999\" already belongs to another student",
            input = "publicId = student Lê Trung Đức\n" +
                    "request = {studentCode: \"2251179999\", other fields valid}",
            exception = "Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC083_updateStudent_studentCodeTakenByOther_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        Account otherAccount = buildAccount(199L, "other@gmail.com", "Nguyễn Văn", "Khác", "0999999999", true);
        Student otherStudent = buildStudent(299L, "2251179999", "K64", "64KTPM1", majorKtpm, otherAccount);
        StudentUpdateRequest request = validStudentUpdateRequest();
        request.setStudentCode("2251179999");

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm));
        given(studentRepository.findAllByStudentCodeIn(eq(Set.of("2251179999")))).willReturn(List.of(otherStudent));
        given(accountRepository.findAllByEmailIn(eq(Set.of("duc.lt@gmail.com")))).willReturn(List.of(account));
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(account));

        assertThatThrownBy(() -> studentService.updateStudent(student.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(studentRepository, never()).save(any());
    }

    // ===== deleteStudent =====

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC084", method = "deleteStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope and has only 1 thesis topic in the ongoing Học kỳ 1 năm học 2025-2026, with no supervisor, topic name or supervisor registration",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The thesis topic of this semester and the account notifications are deleted, and the student profile and account are permanently deleted",
            log = "Xóa sinh viên thành công")
    void UTC084_deleteStudent_onlyTopicInCurrentSemesterUntouched_hardDeleteStudent() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic untouchedTopic = ThesisTopic.builder()
                .id(320L).student(student).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(ongoingSemester.getPublicId()))).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(untouchedTopic)));
        given(thesisTopicService.hasAdvisorRegistration(eq(200L), eq(10L))).willReturn(false);

        String message = studentService.deleteStudent(student.getPublicId().toString(), ongoingSemester.getPublicId());

        assertThat(message).isEqualTo("Xóa sinh viên thành công");
        verify(thesisTopicService).delete(eq(untouchedTopic));
        verify(notificationService).deleteAllOfAccount(eq(100L));
        verify(studentRepository).delete(eq(student));
        verify(accountRepository).delete(eq(account));
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC085", method = "deleteStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope; has 1 historical thesis topic in a previous semester and 1 topic without supervisor, topic name or supervisor registration in the ongoing Học kỳ 1 năm học 2025-2026",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The thesis topic in this semester is deleted, the historical profile is kept and the account is locked from logging in",
            log = "Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập")
    void UTC085_deleteStudent_hasHistoricalTopicInOtherSemester_removeFromSemesterAndLockAccount() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic oldTopic = ThesisTopic.builder()
                .id(319L).student(student).semester(completedSemester).status(TopicStatus.CANCELLED).build();
        ThesisTopic currentUntouched = ThesisTopic.builder()
                .id(321L).student(student).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(ongoingSemester.getPublicId()))).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(oldTopic, currentUntouched)));
        given(thesisTopicService.hasAdvisorRegistration(eq(200L), eq(10L))).willReturn(false);

        String message = studentService.deleteStudent(student.getPublicId().toString(), ongoingSemester.getPublicId());

        assertThat(message).isEqualTo("Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập");
        assertThat(account.getStatus()).isFalse();
        verify(thesisTopicService).delete(eq(currentUntouched));
        verify(accountRepository).save(eq(account));
        verify(studentRepository, never()).delete(any());
        verify(accountRepository, never()).delete(any());
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC086", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "The operator has been removed from all managed majors",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC086_deleteStudent_emptyScope_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertThatThrownBy(() -> studentService.deleteStudent(
                UUID.randomUUID().toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC087", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "The operator manages the major Kỹ thuật phần mềm; no student matches the identifier",
            input = "publicId = non-existent student identifier\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Sinh viên không tồn tại")
    void UTC087_deleteStudent_studentNotFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(missingId))).willReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.deleteStudent(missingId.toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không tồn tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC088", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "The operator only manages the major Kỹ thuật phần mềm; the student belongs to the major Công nghệ thông tin",
            input = "publicId = student of the major Công nghệ thông tin\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách")
    void UTC088_deleteStudent_studentOutOfScope_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student studentCntt = buildStudent(200L, "2251172345", "K64", "64CNTT1", majorCntt, account);
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(studentCntt.getPublicId())))
                .willReturn(Optional.of(studentCntt));

        assertThatThrownBy(() -> studentService.deleteStudent(
                studentCntt.getPublicId().toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_IN_MAJOR_SCOPE);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC089", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = null",
            exception = "Vui lòng chọn học kỳ")
    void UTC089_deleteStudent_nullSemesterId_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));

        assertThatThrownBy(() -> studentService.deleteStudent(student.getPublicId().toString(), null))
                .isInstanceOf(AppException.class)
                .hasMessage("Vui lòng chọn học kỳ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_REQUIRED);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC090", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope; Học kỳ 2 năm học 2024-2025 has ended",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 2 năm học 2024-2025",
            exception = "Học kỳ đã kết thúc, không thể xóa sinh viên")
    void UTC090_deleteStudent_completedSemester_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(completedSemester.getPublicId()))).willReturn(completedSemester);

        assertThatThrownBy(() -> studentService.deleteStudent(
                student.getPublicId().toString(), completedSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ đã kết thúc, không thể xóa sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_COMPLETED_CANNOT_DELETE);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC091", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is within the operator's scope but has no thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Sinh viên không có trong học kỳ này")
    void UTC091_deleteStudent_notInSemester_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(ongoingSemester.getPublicId()))).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L)))).willReturn(Map.of());

        assertThatThrownBy(() -> studentService.deleteStudent(
                student.getPublicId().toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên không có trong học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_IN_SEMESTER);
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC092", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức already has a topic name in Học kỳ 1 năm học 2025-2026",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa")
    void UTC092_deleteStudent_topicAlreadyTouched_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic touchedTopic = ThesisTopic.builder()
                .id(322L).student(student).semester(ongoingSemester)
                .name("Hệ thống quản lý đồ án")
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(ongoingSemester.getPublicId()))).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(touchedTopic)));

        assertThatThrownBy(() -> studentService.deleteStudent(
                student.getPublicId().toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_CANNOT_BE_DELETED);
        verify(thesisTopicService, never()).delete(any());
    }

    // deleteStudent(String publicId, UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC093", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has no supervisor or topic name in Học kỳ 1 năm học 2025-2026 but has submitted a supervisor registration before",
            input = "publicId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            exception = "Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa")
    void UTC093_deleteStudent_hasAdvisorRegistration_throwAppException() {
        Account account = buildAccount(100L, "duc.lt@gmail.com", "Lê Trung", "Đức", "0912345678", true);
        Student student = buildStudent(200L, "2251172345", "K64", "64KTPM1", majorKtpm, account);
        ThesisTopic untouchedTopic = ThesisTopic.builder()
                .id(323L).student(student).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(majorKtpm.getId())));
        given(studentRepository.findWithAccountByPublicId(eq(student.getPublicId()))).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(eq(ongoingSemester.getPublicId()))).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicsByStudentIds(eq(List.of(200L))))
                .willReturn(Map.of(200L, List.of(untouchedTopic)));
        given(thesisTopicService.hasAdvisorRegistration(eq(200L), eq(10L))).willReturn(true);

        assertThatThrownBy(() -> studentService.deleteStudent(
                student.getPublicId().toString(), ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_CANNOT_BE_DELETED);
        verify(thesisTopicService, never()).delete(any());
    }

    // ===== Helpers =====

    private void stubImportBase(MajorScope scope, Semester currentSemester) {
        given(majorScopeResolver.current()).willReturn(scope);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(currentSemester));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
    }

    private Account buildAccount(Long id, String email, String firstName, String lastName, String phone, Boolean status) {
        return Account.builder()
                .id(id)
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(status)
                .roles(new HashSet<>(Set.of(studentRole)))
                .build();
    }

    private Student buildStudent(Long id, String studentCode, String batch, String className, Major major, Account account) {
        return Student.builder()
                .id(id)
                .publicId(UUID.randomUUID())
                .studentCode(studentCode)
                .batch(batch)
                .className(className)
                .major(major)
                .account(account)
                .build();
    }

    private StudentCreationRequest validCreationRequest(String major) {
        return StudentCreationRequest.builder()
                .studentCode("2251172345")
                .firstName("Lê Trung")
                .lastName("Đức")
                .email("duc.lt@gmail.com")
                .phone("0912345678")
                .batch("K64")
                .className("64KTPM1")
                .major(major)
                .build();
    }

    private StudentAccountUpdateRequest validAccountUpdateRequest(String major, Boolean accountStatus) {
        return StudentAccountUpdateRequest.builder()
                .studentCode("2251172345")
                .firstName("Lê Trung")
                .lastName("Đức")
                .email("duc.lt@gmail.com")
                .phone("0912345678")
                .batch("K64")
                .className("64KTPM1")
                .major(major)
                .accountStatus(accountStatus)
                .build();
    }

    private StudentUpdateRequest validStudentUpdateRequest() {
        return StudentUpdateRequest.builder()
                .studentCode("2251172345")
                .firstName("Lê Trung")
                .lastName("Đức")
                .email("duc.lt@gmail.com")
                .phone("0912345678")
                .batch("K64")
                .className("64KTPM1")
                .build();
    }

    private MultipartFile buildStudentExcel(List<List<String>> rows) throws IOException {
        return buildExcelWithHeaders(EXCEL_HEADERS, rows);
    }

    private MultipartFile buildExcelWithHeaders(List<String> headers, List<List<String>> rows) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            writeRowCells(sheet.createRow(0), headers);
            for (int i = 0; i < rows.size(); i++) {
                writeRowCells(sheet.createRow(i + 1), rows.get(i));
            }
            wb.write(out);
            return new MockMultipartFile("file", "students.xlsx", XLSX_CONTENT_TYPE, out.toByteArray());
        }
    }

    private void writeRowCells(Row row, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            row.createCell(i).setCellValue(values.get(i));
        }
    }
}
