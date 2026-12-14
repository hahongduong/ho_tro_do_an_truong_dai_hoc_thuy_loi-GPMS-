package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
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
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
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
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Student Submit Thesis Outline",
        sheet = "NopDeCuong",
        requirement = "Verify viewing outline overview and submission history, uploading outline files (first submission, pending overwrite, resubmission after REQUEST_CHANGES), composing and submitting outlines online, file/business/deadline validation, notifications, and access control for the Student role",
        description = "Integration tests covering student outline overview, stage/status/deadline states (OPEN/CLOSED/NOT_STARTED/EXTENDED), file upload and online DOCX submission, file format/naming/size/title validation, missing-reviewer/closed-deadline/finalized-outline guards, notifications to commenting lecturer, and RBAC/session/IDOR security checks",
        precondition = "An ongoing semester exists with configured outline submission deadline; students, supervisors, and commenting lecturers are assigned in the semester"
)
class NopDeCuongIntegrationTest {

    private static final String OFFICIAL_TITLE_DEFAULT = "Hệ thống quản lý thực tập doanh nghiệp";
    private static final String VALID_PDF_FILENAME = "64HTTT99_9990000501_LeThiHuong.pdf";
    private static final String VALID_DOCX_FILENAME = "64HTTT99_9990000501_LeThiHuong.docx";
    private static final String ONLINE_DOCX_FILENAME = "Lop_9990000501_LeThiHuong.docx";
    private static final String INVALID_EXT_FILENAME = "64HTTT99_9990000501_LeThiHuong.txt";
    private static final String INVALID_NAME_FILENAME = "DeCuongTotNghiep.pdf";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CloudinaryFunction cloudinaryFunction;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private AcademicTitleRepository academicTitleRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Autowired
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @Autowired
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Autowired
    private ThesisTopicRepository thesisTopicRepository;

    @Autowired
    private TopicTitleHistoryRepository topicTitleHistoryRepository;

    @Autowired
    private ThesisOutlineRepository thesisOutlineRepository;

    @Autowired
    private ThesisOutlineHistoryRepository thesisOutlineHistoryRepository;

    @Autowired
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline outlineDeadline;
    private Major major;

    private Teacher mainSupervisor;
    private Teacher reviewer;
    private Teacher headOfMajor;

    private Student student1;
    private Student student2;

    private Cookie student1Cookie;
    private Cookie student2Cookie;
    private Cookie mainSupervisorCookie;
    private Cookie headOfMajorCookie;

