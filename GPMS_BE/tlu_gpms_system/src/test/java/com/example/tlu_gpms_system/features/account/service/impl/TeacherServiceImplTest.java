package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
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
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TeacherServiceImplTest {

    private static final List<String> TEACHER_HEADERS = List.of(
            "Mã giảng viên", "Họ", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị");
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String TLU = "Trường Đại học Thủy lợi";
    private static final String HUST = "Trường Đại học Bách khoa Hà Nội";

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private TeacherRepository teacherRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private MajorService majorService;
    @Mock
    private SemesterService semesterService;
    @Mock
    private MajorScopeResolver majorScopeResolver;
    @Mock
    private SemesterAdvisorRepository semesterAdvisorRepository;
    @Mock
    private AcademicTitleRepository academicTitleRepository;
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private AdvisorRegistrationService advisorRegistrationService;
    @Mock
    private AuthenticationService authenticationService;

    @InjectMocks
    private TeacherServiceImpl teacherService;

    private Major majorKtpm;
    private Major majorCntt;
    private AcademicTitle titleThs;
    private AcademicTitle titleTs;
    private AcademicTitle titlePgs;
    private AcademicTitle titleGs;
    private Semester currentSemester;
    private Role lecturerRole;

    private Account accAn;
    private Account accBinh;
    private Account accCuong;
    private Teacher teacherAn;
    private Teacher teacherBinh;
    private Teacher teacherCuong;

    private final MajorScope adminScope = MajorScope.allMajors();
    private final MajorScope ktpmHeadScope = MajorScope.of(Set.of(1L));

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

        titleThs = new AcademicTitle(1L, "MASTER", "Thạc sĩ", "ThS.", 1);
        titleTs = new AcademicTitle(2L, "DOCTOR", "Tiến sĩ", "TS.", 2);
        titlePgs = new AcademicTitle(3L, "ASSOCIATE_PROFESSOR", "Phó Giáo sư", "PGS.TS.", 3);
        titleGs = new AcademicTitle(4L, "PROFESSOR", "Giáo sư", "GS.TS.", 4);

        currentSemester = Semester.builder()
                .id(10L)
                .publicId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"))
                .name("Học kỳ 1 năm học 2025-2026")
                .build();

        lecturerRole = new Role();
        lecturerRole.setName("LECTURER");

        accAn = buildAccount(100L, "an.nv@tlu.edu.vn", "Nguyễn Văn", "An", "0912345678", true);
        accBinh = buildAccount(101L, "binh.tt@gmail.com", "Trần Thị", "Bình", "0987654321", true);
        accCuong = buildAccount(102L, "cuong.lm@tlu.edu.vn", "Lê Minh", "Cường", "0911222333", true);
        teacherAn = buildTeacher(200L, "GV001", TLU, majorKtpm, titleTs, accAn);
        teacherBinh = buildTeacher(201L, "GV002", HUST, null, titleThs, accBinh);
        teacherCuong = buildTeacher(202L, "GV003", TLU, majorCntt, titlePgs, accCuong);
    }

    // ===== getAcademicTitles =====

    // getAcademicTitles()
    @Test
    @UnitTestCase(id = "UTC001", method = "getAcademicTitles", type = Type.NORMAL,
            precondition = "The academic title catalog contains Thạc sĩ, Tiến sĩ, Phó Giáo sư and Giáo sư",
            input = "N/A",
            returns = "The returned list contains 4 academic titles in display order: ThS., TS., PGS.TS., GS.TS.")
    void UTC001_getAcademicTitles_catalogHasTitles_returnSortedList() {
        given(academicTitleRepository.findAllByOrderBySortOrderAsc())
                .willReturn(List.of(titleThs, titleTs, titlePgs, titleGs));

        List<AcademicTitle> result = teacherService.getAcademicTitles();

        assertThat(result).extracting(AcademicTitle::getAbbreviation)
                .containsExactly("ThS.", "TS.", "PGS.TS.", "GS.TS.");
    }

    // getAcademicTitles()
    @Test
    @UnitTestCase(id = "UTC002", method = "getAcademicTitles", type = Type.BOUNDARY,
            precondition = "The academic title catalog is empty",
            input = "N/A",
            returns = "The returned list is empty")
    void UTC002_getAcademicTitles_emptyCatalog_returnEmptyList() {
        given(academicTitleRepository.findAllByOrderBySortOrderAsc()).willReturn(List.of());

        assertThat(teacherService.getAcademicTitles()).isEmpty();
    }

    // ===== getTeacher =====

    // getTeacher(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getTeacher", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, Tiến sĩ), major Kỹ thuật phần mềm, works at Trường Đại học Thủy lợi",
            input = "publicId = lecturer Nguyễn Văn An",
            returns = "The lecturer details are returned: name \"Nguyễn Văn An\", displayed as \"TS. Nguyễn Văn An\", code GV001, email an.nv@tlu.edu.vn, major Kỹ thuật phần mềm, internal lecturer")
    void UTC003_getTeacher_existingTeacher_returnDetail() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));

        TeacherResponse result = teacherService.getTeacher(teacherAn.getPublicId());

        assertThat(result.getName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getFullNameWithTitle()).isEqualTo("TS. Nguyễn Văn An");
        assertThat(result.getTeacherCode()).isEqualTo("GV001");
        assertThat(result.getEmail()).isEqualTo("an.nv@tlu.edu.vn");
        assertThat(result.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getUnitType()).isEqualTo("INTERNAL");
    }

    // getTeacher(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getTeacher", type = Type.ABNORMAL,
            input = "publicId = null",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC004_getTeacher_nullPublicId_throwAppException() {
        assertThatThrownBy(() -> teacherService.getTeacher(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // getTeacher(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer has the given identifier",
            input = "publicId = non-existent lecturer identifier",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC005_getTeacher_notFound_throwAppException() {
        UUID unknown = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(teacherRepository.findByPublicId(eq(unknown))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getTeacher(unknown))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
    }

    // ===== getTeacherById =====

    // getTeacherById(Long id)
    @Test
    @UnitTestCase(id = "UTC006", method = "getTeacherById", type = Type.NORMAL,
            precondition = "Lecturer Lê Minh Cường (GV003, Phó Giáo sư), major Công nghệ thông tin, exists in the system",
            input = "id = lecturer Lê Minh Cường",
            returns = "The lecturer details are returned: name \"Lê Minh Cường\", displayed as \"PGS.TS. Lê Minh Cường\", major Công nghệ thông tin")
    void UTC006_getTeacherById_existingTeacher_returnDetail() {
        given(teacherRepository.findById(eq(202L))).willReturn(Optional.of(teacherCuong));

        TeacherResponse result = teacherService.getTeacherById(202L);

        assertThat(result.getName()).isEqualTo("Lê Minh Cường");
        assertThat(result.getFullNameWithTitle()).isEqualTo("PGS.TS. Lê Minh Cường");
        assertThat(result.getMajorName()).isEqualTo("Công nghệ thông tin");
    }

    // getTeacherById(Long id)
    @Test
    @UnitTestCase(id = "UTC007", method = "getTeacherById", type = Type.ABNORMAL,
            input = "id = null",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC007_getTeacherById_nullId_throwAppException() {
        assertThatThrownBy(() -> teacherService.getTeacherById(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // getTeacherById(Long id)
    @Test
    @UnitTestCase(id = "UTC008", method = "getTeacherById", type = Type.ABNORMAL,
            precondition = "No lecturer has the given identifier",
            input = "id = non-existent lecturer identifier",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC008_getTeacherById_notFound_throwAppException() {
        given(teacherRepository.findById(eq(999L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getTeacherById(999L))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
    }

    // ===== getTeacherEntity =====

    // getTeacherEntity(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getTeacherEntity", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001) exists in the system",
            input = "publicId = lecturer Nguyễn Văn An",
            returns = "The lecturer record of Nguyễn Văn An (GV001) is returned")
    void UTC009_getTeacherEntity_existingTeacher_returnTeacher() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));

        Teacher result = teacherService.getTeacherEntity(teacherAn.getPublicId());

        assertThat(result).isSameAs(teacherAn);
        assertThat(result.getTeacherCode()).isEqualTo("GV001");
    }

    // getTeacherEntity(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getTeacherEntity", type = Type.ABNORMAL,
            input = "publicId = null",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC010_getTeacherEntity_nullPublicId_throwAppException() {
        assertThatThrownBy(() -> teacherService.getTeacherEntity(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // getTeacherEntity(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getTeacherEntity", type = Type.ABNORMAL,
            precondition = "No lecturer has the given identifier",
            input = "publicId = non-existent lecturer identifier",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC011_getTeacherEntity_notFound_throwAppException() {
        UUID unknown = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(teacherRepository.findByPublicId(eq(unknown))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getTeacherEntity(unknown))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
    }

    // ===== findTeacherByEmail =====

    // findTeacherByEmail(String email)
    @Test
    @UnitTestCase(id = "UTC012", method = "findTeacherByEmail", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An uses the email an.nv@tlu.edu.vn",
            input = "email = \"an.nv@tlu.edu.vn\"",
            returns = "Lecturer Nguyễn Văn An is found")
    void UTC012_findTeacherByEmail_existingEmail_returnTeacher() {
        given(teacherRepository.findByEmail(eq("an.nv@tlu.edu.vn"))).willReturn(Optional.of(teacherAn));

        Optional<Teacher> result = teacherService.findTeacherByEmail("an.nv@tlu.edu.vn");

        assertThat(result).containsSame(teacherAn);
    }

    // findTeacherByEmail(String email)
    @Test
    @UnitTestCase(id = "UTC013", method = "findTeacherByEmail", type = Type.NORMAL,
            precondition = "No lecturer uses the email khong.co@tlu.edu.vn",
            input = "email = \"khong.co@tlu.edu.vn\"",
            returns = "No lecturer is found")
    void UTC013_findTeacherByEmail_unknownEmail_returnEmpty() {
        given(teacherRepository.findByEmail(eq("khong.co@tlu.edu.vn"))).willReturn(Optional.empty());

        assertThat(teacherService.findTeacherByEmail("khong.co@tlu.edu.vn")).isEmpty();
    }

    // ===== getAllActiveTeacherEntities =====

    // getAllActiveTeacherEntities()
    @Test
    @UnitTestCase(id = "UTC014", method = "getAllActiveTeacherEntities", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình have active accounts",
            input = "N/A",
            returns = "The returned list contains 2 lecturers: Nguyễn Văn An and Trần Thị Bình")
    void UTC014_getAllActiveTeacherEntities_hasActiveTeachers_returnList() {
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh));

        List<Teacher> result = teacherService.getAllActiveTeacherEntities();

        assertThat(result).containsExactly(teacherAn, teacherBinh);
    }

    // getAllActiveTeacherEntities()
    @Test
    @UnitTestCase(id = "UTC015", method = "getAllActiveTeacherEntities", type = Type.BOUNDARY,
            precondition = "No lecturer has an active account",
            input = "N/A",
            returns = "The returned list is empty")
    void UTC015_getAllActiveTeacherEntities_noActiveTeacher_returnEmptyList() {
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of());

        assertThat(teacherService.getAllActiveTeacherEntities()).isEmpty();
    }

    // ===== getManagedMajor =====

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC016", method = "getManagedMajor", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm (code KTPM)",
            input = "N/A",
            returns = "The managed major is returned: code KTPM, name Kỹ thuật phần mềm")
    void UTC016_getManagedMajor_headOfMajor_returnManagedMajor() {
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorCntt, majorKtpm));

        MajorResponse result = teacherService.getManagedMajor();

        assertThat(result.getPublicId()).isEqualTo(majorKtpm.getPublicId());
        assertThat(result.getCode()).isEqualTo("KTPM");
        assertThat(result.getName()).isEqualTo("Kỹ thuật phần mềm");
    }

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC017", method = "getManagedMajor", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin who can work on all majors",
            input = "N/A",
            returns = "No specific major is returned (the Admin is not limited to one major)")
    void UTC017_getManagedMajor_admin_returnNull() {
        given(majorScopeResolver.current()).willReturn(adminScope);

        assertThat(teacherService.getManagedMajor()).isNull();
        verifyNoInteractions(majorService);
    }

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC018", method = "getManagedMajor", type = Type.ABNORMAL,
            precondition = "The logged-in user is not an Admin and does not head any major",
            input = "N/A",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC018_getManagedMajor_noManagedMajor_throwAppException() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertThatThrownBy(() -> teacherService.getManagedMajor())
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    // getManagedMajor()
    @Test
    @UnitTestCase(id = "UTC019", method = "getManagedMajor", type = Type.BOUNDARY,
            precondition = "The logged-in user heads a major that is no longer in the major catalog",
            input = "N/A",
            returns = "No major is returned")
    void UTC019_getManagedMajor_managedMajorNotInCatalog_returnNull() {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(99L)));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        assertThat(teacherService.getManagedMajor()).isNull();
    }

    // ===== getAllTeachers =====

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC020", method = "getAllTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (major Kỹ thuật phần mềm, Trường Đại học Thủy lợi) is assigned as a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  Nguyễn Văn An \"\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "unitType = \"Trong trường\"\n" +
                    "isAssigned = true\n" +
                    "pageable = page 0, size 10, sorted by teacherCode in ascending order",
            returns = "The list is searched by keyword \"Nguyễn Văn An\", major Kỹ thuật phần mềm, internal lecturers, assigned lecturers, across all majors, page 0, 10 records per page sorted by teacherCode. It contains 1 lecturer named \"Nguyễn Văn An\" with the status \"Đã phân công\"")
    void UTC020_getAllTeachers_allFilters_returnMatchingAssignedTeacher() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "teacherCode"));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(teacherRepository.findAllTeachers(eq(10L), eq("Nguyễn Văn An"), eq(majorKtpm.getPublicId()),
                eq("INTERNAL"), eq(true), eq(true), eq(List.of(-1L)), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(teacherAn)));
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.ACTIVE)));

        Page<TeacherResponse> result = teacherService.getAllTeachers(currentSemester.getPublicId(),
                "  Nguyễn Văn An ", majorKtpm.getPublicId(), "Trong trường", true, pageable);

        assertThat(result.getContent()).hasSize(1);
        TeacherResponse an = result.getContent().get(0);
        assertThat(an.getName()).isEqualTo("Nguyễn Văn An");
        assertThat(an.getIsAssigned()).isTrue();
        assertThat(an.getAssignmentStatus()).isEqualTo("Đã phân công");
        verify(teacherRepository).findAllTeachers(eq(10L), eq("Nguyễn Văn An"), eq(majorKtpm.getPublicId()),
                eq("INTERNAL"), eq(true), eq(true), eq(List.of(-1L)), eq(pageable));
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC021", method = "getAllTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; Học kỳ 1 năm học 2025-2026 is the current semester; external lecturer Trần Thị Bình is not assigned as a supervisor",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = \"NGOAI_TRUONG\"\n" +
                    "isAssigned = false\n" +
                    "pageable = page 1, size 5, unsorted",
            returns = "The current semester is used; the list is filtered to external, unassigned lecturers within the major Kỹ thuật phần mềm scope; page 1 is displayed with 5 records per page, most recently added lecturers first. It contains 1 lecturer named \"Trần Thị Bình\" with the status \"Chưa phân công\"")
    void UTC021_getAllTeachers_nullSemesterUnsortedExternal_useCurrentSemesterAndDefaultSort() {
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(currentSemester));
        given(teacherRepository.findAllTeachers(eq(10L), eq(null), eq(null), eq("EXTERNAL"), eq(false),
                eq(false), eq(Set.of(1L)), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(teacherBinh)));
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.ACTIVE)));

        Page<TeacherResponse> result = teacherService.getAllTeachers(null, null, null, "NGOAI_TRUONG", false,
                PageRequest.of(1, 5));

        assertThat(result.getContent()).extracting(TeacherResponse::getName).containsExactly("Trần Thị Bình");
        assertThat(result.getContent().get(0).getAssignmentStatus()).isEqualTo("Chưa phân công");
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(teacherRepository).findAllTeachers(eq(10L), eq(null), eq(null), eq("EXTERNAL"), eq(false),
                eq(false), eq(Set.of(1L)), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
        assertThat(captor.getValue().getSort().toList()).containsExactly(Sort.Order.desc("id"));
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC022", method = "getAllTeachers", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; in Học kỳ 1 năm học 2025-2026, the supervisor assignment of Nguyễn Văn An is inactive and the assignment of Lê Minh Cường has no status set",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"   \"\n" +
                    "majorId = null\n" +
                    "unitType = \"abc\"\n" +
                    "isAssigned = null\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "The keyword containing only spaces and the unknown unit type are ignored (no filtering). Nguyễn Văn An is shown as \"Chưa phân công\" and Lê Minh Cường as \"Đã phân công\"")
    void UTC022_getAllTeachers_blankKeywordUnknownUnitTypeInactiveAssignment_ignoreFiltersAndMarkStatus() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(teacherRepository.findAllTeachers(eq(10L), eq(null), eq(null), eq(null), eq(null),
                eq(true), eq(List.of(-1L)), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(teacherAn, teacherCuong)));
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.INACTIVE), advisor(teacherCuong, null)));

        Page<TeacherResponse> result = teacherService.getAllTeachers(currentSemester.getPublicId(),
                "   ", null, "abc", null, pageable);

        assertThat(result.getContent()).extracting(TeacherResponse::getName, TeacherResponse::getAssignmentStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Nguyễn Văn An", "Chưa phân công"),
                        org.assertj.core.groups.Tuple.tuple("Lê Minh Cường", "Đã phân công"));
        verify(teacherRepository).findAllTeachers(eq(10L), eq(null), eq(null), eq(null), eq(null),
                eq(true), eq(List.of(-1L)), eq(pageable));
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC023", method = "getAllTeachers", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; there is no current semester",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = true\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "The list is not filtered by semester assignment; lecturer Nguyễn Văn An is shown with the status \"Chưa phân công\"")
    void UTC023_getAllTeachers_noCurrentSemester_noAssignmentLookup() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());
        given(teacherRepository.findAllTeachers(eq(null), eq(null), eq(null), eq(null), eq(true),
                eq(true), eq(List.of(-1L)), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(teacherAn)));

        Page<TeacherResponse> result = teacherService.getAllTeachers(null, null, null, null, true, pageable);

        assertThat(result.getContent()).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An");
        assertThat(result.getContent().get(0).getAssignmentStatus()).isEqualTo("Chưa phân công");
        verify(teacherRepository).findAllTeachers(eq(null), eq(null), eq(null), eq(null), eq(true),
                eq(true), eq(List.of(-1L)), eq(pageable));
        verifyNoInteractions(semesterAdvisorRepository);
    }

    // getAllTeachers(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC024", method = "getAllTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; the selected semester does not exist",
            input = "semesterId = non-existent semester identifier\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC024_getAllTeachers_semesterNotFound_throwAppException() {
        UUID unknown = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(semesterService.getSemesterEntity(eq(unknown))).willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> teacherService.getAllTeachers(unknown, null, null, null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy học kỳ yêu cầu")
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // ===== getAllTeachersList =====

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC025", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Active lecturers: Nguyễn Văn An (assigned as supervisor in Học kỳ 1 năm học 2025-2026), Trần Thị Bình, Lê Minh Cường",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"  NGUYỄN văn \"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null",
            returns = "The returned list contains 1 lecturer named \"Nguyễn Văn An\" (search is case-insensitive) with the status \"Đã phân công\"")
    void UTC025_getAllTeachersList_keyword_returnMatchingTeacher() {
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.ACTIVE)));
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(currentSemester.getPublicId(),
                "  NGUYỄN văn ", null, null, null);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An");
        assertThat(result.get(0).getAssignmentStatus()).isEqualTo("Đã phân công");
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC026", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "There is no current semester; active lecturers: Nguyễn Văn An (Kỹ thuật phần mềm, internal), Trần Thị Bình (external), Lê Minh Cường (Công nghệ thông tin, internal)",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "isAssigned = null",
            returns = "The returned list contains 1 lecturer named \"Nguyễn Văn An\" with the status \"Chưa phân công\"")
    void UTC026_getAllTeachersList_majorAndInternal_returnTeachersOfMajor() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(null, null, majorKtpm.getPublicId(),
                "INTERNAL", null);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An");
        assertThat(result.get(0).getAssignmentStatus()).isEqualTo("Chưa phân công");
        verifyNoInteractions(semesterAdvisorRepository);
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC027", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is the current semester; active lecturers: Nguyễn Văn An, Lê Minh Cường (Trường Đại học Thủy lợi) and Trần Thị Bình (Trường Đại học Bách khoa Hà Nội, email @gmail.com)",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = \"Ngoài trường\"\n" +
                    "isAssigned = null",
            returns = "The returned list contains 1 external lecturer named \"Trần Thị Bình\"")
    void UTC027_getAllTeachersList_externalUnitType_returnExternalTeachers() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(currentSemester));
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L))).willReturn(List.of());
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(null, null, null, "Ngoài trường", null);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Trần Thị Bình");
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC028", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Only Nguyễn Văn An is assigned as a supervisor in Học kỳ 1 năm học 2025-2026; Trần Thị Bình and Lê Minh Cường are not",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = false",
            returns = "The returned list contains 2 unassigned lecturers: \"Trần Thị Bình\" and \"Lê Minh Cường\"")
    void UTC028_getAllTeachersList_notAssigned_returnUnassignedTeachers() {
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.ACTIVE)));
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(currentSemester.getPublicId(),
                null, null, null, false);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Trần Thị Bình", "Lê Minh Cường");
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC029", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Only Nguyễn Văn An is assigned as a supervisor in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = true",
            returns = "The returned list contains 1 assigned lecturer named \"Nguyễn Văn An\"")
    void UTC029_getAllTeachersList_assigned_returnAssignedTeachers() {
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(semesterAdvisorRepository.findAllBySemesterId(eq(10L)))
                .willReturn(List.of(advisor(teacherAn, ActiveStatus.ACTIVE)));
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(currentSemester.getPublicId(),
                null, null, null, true);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An");
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC030", method = "getAllTeachersList", type = Type.BOUNDARY,
            precondition = "There is no current semester; no lecturer matches the keyword \"xyz\"",
            input = "semesterId = null\n" +
                    "keyword = \"xyz\"\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null",
            returns = "The returned list is empty")
    void UTC030_getAllTeachersList_keywordNoMatch_returnEmptyList() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        assertThat(teacherService.getAllTeachersList(null, "xyz", null, null, null)).isEmpty();
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC031", method = "getAllTeachersList", type = Type.ABNORMAL,
            precondition = "The selected semester does not exist",
            input = "semesterId = non-existent semester identifier\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "isAssigned = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC031_getAllTeachersList_semesterNotFound_throwAppException() {
        UUID unknown = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(semesterService.getSemesterEntity(eq(unknown))).willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> teacherService.getAllTeachersList(unknown, null, null, null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy học kỳ yêu cầu")
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // ===== importTeachers =====

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC032", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the catalog contains the major Kỹ thuật phần mềm (code KTPM) and the title Tiến sĩ (TS.); the system has the Giảng viên role; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "file = .xlsx file with 1 row: code \"GV001\", first name \"Nguyễn Văn\", last name \"An\", email \"AN.NV@TLU.EDU.VN\", phone \"0912345678\", organization \"trường đại học thủy lợi\", major \"KTPM\", title \"TS.\"",
            returns = "1/1 row imported successfully (0 warnings, 0 errors); a new active account with email an.nv@tlu.edu.vn and the Giảng viên role is created; the lecturer profile GV001 is saved with organization \"Trường Đại học Thủy lợi\", major Kỹ thuật phần mềm, title Tiến sĩ",
            log = "Thêm giáo viên thành công")
    void UTC032_importTeachers_validNewInternalTeacher_createAccountAndTeacher() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "AN.NV@TLU.EDU.VN", "0912345678", "trường đại học thủy lợi", "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getTotalRows()).isEqualTo(1);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");

        Account savedAccount = captureSavedAccounts().get(0);
        assertThat(savedAccount.getEmail()).isEqualTo("an.nv@tlu.edu.vn");
        assertThat(savedAccount.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(savedAccount.getLastName()).isEqualTo("An");
        assertThat(savedAccount.getPhone()).isEqualTo("0912345678");
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(lecturerRole);

        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getTeacherCode()).isEqualTo("GV001");
        assertThat(savedTeacher.getOrganization()).isEqualTo(TLU);
        assertThat(savedTeacher.getMajor()).isSameAs(majorKtpm);
        assertThat(savedTeacher.getAcademicTitle()).isSameAs(titleTs);
        assertThat(savedTeacher.getAccount()).isSameAs(savedAccount);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC033", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the catalog contains the title Thạc sĩ (ThS.); the system has the Giảng viên role; email binh.tt@gmail.com, phone 0987654321 and code GV002 are not used yet",
            input = "file = .xlsx file with 1 row: code \"GV002\", first name \"Trần Thị\", last name \"Bình\", email \"binh.tt@gmail.com\", phone \"0987654321\", organization \"Trường Đại học Bách khoa Hà Nội\", major empty, title \"ThS\"",
            returns = "1/1 row imported successfully; the external lecturer GV002 is saved with organization \"Trường Đại học Bách khoa Hà Nội\", no major, title Thạc sĩ",
            log = "Thêm giáo viên thành công")
    void UTC033_importTeachers_validNewExternalTeacher_saveWithoutMajor() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV002", "Trần Thị", "Bình", "binh.tt@gmail.com", "0987654321", HUST, "", "ThS")));
        stubImportBase(adminScope);
        stubNewIdentity("binh.tt@gmail.com", "0987654321");
        given(teacherRepository.existsByTeacherCode(eq("GV002"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getTeacherCode()).isEqualTo("GV002");
        assertThat(savedTeacher.getOrganization()).isEqualTo(HUST);
        assertThat(savedTeacher.getMajor()).isNull();
        assertThat(savedTeacher.getAcademicTitle()).isSameAs(titleThs);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC034", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "file = .xlsx file with 1 row of an internal lecturer (email \"an.nv@tlu.edu.vn\") with empty organization and empty major, other fields valid",
            returns = "1/1 row imported successfully; the lecturer is saved with the Head's major Kỹ thuật phần mềm and organization \"Trường Đại học Thủy lợi\" filled in automatically",
            log = "Thêm giáo viên thành công")
    void UTC034_importTeachers_headOfMajorBlankMajorAndOrg_autoFillFromScope() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", "", "", "TS.")));
        stubImportBase(ktpmHeadScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getMajor()).isSameAs(majorKtpm);
        assertThat(savedTeacher.getOrganization()).isEqualTo(TLU);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC035", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the Giảng viên role does not exist in the system yet; the lecturer data in the file is new",
            input = "file = .xlsx file with 1 valid new internal lecturer row (code \"GV001\", email \"an.nv@tlu.edu.vn\", phone \"0912345678\")",
            returns = "The Giảng viên role (LECTURER, description \"Giáo viên\") is created and assigned to the new account; 1/1 row imported successfully",
            log = "Thêm giáo viên thành công")
    void UTC035_importTeachers_lecturerRoleMissing_createRoleAndAssign() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        given(accountRepository.findAllByEmailIn(eq(Set.of("an.nv@tlu.edu.vn")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.empty());
        given(roleRepository.save(any(Role.class))).willAnswer(inv -> inv.getArgument(0));
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(roleCaptor.capture());
        assertThat(roleCaptor.getValue().getName()).isEqualTo("LECTURER");
        assertThat(roleCaptor.getValue().getDescription()).isEqualTo("Giáo viên");
        assertThat(captureSavedAccounts().get(0).getRoles()).containsExactly(roleCaptor.getValue());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC036", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the lecturer data in the file is new",
            input = "file = .xlsx file using a single \"Họ và tên\" column (no title column) with 1 row: code \"GV001\", full name \"TS. Nguyễn Văn An\", email \"an.nv@tlu.edu.vn\", phone \"0912345678\", organization \"Trường Đại học Thủy lợi\", major \"Kỹ thuật phần mềm\"",
            returns = "1/1 row imported successfully; the account is saved with first name \"Nguyễn Văn\", last name \"An\" and the lecturer gets the title Tiến sĩ taken from the name prefix",
            log = "Thêm giáo viên thành công")
    void UTC036_importTeachers_fullNameColumnWithTitlePrefix_splitNameAndTitle() throws IOException {
        MultipartFile file = buildExcelWithHeaders(
                List.of("Mã giảng viên", "Họ và tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành"),
                List.of(List.of("GV001", "TS. Nguyễn Văn An", "an.nv@tlu.edu.vn", "0912345678", TLU, "Kỹ thuật phần mềm")));
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        Account savedAccount = captureSavedAccounts().get(0);
        assertThat(savedAccount.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(savedAccount.getLastName()).isEqualTo("An");
        assertThat(captureSavedTeachers().get(0).getAcademicTitle()).isSameAs(titleTs);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC037", method = "importTeachers", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0911111111, major Kỹ thuật phần mềm, Tiến sĩ) exists with a locked account; code GV009 and phone 0912345678 are not used by anyone else",
            input = "file = .xlsx file with 1 row re-importing Nguyễn Văn An (email \"an.nv@tlu.edu.vn\") with the new code \"GV009\" and the new phone \"0912345678\", other fields unchanged",
            returns = "1/1 row imported successfully; the account is unlocked, the code becomes GV009 and the phone number becomes 0912345678",
            log = "Đã kích hoạt lại và cập nhật: Mã giảng viên, Số điện thoại")
    void UTC037_importTeachers_lockedTeacherWithChanges_reactivateAndUpdate() throws IOException {
        accAn.setStatus(false);
        accAn.setPhone("0911111111");
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV009", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of());
        given(teacherRepository.existsByTeacherCodeAndIdNot(eq("GV009"), eq(200L))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Đã kích hoạt lại và cập nhật: Mã giảng viên, Số điện thoại");
        assertThat(captureSavedAccounts()).containsExactly(accAn);
        assertThat(captureSavedTeachers()).containsExactly(teacherAn);
        assertThat(accAn.getStatus()).isTrue();
        assertThat(accAn.getPhone()).isEqualTo("0912345678");
        assertThat(teacherAn.getTeacherCode()).isEqualTo("GV009");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC038", method = "importTeachers", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, major Kỹ thuật phần mềm, Tiến sĩ, Trường Đại học Thủy lợi) exists with a locked account",
            input = "file = .xlsx file with 1 row containing exactly the same information as lecturer Nguyễn Văn An",
            returns = "1/1 row imported successfully; the account is unlocked and no other information changes",
            log = "Đã kích hoạt lại tài khoản giáo viên")
    void UTC038_importTeachers_lockedTeacherNoChange_reactivateOnly() throws IOException {
        accAn.setStatus(false);
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Đã kích hoạt lại tài khoản giáo viên");
        assertThat(captureSavedAccounts()).containsExactly(accAn);
        assertThat(accAn.getStatus()).isTrue();
        assertThat(teacherAn.getTeacherCode()).isEqualTo("GV001");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC039", method = "importTeachers", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, Tiến sĩ) already exists with an active account",
            input = "file = .xlsx file with 1 row containing exactly the same information as lecturer Nguyễn Văn An",
            returns = "0 rows imported, 1 warning, 0 errors; nothing is saved",
            log = "Giáo viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC039_importTeachers_activeTeacherSameInfo_returnWarning() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(0);
        assertThat(response.getWarningCount()).isEqualTo(1);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Giáo viên đã có trong hệ thống, thông tin không thay đổi");
        verify(accountRepository, never()).saveAll(anyList());
        verify(teacherRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC040", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the lecturer data in row 2 is new",
            input = "file = .xlsx file with 2 rows: row 2 new lecturer GV001 Nguyễn Văn An, all fields valid; row 3 lecturer GV002 Trần Thị Bình with phone \"12345\"",
            returns = "2 rows processed: 1 success, 0 warnings, 1 error; only lecturer GV001 is saved",
            log = "Row 2: \"Thêm giáo viên thành công\"; Row 3: \"Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0\"")
    void UTC040_importTeachers_mixedRows_saveValidRowAndReportError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS."),
                List.of("GV002", "Trần Thị", "Bình", "binh.tt@gmail.com", "12345", HUST, "", "ThS")));
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getRowNumber()).isEqualTo(2);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        assertThat(response.getRowResults().get(1).getRowNumber()).isEqualTo(3);
        assertThat(response.getRowResults().get(1).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(1).getMessage())
                .isEqualTo("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0");
        assertThat(captureSavedTeachers()).extracting(Teacher::getTeacherCode).containsExactly("GV001");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC041", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with 2 rows that both use the lecturer code \"GV001\" (different emails and phones, other fields valid)",
            returns = "2 rows processed: 0 success, 2 errors; nothing is saved",
            log = "Row 2: \"Mã giảng viên bị trùng với dòng khác trong file\"; Row 3: \"Mã giảng viên bị trùng với dòng khác trong file\"")
    void UTC041_importTeachers_duplicateCodeInFile_markBothRowsError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS."),
                List.of("GV001", "Trần Thị", "Bình", "binh.tt@gmail.com", "0987654321", HUST, "", "ThS")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(0);
        assertThat(response.getErrorCount()).isEqualTo(2);
        assertThat(response.getRowResults()).extracting(r -> r.getMessage())
                .containsExactly("Mã giảng viên bị trùng với dòng khác trong file",
                        "Mã giảng viên bị trùng với dòng khác trong file");
        verify(accountRepository, never()).saveAll(anyList());
        verify(teacherRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC042", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with 1 row: email \"abc@\", phone \"123\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Email và Số điện thoại không hợp lệ, vui lòng kiểm tra lại")
    void UTC042_importTeachers_multipleInvalidFields_returnCombinedError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "abc@", "123", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Email và Số điện thoại không hợp lệ, vui lòng kiểm tra lại");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC043", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with 1 row: email \"an.nv@yahoo.com\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Email giáo viên phải có đuôi @tlu.edu.vn (trong trường) hoặc @gmail.com (ngoài trường)")
    void UTC043_importTeachers_emailDomainInvalid_returnRowError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@yahoo.com", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Email giáo viên phải có đuôi @tlu.edu.vn (trong trường) hoặc @gmail.com (ngoài trường)");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC044", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with 1 row: email \"an.nv@tlu.edu.vn\", organization \"Trường Đại học Bách khoa Hà Nội\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Đơn vị công tác không khớp với email (email @tlu.edu.vn phải là Trường Đại học Thủy lợi, email @gmail.com phải là trường khác)")
    void UTC044_importTeachers_organizationNotMatchEmail_returnRowError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", HUST, "KTPM", "TS.")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo(
                "Đơn vị công tác không khớp với email (email @tlu.edu.vn phải là Trường Đại học Thủy lợi, email @gmail.com phải là trường khác)");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC045", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; the major \"Kinh tế\" is not in the major catalog",
            input = "file = .xlsx file with 1 internal lecturer row: major \"Kinh tế\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Ngành học không tồn tại trong hệ thống")
    void UTC045_importTeachers_majorNotInCatalog_returnRowError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "Kinh tế", "TS.")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Ngành học không tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC046", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with 1 row: academic title empty, other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Vui lòng chọn học hàm / học vị")
    void UTC046_importTeachers_academicTitleEmpty_returnRowError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "")));
        stubImportBase(adminScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Vui lòng chọn học hàm / học vị");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC047", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm",
            input = "file = .xlsx file with 1 internal lecturer row: major \"CNTT\" (Công nghệ thông tin), other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Bạn không có quyền thao tác trên ngành này")
    void UTC047_importTeachers_majorOutOfScope_returnRowError() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV003", "Lê Minh", "Cường", "cuong.lm@tlu.edu.vn", "0911222333", TLU, "CNTT", "PGS.TS.")));
        stubImportBase(ktpmHeadScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Bạn không có quyền thao tác trên ngành này");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC048", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "Email an.nv@tlu.edu.vn is already used by the account of Trần Văn Bình (not a lecturer)",
            input = "file = .xlsx file with 1 row: lecturer Nguyễn Văn An, email \"an.nv@tlu.edu.vn\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC048_importTeachers_emailUsedByOtherPerson_returnDuplicatedError() throws IOException {
        Account other = buildAccount(300L, "an.nv@tlu.edu.vn", "Trần Văn", "Bình", "0900000000", true);
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        given(accountRepository.findAllByEmailIn(eq(Set.of("an.nv@tlu.edu.vn")))).willReturn(List.of(other));
        given(teacherRepository.findAllByAccountIdIn(eq(Set.of(300L)))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Email trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC049", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "Lecturer code GV001 already belongs to another lecturer and phone 0912345678 is used by another account; email an.nv@tlu.edu.vn is not used",
            input = "file = .xlsx file with 1 row: code \"GV001\", email \"an.nv@tlu.edu.vn\", phone \"0912345678\", other fields valid",
            returns = "1 row processed with 1 error; nothing is saved",
            log = "Mã giảng viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC049_importTeachers_codeAndPhoneUsedByOthers_returnDuplicatedError() throws IOException {
        Account other = buildAccount(300L, "khac@tlu.edu.vn", "Trần Văn", "Bình", "0912345678", true);
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        given(accountRepository.findAllByEmailIn(eq(Set.of("an.nv@tlu.edu.vn")))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(other));
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(true);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Mã giảng viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC050", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0911111111) exists with a locked account; phone 0912345678 is used by another account",
            input = "file = .xlsx file with 1 row re-importing Nguyễn Văn An with the new phone \"0912345678\", other fields unchanged",
            returns = "1 row processed with 1 error; the account stays locked and nothing is saved",
            log = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC050_importTeachers_reactivatePhoneUsedByOther_returnDuplicatedError() throws IOException {
        accAn.setStatus(false);
        accAn.setPhone("0911111111");
        Account other = buildAccount(300L, "khac@tlu.edu.vn", "Trần Văn", "Bình", "0912345678", true);
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(other));

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(accAn.getStatus()).isFalse();
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC051", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = empty .xlsx file (0 bytes)",
            exception = "File import không được để trống")
    void UTC051_importTeachers_emptyFile_throwAppException() {
        given(majorScopeResolver.current()).willReturn(adminScope);
        MultipartFile file = new MockMultipartFile("file", "teachers.xlsx", XLSX_CONTENT_TYPE, new byte[0]);

        assertThatThrownBy(() -> teacherService.importTeachers(file))
                .isInstanceOf(AppException.class)
                .hasMessage("File import không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.FILE_EMPTY);
        verifyNoInteractions(accountRepository);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC052", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = teachers.docx (not an .xlsx file)",
            exception = "File import phải có định dạng .xlsx")
    void UTC052_importTeachers_invalidExtension_throwAppException() {
        given(majorScopeResolver.current()).willReturn(adminScope);
        MultipartFile file = new MockMultipartFile("file", "teachers.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "abc".getBytes());

        assertThatThrownBy(() -> teacherService.importTeachers(file))
                .isInstanceOf(AppException.class)
                .hasMessage("File import phải có định dạng .xlsx")
                .extracting("errorCode").isEqualTo(ErrorCode.FILE_INVALID_FORMAT);
        verifyNoInteractions(accountRepository);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC053", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file whose header row is \"STT\", \"Ghi chú\" (not the template header) with 1 data row",
            exception = "Dòng tiêu đề không đúng với file mẫu")
    void UTC053_importTeachers_invalidHeader_throwAppException() throws IOException {
        given(majorScopeResolver.current()).willReturn(adminScope);
        MultipartFile file = buildExcelWithHeaders(List.of("STT", "Ghi chú"), List.of(List.of("1", "abc")));

        assertThatThrownBy(() -> teacherService.importTeachers(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Dòng tiêu đề không đúng với file mẫu")
                .extracting("errorCode").isEqualTo(ErrorCode.FILE_HEADER_INVALID);
        verifyNoInteractions(accountRepository);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC054", method = "importTeachers", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin",
            input = "file = .xlsx file with the template header row and no data rows",
            exception = "File import không có dòng dữ liệu nào")
    void UTC054_importTeachers_headerOnly_throwAppException() throws IOException {
        given(majorScopeResolver.current()).willReturn(adminScope);
        MultipartFile file = buildTeacherExcel(List.of());

        assertThatThrownBy(() -> teacherService.importTeachers(file))
                .isInstanceOf(AppException.class)
                .hasMessage("File import không có dòng dữ liệu nào")
                .extracting("errorCode").isEqualTo(ErrorCode.FILE_NO_DATA);
        verifyNoInteractions(accountRepository);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC055", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is not an Admin and does not head any major",
            input = "file = .xlsx file with 1 valid lecturer row",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC055_importTeachers_noManagedMajor_throwAppException() throws IOException {
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "TS.")));

        assertThatThrownBy(() -> teacherService.importTeachers(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verifyNoInteractions(majorService, accountRepository);
    }

    // ===== createTeacher =====

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC056", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the catalog contains the major Kỹ thuật phần mềm (code KTPM) and the title Tiến sĩ; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "request = {teacherCode: \" GV001 \", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", phone: \"0912345678\", organization: null, major: \"KTPM\", academicTitle: \"TS.\"}",
            returns = "Success result (code 1000); a new active account with the Giảng viên role is created; lecturer GV001 is saved with organization \"Trường Đại học Thủy lợi\" filled in automatically, major Kỹ thuật phần mềm, title Tiến sĩ",
            log = "Thêm giáo viên thành công")
    void UTC056_createTeacher_validInternalTeacher_saveAndReturnSuccess() {
        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode(" GV001 ").firstName("Nguyễn Văn").lastName("An")
                .email("an.nv@tlu.edu.vn").phone("0912345678").major("KTPM").academicTitle("TS.")
                .build();
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");
        Account savedAccount = captureSavedAccounts().get(0);
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(lecturerRole);
        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getTeacherCode()).isEqualTo("GV001");
        assertThat(savedTeacher.getOrganization()).isEqualTo(TLU);
        assertThat(savedTeacher.getMajor()).isSameAs(majorKtpm);
        assertThat(savedTeacher.getAcademicTitle()).isSameAs(titleTs);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC057", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; email binh.tt@gmail.com, phone 0987654321 and code GV002 are not used yet",
            input = "request = {teacherCode: \"GV002\", firstName: \"Trần Thị\", lastName: \"Bình\", email: \"binh.tt@gmail.com\", phone: \"0987654321\", organization: \"Trường Đại học Bách khoa Hà Nội\", majorId: \"1\", academicTitle: \"ThS\"}",
            returns = "Success result (code 1000); the external lecturer GV002 is saved with organization \"Trường Đại học Bách khoa Hà Nội\", without a major (the submitted major is dropped), title Thạc sĩ",
            log = "Thêm giáo viên thành công")
    void UTC057_createTeacher_externalTeacherWithMajor_dropMajorAndSave() {
        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV002").firstName("Trần Thị").lastName("Bình")
                .email("binh.tt@gmail.com").phone("0987654321").organization(HUST).majorId("1").academicTitle("ThS")
                .build();
        stubImportBase(adminScope);
        stubNewIdentity("binh.tt@gmail.com", "0987654321");
        given(teacherRepository.findByTeacherCode(eq("GV002"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV002"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");
        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getOrganization()).isEqualTo(HUST);
        assertThat(savedTeacher.getMajor()).isNull();
        assertThat(savedTeacher.getAcademicTitle()).isSameAs(titleThs);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC058", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; the lecturer data is new",
            input = "request = {teacherCode: \"GV001\", email: \"an.nv@tlu.edu.vn\", major: null, organization: null, other fields valid}",
            returns = "Success result (code 1000); the lecturer is saved with the Head's major Kỹ thuật phần mềm and organization \"Trường Đại học Thủy lợi\"",
            log = "Thêm giáo viên thành công")
    void UTC058_createTeacher_headOfMajorNoMajor_useManagedMajor() {
        TeacherCreationRequest request = validCreationRequest(null);
        stubImportBase(ktpmHeadScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");
        Teacher savedTeacher = captureSavedTeachers().get(0);
        assertThat(savedTeacher.getMajor()).isSameAs(majorKtpm);
        assertThat(savedTeacher.getOrganization()).isEqualTo(TLU);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC059", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the lecturer data is new",
            input = "request = {teacherCode: \"GV001\", majorPublicId: Kỹ thuật phần mềm, other fields valid}",
            returns = "Success result (code 1000); the lecturer is saved with the major Kỹ thuật phần mềm",
            log = "Thêm giáo viên thành công")
    void UTC059_createTeacher_majorByPublicId_resolveMajor() {
        TeacherCreationRequest request = validCreationRequest(null);
        request.setMajorPublicId(majorKtpm.getPublicId());
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);
        given(majorService.getMajorEntity(eq(majorKtpm.getPublicId().toString()))).willReturn(majorKtpm);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");
        assertThat(captureSavedTeachers().get(0).getMajor()).isSameAs(majorKtpm);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC060", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the lecturer data is new",
            input = "request = {teacherCode: \"GV001\", majorId: \"2\" (Công nghệ thông tin), other fields valid}",
            returns = "Success result (code 1000); the lecturer is saved with the major Công nghệ thông tin",
            log = "Thêm giáo viên thành công")
    void UTC060_createTeacher_majorByNumericId_resolveMajor() {
        TeacherCreationRequest request = validCreationRequest(null);
        request.setMajorId("2");
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(captureSavedTeachers().get(0).getMajor()).isSameAs(majorCntt);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC061", method = "createTeacher", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, major Kỹ thuật phần mềm, Tiến sĩ) exists with a locked account and has a supervising limit of 3 students in the current semester Học kỳ 1 năm học 2025-2026; code GV009 is not used",
            input = "request = {teacherCode: \"GV009\", email: \"an.nv@tlu.edu.vn\", maxStudents: 5, other fields same as the current profile}",
            returns = "Success result (code 1000); the account is unlocked, the code becomes GV009 and the supervising limit in the current semester becomes 5",
            log = "Đã kích hoạt lại và cập nhật: Mã giảng viên, Hạn mức")
    void UTC061_createTeacher_lockedTeacherNewCodeAndLimit_reactivateAndUpdate() {
        accAn.setStatus(false);
        SemesterAdvisor sa = advisor(teacherAn, ActiveStatus.ACTIVE);
        sa.setMaxStudents(3);
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setTeacherCode("GV009");
        request.setMaxStudents(5);
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));
        given(teacherRepository.findByTeacherCode(eq("GV009"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCodeAndIdNot(eq("GV009"), eq(200L))).willReturn(false);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(currentSemester));
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(eq(10L), eq(200L))).willReturn(Optional.of(sa));

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã kích hoạt lại và cập nhật: Mã giảng viên, Hạn mức");
        assertThat(accAn.getStatus()).isTrue();
        assertThat(teacherAn.getTeacherCode()).isEqualTo("GV009");
        assertThat(sa.getMaxStudents()).isEqualTo(5);
        verify(semesterAdvisorRepository).save(sa);
        assertThat(captureSavedAccounts()).containsExactly(accAn);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC062", method = "createTeacher", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, major Kỹ thuật phần mềm, Tiến sĩ) already exists with an active account",
            input = "request = {teacherCode: \"GV001\", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", phone: \"0912345678\", major: \"KTPM\", academicTitle: \"TS.\"}",
            returns = "Warning result (code 1100); nothing is saved",
            log = "Giáo viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC062_createTeacher_activeTeacherSameCodeSameInfo_returnWarning() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.of(teacherAn));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1100);
        assertThat(result.getMessage()).isEqualTo("Giáo viên đã có trong hệ thống, thông tin không thay đổi");
        verify(accountRepository, never()).saveAll(anyList());
        verify(teacherRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC063", method = "createTeacher", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, major Kỹ thuật phần mềm, Tiến sĩ) exists with a locked account",
            input = "request = {teacherCode: \"GV001\", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", phone: \"0912345678\", major: \"KTPM\", academicTitle: \"TS.\"}",
            returns = "Success result (code 1000); the account of Nguyễn Văn An is unlocked",
            log = "Đã kích hoạt lại tài khoản giáo viên")
    void UTC063_createTeacher_lockedTeacherSameCode_reactivate() {
        accAn.setStatus(false);
        TeacherCreationRequest request = validCreationRequest("KTPM");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.of(teacherAn));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã kích hoạt lại tài khoản giáo viên");
        assertThat(accAn.getStatus()).isTrue();
        assertThat(captureSavedAccounts()).containsExactly(accAn);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC064", method = "createTeacher", type = Type.ABNORMAL,
            input = "request = {teacherCode: \"   \", other fields valid}",
            exception = "Mã giảng viên không được để trống")
    void UTC064_createTeacher_blankTeacherCode_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setTeacherCode("   ");

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã giảng viên không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_CODE_EMPTY);
        verifyNoInteractions(teacherRepository, accountRepository, majorScopeResolver);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC065", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "Lecturer code GV001 already belongs to lecturer Lê Minh Cường",
            input = "request = {teacherCode: \"GV001\", email: \"an.nv@tlu.edu.vn\" (lecturer Nguyễn Văn An), other fields valid}",
            exception = "Mã giảng viên đã tồn tại trong hệ thống")
    void UTC065_createTeacher_codeUsedByOtherTeacher_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.of(teacherCuong));

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã giảng viên đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_CODE_EXIST);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC066", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "request = {teacherCode: \"GV001\", email: \"an.nv@tlu.edu.vn\" (internal lecturer), major: null, other fields valid}",
            exception = "Ngành học không được để trống")
    void UTC066_createTeacher_internalWithoutMajor_throwAppException() {
        TeacherCreationRequest request = validCreationRequest(null);
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(majorScopeResolver.current()).willReturn(adminScope);

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_EMPTY);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC067", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; the major \"Kinh tế\" is not in the major catalog",
            input = "request = {teacherCode: \"GV001\", major: \"Kinh tế\", other fields valid}",
            exception = "Ngành học không tồn tại trong hệ thống")
    void UTC067_createTeacher_majorNotInCatalog_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("Kinh tế");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_INVALID);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC068", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm",
            input = "request = {teacherCode: \"GV001\", major: \"CNTT\" (Công nghệ thông tin), other fields valid}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC068_createTeacher_majorOutOfScope_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("CNTT");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC069", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "request = {teacherCode: \"GV001\", phone: \"09123\", other fields valid}",
            exception = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
    void UTC069_createTeacher_invalidPhone_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setPhone("09123");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        stubImportBase(adminScope);

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
                .extracting("errorCode").isEqualTo(ErrorCode.PHONE_INVALID);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC070", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "Email an.nv@tlu.edu.vn is already used by the account of Lê Trung Đức (not a lecturer)",
            input = "request = {teacherCode: \"GV001\", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", other fields valid}",
            exception = "Email trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC070_createTeacher_emailUsedByOtherAccount_throwAppException() {
        Account other = buildAccount(300L, "an.nv@tlu.edu.vn", "Lê Trung", "Đức", "0900000000", true);
        TeacherCreationRequest request = validCreationRequest("KTPM");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);
        stubImportBase(adminScope);
        given(accountRepository.findAllByEmailIn(eq(Set.of("an.nv@tlu.edu.vn")))).willReturn(List.of(other));
        given(teacherRepository.findAllByAccountIdIn(eq(Set.of(300L)))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of());
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Email trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC071", method = "createTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is not an Admin and does not head any major",
            input = "request = {teacherCode: \"GV001\", other fields valid}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC071_createTeacher_noManagedMajor_throwAppException() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of()));

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // ===== getAvailableTeachers =====

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC072", method = "getAvailableTeachers", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026, lecturers Nguyễn Văn An, Trần Thị Bình and Lê Minh Cường are not yet assigned as supervisors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \" TLU.EDU.VN \"",
            returns = "The returned list contains 2 lecturers with a @tlu.edu.vn email: \"Nguyễn Văn An\" and \"Lê Minh Cường\"")
    void UTC072_getAvailableTeachers_semesterAndKeyword_returnMatchingTeachers() {
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(teacherRepository.findAvailableTeachersForSemester(eq(10L)))
                .willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAvailableTeachers(currentSemester.getPublicId(), " TLU.EDU.VN ");

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An", "Lê Minh Cường");
    }

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC073", method = "getAvailableTeachers", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is the current semester; lecturers Nguyễn Văn An and Trần Thị Bình are not yet assigned as supervisors",
            input = "semesterId = null\n" +
                    "keyword = null",
            returns = "The current semester is used; the returned list contains 2 lecturers: \"Nguyễn Văn An\" and \"Trần Thị Bình\"")
    void UTC073_getAvailableTeachers_nullSemester_useCurrentSemester() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.of(currentSemester));
        given(teacherRepository.findAvailableTeachersForSemester(eq(10L))).willReturn(List.of(teacherAn, teacherBinh));

        List<TeacherResponse> result = teacherService.getAvailableTeachers((UUID) null, null);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An", "Trần Thị Bình");
    }

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC074", method = "getAvailableTeachers", type = Type.BOUNDARY,
            precondition = "In Học kỳ 1 năm học 2025-2026, lecturers Nguyễn Văn An, Trần Thị Bình and Lê Minh Cường are not yet assigned as supervisors",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "keyword = \"   \"",
            returns = "A keyword containing only spaces is ignored; the returned list contains all 3 lecturers")
    void UTC074_getAvailableTeachers_blankKeyword_returnAllTeachers() {
        given(semesterService.getSemesterEntity(eq(currentSemester.getPublicId()))).willReturn(currentSemester);
        given(teacherRepository.findAvailableTeachersForSemester(eq(10L)))
                .willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAvailableTeachers(currentSemester.getPublicId(), "   ");

        assertThat(result).extracting(TeacherResponse::getName)
                .containsExactly("Nguyễn Văn An", "Trần Thị Bình", "Lê Minh Cường");
    }

    // getAvailableTeachers(UUID semesterId, String keyword)
    @Test
    @UnitTestCase(id = "UTC075", method = "getAvailableTeachers", type = Type.ABNORMAL,
            precondition = "There is no current semester",
            input = "semesterId = null\n" +
                    "keyword = null",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC075_getAvailableTeachers_noCurrentSemester_throwAppException() {
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getAvailableTeachers((UUID) null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy học kỳ yêu cầu")
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verifyNoInteractions(teacherRepository);
    }

    // ===== updateTeacher =====

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC076", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (GV001, Tiến sĩ, major Kỹ thuật phần mềm) exists; code GV010, email anh.nv@tlu.edu.vn and phone 0999888777 are not used by anyone else",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {teacherCode: \"GV010\", firstName: \"Nguyễn Văn\", lastName: \"Anh\", email: \"  ANH.NV@TLU.EDU.VN \", phone: \"0999888777\", academicTitleId: Phó Giáo sư, majorId: \"2\" (Công nghệ thông tin)}",
            returns = "The lecturer is updated and saved: code GV010, name \"Nguyễn Văn Anh\", email anh.nv@tlu.edu.vn, phone 0999888777, title Phó Giáo sư, major Công nghệ thông tin")
    void UTC076_updateTeacher_allFieldsByPublicId_saveChanges() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder()
                .teacherCode("GV010").firstName("Nguyễn Văn").lastName("Anh")
                .email("  ANH.NV@TLU.EDU.VN ").phone("0999888777").academicTitleId(3L).majorId("2")
                .build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(teacherRepository.existsByTeacherCodeAndIdNot(eq("GV010"), eq(200L))).willReturn(false);
        given(accountRepository.existsByEmail(eq("anh.nv@tlu.edu.vn"))).willReturn(false);
        given(accountRepository.findByPhone(eq("0999888777"))).willReturn(Optional.empty());
        given(academicTitleRepository.findById(eq(3L))).willReturn(Optional.of(titlePgs));
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        teacherService.updateTeacher(teacherAn.getPublicId().toString(), request);

        assertThat(teacherAn.getTeacherCode()).isEqualTo("GV010");
        assertThat(accAn.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(accAn.getLastName()).isEqualTo("Anh");
        assertThat(accAn.getEmail()).isEqualTo("anh.nv@tlu.edu.vn");
        assertThat(accAn.getPhone()).isEqualTo("0999888777");
        assertThat(teacherAn.getAcademicTitle()).isSameAs(titlePgs);
        assertThat(teacherAn.getMajor()).isSameAs(majorCntt);
        verify(accountRepository).save(accAn);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC077", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ, major Kỹ thuật phần mềm) exists; the catalog contains the title Thạc sĩ",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {name: \"TS. Trần Quốc Bảo\", academicTitle: \"Thạc sĩ\", other fields not sent}",
            returns = "The lecturer is saved with first name \"Trần Quốc\", last name \"Bảo\" (the title prefix is removed from the name), title Thạc sĩ; the major Kỹ thuật phần mềm is kept")
    void UTC077_updateTeacher_fullNameAndTitleTextByNumericId_saveChanges() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder()
                .name("TS. Trần Quốc Bảo").academicTitle("Thạc sĩ")
                .build();
        given(teacherRepository.findById(eq(200L))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(academicTitleRepository.findByText(eq("Thạc sĩ"))).willReturn(Optional.of(titleThs));

        teacherService.updateTeacher("200", request);

        assertThat(accAn.getFirstName()).isEqualTo("Trần Quốc");
        assertThat(accAn.getLastName()).isEqualTo("Bảo");
        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleThs);
        assertThat(teacherAn.getMajor()).isSameAs(majorKtpm);
        verify(accountRepository).save(accAn);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC078", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (GV001, Trường Đại học Thủy lợi, major Kỹ thuật phần mềm) exists; email an.nv@gmail.com is not used",
            input = "id = \"GV001\"\n" +
                    "request = {organization: \"Trường Đại học Bách khoa Hà Nội\", email: \"an.nv@gmail.com\", other fields not sent}",
            returns = "The lecturer becomes an external lecturer: organization \"Trường Đại học Bách khoa Hà Nội\", email an.nv@gmail.com, the major is removed; changes are saved")
    void UTC078_updateTeacher_switchToExternalByCode_clearMajor() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder()
                .organization(HUST).email("an.nv@gmail.com")
                .build();
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(accountRepository.existsByEmail(eq("an.nv@gmail.com"))).willReturn(false);

        teacherService.updateTeacher("GV001", request);

        assertThat(teacherAn.getOrganization()).isEqualTo(HUST);
        assertThat(accAn.getEmail()).isEqualTo("an.nv@gmail.com");
        assertThat(teacherAn.getMajor()).isNull();
        verify(accountRepository).save(accAn);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC079", method = "updateTeacher", type = Type.ABNORMAL,
            input = "id = \"   \"\n" +
                    "request = {phone: \"0999888777\"}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC079_updateTeacher_blankId_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0999888777").build();

        assertThatThrownBy(() -> teacherService.updateTeacher("   ", request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verifyNoInteractions(teacherRepository, accountRepository);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC080", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer has the code GV999",
            input = "id = \"GV999\"\n" +
                    "request = {phone: \"0999888777\"}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC080_updateTeacher_notFound_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0999888777").build();
        given(teacherRepository.findByTeacherCode(eq("GV999"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.updateTeacher("GV999", request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC081", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; lecturer Lê Minh Cường belongs to the major Công nghệ thông tin",
            input = "id = lecturer Lê Minh Cường\n" +
                    "request = {phone: \"0999888777\"}",
            exception = "Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
    void UTC081_updateTeacher_teacherOfOtherMajor_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0999888777").build();
        given(teacherRepository.findByPublicId(eq(teacherCuong.getPublicId()))).willReturn(Optional.of(teacherCuong));
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherCuong.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);
        assertThat(accCuong.getPhone()).isEqualTo("0911222333");
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC082", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; lecturer code GV003 already belongs to lecturer Lê Minh Cường",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {teacherCode: \"GV003\"}",
            exception = "Mã giảng viên đã tồn tại trong hệ thống")
    void UTC082_updateTeacher_codeUsedByOther_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().teacherCode("GV003").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(teacherRepository.existsByTeacherCodeAndIdNot(eq("GV003"), eq(200L))).willReturn(true);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã giảng viên đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_CODE_EXIST);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC083", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An exists",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {email: \"an.nv@yahoo.com\"}",
            exception = "Email giáo viên phải có đuôi @tlu.edu.vn (trong trường) hoặc @gmail.com (ngoài trường)")
    void UTC083_updateTeacher_emailDomainInvalid_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().email("an.nv@yahoo.com").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Email giáo viên phải có đuôi @tlu.edu.vn (trong trường) hoặc @gmail.com (ngoài trường)")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_EMAIL_DOMAIN_INVALID);
        verify(accountRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC084", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; email cuong.lm@tlu.edu.vn is already used by lecturer Lê Minh Cường",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {email: \"cuong.lm@tlu.edu.vn\"}",
            exception = "Email đã tồn tại trong hệ thống")
    void UTC084_updateTeacher_emailExists_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().email("cuong.lm@tlu.edu.vn").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(accountRepository.existsByEmail(eq("cuong.lm@tlu.edu.vn"))).willReturn(true);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Email đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_EXIST);
        verify(accountRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC085", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; phone 0911222333 is already used by lecturer Lê Minh Cường",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {phone: \"0911222333\"}",
            exception = "Số điện thoại đã tồn tại trong hệ thống")
    void UTC085_updateTeacher_phoneUsedByOther_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0911222333").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(accountRepository.findByPhone(eq("0911222333"))).willReturn(Optional.of(accCuong));

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Số điện thoại đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC086", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; the selected academic title does not exist in the catalog",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {academicTitleId: non-existent academic title}",
            exception = "Học hàm, học vị không hợp lệ")
    void UTC086_updateTeacher_academicTitleNotFound_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().academicTitleId(99L).build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(academicTitleRepository.findById(eq(99L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Học hàm, học vị không hợp lệ")
                .extracting("errorCode").isEqualTo(ErrorCode.ACADEMIC_TITLE_INVALID);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC087", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; internal lecturer Nguyễn Văn An belongs to the major Kỹ thuật phần mềm",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {majorId: \"\"}",
            exception = "Ngành học không được để trống")
    void UTC087_updateTeacher_clearMajorOfInternalTeacher_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().majorId("").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_EMPTY);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC088", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; the major \"Kinh tế\" is not in the major catalog",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {majorId: \"Kinh tế\"}",
            exception = "Ngành học không tồn tại trong hệ thống")
    void UTC088_updateTeacher_majorNotInCatalog_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().majorId("Kinh tế").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_INVALID);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC089", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; lecturer Nguyễn Văn An belongs to the major Kỹ thuật phần mềm",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {majorId: \"CNTT\" (Công nghệ thông tin)}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC089_updateTeacher_moveToMajorOutOfScope_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().majorId("CNTT").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền thao tác trên ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        assertThat(teacherAn.getMajor()).isSameAs(majorKtpm);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC090", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; internal lecturer Nguyễn Văn An (Trường Đại học Thủy lợi) currently has no major",
            input = "id = lecturer Nguyễn Văn An\n" +
                    "request = {phone: \"0912345678\", major fields not sent}",
            exception = "Ngành học không được để trống")
    void UTC090_updateTeacher_internalTeacherWithoutMajor_throwAppException() {
        teacherAn.setMajor(null);
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0912345678").build();
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherAn.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_EMPTY);
        verify(teacherRepository, never()).save(any());
    }

    // ===== deleteTeacher =====

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC091", method = "deleteTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An has no thesis topics and no supervisor registrations",
            input = "id = lecturer Nguyễn Văn An",
            returns = "The supervisor assignments of the lecturer are removed, then the lecturer profile and the account are deleted")
    void UTC091_deleteTeacher_noRelatedData_hardDelete() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(thesisTopicService.hasTopicsWithTeacher(eq(200L))).willReturn(false);
        given(advisorRegistrationService.hasRegistrationsWithLecturer(eq(200L))).willReturn(false);

        teacherService.deleteTeacher(teacherAn.getPublicId().toString());

        verify(semesterAdvisorRepository).deleteAllByTeacherId(eq(200L));
        verify(teacherRepository).delete(teacherAn);
        verify(accountRepository).delete(accAn);
        verify(accountRepository, never()).save(any());
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC092", method = "deleteTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An has no thesis topics and no supervisor registrations, but his profile is still referenced by other data so it cannot be physically deleted",
            input = "id = lecturer Nguyễn Văn An",
            returns = "The lecturer is not deleted; instead the account is locked (deactivated) and saved")
    void UTC092_deleteTeacher_hardDeleteFails_deactivateAccount() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(thesisTopicService.hasTopicsWithTeacher(eq(200L))).willReturn(false);
        given(advisorRegistrationService.hasRegistrationsWithLecturer(eq(200L))).willReturn(false);
        willThrow(new RuntimeException("Cannot delete or update a parent row")).given(teacherRepository).delete(teacherAn);

        teacherService.deleteTeacher(teacherAn.getPublicId().toString());

        assertThat(accAn.getStatus()).isFalse();
        verify(accountRepository).save(accAn);
        verify(accountRepository, never()).delete(any());
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC093", method = "deleteTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; external lecturer Trần Thị Bình (no major) has no thesis topics and no supervisor registrations",
            input = "id = lecturer Trần Thị Bình",
            returns = "The external lecturer Trần Thị Bình and the account are deleted")
    void UTC093_deleteTeacher_headOfMajorDeletesExternalTeacher_hardDelete() {
        given(teacherRepository.findByPublicId(eq(teacherBinh.getPublicId()))).willReturn(Optional.of(teacherBinh));
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        given(thesisTopicService.hasTopicsWithTeacher(eq(201L))).willReturn(false);
        given(advisorRegistrationService.hasRegistrationsWithLecturer(eq(201L))).willReturn(false);

        teacherService.deleteTeacher(teacherBinh.getPublicId().toString());

        verify(semesterAdvisorRepository).deleteAllByTeacherId(eq(201L));
        verify(teacherRepository).delete(teacherBinh);
        verify(accountRepository).delete(accBinh);
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC094", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; lecturer Lê Minh Cường belongs to the major Công nghệ thông tin",
            input = "id = lecturer Lê Minh Cường",
            exception = "Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
    void UTC094_deleteTeacher_teacherOfOtherMajor_throwAppException() {
        given(teacherRepository.findByPublicId(eq(teacherCuong.getPublicId()))).willReturn(Optional.of(teacherCuong));
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);

        assertThatThrownBy(() -> teacherService.deleteTeacher(teacherCuong.getPublicId().toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);
        verify(teacherRepository, never()).delete(any());
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC095", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An is the supervisor of at least one thesis topic",
            input = "id = lecturer Nguyễn Văn An",
            exception = "Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan")
    void UTC095_deleteTeacher_hasThesisTopics_throwAppException() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(thesisTopicService.hasTopicsWithTeacher(eq(200L))).willReturn(true);

        assertThatThrownBy(() -> teacherService.deleteTeacher(teacherAn.getPublicId().toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS);
        verify(teacherRepository, never()).delete(any());
        verifyNoInteractions(semesterAdvisorRepository);
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC096", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An has no thesis topics but has received supervisor registrations from students",
            input = "id = lecturer Nguyễn Văn An",
            exception = "Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan")
    void UTC096_deleteTeacher_hasAdvisorRegistrations_throwAppException() {
        given(teacherRepository.findByPublicId(eq(teacherAn.getPublicId()))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(thesisTopicService.hasTopicsWithTeacher(eq(200L))).willReturn(false);
        given(advisorRegistrationService.hasRegistrationsWithLecturer(eq(200L))).willReturn(true);

        assertThatThrownBy(() -> teacherService.deleteTeacher(teacherAn.getPublicId().toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_HAS_ASSIGNED_STUDENTS);
        verify(teacherRepository, never()).delete(any());
        verifyNoInteractions(semesterAdvisorRepository);
    }

    // deleteTeacher(String id)
    @Test
    @UnitTestCase(id = "UTC097", method = "deleteTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer has the identifier or code \"999\"",
            input = "id = \"999\"",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC097_deleteTeacher_notFound_throwAppException() {
        given(teacherRepository.findById(eq(999L))).willReturn(Optional.empty());
        given(teacherRepository.findByTeacherCode(eq("999"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.deleteTeacher("999"))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verify(teacherRepository, never()).delete(any());
        verifyNoInteractions(majorScopeResolver, accountRepository);
    }

    // ===== getMyInfo =====

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC098", method = "getMyInfo", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (code GV001, TS. - Tiến sĩ, " + TLU + ", major Kỹ thuật phần mềm, faculty Công nghệ thông tin) is logged in and has a lecturer profile",
            input = "N/A",
            returns = "The personal information of the logged-in lecturer is returned: code GV001, academic title TS. (Tiến sĩ), name \"Nguyễn Văn An\", email an.nv@tlu.edu.vn, phone 0912345678, organization " + TLU + ", major Kỹ thuật phần mềm, faculty Công nghệ thông tin")
    void UTC098_getMyInfo_hasProfile_returnInfo() {
        TeacherMyInfoResponse info = new TeacherMyInfoResponse("GV001", "TS.", "Tiến sĩ", "Nguyễn Văn An",
                "an.nv@tlu.edu.vn", "0912345678", TLU, "Kỹ thuật phần mềm", "Công nghệ thông tin");
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.findMyInfo(eq(100L))).willReturn(Optional.of(info));

        TeacherMyInfoResponse result = teacherService.getMyInfo();

        assertThat(result.getTeacherCode()).isEqualTo("GV001");
        assertThat(result.getAcademicTitle()).isEqualTo("TS.");
        assertThat(result.getAcademicTitleName()).isEqualTo("Tiến sĩ");
        assertThat(result.getName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getEmail()).isEqualTo("an.nv@tlu.edu.vn");
        assertThat(result.getPhone()).isEqualTo("0912345678");
        assertThat(result.getOrganization()).isEqualTo(TLU);
        assertThat(result.getMajorName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getFacultyName()).isEqualTo("Công nghệ thông tin");
        verify(teacherRepository).findMyInfo(eq(100L));
    }

    // getMyInfo()
    @Test
    @UnitTestCase(id = "UTC099", method = "getMyInfo", type = Type.ABNORMAL,
            precondition = "The logged-in account Nguyễn Văn An has a lecturer role but no lecturer profile in the system",
            input = "N/A",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC099_getMyInfo_noProfile_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.findMyInfo(eq(100L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getMyInfo())
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
    }

    // ===== updateMyInfo =====

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC100", method = "updateMyInfo", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (phone 0912345678) is logged in and has a lecturer profile; phone 0912000111 is not used by any account",
            input = "request = {firstName: \"Phạm Văn\", lastName: \"Bảo\", phone: \"0912000111\"}",
            returns = "The account is saved with first name \"Phạm Văn\", last name \"Bảo\", phone 0912000111",
            log = "\"Đã cập nhật: Họ, Tên, Số điện thoại\"")
    void UTC100_updateMyInfo_changeAllFields_saveAndReturnChangedFields() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912000111")))).willReturn(List.of());

        TeacherCreationResult result = teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Phạm Văn", "Bảo", "0912000111"));

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Họ, Tên, Số điện thoại");
        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(100L);
        assertThat(captor.getValue().getFirstName()).isEqualTo("Phạm Văn");
        assertThat(captor.getValue().getLastName()).isEqualTo("Bảo");
        assertThat(captor.getValue().getPhone()).isEqualTo("0912000111");
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC101", method = "updateMyInfo", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (phone 0912345678) is logged in and has a lecturer profile; phone 0912345679 is not used by any account",
            input = "request = {firstName: \"  Nguyễn   Văn \", lastName: \" Anh \", phone: \" 0912345679 \"}",
            returns = "Extra spaces are removed before saving: the account is saved with first name \"Nguyễn Văn\", last name \"Anh\", phone 0912345679; only the actually changed fields are reported",
            log = "\"Đã cập nhật: Tên, Số điện thoại\"")
    void UTC101_updateMyInfo_extraSpaces_saveNormalizedValues() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345679")))).willReturn(List.of());

        TeacherCreationResult result = teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("  Nguyễn   Văn ", " Anh ", " 0912345679 "));

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Tên, Số điện thoại");
        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        assertThat(captor.getValue().getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(captor.getValue().getLastName()).isEqualTo("Anh");
        assertThat(captor.getValue().getPhone()).isEqualTo("0912345679");
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC102", method = "updateMyInfo", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An (phone 0912345678) is logged in and has a lecturer profile; phone 0912345678 is used only by his own account",
            input = "request = {firstName: \"Nguyễn Văn\", lastName: \"Anh\", phone: \"0912345678\"}",
            returns = "The phone is not reported as duplicated; the account is saved with last name \"Anh\" and phone 0912345678 kept",
            log = "\"Đã cập nhật: Tên\"")
    void UTC102_updateMyInfo_ownPhoneKept_notDuplicated() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(accAn));

        TeacherCreationResult result = teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Nguyễn Văn", "Anh", "0912345678"));

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Đã cập nhật: Tên");
        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        assertThat(captor.getValue().getLastName()).isEqualTo("Anh");
        assertThat(captor.getValue().getPhone()).isEqualTo("0912345678");
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC103", method = "updateMyInfo", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An (phone 0912345678) is logged in and has a lecturer profile",
            input = "request = {firstName: \"Nguyễn Văn\", lastName: \"An\", phone: \"0912345678\"}",
            returns = "Warning code 1104 is returned and the account is not saved",
            log = "\"Thông tin giảng viên không thay đổi\"")
    void UTC103_updateMyInfo_sameInfo_returnNoChange() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0912345678")))).willReturn(List.of(accAn));

        TeacherCreationResult result = teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Nguyễn Văn", "An", "0912345678"));

        assertThat(result.getCode()).isEqualTo(1104);
        assertThat(result.getMessage()).isEqualTo("Thông tin giảng viên không thay đổi");
        verify(accountRepository, never()).save(any());
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC104", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "The logged-in account Nguyễn Văn An has a lecturer role but no lecturer profile in the system",
            input = "request = {firstName: \"Nguyễn Văn\", lastName: \"Anh\", phone: \"0912345678\"}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC104_updateMyInfo_noProfile_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(false);

        assertThatThrownBy(() -> teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Nguyễn Văn", "Anh", "0912345678")))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verifyNoInteractions(accountRepository);
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC105", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is logged in and has a lecturer profile",
            input = "request = {firstName: \"Nguyễn Văn\", lastName: \"An\", phone: \"091234567\"}",
            exception = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
    void UTC105_updateMyInfo_phoneNineDigits_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);

        assertThatThrownBy(() -> teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Nguyễn Văn", "An", "091234567")))
                .isInstanceOf(AppException.class)
                .hasMessage("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
                .extracting("errorCode").isEqualTo(ErrorCode.PHONE_INVALID);
        verifyNoInteractions(accountRepository);
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC106", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is logged in and has a lecturer profile",
            input = "request = {firstName: \"\", lastName: \"An1\", phone: \"0912345678\"}",
            exception = "Họ và Tên không hợp lệ, vui lòng kiểm tra lại")
    void UTC106_updateMyInfo_emptyFirstNameAndInvalidLastName_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);

        assertThatThrownBy(() -> teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("", "An1", "0912345678")))
                .isInstanceOf(AppException.class)
                .hasMessage("Họ và Tên không hợp lệ, vui lòng kiểm tra lại")
                .extracting("errorCode").isEqualTo(ErrorCode.ROW_INFO_INVALID);
        verifyNoInteractions(accountRepository);
    }

    // updateMyInfo(TeacherMyInfoUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC107", method = "updateMyInfo", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is logged in and has a lecturer profile; phone 0987654321 is already used by lecturer Trần Thị Bình",
            input = "request = {firstName: \"Nguyễn Văn\", lastName: \"An\", phone: \"0987654321\"}",
            exception = "Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC107_updateMyInfo_phoneUsedByOther_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(accAn);
        given(teacherRepository.existsByAccount_Id(eq(100L))).willReturn(true);
        given(accountRepository.findAllByPhoneIn(eq(Set.of("0987654321")))).willReturn(List.of(accBinh));

        assertThatThrownBy(() -> teacherService.updateMyInfo(
                new TeacherMyInfoUpdateRequest("Nguyễn Văn", "An", "0987654321")))
                .isInstanceOf(AppException.class)
                .hasMessage("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).save(any());
    }

    // ===== validateNewTeachers / createNewTeachers (giáo viên mới khi import GVHD) =====

    // validateNewTeachers(List<TeacherCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC131", method = "validateNewTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "requests = [{GV001, Nguyễn Văn An, an.nv@tlu.edu.vn, 0912345678, organization empty, major KTPM, TS.}, {GV002, Trần Thị Bình, binh.tt@tlu.edu.vn, phone empty, major KTPM, TS.}]",
            returns = "[null, \"" + "Số điện thoại không được để trống" + "\"]: the first lecturer is valid (organization filled in as Trường Đại học Thủy lợi), the second misses the phone. Nothing is saved")
    void UTC131_validateNewTeachers_mixedRows_returnErrorPerRowWithoutSaving() {
        TeacherCreationRequest valid = validCreationRequest("KTPM");
        TeacherCreationRequest noPhone = TeacherCreationRequest.builder()
                .teacherCode("GV002").firstName("Trần Thị").lastName("Bình")
                .email("binh.tt@tlu.edu.vn").phone("").major("KTPM").academicTitle("TS.")
                .build();
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        List<String> result = teacherService.validateNewTeachers(List.of(valid, noPhone));

        assertThat(result).containsExactly(null, ErrorCode.PHONE_EMPTY.getMessage());
        verify(accountRepository, never()).saveAll(anyList());
        verify(teacherRepository, never()).saveAll(anyList());
    }

    // validateNewTeachers(List<TeacherCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC132", method = "validateNewTeachers", type = Type.ABNORMAL,
            precondition = "Email an.nv@tlu.edu.vn already belongs to the locked lecturer Nguyễn Văn An (code GV009)",
            input = "requests = [{GV001, Nguyễn Văn An, an.nv@tlu.edu.vn, 0912345678, major KTPM, TS.}]",
            returns = "[\"Email trùng với tài khoản đã tồn tại trong hệ thống\"]; the existing lecturer is not reactivated or changed")
    void UTC132_validateNewTeachers_emailOfExistingTeacher_returnDuplicateWithoutChanging() {
        Account account = buildAccount(200L, "an.nv@tlu.edu.vn", "Nguyễn Văn", "An", "0912345678", false);
        Teacher existing = buildTeacher(100L, "GV009", TLU, majorKtpm, titleThs, account);
        stubImportBase(adminScope);
        stubExistingIdentity(account, existing, "0912345678", List.of(account));

        List<String> result = teacherService.validateNewTeachers(List.of(validCreationRequest("KTPM")));

        assertThat(result).containsExactly("Email trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(account.getStatus()).isFalse();
        assertThat(existing.getTeacherCode()).isEqualTo("GV009");
        assertThat(existing.getAcademicTitle()).isSameAs(titleThs);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // createNewTeachers(List<TeacherCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC133", method = "createNewTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "requests = [{GV001, Nguyễn Văn An, an.nv@tlu.edu.vn, 0912345678, organization empty, major KTPM, TS.}]",
            returns = "A new active account with the Giảng viên role and lecturer GV001 (Trường Đại học Thủy lợi, Kỹ thuật phần mềm, Tiến sĩ) are saved and the saved lecturer is returned")
    void UTC133_createNewTeachers_validRow_saveAndReturnTeacher() {
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        List<Teacher> result = teacherService.createNewTeachers(List.of(validCreationRequest("KTPM")));

        Account savedAccount = captureSavedAccounts().get(0);
        assertThat(savedAccount.getStatus()).isTrue();
        assertThat(savedAccount.getRoles()).containsExactly(lecturerRole);
        List<Teacher> savedTeachers = captureSavedTeachers();
        assertThat(result).containsExactlyElementsOf(savedTeachers);
        assertThat(result.get(0).getTeacherCode()).isEqualTo("GV001");
        assertThat(result.get(0).getOrganization()).isEqualTo(TLU);
        assertThat(result.get(0).getMajor()).isSameAs(majorKtpm);
        assertThat(result.get(0).getAcademicTitle()).isSameAs(titleTs);
        assertThat(result.get(0).getAccount()).isSameAs(savedAccount);
    }

    // createNewTeachers(List<TeacherCreationRequest> requests)
    @Test
    @UnitTestCase(id = "UTC134", method = "createNewTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin",
            input = "requests = [{GV001, Nguyễn Văn An, an.nv@tlu.edu.vn, phone \"09123\", major KTPM, TS.}]",
            exception = "Giáo viên an.nv@tlu.edu.vn: Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
    void UTC134_createNewTeachers_invalidRow_throwAppExceptionWithoutSaving() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setPhone("09123");
        stubImportBase(adminScope);

        assertThatThrownBy(() -> teacherService.createNewTeachers(List.of(request)))
                .isInstanceOf(AppException.class)
                .hasMessage("Giáo viên an.nv@tlu.edu.vn: Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
                .extracting("errorCode").isEqualTo(ErrorCode.PHONE_INVALID);
        verify(accountRepository, never()).saveAll(anyList());
        verify(teacherRepository, never()).saveAll(anyList());
    }
    // ===== Helper =====

    // Stub chung cho pipeline thêm giáo viên: phạm vi ngành, danh mục ngành, danh mục học hàm
    private void stubImportBase(MajorScope scope) {
        given(majorScopeResolver.current()).willReturn(scope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(academicTitleRepository.findAll()).willReturn(List.of(titleThs, titleTs, titlePgs, titleGs));
    }

    // Email, SĐT chưa ai dùng; role LECTURER đã có
    private void stubNewIdentity(String email, String phone) {
        given(accountRepository.findAllByEmailIn(eq(Set.of(email)))).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(eq(Set.of(phone)))).willReturn(List.of());
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));
    }

    // Email đã thuộc về giáo viên có sẵn; phoneOwners là các tài khoản đang giữ SĐT trong dòng
    private void stubExistingIdentity(Account account, Teacher teacher, String phone, List<Account> phoneOwners) {
        given(accountRepository.findAllByEmailIn(eq(Set.of(account.getEmail())))).willReturn(List.of(account));
        given(teacherRepository.findAllByAccountIdIn(eq(Set.of(account.getId())))).willReturn(List.of(teacher));
        given(accountRepository.findAllByPhoneIn(eq(Set.of(phone)))).willReturn(phoneOwners);
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));
    }

    @SuppressWarnings("unchecked")
    private List<Account> captureSavedAccounts() {
        ArgumentCaptor<List<Account>> captor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<Teacher> captureSavedTeachers() {
        ArgumentCaptor<List<Teacher>> captor = ArgumentCaptor.forClass(List.class);
        verify(teacherRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private TeacherCreationRequest validCreationRequest(String major) {
        return TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .email("an.nv@tlu.edu.vn")
                .phone("0912345678")
                .major(major)
                .academicTitle("TS.")
                .build();
    }

    private SemesterAdvisor advisor(Teacher teacher, ActiveStatus status) {
        return SemesterAdvisor.builder()
                .semester(currentSemester)
                .teacher(teacher)
                .status(status)
                .build();
    }

    private Account buildAccount(Long id, String email, String firstName, String lastName, String phone, boolean status) {
        return Account.builder()
                .id(id)
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(status)
                .build();
    }

    private Teacher buildTeacher(Long id, String code, String organization, Major major, AcademicTitle title, Account account) {
        return Teacher.builder()
                .id(id)
                .publicId(UUID.fromString(String.format("00000000-0000-0000-0000-%012d", id)))
                .teacherCode(code)
                .organization(organization)
                .major(major)
                .academicTitle(title)
                .account(account)
                .build();
    }

    private MultipartFile buildTeacherExcel(List<List<String>> rows) throws IOException {
        return buildExcelWithHeaders(TEACHER_HEADERS, rows);
    }

    private MultipartFile buildExcelWithHeaders(List<String> headers, List<List<String>> rows) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Teachers");
            writeRowCells(sheet.createRow(0), headers);
            for (int i = 0; i < rows.size(); i++) {
                writeRowCells(sheet.createRow(i + 1), rows.get(i));
            }
            wb.write(out);
            return new MockMultipartFile("file", "teachers.xlsx", XLSX_CONTENT_TYPE, out.toByteArray());
        }
    }

    private void writeRowCells(Row row, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            row.createCell(i).setCellValue(values.get(i));
        }
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC108", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, major Kỹ thuật phần mềm) exists with a locked account; the code GV009 already belongs to another lecturer",
            input = "file = .xlsx file with 1 row re-importing Nguyễn Văn An (email \"an.nv@tlu.edu.vn\") with the new code \"GV009\"",
            returns = "The row is reported as an error. The account of Nguyễn Văn An stays locked and nothing is saved",
            log = "Mã giảng viên trùng với tài khoản đã tồn tại trong hệ thống")
    void UTC108_importTeachers_lockedTeacherCodeUsedByOther_stayLocked() throws IOException {
        accAn.setStatus(false);
        accAn.setPhone("0911111111");
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV009", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0911111111", TLU, "KTPM", "TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0911111111", List.of(accAn));
        given(teacherRepository.existsByTeacherCodeAndIdNot(eq("GV009"), eq(200L))).willReturn(true);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Mã giảng viên trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(accAn.getStatus()).isFalse();
        assertThat(teacherAn.getTeacherCode()).isEqualTo("GV001");
        verify(accountRepository, never()).saveAll(any());
        verify(teacherRepository, never()).saveAll(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC109", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; lecturer Lê Minh Cường belongs to the major Công nghệ thông tin",
            input = "id = lecturer Lê Minh Cường\n" +
                    "request = {organization: \"Công ty ABC\"} (an organization outside the university)",
            exception = "Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
    void UTC109_updateTeacher_otherMajorSentAsExternal_throwAppException() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().organization("Công ty ABC").build();
        given(teacherRepository.findByPublicId(eq(teacherCuong.getPublicId()))).willReturn(Optional.of(teacherCuong));
        given(majorScopeResolver.current()).willReturn(ktpmHeadScope);
        Major oldMajor = teacherCuong.getMajor();

        assertThatThrownBy(() -> teacherService.updateTeacher(teacherCuong.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_MANAGED_BY_OTHER_MAJOR);
        assertThat(teacherCuong.getMajor()).isSameAs(oldMajor);
        assertThat(teacherCuong.getOrganization()).isEqualTo(TLU);
        verify(teacherRepository, never()).save(any());
    }

    // getAllTeachersList(UUID semesterId, String keyword, UUID majorId, String unitType, Boolean isAssigned)
    @Test
    @UnitTestCase(id = "UTC110", method = "getAllTeachersList", type = Type.NORMAL,
            precondition = "Active lecturers: Nguyễn Văn An (Trường Đại học Thủy lợi), Trần Thị Bình (Trường Đại học Bách khoa Hà Nội, gmail) and Lê Minh Cường (no organization recorded, email @tlu.edu.vn); no current semester",
            input = "semesterId = null\n" +
                    "keyword = null\n" +
                    "majorId = null\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "isAssigned = null",
            returns = "The returned list contains 2 internal lecturers: \"Nguyễn Văn An\" and \"Lê Minh Cường\" (recognised by the university email); Trần Thị Bình is excluded")
    void UTC110_getAllTeachersList_internalUnitType_returnInternalTeachers() {
        teacherCuong.setOrganization(null);
        given(semesterService.findCurrentSemesterEntity()).willReturn(Optional.empty());
        given(teacherRepository.findAllActiveTeachers()).willReturn(List.of(teacherAn, teacherBinh, teacherCuong));

        List<TeacherResponse> result = teacherService.getAllTeachersList(null, null, null, "INTERNAL", null);

        assertThat(result).extracting(TeacherResponse::getName).containsExactly("Nguyễn Văn An", "Lê Minh Cường");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC111", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm; email binh.tt@gmail.com, phone 0987654321 and code GV002 are not used; the major \"Kinh tế\" is not in the catalog",
            input = "file = .xlsx file with 2 rows: row 2 external lecturer GV002 Trần Thị Bình (binh.tt@gmail.com, Trường Đại học Bách khoa Hà Nội, no major, ThS); row 3 internal lecturer GV001 Nguyễn Văn An with major \"Kinh tế\"",
            returns = "2 rows processed: 1 success, 1 error. The external lecturer is saved without a major (no major scope check for external lecturers); row 3 only reports the unknown major, not an out-of-scope error",
            log = "Row 2: \"Thêm giáo viên thành công\"; Row 3: \"Ngành học không tồn tại trong hệ thống\"")
    void UTC111_importTeachers_headOfMajorExternalAndUnknownMajor_skipScopeCheck() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV002", "Trần Thị", "Bình", "binh.tt@gmail.com", "0987654321", HUST, "", "ThS"),
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "Kinh tế", "TS.")));
        stubImportBase(ktpmHeadScope);
        stubNewIdentity("binh.tt@gmail.com", "0987654321");
        given(teacherRepository.existsByTeacherCode(eq("GV002"))).willReturn(false);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo("Thêm giáo viên thành công");
        assertThat(response.getRowResults().get(1).getMessage()).isEqualTo("Ngành học không tồn tại trong hệ thống");
        Teacher saved = captureSavedTeachers().get(0);
        assertThat(saved.getTeacherCode()).isEqualTo("GV002");
        assertThat(saved.getMajor()).isNull();
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC112", method = "importTeachers", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, Tiến sĩ) already exists with an active account; the catalog contains the title Phó Giáo sư",
            input = "file = .xlsx file with 1 row for Nguyễn Văn An with the same information except the academic title \"PGS.TS.\"",
            returns = "0 rows imported, 1 warning; the academic title of Nguyễn Văn An is changed to Phó Giáo sư on the lecturer record, no account is saved in batch",
            log = "Giáo viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC112_importTeachers_activeTeacherNewTitle_updateTitleAndWarn() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "KTPM", "PGS.TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getWarningCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(teacherAn.getAcademicTitle()).isSameAs(titlePgs);
        verify(accountRepository, never()).saveAll(anyList());
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC113", method = "importTeachers", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An (GV001, phone 0912345678, organization \"ĐH Thủy lợi\", major Kỹ thuật phần mềm, Tiến sĩ) exists with a locked account",
            input = "file = .xlsx file with 1 row re-importing Nguyễn Văn An with organization \"Trường Đại học Thủy lợi\", major \"CNTT\" and title \"PGS.TS.\", code and phone unchanged",
            returns = "1/1 row imported successfully; the account is unlocked, the organization becomes \"Trường Đại học Thủy lợi\", the major becomes Công nghệ thông tin and the title becomes Phó Giáo sư",
            log = "Đã kích hoạt lại và cập nhật: Đơn vị công tác, Ngành, Học hàm, học vị")
    void UTC113_importTeachers_lockedTeacherOrgMajorTitleChanged_reactivateAndUpdate() throws IOException {
        accAn.setStatus(false);
        teacherAn.setOrganization("ĐH Thủy lợi");
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0912345678", TLU, "CNTT", "PGS.TS.")));
        stubImportBase(adminScope);
        stubExistingIdentity(accAn, teacherAn, "0912345678", List.of(accAn));

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage())
                .isEqualTo("Đã kích hoạt lại và cập nhật: Đơn vị công tác, Ngành, Học hàm, học vị");
        assertThat(captureSavedTeachers()).containsExactly(teacherAn);
        assertThat(accAn.getStatus()).isTrue();
        assertThat(teacherAn.getOrganization()).isEqualTo(TLU);
        assertThat(teacherAn.getMajor()).isSameAs(majorCntt);
        assertThat(teacherAn.getAcademicTitle()).isSameAs(titlePgs);
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC114", method = "importTeachers", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the title catalog contains Thạc sĩ (listed twice), Tiến sĩ, Phó Giáo sư, Giáo sư and one entry without identifier; none of the 4 lecturers in the file exists yet",
            input = "file = .xlsx file with 4 new internal lecturers of major KTPM whose titles are written freely: \"PGS. TS\", \"GS. TS\", \"TS khoa học\", \"ThS kỹ thuật\"",
            returns = "4/4 rows imported successfully; the titles are recognised by keyword as Phó Giáo sư, Giáo sư, Tiến sĩ and Thạc sĩ",
            log = "Thêm giáo viên thành công")
    void UTC114_importTeachers_freeTextTitles_resolveByKeyword() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV011", "Phạm Văn", "Hải", "hai.pv@tlu.edu.vn", "0911000001", TLU, "KTPM", "PGS. TS"),
                List.of("GV012", "Đỗ Thị", "Lan", "lan.dt@tlu.edu.vn", "0911000002", TLU, "KTPM", "GS. TS"),
                List.of("GV013", "Vũ Minh", "Khoa", "khoa.vm@tlu.edu.vn", "0911000003", TLU, "KTPM", "TS khoa học"),
                List.of("GV014", "Hoàng Thu", "Trang", "trang.ht@tlu.edu.vn", "0911000004", TLU, "KTPM", "ThS kỹ thuật")));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(academicTitleRepository.findAll()).willReturn(List.of(titleThs, titleTs, titlePgs, titleGs,
                new AcademicTitle(1L, "MASTER", "Thạc sĩ", "ThS.", 1), new AcademicTitle(null, null, null, null, 5)));
        stubAnyNewIdentity();

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(4);
        assertThat(captureSavedTeachers()).extracting(t -> t.getAcademicTitle().getAbbreviation())
                .containsExactly("PGS.TS.", "GS.TS.", "TS.", "ThS.");
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC115", method = "importTeachers", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; the academic title catalog is empty; none of the 2 lecturers in the file exists yet",
            input = "file = .xlsx file with 2 new internal lecturers of major KTPM with titles \"PGS. TS\" and \"ThS kỹ thuật\"",
            returns = "2/2 rows imported successfully (titles accepted by keyword) but both lecturers are saved without an academic title because the catalog has no matching entry",
            log = "Thêm giáo viên thành công")
    void UTC115_importTeachers_emptyTitleCatalog_saveWithoutTitle() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV011", "Phạm Văn", "Hải", "hai.pv@tlu.edu.vn", "0911000001", TLU, "KTPM", "PGS. TS"),
                List.of("GV014", "Hoàng Thu", "Trang", "trang.ht@tlu.edu.vn", "0911000004", TLU, "KTPM", "ThS kỹ thuật")));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(majorService.getAllMajorEntities()).willReturn(List.of(majorKtpm, majorCntt));
        given(academicTitleRepository.findAll()).willReturn(List.of());
        stubAnyNewIdentity();

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(captureSavedTeachers()).extracting(Teacher::getAcademicTitle).containsExactly(null, null);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC116", method = "createTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; the catalog contains the major Kỹ thuật phần mềm and the title Phó Giáo sư (identifier 3); email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "request = {teacherCode: \"GV001\", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", phone: \"0912345678\", major: \"KTPM\", academicTitle: \"TS.\", academicTitleId: 3}",
            returns = "Success result (code 1000); lecturer GV001 is saved with the title Phó Giáo sư chosen by identifier (the title text is ignored)",
            log = "Thêm giáo viên thành công")
    void UTC116_createTeacher_titleById_useTitleFromCatalog() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setAcademicTitleId(3L);
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(captureSavedTeachers().get(0).getAcademicTitle()).isSameAs(titlePgs);
    }

    // createTeacher(TeacherCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC117", method = "createTeacher", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; no academic title has identifier 99; email an.nv@tlu.edu.vn, phone 0912345678 and code GV001 are not used yet",
            input = "request = {teacherCode: \"GV001\", firstName: \"Nguyễn Văn\", lastName: \"An\", email: \"an.nv@tlu.edu.vn\", phone: \"0912345678\", major: \"KTPM\", academicTitle: null, academicTitleId: 99}",
            returns = "Success result (code 1000); lecturer GV001 is saved without an academic title",
            log = "Thêm giáo viên thành công")
    void UTC117_createTeacher_unknownTitleIdNoText_saveWithoutTitle() {
        TeacherCreationRequest request = validCreationRequest("KTPM");
        request.setAcademicTitle(null);
        request.setAcademicTitleId(99L);
        stubImportBase(adminScope);
        stubNewIdentity("an.nv@tlu.edu.vn", "0912345678");
        given(teacherRepository.findByTeacherCode(eq("GV001"))).willReturn(Optional.empty());
        given(teacherRepository.existsByTeacherCode(eq("GV001"))).willReturn(false);

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(captureSavedTeachers().get(0).getAcademicTitle()).isNull();
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC118", method = "updateTeacher", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (phone 0912345678) exists; the phone 0999888777 is recorded on the same account of Nguyễn Văn An",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {phone: \"0999888777\"}",
            returns = "The phone is not treated as a duplicate; the phone of Nguyễn Văn An becomes 0999888777 and changes are saved")
    void UTC118_updateTeacher_phoneOwnedBySameAccount_saveChanges() {
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0999888777").build();
        given(teacherRepository.findById(eq(200L))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(accountRepository.findByPhone(eq("0999888777"))).willReturn(Optional.of(accAn));

        teacherService.updateTeacher("200", request);

        assertThat(accAn.getPhone()).isEqualTo("0999888777");
        verify(accountRepository).save(accAn);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC119", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (email an.nv@tlu.edu.vn, major Kỹ thuật phần mềm) exists without an organization recorded",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {lastName: \"Anh\", other fields not sent}",
            returns = "The lecturer is recognised as internal by the university email; the organization is filled with \"Trường Đại học Thủy lợi\", the last name becomes \"Anh\", the major is kept; changes are saved")
    void UTC119_updateTeacher_internalWithoutOrganization_fillUniversityName() {
        teacherAn.setOrganization(null);
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().lastName("Anh").build();
        given(teacherRepository.findById(eq(200L))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);

        teacherService.updateTeacher("200", request);

        assertThat(teacherAn.getOrganization()).isEqualTo(TLU);
        assertThat(accAn.getLastName()).isEqualTo("Anh");
        assertThat(teacherAn.getMajor()).isSameAs(majorKtpm);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC120", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "No lecturer has the given identifier as public identifier or as lecturer code",
            input = "id = \"9f1c2d3e-0000-4000-8000-000000000999\" (identifier format, not used)\n" +
                    "request = {phone: \"0999888777\"}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC120_updateTeacher_unknownPublicId_throwAppException() {
        String id = "9f1c2d3e-0000-4000-8000-000000000999";
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().phone("0999888777").build();
        given(teacherRepository.findByPublicId(eq(UUID.fromString(id)))).willReturn(Optional.empty());
        given(teacherRepository.findByTeacherCode(eq(id))).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.updateTeacher(id, request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        verify(teacherRepository, never()).save(any());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC121", method = "updateTeacher", type = Type.BOUNDARY,
            precondition = "The logged-in user is an Admin; lecturer GV004 Phạm Huy exists without an organization and without an email",
            input = "id = \"GV004\"\n" +
                    "request = {firstName: \"Phạm Quang\", other fields not sent}",
            returns = "The lecturer cannot be recognised as internal, so it is treated as an external lecturer: the major stays empty, the first name becomes \"Phạm Quang\"; changes are saved")
    void UTC121_updateTeacher_noOrganizationNoEmail_treatAsExternal() {
        Account accHuy = buildAccount(103L, null, "Phạm", "Huy", "0900000000", true);
        Teacher teacherHuy = buildTeacher(203L, "GV004", null, null, titleThs, accHuy);
        TeacherUpdateRequest request = TeacherUpdateRequest.builder().firstName("Phạm Quang").build();
        given(teacherRepository.findByTeacherCode(eq("GV004"))).willReturn(Optional.of(teacherHuy));
        given(majorScopeResolver.current()).willReturn(adminScope);

        teacherService.updateTeacher("GV004", request);

        assertThat(accHuy.getFirstName()).isEqualTo("Phạm Quang");
        assertThat(teacherHuy.getMajor()).isNull();
        verify(accountRepository).save(accHuy);
        verify(teacherRepository).save(teacherHuy);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC122", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; no title is named exactly \"PGS\" but the catalog has the abbreviation PGS.TS.",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"PGS\"}",
            returns = "The title is matched by its group abbreviation PGS.TS.; the lecturer is saved with the title Phó Giáo sư")
    void UTC122_updateTeacher_titleByCategory_saveTitle() {
        stubUpdateTitleBase("PGS");
        given(academicTitleRepository.findByAbbreviation(eq("PGS.TS."))).willReturn(Optional.of(titlePgs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("PGS").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titlePgs);
        verify(teacherRepository).save(teacherAn);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC123", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; the catalog has no abbreviation \"pgs.ts\" nor \"PGS.TS.\" but has the code ASSOCIATE_PROFESSOR (Phó Giáo sư)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"pgs.ts\"}",
            returns = "The title is matched by keyword and found by the code ASSOCIATE_PROFESSOR; the lecturer is saved with the title Phó Giáo sư")
    void UTC123_updateTeacher_lowercasePgs_fallbackToCode() {
        stubUpdateTitleBase("pgs.ts");
        given(academicTitleRepository.findByAbbreviation(eq("PGS.TS."))).willReturn(Optional.empty());
        given(academicTitleRepository.findByCode(eq("ASSOCIATE_PROFESSOR"))).willReturn(Optional.of(titlePgs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("pgs.ts").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titlePgs);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC124", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; the catalog has the abbreviation GS.TS. (Giáo sư)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"gs.ts\"}",
            returns = "The title is matched by keyword; the lecturer is saved with the title Giáo sư")
    void UTC124_updateTeacher_lowercaseGs_saveProfessorTitle() {
        stubUpdateTitleBase("gs.ts");
        given(academicTitleRepository.findByAbbreviation(eq("GS.TS."))).willReturn(Optional.of(titleGs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("gs.ts").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleGs);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC125", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Thạc sĩ) exists; the catalog has no abbreviation \"TS.\" but has the code DOCTOR (Tiến sĩ)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"ts\"}",
            returns = "The title is matched by keyword and found by the code DOCTOR; the lecturer is saved with the title Tiến sĩ")
    void UTC125_updateTeacher_lowercaseTs_fallbackToCode() {
        teacherAn.setAcademicTitle(titleThs);
        stubUpdateTitleBase("ts");
        given(academicTitleRepository.findByAbbreviation(eq("TS."))).willReturn(Optional.empty());
        given(academicTitleRepository.findByCode(eq("DOCTOR"))).willReturn(Optional.of(titleTs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("ts").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleTs);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC126", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; the catalog has the abbreviation ThS. (Thạc sĩ)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"ths\"}",
            returns = "The title is matched by keyword; the lecturer is saved with the title Thạc sĩ")
    void UTC126_updateTeacher_lowercaseThs_saveMasterTitle() {
        stubUpdateTitleBase("ths");
        given(academicTitleRepository.findByAbbreviation(eq("ThS."))).willReturn(Optional.of(titleThs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("ths").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleThs);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC127", method = "updateTeacher", type = Type.ABNORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; no academic title matches \"Kỹ sư\"",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"Kỹ sư\"}",
            returns = "The unknown title is ignored; the lecturer keeps the title Tiến sĩ and the record is saved")
    void UTC127_updateTeacher_unknownTitleText_keepCurrentTitle() {
        stubUpdateTitleBase("Kỹ sư");

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("Kỹ sư").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleTs);
        verify(teacherRepository).save(teacherAn);
    }

    // Email/SĐT của mọi dòng đều mới, role LECTURER đã có, mã GV chưa ai dùng
    private void stubAnyNewIdentity() {
        given(accountRepository.findAllByEmailIn(any())).willReturn(List.of());
        given(accountRepository.findAllByPhoneIn(any())).willReturn(List.of());
        given(roleRepository.findById(eq("LECTURER"))).willReturn(Optional.of(lecturerRole));
        given(teacherRepository.existsByTeacherCode(anyString())).willReturn(false);
    }

    // Cập nhật học hàm bằng chữ cho GV An: không khớp tên chính xác; chữ không tự suy ra nhóm danh mục thì cũng không khớp viết tắt
    private void stubUpdateTitleBase(String text) {
        given(teacherRepository.findById(eq(200L))).willReturn(Optional.of(teacherAn));
        given(majorScopeResolver.current()).willReturn(adminScope);
        given(academicTitleRepository.findByText(eq(text))).willReturn(Optional.empty());
        if (!"PGS".equals(text)) {
            given(academicTitleRepository.findByAbbreviation(eq(text))).willReturn(Optional.empty());
        }
    }

    // importTeachers(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC128", method = "importTeachers", type = Type.ABNORMAL,
            precondition = "The logged-in user is the Head of the major Kỹ thuật phần mềm",
            input = "file = .xlsx file with 1 row: lecturer GV003 Lê Minh Cường, email \"cuong.lm@tlu.edu.vn\", organization \"Trường Đại học Bách khoa Hà Nội\", major \"CNTT\" (another major), title \"PGS.TS.\"",
            returns = "1 row processed with 1 error; only the organization error is reported (the major scope check is skipped for a row whose organization is invalid); nothing is saved",
            log = "Đơn vị công tác không khớp với email (email @tlu.edu.vn phải là Trường Đại học Thủy lợi, email @gmail.com phải là trường khác)")
    void UTC128_importTeachers_headOfMajorOrganizationError_skipScopeCheck() throws IOException {
        MultipartFile file = buildTeacherExcel(List.of(
                List.of("GV003", "Lê Minh", "Cường", "cuong.lm@tlu.edu.vn", "0911222333", HUST, "CNTT", "PGS.TS.")));
        stubImportBase(ktpmHeadScope);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getErrorCount()).isEqualTo(1);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo(
                "Đơn vị công tác không khớp với email (email @tlu.edu.vn phải là Trường Đại học Thủy lợi, email @gmail.com phải là trường khác)");
        verify(accountRepository, never()).saveAll(anyList());
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC129", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; the catalog has no abbreviation \"GS.TS.\" but has the code PROFESSOR (Giáo sư)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"gs.ts\"}",
            returns = "The title is matched by keyword and found by the code PROFESSOR; the lecturer is saved with the title Giáo sư")
    void UTC129_updateTeacher_lowercaseGs_fallbackToCode() {
        stubUpdateTitleBase("gs.ts");
        given(academicTitleRepository.findByAbbreviation(eq("GS.TS."))).willReturn(Optional.empty());
        given(academicTitleRepository.findByCode(eq("PROFESSOR"))).willReturn(Optional.of(titleGs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("gs.ts").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleGs);
    }

    // updateTeacher(String id, TeacherUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC130", method = "updateTeacher", type = Type.NORMAL,
            precondition = "The logged-in user is an Admin; lecturer Nguyễn Văn An (Tiến sĩ) exists; the catalog has no abbreviation \"ThS.\" but has the code MASTER (Thạc sĩ)",
            input = "id = \"200\" (internal number of lecturer Nguyễn Văn An)\n" +
                    "request = {academicTitle: \"ths\"}",
            returns = "The title is matched by keyword and found by the code MASTER; the lecturer is saved with the title Thạc sĩ")
    void UTC130_updateTeacher_lowercaseThs_fallbackToCode() {
        stubUpdateTitleBase("ths");
        given(academicTitleRepository.findByAbbreviation(eq("ThS."))).willReturn(Optional.empty());
        given(academicTitleRepository.findByCode(eq("MASTER"))).willReturn(Optional.of(titleThs));

        teacherService.updateTeacher("200", TeacherUpdateRequest.builder().academicTitle("ths").build());

        assertThat(teacherAn.getAcademicTitle()).isSameAs(titleThs);
    }
}
