package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.FacultyRepository;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "View and Update Personal Profile for Head of Major, Supervisor, and Student",
        sheet = "MyInfoProfile",
        requirement = "Verify viewing personal profile information and updating first name, last name, and phone number with validation, no-change warnings, and RBAC enforcement",
        description = "Integration tests covering GET /teacher/my-info, PUT /teacher/my-info, GET /student/my-info, PUT /student/my-info, input/duplicate-phone validation, warning codes 1103/1104, and 401/403 security enforcement",
        precondition = "Active accounts and profiles exist for Head of Major, Supervisor, and Student along with an Admin account and another account with an existing phone number"
)
class MyInfoProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private FacultyRepository facultyRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private AcademicTitleRepository academicTitleRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AuthenticationService authenticationService;

    private Account adminAccount;
    private Account headAccount;
    private Account supervisorAccount;
    private Account studentAccount;
    private Account otherAccount;

    private Teacher headTeacher;
    private Teacher supervisorTeacher;
    private Student studentEntity;

    private Cookie adminCookie;
    private Cookie headCookie;
    private Cookie supervisorCookie;
    private Cookie studentCookie;

    @BeforeEach
    void setUp() {
        Role adminRole = getOrCreateRole("ADMIN", "Quản trị viên");
        Role headRole = getOrCreateRole("HEAD_OF_MAJOR", "Trưởng ngành");
        Role supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        Role studentRole = getOrCreateRole("STUDENT", "Sinh viên");

        Faculty faculty = facultyRepository.saveAndFlush(Faculty.builder()
                .code("FAC_ITC_PROFILE")
                .name("Khoa CNTT Test Profile")
                .status(ActiveStatus.ACTIVE)
                .build());

        headAccount = saveAccount("itc.profile.tbm@tlu.edu.vn", "Nguyễn Văn", "Trưởng", "0991000001", Set.of(headRole, supervisorRole));

        Major major = majorRepository.saveAndFlush(Major.builder()
                .code("MAJ_ITC_PROFILE")
                .name("Kỹ thuật phần mềm Test Profile")
                .status(ActiveStatus.ACTIVE)
                .faculty(faculty)
                .head(headAccount)
                .build());

        AcademicTitle title = academicTitleRepository.findAll().stream().findFirst()
                .orElseGet(() -> academicTitleRepository.saveAndFlush(AcademicTitle.builder()
                        .code("DOCTOR")
                        .name("Tiến sĩ")
                        .abbreviation("TS.")
                        .sortOrder(2)
                        .build()));

        headTeacher = teacherRepository.saveAndFlush(Teacher.builder()
                .teacherCode("GVITC001")
                .academicTitle(title)
                .organization("Trường Đại học Thủy lợi")
                .major(major)
                .account(headAccount)
                .build());

        supervisorAccount = saveAccount("itc.profile.gvhd@tlu.edu.vn", "Nguyễn Văn", "An", "0991000002", Set.of(supervisorRole));
        supervisorTeacher = teacherRepository.saveAndFlush(Teacher.builder()
                .teacherCode("GVITC002")
                .academicTitle(title)
                .organization("Trường Đại học Thủy lợi")
                .major(major)
                .account(supervisorAccount)
                .build());

        studentAccount = saveAccount("itc.profile.sv@gmail.com", "Phạm Thị", "Mai", "0991000003", Set.of(studentRole));
        studentEntity = studentRepository.saveAndFlush(Student.builder()
                .studentCode("9990000801")
                .batch("K65")
                .className("65KTPM1")
                .major(major)
                .account(studentAccount)
                .build());

        otherAccount = saveAccount("itc.profile.other@gmail.com", "Trần Văn", "Khác", "0991000004", Set.of(studentRole));
        adminAccount = saveAccount("itc.profile.admin@tlu.edu.vn", "Quản trị", "Viên", "0991000005", Set.of(adminRole));

        adminCookie = new Cookie("access_token", authenticationService.createToken(adminAccount));
        headCookie = new Cookie("access_token", authenticationService.createToken(headAccount));
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(supervisorAccount));
        studentCookie = new Cookie("access_token", authenticationService.createToken(studentAccount));
    }

    private Role getOrCreateRole(String name, String description) {
        return roleRepository.findById(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            role.setDescription(description);
            return roleRepository.save(role);
        });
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

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC011 .. ITC024)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "View Personal Profile",
            description = "Verify that a Head of Major can view their personal and contact profile information via GET /teacher/my-info",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Open the \"/department/profile\" screen.",
            expected = "1. The API GET /teacher/my-info returns HTTP 200 with code = 1000.\n"
                    + "2. The response data contains teacherCode, academicTitleName, name, email, phone, organization, majorName, and facultyName.\n"
                    + "3. The database confirms the account and teacher record match the returned profile values.\n"
                    + "4. The profile page displays \"Thông tin cá nhân\", \"Thông tin liên hệ\", role label \"Trưởng bộ môn\", and the teacher name, email, and phone.",
            precondition = "1. An active Head of Major account with a teacher profile exists in the system."
    )
    void ITC011_headOfMajorViewsProfile_returnsTeacherMyInfo() throws Exception {
        mockMvc.perform(get("/teacher/my-info").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.teacherCode").value(headTeacher.getTeacherCode()))
                .andExpect(jsonPath("$.data.academicTitleName").isNotEmpty())
                .andExpect(jsonPath("$.data.name").value("Nguyễn Văn Trưởng"))
                .andExpect(jsonPath("$.data.email").value(headAccount.getEmail()))
                .andExpect(jsonPath("$.data.phone").value(headAccount.getPhone()))
                .andExpect(jsonPath("$.data.organization").value("Trường Đại học Thủy lợi"))
                .andExpect(jsonPath("$.data.majorName").value("Kỹ thuật phần mềm Test Profile"))
                .andExpect(jsonPath("$.data.facultyName").value("Khoa CNTT Test Profile"));

        Account persisted = accountRepository.findById(headAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName() + " " + persisted.getLastName()).isEqualTo("Nguyễn Văn Trưởng");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "View Personal Profile",
            description = "Verify that a Supervisor can view their personal and contact profile information via GET /teacher/my-info",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Open the \"/lecturer/profile\" screen.",
            expected = "1. The API GET /teacher/my-info returns HTTP 200 with code = 1000.\n"
                    + "2. The response data contains teacherCode, academicTitleName, name, email, phone, organization, majorName, and facultyName.\n"
                    + "3. The database confirms the account and teacher record match the returned profile values.\n"
                    + "4. The profile page displays \"Thông tin cá nhân\", \"Thông tin liên hệ\", role label \"Giảng viên\", and the teacher name, email, and phone.",
            precondition = "1. An active Supervisor account with a teacher profile exists in the system."
    )
    void ITC012_supervisorViewsProfile_returnsTeacherMyInfo() throws Exception {
        mockMvc.perform(get("/teacher/my-info").cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.teacherCode").value(supervisorTeacher.getTeacherCode()))
                .andExpect(jsonPath("$.data.academicTitleName").isNotEmpty())
                .andExpect(jsonPath("$.data.name").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.email").value(supervisorAccount.getEmail()))
                .andExpect(jsonPath("$.data.phone").value(supervisorAccount.getPhone()))
                .andExpect(jsonPath("$.data.organization").value("Trường Đại học Thủy lợi"))
                .andExpect(jsonPath("$.data.majorName").value("Kỹ thuật phần mềm Test Profile"))
                .andExpect(jsonPath("$.data.facultyName").value("Khoa CNTT Test Profile"));

        Account persisted = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName() + " " + persisted.getLastName()).isEqualTo("Nguyễn Văn An");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "View Personal Profile",
            description = "Verify that a Student can view their contact, thesis, and academic profile information via GET /student/my-info",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open the \"/student/profile\" screen.",
            expected = "1. The API GET /student/my-info returns HTTP 200 with code = 1000.\n"
                    + "2. The response data contains name, studentCode, batch, className, email, phone, majorName, and facultyName.\n"
                    + "3. The database confirms the account and student record match the returned profile values.\n"
                    + "4. The profile page displays \"Thông tin liên hệ\", \"Thông tin đồ án\", \"Thông tin học vụ\", and the student code, class, email, and phone.",
            precondition = "1. An active Student account with a student profile exists in the system."
    )
    void ITC013_studentViewsProfile_returnsStudentMyInfo() throws Exception {
        mockMvc.perform(get("/student/my-info").cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value("Phạm Thị Mai"))
                .andExpect(jsonPath("$.data.studentCode").value(studentEntity.getStudentCode()))
                .andExpect(jsonPath("$.data.batch").value("K65"))
                .andExpect(jsonPath("$.data.className").value("65KTPM1"))
                .andExpect(jsonPath("$.data.email").value(studentAccount.getEmail()))
                .andExpect(jsonPath("$.data.phone").value(studentAccount.getPhone()))
                .andExpect(jsonPath("$.data.majorName").value("Kỹ thuật phần mềm Test Profile"))
                .andExpect(jsonPath("$.data.facultyName").value("Khoa CNTT Test Profile"));

        Account persisted = accountRepository.findById(studentAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName() + " " + persisted.getLastName()).isEqualTo("Phạm Thị Mai");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Update Personal Profile",
            description = "Verify that a Head of Major can successfully update their first name, last name, and phone number with valid input",
            procedure = "1. Log in as a Head of Major and open \"/department/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter \"  Nguyễn   Hoàng  \" in \"Họ và tên đệm\", \"  Minh  \" in \"Tên\", and a valid new phone number in \"Số điện thoại\", then click \"Lưu thay đổi\".",
            expected = "1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message \"Đã cập nhật: Họ, Tên, Số điện thoại\".\n"
                    + "2. The database updates first_name = \"Nguyễn Hoàng\", last_name = \"Minh\", and the new phone on the account while keeping email unchanged.\n"
                    + "3. The UI closes the edit modal, displays toast \"Đã cập nhật: Họ, Tên, Số điện thoại\", and displays the updated full name and phone.",
            precondition = "1. An active Head of Major account exists and no other account uses the new phone number."
    )
    void ITC014_headOfMajorUpdatesProfile_savesNormalizedValues() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"  Nguyễn   Hoàng  \",\"lastName\":\"  Minh  \",\"phone\":\"0988777666\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Họ, Tên, Số điện thoại"));

        Account updated = accountRepository.findById(headAccount.getId()).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Nguyễn Hoàng");
        assertThat(updated.getLastName()).isEqualTo("Minh");
        assertThat(updated.getPhone()).isEqualTo("0988777666");
        assertThat(updated.getEmail()).isEqualTo("itc.profile.tbm@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "Update Personal Profile",
            description = "Verify that a Supervisor can successfully update their first name, last name, and phone number with valid input",
            procedure = "1. Log in as a Supervisor and open \"/lecturer/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter \"  Trần   Quốc  \" in \"Họ và tên đệm\", \"  Tuấn  \" in \"Tên\", and a valid new phone number in \"Số điện thoại\", then click \"Lưu thay đổi\".",
            expected = "1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message \"Đã cập nhật: Họ, Tên, Số điện thoại\".\n"
                    + "2. The database updates first_name = \"Trần Quốc\", last_name = \"Tuấn\", and the new phone on the account while keeping email unchanged.\n"
                    + "3. The UI closes the edit modal, displays toast \"Đã cập nhật: Họ, Tên, Số điện thoại\", and displays the updated full name and phone.",
            precondition = "1. An active Supervisor account exists and no other account uses the new phone number."
    )
    void ITC015_supervisorUpdatesProfile_savesNormalizedValues() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"  Trần   Quốc  \",\"lastName\":\"  Tuấn  \",\"phone\":\"0977666555\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Họ, Tên, Số điện thoại"));

        Account updated = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Trần Quốc");
        assertThat(updated.getLastName()).isEqualTo("Tuấn");
        assertThat(updated.getPhone()).isEqualTo("0977666555");
        assertThat(updated.getEmail()).isEqualTo("itc.profile.gvhd@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "Update Personal Profile",
            description = "Verify that a Student can successfully update their first name, last name, and phone number with valid input",
            procedure = "1. Log in as a Student and open \"/student/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter \"  Lê   Thị  \" in \"Họ và tên đệm\", \"  Hương  \" in \"Tên\", and a valid new phone number in \"Số điện thoại\", then click \"Lưu thay đổi\".",
            expected = "1. The API PUT /student/my-info returns HTTP 200 with code = 1000 and message \"Đã cập nhật: Họ, Tên, Số điện thoại\".\n"
                    + "2. The database updates first_name = \"Lê Thị\", last_name = \"Hương\", and the new phone on the account while keeping email unchanged.\n"
                    + "3. The UI closes the edit modal, displays toast \"Đã cập nhật: Họ, Tên, Số điện thoại\", and displays the updated full name and formatted phone.",
            precondition = "1. An active Student account exists and no other account uses the new phone number."
    )
    void ITC016_studentUpdatesProfile_savesNormalizedValues() throws Exception {
        mockMvc.perform(put("/student/my-info")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"  Lê   Thị  \",\"lastName\":\"  Hương  \",\"phone\":\"0966555444\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Họ, Tên, Số điện thoại"));

        Account updated = accountRepository.findById(studentAccount.getId()).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Lê Thị");
        assertThat(updated.getLastName()).isEqualTo("Hương");
        assertThat(updated.getPhone()).isEqualTo("0966555444");
        assertThat(updated.getEmail()).isEqualTo("itc.profile.sv@gmail.com");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC017",
            function = "Update Personal Profile",
            description = "Verify that submitting unchanged profile values for a Head of Major returns warning code 1104 without modifying the database",
            procedure = "1. Log in as a Head of Major and open \"/department/profile\".\n"
                    + "2. Click \"Sửa thông tin\" and click \"Lưu thay đổi\" without modifying any field.",
            expected = "1. The API PUT /teacher/my-info returns HTTP 200 with code = 1104 and message \"Thông tin giảng viên không thay đổi\".\n"
                    + "2. The database retains the original account first_name, last_name, and phone.\n"
                    + "3. The UI closes the edit modal and displays warning toast \"Thông tin giảng viên không thay đổi\".",
            precondition = "1. An active Head of Major account exists."
    )
    void ITC017_headOfMajorUnchangedProfile_returnsWarning1104() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn Văn\",\"lastName\":\"Trưởng\",\"phone\":\"0991000001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1104))
                .andExpect(jsonPath("$.message").value("Thông tin giảng viên không thay đổi"));

        Account persisted = accountRepository.findById(headAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(persisted.getLastName()).isEqualTo("Trưởng");
        assertThat(persisted.getPhone()).isEqualTo("0991000001");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC018",
            function = "Update Personal Profile",
            description = "Verify that submitting unchanged profile values for a Supervisor returns warning code 1104 without modifying the database",
            procedure = "1. Log in as a Supervisor and open \"/lecturer/profile\".\n"
                    + "2. Click \"Sửa thông tin\" and click \"Lưu thay đổi\" without modifying any field.",
            expected = "1. The API PUT /teacher/my-info returns HTTP 200 with code = 1104 and message \"Thông tin giảng viên không thay đổi\".\n"
                    + "2. The database retains the original account first_name, last_name, and phone.\n"
                    + "3. The UI closes the edit modal and displays warning toast \"Thông tin giảng viên không thay đổi\".",
            precondition = "1. An active Supervisor account exists."
    )
    void ITC018_supervisorUnchangedProfile_returnsWarning1104() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn Văn\",\"lastName\":\"An\",\"phone\":\"0991000002\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1104))
                .andExpect(jsonPath("$.message").value("Thông tin giảng viên không thay đổi"));

        Account persisted = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(persisted.getLastName()).isEqualTo("An");
        assertThat(persisted.getPhone()).isEqualTo("0991000002");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC019",
            function = "Update Personal Profile",
            description = "Verify that submitting unchanged profile values for a Student returns warning code 1103 without modifying the database",
            procedure = "1. Log in as a Student and open \"/student/profile\".\n"
                    + "2. Click \"Sửa thông tin\" and click \"Lưu thay đổi\" without modifying any field.",
            expected = "1. The API PUT /student/my-info returns HTTP 200 with code = 1103 and message \"Thông tin sinh viên không thay đổi\".\n"
                    + "2. The database retains the original account first_name, last_name, and phone.\n"
                    + "3. The UI closes the edit modal and displays warning toast \"Thông tin sinh viên không thay đổi\".",
            precondition = "1. An active Student account exists."
    )
    void ITC019_studentUnchangedProfile_returnsWarning1103() throws Exception {
        mockMvc.perform(put("/student/my-info")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Phạm Thị\",\"lastName\":\"Mai\",\"phone\":\"0991000003\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1103))
                .andExpect(jsonPath("$.message").value("Thông tin sinh viên không thay đổi"));

        Account persisted = accountRepository.findById(studentAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Phạm Thị");
        assertThat(persisted.getLastName()).isEqualTo("Mai");
        assertThat(persisted.getPhone()).isEqualTo("0991000003");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC020",
            function = "Update Personal Profile",
            description = "Verify that a Supervisor can update only their phone number while keeping first name and last name unchanged",
            procedure = "1. Log in as a Supervisor and open \"/lecturer/profile\".\n"
                    + "2. Click \"Sửa thông tin\", replace only \"Số điện thoại\" with a valid new phone number, and click \"Lưu thay đổi\".",
            expected = "1. The API PUT /teacher/my-info returns HTTP 200 with code = 1000 and message \"Đã cập nhật: Số điện thoại\".\n"
                    + "2. The database updates only phone on the account while preserving first_name and last_name.\n"
                    + "3. The UI closes the edit modal, displays toast \"Đã cập nhật: Số điện thoại\", and displays the new phone.",
            precondition = "1. An active Supervisor account exists and no other account uses the new phone number."
    )
    void ITC020_supervisorUpdatesPhoneOnly_updatesOnlyPhone() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn Văn\",\"lastName\":\"An\",\"phone\":\"0965111222\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã cập nhật: Số điện thoại"));

        Account updated = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(updated.getLastName()).isEqualTo("An");
        assertThat(updated.getPhone()).isEqualTo("0965111222");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC021",
            function = "Validate Profile Update Input",
            description = "Verify that entering an invalid phone number on the Supervisor profile modal is rejected with validation message",
            procedure = "1. Log in as a Supervisor and open \"/lecturer/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter \"12345\" in \"Số điện thoại\", and click \"Lưu thay đổi\".",
            expected = "1. The form prevents invalid submission and displays the field error \"Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0\" (if sent to backend, PUT /teacher/my-info returns HTTP 400 with code = 4000 and the same message).\n"
                    + "2. The edit modal remains open and the database retains the original phone number.",
            precondition = "1. An active Supervisor account exists."
    )
    void ITC021_supervisorInvalidPhone_returns400() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn Văn\",\"lastName\":\"An\",\"phone\":\"12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0"));

        Account persisted = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(persisted.getPhone()).isEqualTo("0991000002");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC022",
            function = "Validate Profile Update Input",
            description = "Verify that entering an invalid first name containing digits on the Student profile modal is rejected with validation message",
            procedure = "1. Log in as a Student and open \"/student/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter \"Le123\" in \"Họ và tên đệm\", and click \"Lưu thay đổi\".",
            expected = "1. The form prevents invalid submission and displays the field error \"Họ không được chứa số và kí tự đặc biệt\" (if sent to backend, PUT /student/my-info returns HTTP 400 with code = 4000 and the same message).\n"
                    + "2. The edit modal remains open and the database retains the original first_name.",
            precondition = "1. An active Student account exists."
    )
    void ITC022_studentInvalidFirstName_returns400() throws Exception {
        mockMvc.perform(put("/student/my-info")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Le123\",\"lastName\":\"Mai\",\"phone\":\"0991000003\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Họ không được chứa số và kí tự đặc biệt"));

        Account persisted = accountRepository.findById(studentAccount.getId()).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Phạm Thị");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC023",
            function = "Validate Profile Update Input",
            description = "Verify that updating a Supervisor profile with a phone number already owned by another account returns HTTP 409 code 3014",
            procedure = "1. Log in as a Supervisor and open \"/lecturer/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter a phone number already belonging to another account in \"Số điện thoại\", and click \"Lưu thay đổi\".",
            expected = "1. The API PUT /teacher/my-info returns HTTP 409 with code = 3014 and message \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. The database retains the Supervisor account original phone number.\n"
                    + "3. The edit modal remains open and displays the field error \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".",
            precondition = "1. An active Supervisor account exists and another active account already uses the target phone number."
    )
    void ITC023_supervisorDuplicatePhone_returns409() throws Exception {
        mockMvc.perform(put("/teacher/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn Văn\",\"lastName\":\"An\",\"phone\":\"" + otherAccount.getPhone() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3014))
                .andExpect(jsonPath("$.message").value("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống"));

        Account persisted = accountRepository.findById(supervisorAccount.getId()).orElseThrow();
        assertThat(persisted.getPhone()).isEqualTo("0991000002");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC024",
            function = "Validate Profile Update Input",
            description = "Verify that updating a Student profile with a phone number already owned by another account returns HTTP 409 code 3014",
            procedure = "1. Log in as a Student and open \"/student/profile\".\n"
                    + "2. Click \"Sửa thông tin\", enter a phone number already belonging to another account in \"Số điện thoại\", and click \"Lưu thay đổi\".",
            expected = "1. The API PUT /student/my-info returns HTTP 409 with code = 3014 and message \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. The database retains the Student account original phone number.\n"
                    + "3. The edit modal remains open and displays the field error \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".",
            precondition = "1. An active Student account exists and another active account already uses the target phone number."
    )
    void ITC024_studentDuplicatePhone_returns409() throws Exception {
        mockMvc.perform(put("/student/my-info")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Phạm Thị\",\"lastName\":\"Mai\",\"phone\":\"" + otherAccount.getPhone() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3014))
                .andExpect(jsonPath("$.message").value("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống"));

        Account persisted = accountRepository.findById(studentAccount.getId()).orElseThrow();
        assertThat(persisted.getPhone()).isEqualTo("0991000003");
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-064 .. TC-SEC-069)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-064",
            scenario = "An unauthenticated user opens \"/department/profile\" and calls teacher profile APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/department/profile\" on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info",
            then = "GET /my-info, GET /teacher/my-info, and PUT /teacher/my-info return HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no teacher profile"
    )
    void TC_SEC_064_unauthenticatedTeacherProfile_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/teacher/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/teacher/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-065",
            scenario = "An unauthenticated user opens \"/student/profile\" and calls student profile APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student/profile\" on the Student portal and call GET /student/my-info and PUT /student/my-info",
            then = "GET /my-info, GET /student/my-info, and PUT /student/my-info return HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no student profile"
    )
    void TC_SEC_065_unauthenticatedStudentProfile_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/student/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/student/my-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-066",
            scenario = "A Student opens \"/department/profile\" and calls teacher profile APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without teacher or head of major roles)",
            when = "Open \"/department/profile\" on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info",
            then = "The UI blocks portal access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /teacher/my-info and PUT /teacher/my-info return HTTP 403 with code = 2001"
    )
    void TC_SEC_066_studentCallsTeacherProfile_returns403() throws Exception {
        mockMvc.perform(get("/teacher/my-info").cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/teacher/my-info")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn\",\"lastName\":\"An\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-067",
            scenario = "A Head of Major opens \"/student/profile\" and calls student profile APIs",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without STUDENT role)",
            when = "Open \"/student/profile\" on the Student portal and call GET /student/my-info and PUT /student/my-info",
            then = "The UI blocks portal access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; GET /student/my-info and PUT /student/my-info return HTTP 403 with code = 2001"
    )
    void TC_SEC_067_headOfMajorCallsStudentProfile_returns403() throws Exception {
        mockMvc.perform(get("/student/my-info").cookie(headCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/student/my-info")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Phạm\",\"lastName\":\"Mai\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-068",
            scenario = "A Supervisor opens \"/department/profile\" directly and calls student profile APIs",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without HEAD_OF_MAJOR or STUDENT roles)",
            when = "Open \"/department/profile\" directly on the Lecturer portal and call GET /student/my-info and PUT /student/my-info",
            then = "The browser redirects away from \"/department/profile\" to \"/lecturer\" without showing \"Trưởng bộ môn\"; GET /student/my-info and PUT /student/my-info return HTTP 403 with code = 2001"
    )
    void TC_SEC_068_supervisorCallsStudentProfile_returns403() throws Exception {
        mockMvc.perform(get("/student/my-info").cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/student/my-info")
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Phạm\",\"lastName\":\"Mai\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-069",
            scenario = "An Admin opens \"/lecturer/profile\" directly and calls teacher profile APIs",
            roleSession = "Admin (ADMIN), logged in",
            technique = Technique.EP,
            given = "Logged in with an Admin account (without teacher or head of major roles)",
            when = "Open \"/lecturer/profile\" directly on the Lecturer portal and call GET /teacher/my-info and PUT /teacher/my-info",
            then = "The browser redirects away from \"/lecturer/profile\" to \"/admin\"; GET /teacher/my-info and PUT /teacher/my-info return HTTP 403 with code = 2001"
    )
    void TC_SEC_069_adminCallsTeacherProfile_returns403() throws Exception {
        mockMvc.perform(get("/teacher/my-info").cookie(adminCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/teacher/my-info")
                        .cookie(adminCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Nguyễn\",\"lastName\":\"An\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }
}