    @BeforeEach
    void setUp() {
        when(cloudinaryFunction.uploadFile(any(MultipartFile.class))).thenAnswer(inv -> {
            MultipartFile f = inv.getArgument(0);
            String fileName = f != null && f.getOriginalFilename() != null ? f.getOriginalFilename() : "outline.pdf";
            return "https://res.cloudinary.com/test/raw/upload/v1/00000000-0000-0000-0000-000000000001_" + fileName;
        });

        List<Semester> ongoingList = semesterRepository.findAll().stream()
                .filter(s -> s.calculateStatus() == SemesterStatus.ONGOING)
                .toList();

        if (ongoingList.size() == 1) {
            ongoingSemester = ongoingList.get(0);
        } else {
            for (Semester s : ongoingList) {
                s.setStartDate(LocalDate.now().minusYears(2));
                s.setEndDate(LocalDate.now().minusYears(1));
                s.setStatus(SemesterStatus.COMPLETED);
                semesterRepository.save(s);
            }
            ongoingSemester = Semester.builder()
                    .name("Học kỳ Kiểm thử ITC Nộp Đề Cương 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 2")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate outlineTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                                .name("Hạn sinh viên chỉnh sửa & nộp lại đề cương")
                                .stage(DeadlineStage.GIAO_NHAN)
                                .orderIndex(3)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(ongoingSemester.getId(), DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG);
        if (!existingDeadlines.isEmpty()) {
            outlineDeadline = existingDeadlines.get(0);
        } else {
            outlineDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(outlineTemplate)
                    .build();
        }
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        outlineDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        outlineDeadline = semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No major exists in the system"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);
        AcademicTitle thsTitle = academicTitleRepository.findByAbbreviation("ThS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role commentingRole = roleRepository.findById("COMMENTING_LECTURER").orElseThrow();
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Khởi tạo giảng viên hướng dẫn, giảng viên nhận xét và trưởng bộ môn test sạch trong transaction
        mainSupervisor = upsertTestTeacher(
                "GV999501", "itc.mock.svoutline.gv.999501@tlu.edu.vn", "Nguyễn Văn", "Hùng",
                "0989951501", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        reviewer = upsertTestTeacher(
                "GV999502", "itc.mock.svoutline.gv.999502@tlu.edu.vn", "Hoàng Thị", "Thu",
                "0989951502", thsTitle, major, commentingRole);
        upsertSemesterAdvisor(ongoingSemester, reviewer, 20);
        notificationRepository.deleteAllByAccountId(reviewer.getAccount().getId());

        headOfMajor = upsertTestTeacher(
                "GV999503", "itc.mock.svoutline.hod.999503@tlu.edu.vn", "Phạm Quang", "Dũng",
                "0989951503", tsTitle, major, hodRole);

        // Khởi tạo 2 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000501", "itc.mock.svoutline.sv.9990000501@gmail.com", "Lê Thị", "Hương",
                "0989951101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000502", "itc.mock.svoutline.sv.9990000502@gmail.com", "Đỗ Gia", "Huy",
                "0989951102", major, studentRole);

        student1Cookie = new Cookie("access_token", authenticationService.createToken(student1.getAccount()));
        student2Cookie = new Cookie("access_token", authenticationService.createToken(student2.getAccount()));
        mainSupervisorCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        headOfMajorCookie = new Cookie("access_token", authenticationService.createToken(headOfMajor.getAccount()));
    }

    private Teacher upsertTestTeacher(
            String teacherCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            AcademicTitle title,
            Major teacherMajor,
            Role role
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(role)));
                    accountRepository.save(acc);
                    existing.setAcademicTitle(title);
                    existing.setMajor(teacherMajor);
                    existing.setOrganization("Trường Đại học Thủy lợi");
                    return teacherRepository.save(existing);
                })
                .orElseGet(() -> {
                    Account acc = accountRepository.findByEmail(email)
                            .orElseGet(() -> accountRepository.save(Account.builder()
                                    .email(email)
                                    .firstName(firstName)
                                    .lastName(lastName)
                                    .phone(phone)
                                    .status(true)
                                    .roles(new HashSet<>(Set.of(role)))
                                    .build()));
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(role)));
                    acc = accountRepository.save(acc);
                    return teacherRepository.save(Teacher.builder()
                            .teacherCode(teacherCode)
                            .academicTitle(title)
                            .organization("Trường Đại học Thủy lợi")
                            .major(teacherMajor)
                            .account(acc)
                            .build());
                });
    }

    private Student upsertTestStudent(
            String studentCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            Major studentMajor,
            Role studentRole
    ) {
        Student existingStudent = studentRepository.findAllByStudentCodeIn(Set.of(studentCode)).stream()
                .findFirst()
                .orElse(null);

        if (existingStudent != null) {
            thesisTopicRepository.findByStudentIdAndSemesterId(existingStudent.getId(), ongoingSemester.getId())
                    .ifPresent(topic -> {
                        thesisOutlineRepository.findByThesisTopicId(topic.getId()).ifPresent(outline -> {
                            List<ThesisOutlineHistory> outlineHistories =
                                    thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
                            thesisOutlineHistoryRepository.deleteAll(outlineHistories);
                            thesisOutlineHistoryRepository.flush();
                            thesisOutlineRepository.delete(outline);
                            thesisOutlineRepository.flush();
                        });
                        List<TopicTitleHistory> titleHistories =
                                topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
                        topicTitleHistoryRepository.deleteAll(titleHistories);
                        topicTitleHistoryRepository.flush();
                        thesisTopicRepository.delete(topic);
                        thesisTopicRepository.flush();
                    });
            advisorRegistrationRepository.findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
                    .forEach(advisorRegistrationRepository::delete);
            advisorRegistrationRepository.flush();
            notificationRepository.deleteAllByAccountId(existingStudent.getAccount().getId());

            Account acc = existingStudent.getAccount();
            acc.setFirstName(firstName);
            acc.setLastName(lastName);
            acc.setStatus(true);
            acc.setRoles(new HashSet<>(Set.of(studentRole)));
            accountRepository.save(acc);
            existingStudent.setMajor(studentMajor);
            return studentRepository.save(existingStudent);
        }

        Account acc = accountRepository.findByEmail(email)
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email(email)
                        .firstName(firstName)
                        .lastName(lastName)
                        .phone(phone)
                        .status(true)
                        .roles(new HashSet<>(Set.of(studentRole)))
                        .build()));
        acc.setStatus(true);
        acc.setRoles(new HashSet<>(Set.of(studentRole)));
        acc = accountRepository.save(acc);
        return studentRepository.save(Student.builder()
                .studentCode(studentCode)
                .batch("K64")
                .className("64HTTT99")
                .major(studentMajor)
                .account(acc)
                .build());
    }

    private void upsertSemesterAdvisor(Semester semester, Teacher teacher, int maxStudents) {
        SemesterAdvisor sa = semesterAdvisorRepository
                .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId())
                .orElseGet(() -> SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .build());
        sa.setMaxStudents(maxStudents);
        sa.setStatus(ActiveStatus.ACTIVE);
        semesterAdvisorRepository.save(sa);
    }

    private ThesisTopic saveTopic(
            Student student,
            Teacher supervisor,
            String officialName,
            ThesisStage stage,
            TopicStatus status,
            String disqualificationReason
    ) {
        ThesisTopic topic = ThesisTopic.builder()
                .student(student)
                .semester(ongoingSemester)
                .lecturer(supervisor)
                .name(officialName)
                .currentStage(stage)
                .status(status)
                .disqualificationReason(disqualificationReason)
                .build();
        return thesisTopicRepository.saveAndFlush(topic);
    }

    private ThesisOutline saveOutline(
            ThesisTopic topic,
            Teacher assignedReviewer,
            OutlineStatus status,
            String title,
            String fileUrl,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) {
        ThesisOutline outline = ThesisOutline.builder()
                .thesisTopic(topic)
                .reviewer(assignedReviewer)
                .deadline(outlineDeadline)
                .title(title)
                .outlineFile(fileUrl)
                .status(status)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewedAt)
                .build();
        return thesisOutlineRepository.saveAndFlush(outline);
    }

    private ThesisOutlineHistory saveOutlineHistory(
            ThesisOutline outline,
            String fileUrl,
            String submissionNote,
            OutlineStatus status,
            Teacher rev,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) {
        ThesisOutlineHistory history = ThesisOutlineHistory.builder()
                .thesisOutline(outline)
                .outlineHistoryFile(fileUrl)
                .submissionNote(submissionNote)
                .status(status)
                .reviewer(rev)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewedAt)
                .build();
        return thesisOutlineHistoryRepository.saveAndFlush(history);
    }

    private MockMultipartFile validPdfFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/pdf",
                "%PDF-1.4\nTLU GPMS Test Outline\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );
    }

    private MockMultipartFile validDocxFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "PK\u0003\u0004TLU GPMS Test Outline DOCX".getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================================================
    // FUNCTION 1: View Outline Overview and Submission History (ITC035..ITC040)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC035",
            function = "View Outline Overview and Submission History",
            description = "Verify that a student with a confirmed thesis title and an assigned commenting lecturer can view the outline overview and enabled submission buttons when the deadline is open",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\").\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /outline/my-outline returns HTTP 200 with code = 1000, currentStage = \"STAGE_2_TOPIC_CONFIRMED\", status = null, lecturerName = \"Nguyễn Văn Hùng\", reviewerName = \"Hoàng Thị Thu\", deadlineStatus = \"OPEN\", and an empty histories list.\n"
                    + "2. The database confirms student \"9990000501\" has a thesis outline assigned to commenting lecturer \"GV999502\" with status = NULL and 0 outline history records.\n"
                    + "3. The UI displays supervisor \"Nguyễn Văn Hùng\", commenting lecturer \"Hoàng Thị Thu\", open deadline \"(Đang mở)\", empty history message \"Chưa có lần nộp đề cương nào trong học kỳ này.\", and enabled \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\" buttons.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") has confirmed official title \"Hệ thống quản lý thực tập doanh nghiệp\" at STAGE_2_TOPIC_CONFIRMED, main supervisor \"Nguyễn Văn Hùng\" (\"GV999501\"), assigned commenting lecturer \"Hoàng Thị Thu\" (\"GV999502\"), and has not submitted any outline file yet."
    )
    void ITC035_viewOutlineOverview_assignedReviewerNotSubmitted_returnsOpenAndEmptyHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_2_TOPIC_CONFIRMED"))
                .andExpect(jsonPath("$.data.status").value(nullValue()))
                .andExpect(jsonPath("$.data.lecturerName").value("Nguyễn Văn Hùng"))
                .andExpect(jsonPath("$.data.reviewerName").value("Hoàng Thị Thu"))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.histories", empty()));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isNull();
        assertThat(persisted.getReviewer().getTeacherCode()).isEqualTo("GV999502");
        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC036",
            function = "View Outline Overview and Submission History",
            description = "Verify that the outline upload and online editor buttons are disabled when the student has not been assigned a supervisor yet",
            procedure = "1. Log in as a Student (\"Đỗ Gia Huy\") who has not been assigned a supervisor yet.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /outline/my-outline returns HTTP 200 with code = 1000, currentStage = \"STAGE_1_REGISTERING_ADVISOR\", lecturerName = null, status = null, and an empty histories list.\n"
                    + "2. The database confirms student \"9990000502\"'s thesis topic is at STAGE_1_REGISTERING_ADVISOR with no assigned supervisor and 0 thesis outline records.\n"
                    + "3. The UI displays supervisor \"Chưa phân công\", disables both the \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\" buttons, and displays \"Chưa có lần nộp đề cương nào trong học kỳ này.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Đỗ Gia Huy\" (\"9990000502\") is at STAGE_1_REGISTERING_ADVISOR with no assigned supervisor and no thesis outline record."
    )
    void ITC036_viewOutlineOverview_unassignedStudent_returnsStage1Registering() throws Exception {
        ThesisTopic topic = saveTopic(student2, null, null,
                ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/outline/my-outline").cookie(student2Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_1_REGISTERING_ADVISOR"))
                .andExpect(jsonPath("$.data.lecturerName").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value(nullValue()))
                .andExpect(jsonPath("$.data.histories", empty()));

        ThesisTopic persisted = thesisTopicRepository.findById(topic.getId()).orElseThrow();
        assertThat(persisted.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(persisted.getLecturer()).isNull();
        assertThat(thesisOutlineRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC037",
            function = "View Outline Overview and Submission History",
            description = "Verify that a student whose outline requires changes can view both reviewer and supervisor feedback and keep submission buttons enabled",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") whose submitted outline was reviewed as REQUEST_CHANGES with reviewer and supervisor feedback.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /outline/my-outline returns HTTP 200 with code = 1000, status = \"REQUEST_CHANGES\", reviewFeedback = \"Cần bổ sung sơ đồ kiến trúc hệ thống\", advisorFeedback = \"Em nên làm rõ phần phạm vi đề tài\", and 1 history record in REQUEST_CHANGES status.\n"
                    + "2. The database confirms student \"9990000501\"'s outline and its history record store REQUEST_CHANGES status with both reviewer and supervisor feedback.\n"
                    + "3. The UI displays the reviewer feedback card, the supervisor feedback card, 1 history row with badge \"Yêu cầu chỉnh sửa\", and keeps both \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\" buttons enabled.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") submitted an outline that commenting lecturer \"GV999502\" reviewed as REQUEST_CHANGES (\"Cần bổ sung sơ đồ kiến trúc hệ thống\") and supervisor \"GV999501\" commented on (\"Em nên làm rõ phần phạm vi đề tài\")."
    )
    void ITC037_viewOutlineOverview_requestChangesWithFeedback_returnsBothFeedbacks() throws Exception {
        String reviewFeedback = "Cần bổ sung sơ đồ kiến trúc hệ thống";
        String advisorFeedback = "Em nên làm rõ phần phạm vi đề tài";
        String fileUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.REQUEST_CHANGES, OFFICIAL_TITLE_DEFAULT,
                fileUrl, reviewFeedback, advisorFeedback, LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveOutlineHistory(outline, fileUrl, null, OutlineStatus.REQUEST_CHANGES, reviewer,
                reviewFeedback, advisorFeedback, LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("REQUEST_CHANGES"))
                .andExpect(jsonPath("$.data.reviewFeedback").value(reviewFeedback))
                .andExpect(jsonPath("$.data.advisorFeedback").value(advisorFeedback))
                .andExpect(jsonPath("$.data.histories", hasSize(1)))
                .andExpect(jsonPath("$.data.histories[0].status").value("REQUEST_CHANGES"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(persisted.getReviewFeedback()).isEqualTo(reviewFeedback);
        assertThat(persisted.getAdvisorFeedback()).isEqualTo(advisorFeedback);
        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC038",
            function = "View Outline Overview and Submission History",
            description = "Verify that a student whose outline has been approved sees the approved status and cannot resubmit",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") whose outline has been approved.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /outline/my-outline returns HTTP 200 with code = 1000, status = \"APPROVED\", currentStage = \"STAGE_3_OUTLINE_APPROVED\", and reviewFeedback = \"Đề cương đạt yêu cầu, triển khai đúng kế hoạch\".\n"
                    + "2. The database confirms student \"9990000501\"'s outline status is APPROVED and the thesis topic has advanced to STAGE_3_OUTLINE_APPROVED.\n"
                    + "3. The UI displays lock notice \"Đề cương đã được phê duyệt, không thể nộp lại.\", shows history badge \"Đã duyệt\", and disables both \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\" buttons.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") submitted an outline and commenting lecturer \"GV999502\" approved it with feedback \"Đề cương đạt yêu cầu, triển khai đúng kế hoạch\"."
    )
    void ITC038_viewOutlineOverview_approvedOutline_returnsApprovedAndStage3() throws Exception {
        String approveFeedback = "Đề cương đạt yêu cầu, triển khai đúng kế hoạch";
        String fileUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.APPROVED, OFFICIAL_TITLE_DEFAULT,
                fileUrl, approveFeedback, null, LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveOutlineHistory(outline, fileUrl, null, OutlineStatus.APPROVED, reviewer,
                approveFeedback, null, LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_3_OUTLINE_APPROVED"))
                .andExpect(jsonPath("$.data.reviewFeedback").value(approveFeedback));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(persisted.getThesisTopic().getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC039",
            function = "View Outline Overview and Submission History",
            description = "Verify that a student whose outline was rejected and thesis disqualified sees the disqualification banner and disabled submission buttons",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") whose outline was rejected during the extended grading period.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /outline/my-outline returns HTTP 200 with code = 1000, status = \"REJECTED\", topicStatus = \"DISQUALIFIED\", and disqualificationReason = \"Không hoàn thành phê duyệt đề cương đúng hạn\".\n"
                    + "2. The database confirms student \"9990000501\"'s outline status is REJECTED and thesis topic status is DISQUALIFIED.\n"
                    + "3. The UI displays the disqualification alert \"Đề tài đã bị đình chỉ (DISQUALIFIED)\", shows history badge \"Không đạt\", and disables both \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\" buttons.",
            precondition = "1. Student \"Lê Thị Hương\" (\"9990000501\") submitted an outline while the deadline was open, and commenting lecturer \"GV999502\" rejected it during the EXTENDED grading period."
    )
    void ITC039_viewOutlineOverview_rejectedAndDisqualified_returnsDisqualified() throws Exception {
        String reason = "Không hoàn thành phê duyệt đề cương đúng hạn";
        String fileUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED, reason);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.REJECTED, OFFICIAL_TITLE_DEFAULT,
                fileUrl, "Đề cương không đạt yêu cầu sau thời gian gia hạn", null,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveOutlineHistory(outline, fileUrl, null, OutlineStatus.REJECTED, reviewer,
                "Đề cương không đạt yêu cầu sau thời gian gia hạn", null,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.topicStatus").value("DISQUALIFIED"))
                .andExpect(jsonPath("$.data.disqualificationReason").value(reason));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(persisted.getThesisTopic().getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC040",
            function = "View Outline Overview and Submission History",
            description = "Verify that the outline submission buttons are disabled when the outline submission deadline is closed, not started, or in extended grading period",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen while the deadline is CLOSED.\n"
                    + "2. Update the deadline to NOT_STARTED and reload the \"Nộp đề cương\" screen.\n"
                    + "3. Update the deadline to EXTENDED and reload the \"Nộp đề cương\" screen.",
            expected = "1. When CLOSED, GET /outline/my-outline returns HTTP 200 with code = 1000 and deadlineStatus = \"CLOSED\"; the UI displays \"Đã hết hạn\" and disables both \"TẢI TỆP LÊN\" and \"SOẠN TRỰC TUYẾN\".\n"
                    + "2. When NOT_STARTED, GET /outline/my-outline returns HTTP 200 with code = 1000 and deadlineStatus = \"NOT_STARTED\"; the UI displays \"Chưa mở\" and disables both buttons.\n"
                    + "3. When EXTENDED, GET /outline/my-outline returns HTTP 200 with code = 1000 and deadlineStatus = \"EXTENDED\"; the UI displays \"Đã hết hạn nộp — Đang trong thời gian gia hạn chấm của giảng viên\" and disables both buttons.",
            precondition = "1. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with an assigned commenting lecturer.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is configured sequentially as CLOSED, NOT_STARTED, and EXTENDED."
    )
    void ITC040_viewOutlineOverview_closedNotStartedExtendedDeadlines_returnsMatchingStatuses() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        // 1. CLOSED
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("CLOSED"));

        // 2. NOT_STARTED
        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(4));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("NOT_STARTED"));

        // 3. EXTENDED
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/outline/my-outline").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("EXTENDED"));
    }

    // =========================================================================
    // FUNCTION 2: Submit Outline via File Upload (ITC041..ITC049)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC041",
            function = "Submit Outline via File Upload",
            description = "Verify that a student can successfully upload a valid PDF outline file for the first time",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\", select the valid PDF file \"64HTTT99_9990000501_LeThiHuong.pdf\", and click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp đề cương thành công\".\n"
                    + "3. The database updates student \"9990000501\"'s thesis outline to PENDING with a non-empty file URL, title inherited as \"Hệ thống quản lý thực tập doanh nghiệp\", creates 1 PENDING outline history record, and stores a notification for commenting lecturer \"GV999502\".\n"
                    + "4. The UI shows toast \"Nộp đề cương thành công!\", closes the \"Tải lên tệp đề cương\" modal, and displays 1 row in \"Lịch sử nộp đề cương\" with file name containing \"64HTTT99_9990000501_LeThiHuong.pdf\" and status \"Đã nộp, chờ nhận xét\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with official title \"Hệ thống quản lý thực tập doanh nghiệp\", assigned commenting lecturer \"GV999502\", and has not submitted any outline file yet."
    )
    void ITC041_submitOutline_firstValidPdf_savesPendingHistoryAndNotifiesReviewer() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(persisted.getTitle()).isEqualTo(OFFICIAL_TITLE_DEFAULT);
        assertThat(persisted.getOutlineFile()).contains(VALID_PDF_FILENAME);
        assertThat(persisted.getSubmittedAt()).isNotNull();

        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(OutlineStatus.PENDING);

        List<Notification> notifs = notificationRepository.findNotifications(reviewer.getAccount().getId(), null);
        assertThat(notifs).anyMatch(n -> n.getContent().contains("Lê Thị Hương")
                && n.getContent().contains("đã nộp đề cương"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC042",
            function = "Submit Outline via File Upload",
            description = "Verify that re-uploading a valid DOCX outline file while the current submission is still PENDING updates the existing pending history record in place",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") who already has a PENDING PDF outline submission, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\", select the valid DOCX file \"64HTTT99_9990000501_LeThiHuong.docx\", and click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp đề cương thành công\".\n"
                    + "3. The database keeps student \"9990000501\"'s thesis outline in PENDING status with the updated DOCX file URL and retains exactly 1 PENDING history record (updated in place without creating a duplicate row).\n"
                    + "4. The UI shows toast \"Nộp đề cương thành công!\" and updates the single row in \"Lịch sử nộp đề cương\" to display \"64HTTT99_9990000501_LeThiHuong.docx\" with status \"Đã nộp, chờ nhận xét\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") has 1 PENDING outline submission (\"64HTTT99_9990000501_LeThiHuong.pdf\") awaiting review by \"GV999502\"."
    )
    void ITC042_submitOutline_overwritePendingWithDocx_updatesSingleHistoryInPlace() throws Exception {
        String oldUrl = "https://res.cloudinary.com/test/raw/upload/v1/old_" + VALID_PDF_FILENAME;
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.PENDING, OFFICIAL_TITLE_DEFAULT,
                oldUrl, null, null, LocalDateTime.now().minusMinutes(30), null);
        saveOutlineHistory(outline, oldUrl, null, OutlineStatus.PENDING, null,
                null, null, LocalDateTime.now().minusMinutes(30), null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validDocxFile(VALID_DOCX_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(persisted.getOutlineFile()).contains(VALID_DOCX_FILENAME);

        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(histories.get(0).getOutlineHistoryFile()).contains(VALID_DOCX_FILENAME);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC043",
            function = "Submit Outline via File Upload",
            description = "Verify that a student can resubmit a revised PDF outline after REQUEST_CHANGES, creating a second history record and clearing current outline feedback",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") whose outline is in REQUEST_CHANGES status with reviewer and supervisor feedback, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\", select the revised file \"64HTTT99_9990000501_LeThiHuong.pdf\", and click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp đề cương thành công\".\n"
                    + "3. The database transitions the main thesis outline back to PENDING with review_feedback = NULL, advisor_feedback = NULL, and reviewed_at = NULL, while thesis_outline_history stores 2 records (the newest PENDING and the previous REQUEST_CHANGES preserving both feedbacks).\n"
                    + "4. The UI shows toast \"Nộp đề cương thành công!\", hides the current feedback summary banner, and displays 2 rows in \"Lịch sử nộp đề cương\" with the newest row in status \"Đã nộp, chờ nhận xét\" and the older row in status \"Yêu cầu chỉnh sửa\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") has 1 outline submission reviewed as REQUEST_CHANGES by \"GV999502\" and commented on by supervisor \"GV999501\"."
    )
    void ITC043_submitOutline_resubmitAfterRequestChanges_createsSecondHistoryAndResetsFeedback() throws Exception {
        String reviewFeedback = "Bổ sung chương cơ sở lý thuyết";
        String advisorFeedback = "Kiểm tra lại tài liệu tham khảo";
        String oldUrl = "https://res.cloudinary.com/test/raw/upload/v1/old_" + VALID_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.REQUEST_CHANGES, OFFICIAL_TITLE_DEFAULT,
                oldUrl, reviewFeedback, advisorFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveOutlineHistory(outline, oldUrl, null, OutlineStatus.REQUEST_CHANGES, reviewer,
                reviewFeedback, advisorFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(persisted.getReviewFeedback()).isNull();
        assertThat(persisted.getAdvisorFeedback()).isNull();
        assertThat(persisted.getReviewedAt()).isNull();

        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(persisted.getId());
        assertThat(histories).hasSize(2);
        assertThat(histories.get(0).getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(histories.get(1).getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(histories.get(1).getReviewFeedback()).isEqualTo(reviewFeedback);
        assertThat(histories.get(1).getAdvisorFeedback()).isEqualTo(advisorFeedback);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC044",
            function = "Submit Outline via File Upload",
            description = "Verify that selecting an unsupported file format (.txt) is blocked by validation and does not create an outline submission",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\" and select the invalid file \"64HTTT99_9990000501_LeThiHuong.txt\".",
            expected = "1. No request is sent to POST /outline/submit.\n"
                    + "2. The modal displays validation error \"File đề cương chỉ hỗ trợ định dạng .doc, .docx hoặc .pdf.\" and keeps the \"Nộp đề cương\" button disabled.\n"
                    + "3. The database contains 0 outline history records for student \"9990000501\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with an assigned commenting lecturer and no outline submissions."
    )
    void ITC044_submitOutline_invalidExtensionTxt_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        MockMultipartFile txtFile = new MockMultipartFile(
                "file", INVALID_EXT_FILENAME, "text/plain", "Plain text content".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/outline/submit")
                        .file(txtFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File đề cương chỉ hỗ trợ định dạng .doc, .docx hoặc .pdf"));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC045",
            function = "Submit Outline via File Upload",
            description = "Verify that selecting a PDF file whose name violates the Tenlop_MaSV_HoVaTen convention is blocked by validation",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\" and select the improperly named file \"DeCuongTotNghiep.pdf\".",
            expected = "1. No request is sent to POST /outline/submit.\n"
                    + "2. The modal displays validation error \"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)\" and keeps the \"Nộp đề cương\" button disabled.\n"
                    + "3. The database contains 0 outline history records for student \"9990000501\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with an assigned commenting lecturer and no outline submissions."
    )
    void ITC045_submitOutline_invalidFileNameConvention_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(INVALID_NAME_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC046",
            function = "Submit Outline via File Upload",
            description = "Verify that selecting an empty (0-byte) file or a file of 10 MB or larger is blocked by validation",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\" and select a 0-byte file \"64HTTT99_9990000501_LeThiHuong.pdf\".\n"
                    + "3. Select a 10 MB file \"64HTTT99_9990000501_LeThiHuong.pdf\".",
            expected = "1. No request is sent to POST /outline/submit in either attempt.\n"
                    + "2. The modal displays \"Vui lòng chọn file đề cương cần tải lên.\" for the 0-byte file and \"Dung lượng file đề cương phải nhỏ hơn 10 MB.\" for the 10 MB file, keeping \"Nộp đề cương\" disabled.\n"
                    + "3. The database contains 0 outline history records for student \"9990000501\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with an assigned commenting lecturer and no outline submissions."
    )
    void ITC046_submitOutline_emptyOrOversizedFile_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        MockMultipartFile emptyFile = new MockMultipartFile("file", VALID_PDF_FILENAME, "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/outline/submit")
                        .file(emptyFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File đề cương tải lên không được để trống"));

        MockMultipartFile tenMbFile = new MockMultipartFile(
                "file", VALID_PDF_FILENAME, "application/pdf", new byte[10 * 1024 * 1024]);
        mockMvc.perform(multipart("/outline/submit")
                        .file(tenMbFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Dung lượng file đề cương phải nhỏ hơn 10 MB"));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC047",
            function = "Submit Outline via File Upload",
            description = "Verify that a student with an assigned supervisor and official topic title can submit an outline even before a commenting lecturer is assigned",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") who has an assigned supervisor and confirmed official title, but no assigned commenting lecturer yet, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"TẢI TỆP LÊN\", select \"64HTTT99_9990000501_LeThiHuong.pdf\", and click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp đề cương thành công\".\n"
                    + "3. The database creates 1 thesis outline record with status = PENDING, reviewer = NULL, and 1 PENDING outline history record for student \"9990000501\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") has an assigned supervisor and official title at STAGE_2_TOPIC_CONFIRMED with no commenting lecturer assigned."
    )
    void ITC047_submitOutline_whenReviewerNotAssigned_succeedsWithNullReviewer() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getReviewer()).isNull();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(persisted.getTitle()).isEqualTo(OFFICIAL_TITLE_DEFAULT);
        assertThat(persisted.getOutlineFile()).contains(VALID_PDF_FILENAME);

        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC048",
            function = "Submit Outline via File Upload",
            description = "Verify that submitting an outline file is blocked when the submission deadline closes concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\"), open the \"Nộp đề cương\" screen while the deadline is open, click \"TẢI TỆP LÊN\", and select \"64HTTT99_9990000501_LeThiHuong.pdf\".\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to COMPLETED before clicking submit.\n"
                    + "3. Click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 403 with code = 3085.\n"
                    + "2. The response message is \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database keeps the thesis outline status as NULL and contains 0 outline history records for student \"9990000501\".\n"
                    + "4. The UI displays error toast \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".",
            precondition = "1. Student \"Lê Thị Hương\" (\"9990000501\") opens the file upload modal while the deadline is OPEN, and the deadline transitions to COMPLETED before submission."
    )
    void ITC048_submitOutline_whenDeadlineClosed_returns403() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3085))
                .andExpect(jsonPath("$.message").value("Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isNull();
        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC049",
            function = "Submit Outline via File Upload",
            description = "Verify that submitting an outline file is blocked when the outline is approved concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") with a PENDING outline, open the \"Nộp đề cương\" screen, click \"TẢI TỆP LÊN\", and select \"64HTTT99_9990000501_LeThiHuong.docx\".\n"
                    + "2. Concurrently, commenting lecturer \"GV999502\" approves the pending outline.\n"
                    + "3. Click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 409 with code = 3081.\n"
                    + "2. The response message is \"Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\".\n"
                    + "3. The database preserves the APPROVED outline status and retains only the 1 APPROVED history record.\n"
                    + "4. The UI displays error toast \"Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\".",
            precondition = "1. Student \"Lê Thị Hương\" (\"9990000501\") has 1 PENDING outline submission and opens the upload modal before commenting lecturer \"GV999502\" approves it."
    )
    void ITC049_submitOutline_whenAlreadyApproved_returns409() throws Exception {
        String existingUrl = "https://res.cloudinary.com/test/raw/upload/v1/approved_" + VALID_PDF_FILENAME;
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, OutlineStatus.APPROVED, OFFICIAL_TITLE_DEFAULT,
                existingUrl, "Đã duyệt đạt trong phiên đồng thời", null,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusMinutes(5));
        saveOutlineHistory(outline, existingUrl, null, OutlineStatus.APPROVED, reviewer,
                "Đã duyệt đạt trong phiên đồng thời", null,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusMinutes(5));

        mockMvc.perform(multipart("/outline/submit")
                        .file(validDocxFile(VALID_DOCX_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3081))
                .andExpect(jsonPath("$.message").value(
                        "Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).hasSize(1);
    }

    // =========================================================================
    // FUNCTION 3: Compose and Submit Outline Online (ITC050..ITC051)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC050",
            function = "Compose and Submit Outline Online",
            description = "Verify that a student can compose an outline in the online editor and submit the auto-generated DOCX file successfully",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Click \"SOẠN TRỰC TUYẾN\", enter the Vietnamese title \"Hệ thống quản lý thực tập doanh nghiệp phiên bản trực tuyến\", fill all 4 required content sections and 1 implementation plan row, and click \"Nộp đề cương\".",
            expected = "1. The API POST /outline/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp đề cương thành công\".\n"
                    + "3. The database updates student \"9990000501\"'s thesis outline to PENDING with title \"Hệ thống quản lý thực tập doanh nghiệp phiên bản trực tuyến\" and a DOCX file URL, creates 1 PENDING history record with submission_note = \"Soạn và nộp từ hệ thống trực tuyến\", and stores a notification for commenting lecturer \"GV999502\".\n"
                    + "4. The UI shows toast \"Nộp đề cương thành công!\", closes the \"Soạn đề cương trực tuyến\" modal, and displays 1 row in \"Lịch sử nộp đề cương\" with file name containing \"Lop_9990000501_LeThiHuong.docx\", note \"Ghi chú: Soạn và nộp từ hệ thống trực tuyến\", and status \"Đã nộp, chờ nhận xét\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with assigned commenting lecturer \"GV999502\" and no outline submissions yet."
    )
    void ITC050_submitOutlineOnline_validDocxTitleAndNote_savesAndNotifiesReviewer() throws Exception {
        String onlineTitle = "Hệ thống quản lý thực tập doanh nghiệp phiên bản trực tuyến";
        String onlineNote = "Soạn và nộp từ hệ thống trực tuyến";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validDocxFile(ONLINE_DOCX_FILENAME))
                        .param("title", onlineTitle)
                        .param("submissionNote", onlineNote)
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp đề cương thành công"));

        ThesisOutline persisted = thesisOutlineRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(persisted.getTitle()).isEqualTo(onlineTitle);
        assertThat(persisted.getOutlineFile()).contains(ONLINE_DOCX_FILENAME);

        List<ThesisOutlineHistory> histories =
                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getSubmissionNote()).isEqualTo(onlineNote);

        List<Notification> notifs = notificationRepository.findNotifications(reviewer.getAccount().getId(), null);
        assertThat(notifs).anyMatch(n -> n.getContent().contains("Lê Thị Hương")
                && n.getContent().contains("đã nộp đề cương"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC051",
            function = "Compose and Submit Outline Online",
            description = "Verify that submitting the online outline editor with missing required fields or a title exceeding 500 characters is blocked by validation",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\"), open the \"Nộp đề cương\" screen, and click \"SOẠN TRỰC TUYẾN\".\n"
                    + "2. Enter a 501-character Vietnamese title, leave required content sections and implementation plan task empty, and click \"Nộp đề cương\".",
            expected = "1. No request is sent to POST /outline/submit.\n"
                    + "2. The modal displays footer warning \"Còn thông tin bắt buộc chưa điền, vui lòng kiểm tra các mục báo đỏ.\", title error \"Tiêu đề đề cương không được vượt quá 500 ký tự.\", section error \"Vui lòng nhập nội dung mục này.\", and plan error \"Cần ít nhất một công việc trong kế hoạch thực hiện.\".\n"
                    + "3. The database contains 0 outline history records for student \"9990000501\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Hương\" (\"9990000501\") is at STAGE_2_TOPIC_CONFIRMED with an assigned commenting lecturer and no outline submissions."
    )
    void ITC051_submitOutlineOnline_titleExceeds500Chars_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validDocxFile(ONLINE_DOCX_FILENAME))
                        .param("title", "A".repeat(501))
                        .param("submissionNote", "Soạn và nộp từ hệ thống trực tuyến")
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tiêu đề đề cương không được vượt quá 500 ký tự"));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC445",
            function = "Submit Outline via File Upload",
            description = "Verify that submitting an outline is rejected with code 3101 when the student has an assigned supervisor but no official topic title yet",
            procedure = "1. Log in as a Student (\"Lê Thị Hương\") who has an assigned supervisor but topic.name is null.\n"
                    + "2. Call POST /outline/submit with a valid PDF file.",
            expected = "1. The API POST /outline/submit returns HTTP 409 with code = 3101.\n"
                    + "2. The response message is \"Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương\".\n"
                    + "3. No thesis outline record is created in the database.",
            precondition = "An ongoing semester exists with an OPEN outline deadline; student \"9990000501\" has an assigned supervisor and null topic title."
    )
    void ITC445_submitOutline_whenTopicTitleMissing_returns409Code3101() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3101))
                .andExpect(jsonPath("$.message").value(
                        "Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương"));

        assertThat(thesisOutlineRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC446",
            function = "Submit Outline and Reviewer List Integration",
            description = "Verify end-to-end flow: student submits outline before reviewer assignment, Head of Major assigns commenting lecturer, and commenting lecturer sees the student in GET /outline/review-list without assignment notification",
            procedure = "1. Student \"Lê Thị Hương\" submits outline via POST /outline/submit before any commenting lecturer is assigned.\n"
                    + "2. Head of Major assigns \"GV999502\" via POST /api/v1/assignments/commenting-lecturers/manual.\n"
                    + "3. Commenting lecturer \"GV999502\" calls GET /outline/review-list for the ongoing semester.",
            expected = "1. Outline submission succeeds (HTTP 200).\n"
                    + "2. Manual commenting lecturer assignment succeeds (HTTP 200) without sending notification.\n"
                    + "3. GET /outline/review-list returns HTTP 200 containing student \"9990000501\"'s PENDING outline with canReview = true and the submitted file URL.",
            precondition = "Student \"9990000501\" has an assigned supervisor and official topic title; Head of Major and commenting lecturer \"GV999502\" exist."
    )
    void ITC446_submitThenAssignReviewer_reviewerSeesStudentInReviewList() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        String assignBody = String.format(
                "{\"commentingLecturerId\":%d,\"studentOrTopicIds\":[%d]}",
                reviewer.getId(), topic.getId());
        mockMvc.perform(post("/api/v1/assignments/commenting-lecturers/manual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody)
                        .cookie(headOfMajorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        assertThat(notificationRepository.findNotifications(reviewer.getAccount().getId(), null)).isEmpty();

        Cookie reviewerCookie = new Cookie("access_token", authenticationService.createToken(reviewer.getAccount()));
        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(reviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[?(@.studentCode=='9990000501')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.studentCode=='9990000501')].status", hasItem("PENDING")))
                .andExpect(jsonPath("$.data[?(@.studentCode=='9990000501')].canReview", hasItem(true)));
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-020 .. TC-SEC-024)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-020",
            scenario = "An unauthenticated user opens the Student outline screen directly and calls student outline APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student/outline\" directly on the Student portal and call GET /outline/my-outline and POST /outline/submit",
            then = "GET /my-info, GET /outline/my-outline, and POST /outline/submit return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no outline data"
    )
    void TC_SEC_020_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/my-outline"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-021",
            scenario = "A supervisor accesses the Student outline screen and calls POST /outline/submit",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without STUDENT role or SUBMIT_OUTLINE authority)",
            when = "Open \"/student/outline\" directly on the Student portal and call POST /outline/submit with a valid PDF file",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; POST /outline/submit returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_021_supervisorCallsSubmitOutline_returns403() throws Exception {
        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-022",
            scenario = "A Head of Major accesses the Student outline screen and calls POST /outline/submit",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without STUDENT role or SUBMIT_OUTLINE authority)",
            when = "Open \"/student/outline\" directly on the Student portal and call POST /outline/submit with a valid PDF file",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; POST /outline/submit returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_022_headOfMajorCallsSubmitOutline_returns403() throws Exception {
        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(headOfMajorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-023",
            scenario = "A student session with a logged-out token accesses the outline screen and calls student outline APIs",
            roleSession = "Student (STUDENT), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The student has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/student/outline\" and call GET /outline/my-outline and POST /outline/submit with the logged-out token",
            then = "GET /my-info, GET /outline/my-outline, and POST /outline/submit return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no outline data, and 0 outline history records are created in the database"
    )
    void TC_SEC_023_loggedOutStudentToken_returns401AndWritesNoHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline outline = saveOutline(topic, reviewer, null, null, null, null, null, null, null);

        String rawToken = authenticationService.createToken(student1.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/my-info").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/my-outline").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/outline/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-024",
            scenario = "A student attempts to view another student's outline detail by publicId (IDOR check)",
            roleSession = "Student (STUDENT), logged in as non-owner",
            technique = Technique.EP,
            given = "Student \"Lê Thị Hương\" (\"9990000501\") has an outline record with a valid publicId; another student \"Đỗ Gia Huy\" (\"9990000502\") is logged in",
            when = "Student \"Đỗ Gia Huy\" opens \"/student/outline\" and calls GET /outline/{publicId} using student \"9990000501\"'s outline publicId",
            then = "Student \"Đỗ Gia Huy\"'s own screen does not display student \"9990000501\"'s outline data, and GET /outline/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề cương này\""
    )
    void TC_SEC_024_anotherStudentAccessesOutlineDetail_returns403() throws Exception {
        String fileUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;
        ThesisTopic ownerTopic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        ThesisOutline ownerOutline = saveOutline(ownerTopic, reviewer, OutlineStatus.PENDING, OFFICIAL_TITLE_DEFAULT,
                fileUrl, null, null, LocalDateTime.now().minusMinutes(10), null);
        saveOutlineHistory(ownerOutline, fileUrl, null, OutlineStatus.PENDING, null,
                null, null, LocalDateTime.now().minusMinutes(10), null);

        mockMvc.perform(get("/outline/{publicId}", ownerOutline.getPublicId())
                        .cookie(student2Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề cương này"));
    }
}
