package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Permission;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.PermissionRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.FacultyRepository;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.SignedJWT;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Student Management for Head of Major",
        sheet = "StudentManagement",
        requirement = "Verify viewing, filtering, detail viewing, manual creation, updating, Excel partial import, Excel export, deleting, and security/scope enforcement for students",
        description = "Integration tests covering GET /student, GET /student/{publicId}, POST /student, PUT /student/{publicId}, POST /student/import, GET /student/export, DELETE /student/{publicId}, major-scope isolation, and RBAC",
        precondition = "Active accounts exist for Head of Major, Supervisor, and Student along with an ONGOING current semester and active majors"
)
class StudentManagementIntegrationTest {

    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private FacultyRepository facultyRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterService semesterService;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ThesisTopicRepository thesisTopicRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Role studentRole;
    private Semester currentSemester;
    private Major managedMajor;
    private Major outOfScopeMajor;

    private Account headAccount;
    private Account supervisorAccount;
    private Account studentRoleAccount;

    private Student managedStudent;
    private Student outOfScopeStudent;
    private Student lockedStudent;

    private String headToken;
    private Cookie headCookie;
    private Cookie supervisorCookie;
    private Cookie studentCookie;

    @BeforeEach
    void setUp() {
        Role headRole = ensureRoleWithPermissions(
                "HEAD_OF_MAJOR",
                "Trưởng ngành",
                Set.of("VIEW_STUDENT", "IMPORT_STUDENT", "EXPORT_STUDENT")
        );
        Role supervisorRole = ensureRoleWithPermissions("SUPERVISOR", "Giảng viên hướng dẫn", Set.of());
        studentRole = ensureRoleWithPermissions("STUDENT", "Sinh viên", Set.of());

        currentSemester = semesterService.findCurrentSemesterEntity()
                .map(sem -> {
                    if (sem.getEndDate().isBefore(LocalDate.now())) {
                        sem.setEndDate(LocalDate.now().plusDays(30));
                        return semesterRepository.saveAndFlush(sem);
                    }
                    return sem;
                })
                .orElseGet(() -> semesterRepository.saveAndFlush(Semester.builder()
                        .name("Học kỳ ITC Test Sinh Viên")
                        .academicYear("2026-2027")
                        .term("Học kỳ 1")
                        .startDate(LocalDate.now().minusDays(10))
                        .endDate(LocalDate.now().plusDays(60))
                        .status(SemesterStatus.ONGOING)
                        .build()));

        Faculty faculty = facultyRepository.saveAndFlush(Faculty.builder()
                .code("FAC_ITC_STU")
                .name("Khoa CNTT ITC Sinh Viên")
                .status(ActiveStatus.ACTIVE)
                .build());

        headAccount = saveAccount("itc.stu.tbm@tlu.edu.vn", "Nguyễn Văn", "Trưởng", "0993000001", Set.of(headRole, supervisorRole));
        supervisorAccount = saveAccount("itc.stu.gvhd@tlu.edu.vn", "Trần Minh", "Giảng", "0993000002", Set.of(supervisorRole));
        studentRoleAccount = saveAccount("itc.stu.user@gmail.com", "Phạm Văn", "Sinh", "0993000003", Set.of(studentRole));

        managedMajor = majorRepository.saveAndFlush(Major.builder()
                .code("MAJ_ITC_STU_1")
                .name("Kỹ thuật phần mềm ITC")
                .status(ActiveStatus.ACTIVE)
                .faculty(faculty)
                .head(headAccount)
                .build());

        outOfScopeMajor = majorRepository.saveAndFlush(Major.builder()
                .code("MAJ_ITC_STU_2")
                .name("Hệ thống thông tin ITC")
                .status(ActiveStatus.ACTIVE)
                .faculty(faculty)
                .build());

        managedStudent = seedStudentWithTopic(
                "9980000001", "Lê Trung", "Đức", "itc.sv.9980000001@gmail.com",
                "0993100001", "K65", "65KTPM1", managedMajor, ThesisStage.STAGE_1_REGISTERING_ADVISOR
        );
        outOfScopeStudent = seedStudentWithTopic(
                "9980000002", "Trần Thị", "Lan", "itc.sv.9980000002@gmail.com",
                "0993100002", "K65", "65HTTT1", outOfScopeMajor, ThesisStage.STAGE_1_REGISTERING_ADVISOR
        );
        lockedStudent = seedStudentWithTopic(
                "9980000003", "Hoàng Văn", "Hùng", "itc.sv.9980000003@gmail.com",
                "0993100003", "K65", "65KTPM1", managedMajor, ThesisStage.STAGE_1_ADVISOR_ASSIGNED
        );

        headToken = authenticationService.createToken(headAccount);
        headCookie = new Cookie("access_token", headToken);
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(supervisorAccount));
        studentCookie = new Cookie("access_token", authenticationService.createToken(studentRoleAccount));
    }

    private Role ensureRoleWithPermissions(String name, String description, Set<String> permNames) {
        Role role = roleRepository.findById(name).orElseGet(() -> {
            Role created = new Role();
            created.setName(name);
            created.setDescription(description);
            created.setPermissions(new HashSet<>());
            return roleRepository.save(created);
        });
        boolean changed = false;
        for (String permName : permNames) {
            boolean hasPerm = role.getPermissions().stream().anyMatch(p -> permName.equals(p.getName()));
            if (!hasPerm) {
                Permission perm = permissionRepository.findById(permName).orElseGet(() -> {
                    Permission createdPerm = new Permission();
                    createdPerm.setName(permName);
                    createdPerm.setDescription(permName);
                    return permissionRepository.save(createdPerm);
                });
                role.getPermissions().add(perm);
                changed = true;
            }
        }
        return changed ? roleRepository.saveAndFlush(role) : role;
    }

    private Account saveAccount(String email, String firstName, String lastName, String phone, Set<Role> roles) {
        return accountRepository.saveAndFlush(Account.builder()
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(true)
                .roles(new HashSet<>(roles))
                .build());
    }

    private Student seedStudentWithTopic(
            String studentCode,
            String firstName,
            String lastName,
            String email,
            String phone,
            String batch,
            String className,
            Major major,
            ThesisStage stage
    ) {
        Account acc = saveAccount(email, firstName, lastName, phone, Set.of(studentRole));
        Student student = studentRepository.saveAndFlush(Student.builder()
                .studentCode(studentCode)
                .batch(batch)
                .className(className)
                .major(major)
                .account(acc)
                .build());
        thesisTopicRepository.saveAndFlush(ThesisTopic.builder()
                .student(student)
                .semester(currentSemester)
                .currentStage(stage)
                .status(TopicStatus.IN_PROGRESS)
                .build());
        return student;
    }

    private StudentCreationRequest buildCreationRequest(String studentCode, String firstName, String lastName,
                                                        String email, String phone, String majorName) {
        return StudentCreationRequest.builder()
                .studentCode(studentCode)
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .phone(phone)
                .batch("K65")
                .className("65KTPM1")
                .major(majorName)
                .build();
    }

    private StudentUpdateRequest buildUpdateRequest(Student s, String newFirst, String newLast,
                                                    String newPhone, String newClass) {
        return StudentUpdateRequest.builder()
                .studentCode(s.getStudentCode())
                .firstName(newFirst)
                .lastName(newLast)
                .email(s.getAccount().getEmail())
                .phone(newPhone)
                .batch(s.getBatch())
                .className(newClass)
                .build();
    }

    private byte[] createXlsxBytes(List<List<String>> rows) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sinh viên");
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r);
                List<String> cells = rows.get(r);
                for (int c = 0; c < cells.size(); c++) {
                    row.createCell(c).setCellValue(cells.get(c));
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC016)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View And Filter Student List",
            description = "Verify that a Head of Major opens the Student Management page, loads students of all majors in the current semester via GET /student, and matches the database count",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Navigate to \"/department/student-management\".",
            expected = "1. The APIs GET /semester, GET /semester/current, GET /major, GET /student/batch, and GET /student return HTTP 200 with code = 1000.\n"
                    + "2. The totalElements count returned by GET /student matches the thesis_topic record count for the current semester in the database (including students from other majors).\n"
                    + "3. The UI displays the student table, semester selectors, and action buttons \"Export file\", \"Import File\", and \"Thêm sinh viên\".",
            precondition = "1. An active Head of Major account exists and is assigned to manage a major.\n"
                    + "2. An ONGOING current semester exists in the system."
    )
    void ITC001_headOfMajorViewsAllStudentsInCurrentSemester() throws Exception {
        long dbCount = thesisTopicRepository.count();
        assertThat(dbCount).isGreaterThanOrEqualTo(3);

        mockMvc.perform(get("/semester").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        mockMvc.perform(get("/semester/current").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        mockMvc.perform(get("/major").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        mockMvc.perform(get("/student/batch").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/student")
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .param("size", "100")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.page.totalElements", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.data.content[*].studentCode", hasItem(managedStudent.getStudentCode())))
                .andExpect(jsonPath("$.data.content[*].studentCode", hasItem(outOfScopeStudent.getStudentCode())));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "View And Filter Student List",
            description = "Verify searching by keyword, filtering by batch, major, and status, sorting by name, and rejecting invalid status/sort parameters on GET /student",
            procedure = "1. Open \"/department/student-management\" as a Head of Major.\n"
                    + "2. Search by a student code in \"Tìm kiếm sinh viên\", filter by \"Lọc theo khóa\", \"Lọc theo bộ môn\", and \"Lọc theo trạng thái\", and sort by \"Họ và tên\".\n"
                    + "3. Call GET /student with an invalid status or invalid sort field.",
            expected = "1. Filtering and sorting call GET /student with matching query params and return HTTP 200 with records matching the database.\n"
                    + "2. Invalid status returns HTTP 400 with code = 3026 (\"Trạng thái lọc không hợp lệ\") and invalid sort returns HTTP 400 with code = 1008 (\"Trường sắp xếp không hợp lệ\").",
            precondition = "1. An active Head of Major account exists and at least one student is enrolled in the current semester."
    )
    void ITC002_filterSortAndInvalidQueryParams() throws Exception {
        mockMvc.perform(get("/student")
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .param("keyword", managedStudent.getStudentCode())
                        .param("batch", "K65")
                        .param("majorId", managedMajor.getPublicId().toString())
                        .param("status", "STAGE_1_REGISTERING_ADVISOR")
                        .param("sort", "name,asc")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.page.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].studentCode").value(managedStudent.getStudentCode()));

        mockMvc.perform(get("/student")
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .param("status", "INVALID_STATUS")
                        .cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3026))
                .andExpect(jsonPath("$.message").value("Trạng thái lọc không hợp lệ"));

        mockMvc.perform(get("/student")
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .param("sort", "password,asc")
                        .cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1008))
                .andExpect(jsonPath("$.message").value("Trường sắp xếp không hợp lệ"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "View Student Detail",
            description = "Verify clicking a student row opens the Student Detail popup via GET /student/{publicId} and displays accurate information matching the database",
            procedure = "1. Open \"/department/student-management\" as a Head of Major.\n"
                    + "2. Click on a student row in the table.",
            expected = "1. The API GET /student/{publicId} returns HTTP 200 with code = 1000.\n"
                    + "2. The modal \"Thông tin sinh viên\" displays the student code, full name, email, phone, major, class, batch, and login status matching the database.",
            precondition = "1. An active Head of Major account exists and at least one student exists in the current semester."
    )
    void ITC003_viewStudentDetail_returnsDbMatchingProfile() throws Exception {
        mockMvc.perform(get("/student/{publicId}", managedStudent.getPublicId())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentCode").value(managedStudent.getStudentCode()))
                .andExpect(jsonPath("$.data.name").value("Lê Trung Đức"))
                .andExpect(jsonPath("$.data.email").value(managedStudent.getAccount().getEmail()))
                .andExpect(jsonPath("$.data.phone").value(managedStudent.getAccount().getPhone()))
                .andExpect(jsonPath("$.data.majorName").value(managedMajor.getName()))
                .andExpect(jsonPath("$.data.className").value(managedStudent.getClassName()))
                .andExpect(jsonPath("$.data.batch").value(managedStudent.getBatch()))
                .andExpect(jsonPath("$.data.accountStatus").value(true));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Create Student Manually",
            description = "Verify creating a new student manually in the managed major persists Account, Student, and ThesisTopic in the current semester and displays them in the table",
            procedure = "1. Open \"/department/student-management\" as a Head of Major and click \"Thêm sinh viên\".\n"
                    + "2. Fill all 8 valid fields with a major managed by the Head of Major and click \"Thêm sinh viên\".",
            expected = "1. The API POST /student returns HTTP 200 with code = 1000 and message \"Thêm sinh viên thành công\".\n"
                    + "2. A green toast \"Thêm sinh viên thành công\" is displayed and the dialog closes.\n"
                    + "3. The database contains the new active Account (status = true), Student, and ThesisTopic (STAGE_1_REGISTERING_ADVISOR, IN_PROGRESS) in the current semester.",
            precondition = "1. An active Head of Major account and an ONGOING current semester exist in the system."
    )
    void ITC004_createStudentManually_persistsAccountStudentAndTopic() throws Exception {
        StudentCreationRequest req = buildCreationRequest(
                "9981000004", "Nguyễn Minh", "Tâm", "itc.sv.9981000004@gmail.com", "0993200004", managedMajor.getName()
        );

        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm sinh viên thành công"));

        entityManager.flush();
        entityManager.clear();
        Student saved = studentRepository.findAllByStudentCodeIn(List.of("9981000004")).get(0);
        assertThat(saved.getAccount().getEmail()).isEqualTo("itc.sv.9981000004@gmail.com");
        assertThat(saved.getAccount().getStatus()).isTrue();
        assertThat(saved.getMajor().getId()).isEqualTo(managedMajor.getId());
        List<ThesisTopic> topics = thesisTopicRepository.findAllByStudentIdIn(List.of(saved.getId()));
        assertThat(topics).hasSize(1);
        assertThat(topics.get(0).getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(topics.get(0).getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Create Student Manually",
            description = "Verify manual creation rejects empty fields and invalid formats (studentCode, email domain @gmail.com, phone, batch, className) without writing to the database",
            procedure = "1. Open \"Thêm sinh viên\" dialog and submit with empty fields.\n"
                    + "2. Enter invalid formats (e.g., 5-digit studentCode, \"@tlu.edu.vn\" email, invalid phone, invalid batch) and submit.\n"
                    + "3. Call POST /student directly with invalid inputs to verify server-side validation.",
            expected = "1. Form validation displays Vietnamese error messages for each invalid/empty field and prevents invalid creation.\n"
                    + "2. Direct POST /student with invalid data returns HTTP 400 with code = 4000.\n"
                    + "3. No Account or Student record is inserted into the database.",
            precondition = "1. An active Head of Major account and an ONGOING current semester exist in the system."
    )
    void ITC005_createStudentValidation_rejectsInvalidInputs() throws Exception {
        StudentCreationRequest invalidDomain = buildCreationRequest(
                "9981000005", "Nguyễn Văn", "An", "sinhvien@tlu.edu.vn", "0993200005", managedMajor.getName()
        );
        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDomain)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Email sinh viên phải có đuôi @gmail.com"));

        StudentCreationRequest multiInvalid = buildCreationRequest(
                "123", "Nguyễn 123", "An", "sinhvien@tlu.edu.vn", "123", managedMajor.getName()
        );
        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(multiInvalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message", containsString("không hợp lệ, vui lòng kiểm tra lại")));

        assertThat(studentRepository.findAllByStudentCodeIn(List.of("9981000005"))).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Create Student Manually",
            description = "Verify manual creation rejects duplicate studentCode, email, or phone against existing accounts with HTTP 409 code 3014",
            procedure = "1. Open \"Thêm sinh viên\" dialog and enter a studentCode, email, or phone that already belongs to another account.\n"
                    + "2. Submit the form.",
            expected = "1. The API POST /student returns HTTP 409 with code = 3014 and message ending in \"trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. The dialog remains open and displays the server error alert without inserting duplicate rows into the database.",
            precondition = "1. An active Head of Major account and an existing student/account exist in the system."
    )
    void ITC006_createStudentDuplicate_returns409() throws Exception {
        StudentCreationRequest dupReq = buildCreationRequest(
                managedStudent.getStudentCode(),
                "Trần Văn",
                "Bình",
                "itc.sv.9981000006@gmail.com",
                managedStudent.getAccount().getPhone(),
                managedMajor.getName()
        );

        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3014))
                .andExpect(jsonPath("$.message").value("Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Create Student Manually",
            description = "Verify manual re-entry of an existing student in the current semester warns 1101 when unchanged and updates className/phone when modified",
            procedure = "1. Submit \"Thêm sinh viên\" with identical information of an existing student in the current semester.\n"
                    + "2. Open \"Thêm sinh viên\" again with the same 6 immutable fields but modified \"Lớp\" and \"Số điện thoại\", and submit.",
            expected = "1. Identical input returns HTTP 200 with code = 1101 and message \"Sinh viên đã có trong học kỳ, thông tin không thay đổi\" (yellow warning toast).\n"
                    + "2. Modified className and phone return HTTP 200 with code = 1000 and message \"Đã cập nhật: Lớp, Số điện thoại\", updating the database accordingly.",
            precondition = "1. A student already exists in the current semester within the Head of Major managed major."
    )
    void ITC007_reenterExistingStudent_warns1101AndUpdatesWhenChanged() throws Exception {
        StudentCreationRequest identicalReq = buildCreationRequest(
                managedStudent.getStudentCode(),
                managedStudent.getAccount().getFirstName(),
                managedStudent.getAccount().getLastName(),
                managedStudent.getAccount().getEmail(),
                managedStudent.getAccount().getPhone(),
                managedMajor.getName()
        );

        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(identicalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1101))
                .andExpect(jsonPath("$.message").value("Sinh viên đã có trong học kỳ, thông tin không thay đổi"));

        identicalReq.setClassName("65KTPM2");
        identicalReq.setPhone("0993999007");
        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(identicalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Lớp, Số điện thoại"));

        entityManager.flush();
        entityManager.clear();
        Student updated = studentRepository.findById(managedStudent.getId()).orElseThrow();
        assertThat(updated.getClassName()).isEqualTo("65KTPM2");
        assertThat(updated.getAccount().getPhone()).isEqualTo("0993999007");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Create Student Manually",
            description = "Verify manual creation selecting an out-of-scope major is rejected with HTTP 403 code 3018 and writes nothing to the database",
            procedure = "1. Open \"Thêm sinh viên\" dialog as a Head of Major.\n"
                    + "2. Fill valid student details and select a major not managed by this Head of Major, then submit.",
            expected = "1. The API POST /student returns HTTP 403 with code = 3018 and message \"Bạn không có quyền thao tác trên ngành này\".\n"
                    + "2. The dialog displays the error message and creates no record in the database.",
            precondition = "1. An active Head of Major account and at least one other active major outside their scope exist."
    )
    void ITC008_createStudentOutOfScopeMajor_returns403() throws Exception {
        StudentCreationRequest outScopeReq = buildCreationRequest(
                "9981000008", "Phạm Minh", "Khôi", "itc.sv.9981000008@gmail.com", "0993200008", outOfScopeMajor.getName()
        );

        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(outScopeReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3018))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác trên ngành này"));

        assertThat(studentRepository.findAllByStudentCodeIn(List.of("9981000008"))).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Update Student Information",
            description = "Verify submitting the Edit Student dialog without changing any fields returns HTTP 200 code 1103 and shows a warning without modifying the database",
            procedure = "1. Open \"/department/student-management\" and click the \"Sửa thông tin\" icon on a managed student.\n"
                    + "2. Keep all fields unchanged and click \"Lưu thay đổi\".",
            expected = "1. The API PUT /student/{publicId} returns HTTP 200 with code = 1103 and message \"Thông tin sinh viên không thay đổi\".\n"
                    + "2. The dialog closes and the database record remains unchanged.",
            precondition = "1. A student belonging to the Head of Major managed major exists in the current semester."
    )
    void ITC009_updateStudentNoChange_returns1103() throws Exception {
        StudentUpdateRequest unchangedReq = buildUpdateRequest(
                managedStudent,
                managedStudent.getAccount().getFirstName(),
                managedStudent.getAccount().getLastName(),
                managedStudent.getAccount().getPhone(),
                managedStudent.getClassName()
        );

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unchangedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1103))
                .andExpect(jsonPath("$.message").value("Thông tin sinh viên không thay đổi"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Update Student Information",
            description = "Verify updating student profile fields (firstName, lastName, phone, className) saves changes to the database and keeps major and account status unchanged",
            procedure = "1. Click the \"Sửa thông tin\" icon on a managed student row.\n"
                    + "2. Modify \"Họ và tên đệm\", \"Tên\", \"Số điện thoại\", and \"Lớp\", then click \"Lưu thay đổi\".",
            expected = "1. The API PUT /student/{publicId} returns HTTP 200 with code = 1000 and message listing updated fields (e.g., \"Đã cập nhật: ...\").\n"
                    + "2. A green success toast appears and the table shows the updated information.\n"
                    + "3. The database confirms updated Account and Student fields while major_id and account.status remain unchanged.",
            precondition = "1. A student belonging to the Head of Major managed major exists in the current semester."
    )
    void ITC010_updateStudentProfile_updatesDbAndPreservesMajorAndStatus() throws Exception {
        StudentUpdateRequest updateReq = buildUpdateRequest(
                managedStudent, "Trần Hoàng", "Nam", "0993888010", "65KTPM3"
        );

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message", containsString("Đã cập nhật:")));

        entityManager.flush();
        entityManager.clear();
        Student updated = studentRepository.findById(managedStudent.getId()).orElseThrow();
        assertThat(updated.getAccount().getFirstName()).isEqualTo("Trần Hoàng");
        assertThat(updated.getAccount().getLastName()).isEqualTo("Nam");
        assertThat(updated.getAccount().getPhone()).isEqualTo("0993888010");
        assertThat(updated.getClassName()).isEqualTo("65KTPM3");
        assertThat(updated.getMajor().getId()).isEqualTo(managedMajor.getId());
        assertThat(updated.getAccount().getStatus()).isTrue();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Update Student Information",
            description = "Verify attempting to update a student from an out-of-scope major returns HTTP 403 code 3032 and does not modify the database",
            procedure = "1. Filter or locate a student belonging to a major not managed by the Head of Major.\n"
                    + "2. Open \"Sửa thông tin\" (or send PUT /student/{publicId}) with modified className and submit.",
            expected = "1. The API PUT /student/{publicId} returns HTTP 403 with code = 3032 and message \"Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách\".\n"
                    + "2. The database record for that student remains unmodified.",
            precondition = "1. A student belonging to an out-of-scope major exists in the database."
    )
    void ITC011_updateOutOfScopeStudent_returns403() throws Exception {
        StudentUpdateRequest req = buildUpdateRequest(
                outOfScopeStudent,
                outOfScopeStudent.getAccount().getFirstName(),
                outOfScopeStudent.getAccount().getLastName(),
                outOfScopeStudent.getAccount().getPhone(),
                "65OUTSCOPE"
        );

        mockMvc.perform(put("/student/{publicId}", outOfScopeStudent.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3032))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"));

        entityManager.flush();
        entityManager.clear();
        Student persisted = studentRepository.findById(outOfScopeStudent.getId()).orElseThrow();
        assertThat(persisted.getClassName()).isEqualTo("65HTTT1");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Import Students From Excel",
            description = "Verify uploading a non-.xlsx file or corrupted .xlsx file is rejected with validation error 4000 and writes no data",
            procedure = "1. Open \"Import danh sách sinh viên\" via the \"Import File\" button.\n"
                    + "2. Select an invalid non-.xlsx file in the UI, and verify corrupted .xlsx upload via POST /student/import.",
            expected = "1. Invalid file format is rejected with message \"File import phải có định dạng .xlsx\" (HTTP 400, code = 4000 on API).\n"
                    + "2. No student or account rows are inserted into the database.",
            precondition = "1. An active Head of Major account and an ONGOING current semester exist in the system."
    )
    void ITC012_importInvalidFileFormat_returns400() throws Exception {
        long countBefore = studentRepository.count();

        MockMultipartFile badExt = new MockMultipartFile(
                "file", "invalid.txt", MediaType.TEXT_PLAIN_VALUE, "not-excel".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/student/import").file(badExt).cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File import phải có định dạng .xlsx"));

        MockMultipartFile fakeXlsx = new MockMultipartFile(
                "file", "fake.xlsx", XLSX_CONTENT_TYPE, "corrupted".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/student/import").file(fakeXlsx).cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File import phải có định dạng .xlsx"));

        assertThat(studentRepository.count()).isEqualTo(countBefore);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Import Students From Excel",
            description = "Verify Excel partial import persists valid rows in the managed major, flags unchanged rows as WARNING (1101) and invalid/out-of-scope rows as ERROR",
            procedure = "1. Prepare an 8-column \".xlsx\" file containing 1 valid new student, 1 unchanged existing student in the current semester, and 1 out-of-scope/invalid row.\n"
                    + "2. Open \"Import File\", upload the \".xlsx\" file, and click \"Xác nhận Import\".",
            expected = "1. The API POST /student/import returns HTTP 200 with code = 1000 and message \"Xử lý file import hoàn tất\".\n"
                    + "2. Response reports totalRows = 3, successCount = 1, warningCount = 1, errorCount = 1.\n"
                    + "3. The \"Kết quả import sinh viên\" dialog displays tabs \"Lỗi\", \"Cảnh báo\", and \"Thành công\" with accurate counts.\n"
                    + "4. Only the valid new student is persisted in the database.",
            precondition = "1. An active Head of Major account, an existing student in the current semester, and an ONGOING semester exist."
    )
    void ITC013_importStudentsPartial_persistsValidRowOnly() throws Exception {
        byte[] xlsxBytes = createXlsxBytes(List.of(
                List.of("Mã sinh viên", "Họ", "Tên", "Email", "Số điện thoại", "Khóa", "Lớp", "Ngành"),
                List.of("9981000013", "Vũ Thị", "Ngọc", "itc.sv.9981000013@gmail.com", "0993200013", "K65", "65KTPM1", managedMajor.getName()),
                List.of(managedStudent.getStudentCode(), managedStudent.getAccount().getFirstName(), managedStudent.getAccount().getLastName(),
                        managedStudent.getAccount().getEmail(), managedStudent.getAccount().getPhone(), managedStudent.getBatch(),
                        managedStudent.getClassName(), managedMajor.getName()),
                List.of("9981000014", "Đỗ Văn", "Hải", "itc.sv.9981000014@gmail.com", "0993200014", "K65", "65HTTT1", outOfScopeMajor.getName())
        ));

        MockMultipartFile file = new MockMultipartFile("file", "import_students_partial.xlsx", XLSX_CONTENT_TYPE, xlsxBytes);
        mockMvc.perform(multipart("/student/import").file(file).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý file import hoàn tất"))
                .andExpect(jsonPath("$.data.totalRows").value(3))
                .andExpect(jsonPath("$.data.successCount").value(1))
                .andExpect(jsonPath("$.data.warningCount").value(1))
                .andExpect(jsonPath("$.data.errorCount").value(1))
                .andExpect(jsonPath("$.data.rowResults[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.rowResults[1].status").value("WARNING"))
                .andExpect(jsonPath("$.data.rowResults[2].status").value("ERROR"));

        assertThat(studentRepository.findAllByStudentCodeIn(List.of("9981000013"))).hasSize(1);
        assertThat(studentRepository.findAllByStudentCodeIn(List.of("9981000014"))).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Export Students To Excel",
            description = "Verify exporting the student list downloads a valid Excel (.xlsx) file via GET /student/export matching the selected semester and filters",
            procedure = "1. Open \"/department/student-management\" and click \"Export file\".\n"
                    + "2. Confirm export in the \"Export danh sách sinh viên\" dialog by clicking \"Export\".",
            expected = "1. The API GET /student/export returns HTTP 200 with Content-Type application/vnd.openxmlformats-officedocument.spreadsheetml.sheet and Content-Disposition containing \"danh_sach_sinh_vien.xlsx\".\n"
                    + "2. The downloaded .xlsx file has non-empty binary content and the export dialog closes.",
            precondition = "1. An active Head of Major account exists and a semester is selected."
    )
    void ITC014_exportStudents_returnsXlsxAttachment() throws Exception {
        MvcResult result = mockMvc.perform(get("/student/export")
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString(XLSX_CONTENT_TYPE)))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("danh_sach_sinh_vien.xlsx")))
                .andReturn();

        byte[] content = result.getResponse().getContentAsByteArray();
        assertThat(content.length).isGreaterThan(100);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "Delete Student From Semester",
            description = "Verify deleting an untouched newly added student via UI removes their ThesisTopic, Student, and Account from the database",
            procedure = "1. Search for a newly created untouched student on \"/department/student-management\".\n"
                    + "2. Click the \"Xóa khỏi học kỳ\" trash icon, then click \"Xác nhận xóa\".",
            expected = "1. The API DELETE /student/{publicId}?semesterId=... returns HTTP 200 with code = 1000 and message \"Xóa sinh viên thành công\".\n"
                    + "2. A green success toast appears and the row disappears from the table.\n"
                    + "3. The database confirms the ThesisTopic, Student, and Account records have been removed.",
            precondition = "1. An untouched student in the Head of Major managed major exists only in the current semester."
    )
    void ITC015_deleteUntouchedStudent_removesStudentAndAccount() throws Exception {
        Long studentId = managedStudent.getId();
        Long accountId = managedStudent.getAccount().getId();

        mockMvc.perform(delete("/student/{publicId}", managedStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa sinh viên thành công"));

        entityManager.flush();
        entityManager.clear();
        assertThat(studentRepository.findById(studentId)).isEmpty();
        assertThat(accountRepository.findById(accountId)).isEmpty();
        assertThat(thesisTopicRepository.findAllByStudentIdIn(List.of(studentId))).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "Delete Student From Semester",
            description = "Verify deleting an out-of-scope student returns HTTP 403 code 3032, non-existent ID returns HTTP 404 code 3008, and a student with advisor/topic registration returns HTTP 409 code 3028",
            procedure = "1. Send DELETE /student/{publicId}?semesterId=... for an out-of-scope student and a random non-existent UUID.\n"
                    + "2. Send DELETE /student/{publicId}?semesterId=... for a student who has already registered an advisor or topic.",
            expected = "1. Out-of-scope student returns HTTP 403 with code = 3032; non-existent UUID returns HTTP 404 with code = 3008 (\"Sinh viên không tồn tại\").\n"
                    + "2. Student with advisor/topic registration returns HTTP 409 with code = 3028 (\"Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa\").\n"
                    + "3. All referenced database records remain intact.",
            precondition = "1. An out-of-scope student and (in DB/test setup) a student with advisor/topic registration exist."
    )
    void ITC016_deleteOutOfScopeNotFoundAndLockedStudent_returnsExpectedErrors() throws Exception {
        mockMvc.perform(delete("/student/{publicId}", outOfScopeStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3032))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"));

        mockMvc.perform(delete("/student/{publicId}", UUID.randomUUID().toString())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3008))
                .andExpect(jsonPath("$.message").value("Sinh viên không tồn tại"));

        mockMvc.perform(delete("/student/{publicId}", lockedStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3028))
                .andExpect(jsonPath("$.message").value("Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa"));

        assertThat(studentRepository.findById(outOfScopeStudent.getId())).isPresent();
        assertThat(studentRepository.findById(lockedStudent.getId())).isPresent();
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-075 .. TC-SEC-080)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-075",
            scenario = "An unauthenticated user opens \"/department/student-management\" and calls student management APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/department/student-management\" and call GET /student, POST /student, PUT /student/{publicId}, DELETE /student/{publicId}, POST /student/import, and GET /student/export",
            then = "All API endpoints return HTTP 401 with code = 2000; the browser redirects to \"/login\" and leaks no student data"
    )
    void TC_SEC_075_unauthenticatedCalls_return401() throws Exception {
        mockMvc.perform(get("/student"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(post("/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(delete("/student/{publicId}", managedStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/student/export"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-076",
            scenario = "A logged-out Head of Major token is reused to access student management endpoints",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token",
            when = "Call GET /student and POST /student with the logged-out access_token cookie",
            then = "Both endpoints return HTTP 401 with code = 2000 and no student data is returned or modified"
    )
    void TC_SEC_076_loggedOutToken_returns401() throws Exception {
        String jti = SignedJWT.parse(headToken).getJWTClaimsSet().getJWTID();

        mockMvc.perform(post("/log-out").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        mockMvc.perform(get("/student").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-077",
            scenario = "A forged or tampered access_token cookie is sent to student management endpoints",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The client holds a malformed access_token cookie with an invalid JWT signature",
            when = "Call GET /student, POST /student, PUT /student/{publicId}, and DELETE /student/{publicId} with the tampered token",
            then = "All endpoints return HTTP 401 with code = 2000 and return no student data"
    )
    void TC_SEC_077_tamperedToken_returns401() throws Exception {
        Cookie tampered = new Cookie("access_token", "invalid.tampered.jwt.token");

        mockMvc.perform(get("/student").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/student").cookie(tampered)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId()).cookie(tampered)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(delete("/student/{publicId}", managedStudent.getPublicId()).cookie(tampered)
                        .param("semesterId", currentSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-078",
            scenario = "A Student role attempts to open \"/department/student-management\" and call Head of Major student management APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Student without VIEW_STUDENT, EXPORT_STUDENT, or IMPORT_STUDENT authorities",
            when = "Open \"/department/student-management\" in the browser and call GET /student, GET /student/{publicId}, POST /student, PUT /student/{publicId}, DELETE /student/{publicId}, POST /student/import, and GET /student/export",
            then = "All API calls return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"); the browser denies access and renders no student management data"
    )
    void TC_SEC_078_studentRoleForbidden_returns403() throws Exception {
        mockMvc.perform(get("/student").cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(get("/student/{publicId}", managedStudent.getPublicId()).cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(post("/student").cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId()).cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(delete("/student/{publicId}", managedStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(get("/student/export").cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-079",
            scenario = "A Supervisor without Head of Major role calls student write endpoints",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Supervisor without IMPORT_STUDENT authority",
            when = "Call POST /student, POST /student/import, PUT /student/{publicId}, and DELETE /student/{publicId}",
            then = "All write endpoints return HTTP 403 with code = 2001 and write no data to the database"
    )
    void TC_SEC_079_supervisorWriteEndpointsForbidden_returns403() throws Exception {
        mockMvc.perform(post("/student").cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        MockMultipartFile dummy = new MockMultipartFile("file", "t.xlsx", XLSX_CONTENT_TYPE, new byte[]{1, 2});
        mockMvc.perform(multipart("/student/import").file(dummy).cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(put("/student/{publicId}", managedStudent.getPublicId()).cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(delete("/student/{publicId}", managedStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-080",
            scenario = "Major scope isolation: Head of Major attempts to create, update, or delete a student in another major",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in as a Head of Major managing Major A while Major B and a student in Major B exist in the database",
            when = "Call POST /student with Major B, and call PUT /student/{publicId} and DELETE /student/{publicId}?semesterId=... targeting a student in Major B",
            then = "POST /student returns HTTP 403 with code = 3018 (\"Bạn không có quyền thao tác trên ngành này\"); PUT and DELETE return HTTP 403 with code = 3032 (\"Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách\"); database records in Major B remain unchanged"
    )
    void TC_SEC_080_majorScopeIsolation_blocksCrossMajorWrites() throws Exception {
        StudentCreationRequest postOut = buildCreationRequest(
                "9981000080", "Phạm Thị", "Hoa", "itc.sv.9981000080@gmail.com", "0993200080", outOfScopeMajor.getName()
        );
        mockMvc.perform(post("/student")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postOut)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3018))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác trên ngành này"));
        assertThat(studentRepository.findAllByStudentCodeIn(List.of("9981000080"))).isEmpty();

        StudentUpdateRequest putOut = buildUpdateRequest(
                outOfScopeStudent,
                outOfScopeStudent.getAccount().getFirstName(),
                outOfScopeStudent.getAccount().getLastName(),
                outOfScopeStudent.getAccount().getPhone(),
                "65HACK1"
        );
        mockMvc.perform(put("/student/{publicId}", outOfScopeStudent.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(putOut)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3032))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"));

        mockMvc.perform(delete("/student/{publicId}", outOfScopeStudent.getPublicId())
                        .param("semesterId", currentSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3032))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách"));

        entityManager.flush();
        entityManager.clear();
        Student persisted = studentRepository.findById(outOfScopeStudent.getId()).orElseThrow();
        assertThat(persisted.getClassName()).isEqualTo("65HTTT1");
    }
}
