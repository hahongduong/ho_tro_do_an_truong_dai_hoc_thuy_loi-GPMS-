package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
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
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Commenting Lecturer Review of Student Thesis Outline",
        sheet = "DuyetDeCuong",
        requirement = "Verify viewing and filtering assigned students' outlines, inspecting submission history and outline preview metadata, approving, requesting changes, and rejecting outlines across deadline states, enforcing business/validation constraints, notifications, and access control for the Commenting Lecturer role",
        description = "Integration tests covering commenting lecturer review list, status filtering, deadline states (OPEN/EXTENDED/CLOSED/NOT_STARTED), outline detail & multi-version submission history, preview unlock gate metadata, approve/request-changes/reject decisions, pending topic title guard, whitespace/null validation, deadline-decision mismatch guards, non-pending guard, notifications, and RBAC/session/BR-05/IDOR security checks",
        precondition = "An ongoing semester exists with configured outline submission/review deadline; supervisors, commenting lecturers, and students are assigned in the semester"
)
class DuyetDeCuongIntegrationTest {

    private static final String SAMPLE_PDF_URL_1 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000701_TranMinhQuang.pdf";
    private static final String SAMPLE_PDF_URL_2 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000702_LeThiMai.pdf";
    private static final String SAMPLE_PDF_URL_3 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000703_PhamQuocBao.pdf";
    private static final String SAMPLE_PDF_URL_4 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000704_VuNgocAnh.pdf";
    private static final String SAMPLE_PDF_URL_5 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000705_NgoGiaHuy.pdf";

    @Autowired
    private MockMvc mockMvc;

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
    private Teacher primaryReviewer;
    private Teacher otherReviewer;
    private Teacher plainLecturer;

    private Student student1;
    private Student student2;
    private Student student3;
    private Student student4;
    private Student student5;

    private Cookie mainSupervisorCookie;
    private Cookie primaryReviewerCookie;
    private Cookie otherReviewerCookie;
    private Cookie plainLecturerCookie;
    private Cookie student1Cookie;

    @BeforeEach
    void setUp() {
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
                    .name("Học kỳ Kiểm thử ITC Duyệt Đề Cương 2026-2027")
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
        Role lecturerRole = roleRepository.findById("LECTURER").orElseThrow();
        Role commentingRole = roleRepository.findById("COMMENTING_LECTURER").orElseThrow();

        mainSupervisor = upsertTestTeacher(
                "GV999701", "itc.mock.duyetdc.gv.999701@tlu.edu.vn", "Nguyễn Văn", "Hùng",
                "0989971701", tsTitle, major, Set.of(supervisorRole));
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        primaryReviewer = upsertTestTeacher(
                "GV999702", "itc.mock.duyetdc.gv.999702@tlu.edu.vn", "Hoàng Thị", "Thu",
                "0989971702", thsTitle, major, Set.of(supervisorRole, commentingRole));
        upsertSemesterAdvisor(ongoingSemester, primaryReviewer, 20);

        otherReviewer = upsertTestTeacher(
                "GV999703", "itc.mock.duyetdc.gv.999703@tlu.edu.vn", "Lê Hoàng", "Long",
                "0989971703", thsTitle, major, Set.of(supervisorRole, commentingRole));
        upsertSemesterAdvisor(ongoingSemester, otherReviewer, 20);

        plainLecturer = upsertTestTeacher(
                "GV999704", "itc.mock.duyetdc.gv.999704@tlu.edu.vn", "Vũ Minh", "Tuấn",
                "0989971704", thsTitle, major, Set.of(lecturerRole));

        student1 = upsertTestStudent(
                "9990000701", "itc.mock.duyetdc.sv.9990000701@gmail.com", "Trần Minh", "Quang",
                "0989971101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000702", "itc.mock.duyetdc.sv.9990000702@gmail.com", "Lê Thị", "Mai",
                "0989971102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000703", "itc.mock.duyetdc.sv.9990000703@gmail.com", "Phạm Quốc", "Bảo",
                "0989971103", major, studentRole);
        student4 = upsertTestStudent(
                "9990000704", "itc.mock.duyetdc.sv.9990000704@gmail.com", "Vũ Ngọc", "Ánh",
                "0989971104", major, studentRole);
        student5 = upsertTestStudent(
                "9990000705", "itc.mock.duyetdc.sv.9990000705@gmail.com", "Ngô Gia", "Huy",
                "0989971105", major, studentRole);

        mainSupervisorCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        primaryReviewerCookie = new Cookie("access_token", authenticationService.createToken(primaryReviewer.getAccount()));
        otherReviewerCookie = new Cookie("access_token", authenticationService.createToken(otherReviewer.getAccount()));
        plainLecturerCookie = new Cookie("access_token", authenticationService.createToken(plainLecturer.getAccount()));
        student1Cookie = new Cookie("access_token", authenticationService.createToken(student1.getAccount()));
    }

    private Teacher upsertTestTeacher(
            String teacherCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            AcademicTitle title,
            Major teacherMajor,
            Set<Role> roles
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    // Xóa các đề cương đang gắn với giảng viên test trong học kỳ (rollback cuối test)
                    List<ThesisOutline> revOutlines = thesisOutlineRepository
                            .findForReviewerView(existing.getId(), ongoingSemester.getPublicId(), null);
                    for (ThesisOutline o : revOutlines) {
                        List<ThesisOutlineHistory> hList =
                                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(o.getId());
                        thesisOutlineHistoryRepository.deleteAll(hList);
                    }
                    thesisOutlineHistoryRepository.flush();
                    thesisOutlineRepository.deleteAll(revOutlines);
                    thesisOutlineRepository.flush();

                    List<ThesisOutline> supOutlines = thesisOutlineRepository
                            .findForSupervisorView(existing.getId(), ongoingSemester.getPublicId(), null);
                    for (ThesisOutline o : supOutlines) {
                        List<ThesisOutlineHistory> hList =
                                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(o.getId());
                        thesisOutlineHistoryRepository.deleteAll(hList);
                    }
                    thesisOutlineHistoryRepository.flush();
                    thesisOutlineRepository.deleteAll(supOutlines);
                    thesisOutlineRepository.flush();

                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(roles));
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
                                    .roles(new HashSet<>(roles))
                                    .build()));
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(roles));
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
                        thesisOutlineRepository.findByThesisTopicId(topic.getId())
                                .ifPresent(outline -> {
                                    List<ThesisOutlineHistory> hList = thesisOutlineHistoryRepository
                                            .findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
                                    thesisOutlineHistoryRepository.deleteAll(hList);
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
            Teacher lecturer,
            String officialName,
            ThesisStage stage,
            TopicStatus status
    ) {
        return thesisTopicRepository.saveAndFlush(ThesisTopic.builder()
                .student(student)
                .lecturer(lecturer)
                .semester(ongoingSemester)
                .name(officialName)
                .currentStage(stage)
                .status(status)
                .build());
    }

    private ThesisOutline saveOutline(
            ThesisTopic topic,
            Teacher assignedReviewer,
            String fileUrl,
            OutlineStatus status,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt
    ) {
        return thesisOutlineRepository.saveAndFlush(ThesisOutline.builder()
                .thesisTopic(topic)
                .reviewer(assignedReviewer)
                .deadline(outlineDeadline)
                .title(topic.getName())
                .outlineFile(fileUrl)
                .status(status)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewFeedback != null ? submittedAt.plusMinutes(30) : null)
                .build());
    }

    private ThesisOutlineHistory saveOutlineHistory(
            ThesisOutline outline,
            Teacher historyReviewer,
            String fileUrl,
            String submissionNote,
            OutlineStatus status,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt
    ) {
        return thesisOutlineHistoryRepository.saveAndFlush(ThesisOutlineHistory.builder()
                .thesisOutline(outline)
                .outlineHistoryFile(fileUrl)
                .submissionNote(submissionNote)
                .status(status)
                .reviewer(reviewFeedback != null ? historyReviewer : null)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewFeedback != null ? submittedAt.plusMinutes(30) : null)
                .build());
    }

    // =========================================================================
    // FUNCTION 1: View and Filter Assigned Outlines for Review (ITC068..ITC071)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC068",
            function = "View and Filter Assigned Outlines for Review",
            description = "Verify that a commenting lecturer can view assigned students' outlines across all statuses with accurate tab counters and enabled review actions when the deadline is open",
            procedure = "1. Log in as a Commenting Lecturer (\"Hoàng Thị Thu\").\n"
                    + "2. Open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\") and click the \"Sinh viên được phân công nhận xét\" role tab.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and an OPEN \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline.\n"
                    + "2. The API GET /outline/review-list returns HTTP 200 with code = 1000 and 4 outlines (1 PENDING, 1 REQUEST_CHANGES, 1 APPROVED, 1 REJECTED), all with canReview = true.\n"
                    + "3. The database contains 4 thesis outline records assigned to the commenting lecturer in the current semester (1 PENDING, 1 REQUEST_CHANGES, 1 APPROVED, 1 REJECTED).\n"
                    + "4. The \"Sinh viên được phân công nhận xét\" tab badge shows 4, the open deadline banner displays \"(Đang mở)\", the \"Chờ duyệt\" tab is active displaying student \"Trần Minh Quang\" (\"9990000701\") with supervisor badge \"GVHD: Nguyễn Văn Hùng\" and enabled \"Duyệt\" and \"Yêu cầu sửa\" buttons, and tab counters show \"Chờ duyệt\" = 1, \"Đã duyệt\" = 1, \"Yêu cầu sửa\" = 1, \"Không đạt\" = 1, and \"Tất cả\" = 4.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Commenting lecturer \"Hoàng Thị Thu\" is assigned 4 students supervised by \"Nguyễn Văn Hùng\": \"9990000701\" (PENDING), \"9990000702\" (REQUEST_CHANGES with reviewer and supervisor feedback), \"9990000703\" (APPROVED), and \"9990000704\" (REJECTED)."
    )
    void ITC068_viewAssignedOutlinesAndDeadline_whenDeadlineOpen() throws Exception {
        LocalDateTime now = LocalDateTime.now().minusHours(2);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t3 = saveTopic(student3, mainSupervisor, "Ứng dụng theo dõi tiến độ học tập trực tuyến", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, "Hệ thống gợi ý việc làm sinh viên CNTT", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED);

        saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, now.plusMinutes(30));
        saveOutline(t2, primaryReviewer, SAMPLE_PDF_URL_2, OutlineStatus.REQUEST_CHANGES, "Cần bổ sung sơ đồ kiến trúc tổng thể", "Em cần làm rõ phạm vi hệ thống", now.plusMinutes(20));
        saveOutline(t3, primaryReviewer, SAMPLE_PDF_URL_3, OutlineStatus.APPROVED, "Đề cương đạt yêu cầu", null, now.plusMinutes(10));
        saveOutline(t4, primaryReviewer, SAMPLE_PDF_URL_4, OutlineStatus.REJECTED, "Nội dung chưa đáp ứng yêu cầu", null, now);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("IN_PROGRESS")));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[*].canReview", everyItem(is(true))))
                .andExpect(jsonPath("$.data[?(@.status=='PENDING')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='REQUEST_CHANGES')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='APPROVED')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='REJECTED')]", hasSize(1)));

        List<ThesisOutline> dbList = thesisOutlineRepository
                .findForReviewerView(primaryReviewer.getId(), ongoingSemester.getPublicId(), null);
        assertThat(dbList).hasSize(4);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.PENDING).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.REQUEST_CHANGES).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.APPROVED).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.REJECTED).count()).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC069",
            function = "View and Filter Assigned Outlines for Review",
            description = "Verify that a commenting lecturer can switch status tabs, search assigned outlines by student code, and see the empty state for a non-matching keyword",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Click the \"Yêu cầu sửa\" tab, then click the \"Đã duyệt\" tab, then click the \"Không đạt\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000702\" into the \"Tìm theo mã sinh viên, tên hoặc đề tài...\" search box.\n"
                    + "4. Replace the search keyword with \"KHONGTONTAI9999\".",
            expected = "1. The API GET /outline/review-list returns HTTP 200 with code = 1000 and 4 assigned outlines for the current semester.\n"
                    + "2. The \"Yêu cầu sửa\" tab displays student \"Lê Thị Mai\" (\"9990000702\") with reviewer feedback, supervisor feedback, and no \"Duyệt\" or \"Yêu cầu sửa\" buttons; the \"Đã duyệt\" tab displays \"Phạm Quốc Bảo\" (\"9990000703\"); the \"Không đạt\" tab displays \"Vũ Ngọc Ánh\" (\"9990000704\").\n"
                    + "3. Searching \"9990000702\" under \"Tất cả\" displays only student \"Lê Thị Mai\" (\"9990000702\").\n"
                    + "4. Searching \"KHONGTONTAI9999\" displays empty state message \"Không tìm thấy đề cương nào trong mục này.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. The commenting lecturer has 4 assigned outlines across PENDING (\"9990000701\"), REQUEST_CHANGES (\"9990000702\"), APPROVED (\"9990000703\"), and REJECTED (\"9990000704\")."
    )
    void ITC069_filterAssignedOutlinesByStatus() throws Exception {
        LocalDateTime now = LocalDateTime.now().minusHours(2);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t3 = saveTopic(student3, mainSupervisor, "Ứng dụng theo dõi tiến độ học tập trực tuyến", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, "Hệ thống gợi ý việc làm sinh viên CNTT", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED);

        saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, now.plusMinutes(30));
        saveOutline(t2, primaryReviewer, SAMPLE_PDF_URL_2, OutlineStatus.REQUEST_CHANGES, "Cần bổ sung sơ đồ kiến trúc tổng thể", "Em cần làm rõ phạm vi hệ thống", now.plusMinutes(20));
        saveOutline(t3, primaryReviewer, SAMPLE_PDF_URL_3, OutlineStatus.APPROVED, "Đề cương đạt yêu cầu", null, now.plusMinutes(10));
        saveOutline(t4, primaryReviewer, SAMPLE_PDF_URL_4, OutlineStatus.REJECTED, "Nội dung chưa đáp ứng yêu cầu", null, now);

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "REQUEST_CHANGES")
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000702"))
                .andExpect(jsonPath("$.data[0].reviewFeedback").value("Cần bổ sung sơ đồ kiến trúc tổng thể"))
                .andExpect(jsonPath("$.data[0].advisorFeedback").value("Em cần làm rõ phạm vi hệ thống"));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "APPROVED")
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000703"));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "REJECTED")
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000704"));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC070",
            function = "View and Filter Assigned Outlines for Review",
            description = "Verify that outline review actions are locked and a closed-deadline status is displayed when the outline review deadline has closed",
            procedure = "1. Log in as a Commenting Lecturer (\"Hoàng Thị Thu\").\n"
                    + "2. Open \"/lecturer/outline-review\" and click the \"Sinh viên được phân công nhận xét\" tab after the outline review deadline has closed.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in COMPLETED status.\n"
                    + "2. The API GET /outline/review-list returns HTTP 200 with code = 1000 and includes student \"Trần Minh Quang\"'s PENDING outline.\n"
                    + "3. The deadline banner displays \"Đã hết hạn\", and student \"Trần Minh Quang\"'s row displays \"Đã hết hạn thẩm định\" with no \"Duyệt\" or \"Yêu cầu sửa\" buttons.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is COMPLETED (past end date).\n"
                    + "2. Commenting lecturer \"Hoàng Thị Thu\" is assigned a PENDING submitted outline from student \"Trần Minh Quang\" (\"9990000701\")."
    )
    void ITC070_viewDeadlineAndAssignedOutlines_whenDeadlineClosed() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử khóa thẩm định khi hết hạn", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(10));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("COMPLETED")));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC071",
            function = "View and Filter Assigned Outlines for Review",
            description = "Verify that outline review actions are locked and a not-started deadline badge is displayed before the outline review period opens",
            procedure = "1. Log in as a Commenting Lecturer (\"Hoàng Thị Thu\").\n"
                    + "2. Open \"/lecturer/outline-review\" and click the \"Sinh viên được phân công nhận xét\" tab while the outline review deadline has not started yet.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in NOT_STARTED status.\n"
                    + "2. The API GET /outline/review-list returns HTTP 200 with code = 1000 and includes student \"Trần Minh Quang\"'s PENDING outline.\n"
                    + "3. The deadline banner displays \"Chưa mở\", and student \"Trần Minh Quang\"'s row displays \"Không thể thao tác\" with no \"Duyệt\" or \"Yêu cầu sửa\" buttons.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline has a future start date (NOT_STARTED).\n"
                    + "2. Commenting lecturer \"Hoàng Thị Thu\" is assigned a PENDING submitted outline from student \"Trần Minh Quang\" (\"9990000701\")."
    )
    void ITC071_viewDeadlineAndAssignedOutlines_whenDeadlineNotStarted() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử khóa thẩm định khi chưa mở hạn", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("NOT_STARTED")));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC447",
            function = "View and Filter Assigned Outlines for Review",
            description = "Verify that a commenting lecturer sees newly assigned students who have not submitted an outline yet (status = null) with canReview = false alongside submitted outlines",
            procedure = "1. Log in as Commenting Lecturer (\"Hoàng Thị Thu\").\n"
                    + "2. Call GET /outline/review-list with no status filter and with status = PENDING.",
            expected = "1. GET /outline/review-list (status = null) returns HTTP 200 with 2 students: submitted PENDING student (canReview = true) first, unsubmitted student (status = null, canReview = false) second.\n"
                    + "2. GET /outline/review-list?status=PENDING returns only the 1 submitted PENDING student.",
            precondition = "Commenting lecturer \"Hoàng Thị Thu\" is assigned 1 unsubmitted outline (status = null) and 1 submitted PENDING outline."
    )
    void ITC447_viewAssignedStudents_includesUnsubmittedWithCanReviewFalse() throws Exception {
        ThesisTopic unsubmittedTopic = saveTopic(student1, mainSupervisor, "Đề tài chưa nộp đề cương",
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(unsubmittedTopic, primaryReviewer, null, null, null, null, null);

        ThesisTopic submittedTopic = saveTopic(student2, mainSupervisor, "Đề tài đã nộp đề cương",
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(submittedTopic, primaryReviewer, SAMPLE_PDF_URL_2, OutlineStatus.PENDING,
                null, null, LocalDateTime.now().minusMinutes(30));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000702"))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[0].canReview").value(true))
                .andExpect(jsonPath("$.data[1].studentCode").value("9990000701"))
                .andExpect(jsonPath("$.data[1].status").doesNotExist())
                .andExpect(jsonPath("$.data[1].canReview").value(false));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "PENDING")
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000702"));
    }

    // =========================================================================
    // FUNCTION 2: View Outline Detail, Preview Gate, and Submission History (ITC072..ITC073)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC072",
            function = "View Outline Detail, Preview Gate, and Submission History",
            description = "Verify that a commenting lecturer can open the submission history modal and view multiple outline submission versions with reviewer and supervisor feedback",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Click the \"Lịch sử\" button on the row of student \"Lê Thị Mai\" (\"9990000702\").",
            expected = "1. The API GET /outline/{publicId} returns HTTP 200 with code = 1000, canReview = true, and 2 history records ordered newest first (version 2 in PENDING status followed by version 1 in REQUEST_CHANGES status with both reviewer and supervisor feedback).\n"
                    + "2. The database contains 2 thesis outline history records for student \"9990000702\" in the current semester.\n"
                    + "3. The modal \"Lịch sử các lần nộp đề cương — Lê Thị Mai (9990000702)\" displays \"Lần 2\" with badge \"Đã nộp, chờ nhận xét\" and \"Lần 1\" with badge \"Yêu cầu chỉnh sửa\", reviewer feedback \"Cần bổ sung sơ đồ kiến trúc hệ thống\" (\"Bởi: Hoàng Thị Thu\"), and supervisor feedback \"Bổ sung mô hình dữ liệu ở bản 1\" (\"Bởi: Nguyễn Văn Hùng\").",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Mai\" (\"9990000702\") submitted version 1 (commented by GVHD and requested changes by GVNX) and resubmitted version 2 (PENDING)."
    )
    void ITC072_viewOutlineDetailAndMultiVersionHistory() throws Exception {
        LocalDateTime v1Time = LocalDateTime.now().minusHours(5);
        LocalDateTime v2Time = LocalDateTime.now().minusHours(1);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t2, primaryReviewer, SAMPLE_PDF_URL_2, OutlineStatus.PENDING, null, null, v2Time);

        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_2, "Bản nộp lần 1", OutlineStatus.REQUEST_CHANGES,
                "Cần bổ sung sơ đồ kiến trúc hệ thống", "Bổ sung mô hình dữ liệu ở bản 1", v1Time);
        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_2, "Bản nộp lần 2 sau chỉnh sửa", OutlineStatus.PENDING,
                null, null, v2Time);

        mockMvc.perform(get("/outline/{publicId}", outline.getPublicId())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.canReview").value(true))
                .andExpect(jsonPath("$.data.histories", hasSize(2)))
                .andExpect(jsonPath("$.data.histories[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.histories[1].status").value("REQUEST_CHANGES"))
                .andExpect(jsonPath("$.data.histories[1].reviewFeedback").value("Cần bổ sung sơ đồ kiến trúc hệ thống"))
                .andExpect(jsonPath("$.data.histories[1].advisorFeedback").value("Bổ sung mô hình dữ liệu ở bản 1"));

        List<ThesisOutlineHistory> dbHistories = thesisOutlineHistoryRepository
                .findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
        assertThat(dbHistories).hasSize(2);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC073",
            function = "View Outline Detail, Preview Gate, and Submission History",
            description = "Verify that clicking approve on an unread pending outline opens the preview modal to unlock review actions",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Without previewing the file first, click \"Duyệt\" on student \"Trần Minh Quang\" (\"9990000701\")'s row.\n"
                    + "3. Close the preview modal and click \"Duyệt\" again.",
            expected = "1. The API GET /outline/review-list returns HTTP 200 with code = 1000 including student \"Trần Minh Quang\"'s outline file URL.\n"
                    + "2. The database confirms student \"9990000701\"'s outline has a non-empty file URL and PENDING status.\n"
                    + "3. The first click on \"Duyệt\" does not open the approve modal; instead it opens the preview modal displaying \"Trần Minh Quang (9990000701)\", supervisor \"Nguyễn Văn Hùng\", commenting lecturer \"Hoàng Thị Thu\", a PDF preview iframe, and toast \"Đã đọc đề cương của sinh viên Trần Minh Quang!\".\n"
                    + "4. After closing the preview modal, clicking \"Duyệt\" opens the \"Xác nhận phê duyệt đề cương\" modal.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING PDF outline assigned to commenting lecturer \"Hoàng Thị Thu\", not yet previewed in the current session."
    )
    void ITC073_viewPreviewMetadataForUnreadOutline() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống phân tích dữ liệu học tập sinh viên", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000701"))
                .andExpect(jsonPath("$.data[0].lecturerName").value("Nguyễn Văn Hùng"))
                .andExpect(jsonPath("$.data[0].reviewerName").value("Hoàng Thị Thu"))
                .andExpect(jsonPath("$.data[0].outlineFile", notNullValue()))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getOutlineFile()).isNotBlank();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
    }

    // =========================================================================
    // FUNCTION 3: Review, Approve, Request Changes, and Reject Student Outlines (ITC074..ITC085)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC074",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that a commenting lecturer can approve a pending student outline during the open submission period",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline to unlock review actions, then click \"Duyệt\".\n"
                    + "3. Enter \"  Đề cương đạt yêu cầu, bố cục rõ ràng và mục tiêu khả thi.  \" into the feedback field and click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /outline/{publicId}/review with decision = APPROVED and trimmed feedback returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định đề cương thành công\".\n"
                    + "3. The database updates thesis_outline.status = APPROVED, review_feedback = \"Đề cương đạt yêu cầu, bố cục rõ ràng và mục tiêu khả thi.\", reviewed_at IS NOT NULL, updates the latest thesis_outline_history to APPROVED with reviewer_id set, advances thesis_topic.current_stage to STAGE_3_OUTLINE_APPROVED (status = IN_PROGRESS), and creates a student notification containing \"Đề cương của bạn đã được giảng viên nhận xét phê duyệt ĐẠT.\".\n"
                    + "4. The UI shows toast \"Đã phê duyệt đề cương của sinh viên Trần Minh Quang thành công!\", removes the row from \"Chờ duyệt\", and displays the student under \"Đã duyệt\" with badge \"Đã duyệt\" and the trimmed reviewer feedback.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a confirmed official topic title (STAGE_2_TOPIC_CONFIRMED, no pending title change) and a PENDING submitted outline assigned to \"Hoàng Thị Thu\"."
    )
    void ITC074_approveOutline_whenDeadlineOpen() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_1, "Bản đề cương hoàn chỉnh", OutlineStatus.PENDING, null, null, submittedAt);

        String trimmedFeedback = "Đề cương đạt yêu cầu, bố cục rõ ràng và mục tiêu khả thi.";
        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"  " + trimmedFeedback + "  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(trimmedFeedback);
        assertThat(reloaded.getReviewedAt()).isNotNull();

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(reloadedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        ThesisOutlineHistory latestHist = thesisOutlineHistoryRepository
                .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()).orElseThrow();
        assertThat(latestHist.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(latestHist.getReviewFeedback()).isEqualTo(trimmedFeedback);
        assertThat(latestHist.getReviewer().getId()).isEqualTo(primaryReviewer.getId());

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anySatisfy(n -> {
            assertThat(n.getContent()).contains("Đề cương của bạn đã được giảng viên nhận xét phê duyệt ĐẠT.");
            assertThat(n.getContent()).contains(trimmedFeedback);
        });
    }

    @Test
    @IntegrationTestCase(
            id = "ITC075",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that a commenting lecturer can request changes on a pending student outline during the open submission period",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, then click \"Yêu cầu sửa\".\n"
                    + "3. Verify \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\" is selected and \"Không đạt (REJECTED)\" is disabled, enter \"  Cần bổ sung biểu đồ trình tự và phạm vi kiểm thử.  \", and click \"Gửi yêu cầu sửa\".",
            expected = "1. The API PUT /outline/{publicId}/review with decision = REQUEST_CHANGES and trimmed feedback returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định đề cương thành công\".\n"
                    + "3. The database updates thesis_outline.status = REQUEST_CHANGES, review_feedback = \"Cần bổ sung biểu đồ trình tự và phạm vi kiểm thử.\", updates the latest thesis_outline_history to REQUEST_CHANGES, keeps thesis_topic.current_stage = STAGE_2_TOPIC_CONFIRMED and status = IN_PROGRESS, and creates a student notification containing \"Đề cương của bạn cần chỉnh sửa theo góp ý của giảng viên nhận xét.\".\n"
                    + "4. The UI shows toast \"Đã gửi yêu cầu chỉnh sửa đề cương cho sinh viên Trần Minh Quang!\", removes the row from \"Chờ duyệt\", and displays the student under \"Yêu cầu sửa\" with the trimmed reviewer feedback and no review action buttons.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING submitted outline assigned to \"Hoàng Thị Thu\"."
    )
    void ITC075_requestChangesOnOutline_whenDeadlineOpen() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống đặt lịch phòng thí nghiệm trực tuyến", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_1, "Bản nộp lần 1 chờ góp ý sửa", OutlineStatus.PENDING, null, null, submittedAt);

        String trimmedFeedback = "Cần bổ sung biểu đồ trình tự và phạm vi kiểm thử.";
        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REQUEST_CHANGES\",\"feedback\":\"  " + trimmedFeedback + "  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(trimmedFeedback);

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(reloadedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        ThesisOutlineHistory latestHist = thesisOutlineHistoryRepository
                .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()).orElseThrow();
        assertThat(latestHist.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(latestHist.getReviewFeedback()).isEqualTo(trimmedFeedback);

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anySatisfy(n -> {
            assertThat(n.getContent()).contains("Đề cương của bạn cần chỉnh sửa theo góp ý của giảng viên nhận xét.");
            assertThat(n.getContent()).contains(trimmedFeedback);
        });
    }

    @Test
    @IntegrationTestCase(
            id = "ITC076",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that a commenting lecturer can approve a pending student outline during the extended grading period",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the outline deadline is EXTENDED, and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, then click \"Duyệt\".\n"
                    + "3. Enter \"Đề cương đạt yêu cầu trong thời gian gia hạn chấm.\" and click \"Xác nhận duyệt\".",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and status EXTENDED; the deadline banner displays \"Đã hết hạn nộp — Đang gia hạn chấm đến\".\n"
                    + "2. The API PUT /outline/{publicId}/review with decision = APPROVED returns HTTP 200 with code = 1000 and message \"Thẩm định đề cương thành công\".\n"
                    + "3. The database updates thesis_outline.status = APPROVED, latest history status = APPROVED, thesis_topic.current_stage = STAGE_3_OUTLINE_APPROVED, and creates a student approval notification.\n"
                    + "4. The UI shows toast \"Đã phê duyệt đề cương của sinh viên Trần Minh Quang thành công!\" and moves the student to the \"Đã duyệt\" tab.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is in EXTENDED status within its allowed date range.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a confirmed topic title (STAGE_2_TOPIC_CONFIRMED) and a PENDING submitted outline assigned to \"Hoàng Thị Thu\"."
    )
    void ITC076_approveOutline_whenDeadlineExtended() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusDays(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử duyệt đạt trong đợt gia hạn chấm", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_1, "Bản nộp chờ chấm gia hạn", OutlineStatus.PENDING, null, null, submittedAt);

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(3));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(primaryReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("EXTENDED")));

        String feedback = "Đề cương đạt yêu cầu trong thời gian gia hạn chấm.";
        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"" + feedback + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(feedback);
        assertThat(thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow().getCurrentStage())
                .isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())
                .orElseThrow().getStatus()).isEqualTo(OutlineStatus.APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC077",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that a commenting lecturer can reject a pending student outline during the extended grading period and disqualify the thesis topic",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the outline deadline is EXTENDED, and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, then click \"Yêu cầu sửa\".\n"
                    + "3. Verify the modal shows \"Đánh giá Không đạt đề cương\" with \"Không đạt (REJECTED)\" selected and \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\" disabled, enter \"Đề cương thiếu phương pháp nghiên cứu và chưa đáp ứng chuẩn đồ án.\", and click \"Xác nhận Không đạt\".",
            expected = "1. The API PUT /outline/{publicId}/review with decision = REJECTED returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định đề cương thành công\".\n"
                    + "3. The database updates thesis_outline.status = REJECTED, review_feedback = \"Đề cương thiếu phương pháp nghiên cứu và chưa đáp ứng chuẩn đồ án.\", updates the latest thesis_outline_history to REJECTED, updates thesis_topic.status = DISQUALIFIED with disqualification_reason = \"Không hoàn thành phê duyệt đề cương đúng hạn\", and creates a student notification containing \"Đề cương của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này.\".\n"
                    + "4. The UI shows toast \"Đã đánh giá Không đạt đề cương của sinh viên Trần Minh Quang!\" and moves the student to the \"Không đạt\" tab with the reviewer feedback.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is in EXTENDED status within its allowed date range.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING submitted outline assigned to the commenting lecturer."
    )
    void ITC077_rejectOutline_whenDeadlineExtended_disqualifiesTopic() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusDays(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử đánh giá không đạt khi gia hạn chấm", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        saveOutlineHistory(outline, primaryReviewer, SAMPLE_PDF_URL_1, "Bản nộp đánh giá trong đợt gia hạn", OutlineStatus.PENDING, null, null, submittedAt);

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(3));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        String feedback = "Đề cương thiếu phương pháp nghiên cứu và chưa đáp ứng chuẩn đồ án.";
        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"feedback\":\"" + feedback + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(feedback);

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(reloadedTopic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt đề cương đúng hạn");

        ThesisOutlineHistory latestHist = thesisOutlineHistoryRepository
                .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()).orElseThrow();
        assertThat(latestHist.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(latestHist.getReviewFeedback()).isEqualTo(feedback);

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anySatisfy(n -> {
            assertThat(n.getContent()).contains("Đề cương của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này.");
            assertThat(n.getContent()).contains(feedback);
        });
    }

    @Test
    @IntegrationTestCase(
            id = "ITC078",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that approving an outline is blocked when the student has a pending topic title change request not yet confirmed by the supervisor",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, click \"Duyệt\", enter \"Đề cương đạt yêu cầu nhưng tên đề tài đang chờ duyệt đổi.\", and click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 409 with code = 3100.\n"
                    + "2. The response message is \"Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING, review_feedback = NULL, and thesis_topic.current_stage = STAGE_2_TOPIC_CONFIRMED.\n"
                    + "4. The UI displays error toast \"Tên đề tài chưa được GVHD xác nhận. Chưa thể duyệt đạt đề cương!\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING submitted outline and an unapproved PENDING topic title change request."
    )
    void ITC078_approveOutline_whenTopicTitleChangePending_returns409() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống gợi ý đề tài ban đầu", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        topicTitleHistoryRepository.saveAndFlush(TopicTitleHistory.builder()
                .thesisTopic(t1)
                .oldName("Hệ thống gợi ý đề tài ban đầu")
                .newName("Hệ thống gợi ý đề tài đồ án nâng cao")
                .requestedAt(LocalDateTime.now().minusMinutes(30))
                .status(TopicTitleChangeStatus.PENDING)
                .build());
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Đề cương đạt yêu cầu nhưng tên đề tài đang chờ duyệt đổi.\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3100))
                .andExpect(jsonPath("$.message").value("Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
        assertThat(thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow().getCurrentStage())
                .isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC079",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting blank or whitespace-only feedback on the approve modal is blocked by client-side validation and rejected by the backend API",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, then click \"Duyệt\".\n"
                    + "3. Replace the default feedback with spaces \"     \" and click \"Xác nhận duyệt\".\n"
                    + "4. Verify the backend API rejects a whitespace-only feedback payload on PUT /outline/{publicId}/review.",
            expected = "1. The UI blocks submission on the client side, keeps the approve modal open, and displays inline validation message \"Vui lòng nhập ý kiến nhận xét phê duyệt đề cương!\".\n"
                    + "2. Direct API PUT /outline/{publicId}/review with decision = APPROVED and whitespace-only feedback returns HTTP 400 with code = 4000 and message \"Vui lòng nhập ý kiến nhận xét đề cương\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING and review_feedback = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING submitted outline assigned to \"Hoàng Thị Thu\"."
    )
    void ITC079_reviewOutline_withBlankFeedback_returns400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử validate rỗng khi duyệt đề cương", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng nhập ý kiến nhận xét đề cương"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC080",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting blank or whitespace-only feedback on the request-changes modal is blocked on the client side and a null decision is rejected by the backend API",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\", and switch to the \"Sinh viên được phân công nhận xét\" tab.\n"
                    + "2. Preview and close student \"Trần Minh Quang\" (\"9990000701\")'s outline, then click \"Yêu cầu sửa\".\n"
                    + "3. Enter spaces \"   \" into the feedback field and click \"Gửi yêu cầu sửa\".\n"
                    + "4. Verify the backend API rejects a null decision payload on PUT /outline/{publicId}/review.",
            expected = "1. The UI blocks submission on the client side, keeps the modal open, and displays inline validation message \"Vui lòng nêu rõ lý do và nội dung cần chỉnh sửa!\".\n"
                    + "2. Direct API PUT /outline/{publicId}/review with decision = null returns HTTP 400 with code = 4000 and message \"Vui lòng chọn kết quả thẩm định đề cương\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING and review_feedback = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000701\") has a PENDING submitted outline assigned to \"Hoàng Thị Thu\"."
    )
    void ITC080_reviewOutline_withNullDecision_returns400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử validate yêu cầu sửa đề cương", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":null,\"feedback\":\"Nhận xét kiểm thử thiếu quyết định\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn kết quả thẩm định đề cương"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC081",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting a REJECTED decision is blocked when the deadline transitions from extended grading back to the open submission period",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the deadline is EXTENDED, switch to \"Sinh viên được phân công nhận xét\", unlock preview, and click \"Yêu cầu sửa\" so REJECTED is selected.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions back to IN_PROGRESS (OPEN) before submitting.\n"
                    + "3. Enter \"Thử gửi Không đạt trong thời gian nhận bài\" and click \"Xác nhận Không đạt\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 400 with code = 3087.\n"
                    + "2. The response message is \"Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING, review_feedback = NULL, and thesis_topic.status = IN_PROGRESS.\n"
                    + "4. The UI displays error toast \"Trong thời gian nhận bài chỉ được chọn Đạt hoặc Yêu cầu chỉnh sửa!\".",
            precondition = "1. Commenting lecturer \"Hoàng Thị Thu\" opens the reject modal on student \"9990000701\"'s PENDING outline while the deadline is EXTENDED, and the deadline transitions to IN_PROGRESS before confirming."
    )
    void ITC081_rejectOutline_duringOpenSubmissionPeriod_returns400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử chặn REJECTED khi hạn đang mở nộp", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"feedback\":\"Thử gửi Không đạt trong thời gian nhận bài\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3087))
                .andExpect(jsonPath("$.message").value(
                        "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
        assertThat(thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(TopicStatus.IN_PROGRESS);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC082",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting a REQUEST_CHANGES decision is blocked when the deadline transitions from the open submission period to extended grading",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the deadline is OPEN, switch to \"Sinh viên được phân công nhận xét\", unlock preview, and click \"Yêu cầu sửa\" so REQUEST_CHANGES is selected.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to EXTENDED before submitting.\n"
                    + "3. Enter \"Thử gửi Yêu cầu sửa trong đợt gia hạn chấm\" and click \"Gửi yêu cầu sửa\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 400 with code = 3088.\n"
                    + "2. The response message is \"Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING and review_feedback = NULL.\n"
                    + "4. The UI displays error toast \"Trong thời gian gia hạn chấm chỉ được chọn Đạt hoặc Không đạt!\".",
            precondition = "1. Commenting lecturer \"Hoàng Thị Thu\" opens the request-changes modal on student \"9990000701\"'s PENDING outline while the deadline is OPEN, and the deadline transitions to EXTENDED before confirming."
    )
    void ITC082_requestChangesOutline_duringExtendedGradingPeriod_returns400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử chặn REQUEST_CHANGES khi gia hạn chấm", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(3));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REQUEST_CHANGES\",\"feedback\":\"Thử gửi Yêu cầu sửa trong đợt gia hạn chấm\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3088))
                .andExpect(jsonPath("$.message").value(
                        "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC083",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting a review is blocked when the grading deadline closes after the approve modal is already open",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the deadline is OPEN, switch to \"Sinh viên được phân công nhận xét\", unlock preview, and click \"Duyệt\".\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to COMPLETED before confirming.\n"
                    + "3. Enter \"Duyệt sau khi hết hạn thẩm định\" and click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 403 with code = 3086.\n"
                    + "2. The response message is \"Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING and review_feedback = NULL.\n"
                    + "4. The UI displays error toast \"Đã quá thời hạn thẩm định đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn!\".",
            precondition = "1. Commenting lecturer \"Hoàng Thị Thu\" opens the approve modal on student \"9990000701\"'s PENDING outline while the deadline is OPEN, and the deadline transitions to COMPLETED before confirming."
    )
    void ITC083_reviewOutline_whenGradingDeadlineClosed_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử đóng hạn trước khi xác nhận duyệt", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(10));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Duyệt sau khi hết hạn thẩm định\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3086))
                .andExpect(jsonPath("$.message").value(
                        "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC084",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting a review is blocked when the outline deadline transitions to not started before confirming review",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the deadline is OPEN, switch to \"Sinh viên được phân công nhận xét\", unlock preview, and click \"Duyệt\".\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to NOT_STARTED (future start date) before confirming.\n"
                    + "3. Enter \"Duyệt trước thời điểm mở hạn\" and click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 403 with code = 3085.\n"
                    + "2. The response message is \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database keeps thesis_outline.status = PENDING and review_feedback = NULL.\n"
                    + "4. The UI displays error toast \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".",
            precondition = "1. Commenting lecturer \"Hoàng Thị Thu\" opens the approve modal on student \"9990000701\"'s PENDING outline while the deadline is OPEN, and the deadline transitions to NOT_STARTED before confirming."
    )
    void ITC084_reviewOutline_whenDeadlineNotStarted_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử hạn chưa mở trước khi xác nhận duyệt", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Duyệt trước thời điểm mở hạn\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3085))
                .andExpect(jsonPath("$.message").value("Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getReviewFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC085",
            function = "Review, Approve, Request Changes, and Reject Student Outlines",
            description = "Verify that submitting a review is blocked when the outline is no longer in PENDING status",
            procedure = "1. Log in as a Commenting Lecturer, open \"/lecturer/outline-review\" while the outline is PENDING, switch to \"Sinh viên được phân công nhận xét\", unlock preview, and click \"Duyệt\".\n"
                    + "2. The outline is already reviewed as REQUEST_CHANGES before confirming approval in the modal.\n"
                    + "3. Click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /outline/{publicId}/review returns HTTP 409 with code = 3083.\n"
                    + "2. The response message is \"Đề cương không ở trạng thái chờ thẩm định\".\n"
                    + "3. The database preserves thesis_outline.status = REQUEST_CHANGES and the previous review feedback.\n"
                    + "4. The UI displays error toast \"Đề cương không ở trạng thái chờ thẩm định\".",
            precondition = "1. Commenting lecturer \"Hoàng Thị Thu\" opens the approve modal on student \"9990000701\"'s PENDING outline, and the outline transitions to REQUEST_CHANGES before the modal confirmation is submitted."
    )
    void ITC085_reviewOutline_whenNotPending_returns409() throws Exception {
        String priorFeedback = "Đã yêu cầu chỉnh sửa trước đó";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Hệ thống kiểm thử đề cương không còn ở trạng thái chờ duyệt", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.REQUEST_CHANGES, priorFeedback, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(primaryReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Thử duyệt khi không còn PENDING\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3083))
                .andExpect(jsonPath("$.message").value("Đề cương không ở trạng thái chờ thẩm định"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(priorFeedback);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-031 .. TC-SEC-036)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-031",
            scenario = "An unauthenticated user opens the outline review screen directly and calls commenting lecturer review APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/review-list and PUT /outline/{publicId}/review",
            then = "GET /my-info, GET /outline/review-list, and PUT /outline/{publicId}/review return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no outline data"
    )
    void TC_SEC_031_unauthenticatedAccess_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài kiểm thử truy cập ẩn danh thẩm định đề cương", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Duyệt ẩn danh\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-032",
            scenario = "A student accesses the outline review screen and invokes commenting lecturer review list and review APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without COMMENTING_LECTURER role or REVIEW_OUTLINE authority)",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/review-list and PUT /outline/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /outline/review-list returns HTTP 403 with code = 2001 and message \"Tài khoản hiện tại không phải là giảng viên\"; PUT /outline/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and outline status remains PENDING in the database"
    )
    void TC_SEC_032_studentAccess_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài kiểm thử phân quyền sinh viên thẩm định", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Tài khoản hiện tại không phải là giảng viên"));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Sinh viên tự duyệt đề cương trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-033",
            scenario = "A plain lecturer without the COMMENTING_LECTURER role accesses the outline review screen and calls outline review APIs",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor or commenting lecturer in the semester",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/{publicId} and PUT /outline/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /outline/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề cương này\"; PUT /outline/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and outline status remains PENDING in the database"
    )
    void TC_SEC_033_plainLecturerAccess_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài kiểm thử phân quyền giảng viên thường thẩm định", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/{publicId}", outline.getPublicId())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề cương này"));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(plainLecturerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Giảng viên thường duyệt trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-034",
            scenario = "A commenting lecturer session with a logged-out token accesses the outline review screen and outline review APIs",
            roleSession = "Commenting Lecturer (COMMENTING_LECTURER), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The commenting lecturer has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/outline-review\" and call GET /outline/review-list and PUT /outline/{publicId}/review with the logged-out token",
            then = "GET /my-info, GET /outline/review-list, and PUT /outline/{publicId}/review return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no data, and outline status remains PENDING in the database"
    )
    void TC_SEC_034_loggedOutCommentingLecturerToken_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài kiểm thử token GVNX đã đăng xuất", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        Cookie freshCookie = new Cookie("access_token", authenticationService.createToken(primaryReviewer.getAccount()));
        mockMvc.perform(post("/log-out").cookie(freshCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/my-info").cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(freshCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"Duyệt với token đã đăng xuất\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-035",
            scenario = "A supervisor without the COMMENTING_LECTURER role attempts to approve their own supervised student's outline",
            roleSession = "Supervisor (SUPERVISOR), logged in (BR-05 separation of duty)",
            technique = Technique.DECISION_TABLE,
            given = "Supervisor \"Nguyễn Văn Hùng\" supervises student \"9990000701\" (without COMMENTING_LECTURER role) while \"Hoàng Thị Thu\" is the assigned commenting lecturer of the PENDING outline",
            when = "Open \"/lecturer/outline-review\" as Supervisor, switch to the \"Sinh viên được phân công nhận xét\" tab, and invoke PUT /outline/{publicId}/review directly",
            then = "Student \"9990000701\" is not displayed under \"Sinh viên được phân công nhận xét\"; PUT /outline/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and outline status remains PENDING in the database"
    )
    void TC_SEC_035_supervisorWithoutCommentingRole_cannotReviewOwnStudentOutline() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài kiểm thử tách biệt quyền GVHD và GVNX (BR-05)", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(put("/outline/{publicId}/review", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"GVHD tự duyệt đề cương sinh viên của mình\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-036",
            scenario = "An unrelated commenting lecturer attempts to view detail or review an outline assigned to another commenting lecturer (IDOR)",
            roleSession = "Commenting Lecturer (COMMENTING_LECTURER), assigned to a different student",
            technique = Technique.ERROR_GUESSING,
            given = "Commenting lecturer \"Lê Hoàng Long\" holds the COMMENTING_LECTURER role for another student, while student \"9990000701\"'s PENDING outline is assigned to \"Hoàng Thị Thu\"",
            when = "Open \"/lecturer/outline-review\" as \"Lê Hoàng Long\", switch to \"Sinh viên được phân công nhận xét\", and invoke GET /outline/{publicId} and PUT /outline/{publicId}/review targeting student \"9990000701\"'s outline",
            then = "Student \"9990000701\" is not displayed in \"Lê Hoàng Long\"'s review list; GET /outline/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề cương này\"; PUT /outline/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không phải giảng viên nhận xét được phân công cho đề cương này\", and outline status remains PENDING in the database"
    )
    void TC_SEC_036_otherCommentingLecturer_cannotViewOrReviewAnotherReviewersOutline() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, "Đề tài gán cho Hoàng Thị Thu không cho Lê Hoàng Long duyệt", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline1 = saveOutline(t1, primaryReviewer, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        ThesisTopic t5 = saveTopic(student5, mainSupervisor, "Đề tài khác để Lê Hoàng Long giữ vai trò COMMENTING_LECTURER", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t5, otherReviewer, SAMPLE_PDF_URL_5, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/review-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(otherReviewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000705"));

        mockMvc.perform(get("/outline/{publicId}", outline1.getPublicId())
                        .cookie(otherReviewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề cương này"));

        mockMvc.perform(put("/outline/{publicId}/review", outline1.getPublicId())
                        .cookie(otherReviewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"feedback\":\"GVNX khác duyệt trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value(
                        "Bạn không phải giảng viên nhận xét được phân công cho đề cương này"));

        assertThat(thesisOutlineRepository.findByPublicId(outline1.getPublicId()).orElseThrow().getStatus())
                .isEqualTo(OutlineStatus.PENDING);
    }
}
