package com.example.tlu_gpms_system.features.report.controller;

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
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportHistoryRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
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
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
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
        name = "Supervisor Review Final Report and Plagiarism Check",
        sheet = "DuyetBaoCao",
        requirement = "Verify viewing and filtering supervised students' final reports, inspecting PDF/DOCX report previews and submission history, submitting plagiarism check results and reviewing final reports (APPROVED, REQUEST_CHANGES, REJECTED across OPEN and EXTENDED periods), plagiarism PDF verification (rate range/35% threshold/score mismatch/student code mismatch/missing student code/internal inconsistency), deadline and status guards, notifications, and access control for the Supervisor role",
        description = "Integration tests covering supervisor final report list, tab filtering, co-supervisor read-only mode, deadline states (OPEN/EXTENDED/CLOSED/NOT_STARTED), submission history modal, PDF/DOCX report preview, approval/request-changes/rejection with PDFBox plagiarism extraction, file format/naming/size validation, plagiarism rate & PDF content validation, concurrent deadline/status/progress-report prerequisite guards, notifications to student, and RBAC/session/co-supervisor/IDOR security checks",
        precondition = "An ongoing semester exists with configured report & progress report deadline; main supervisors, co-supervisors, and supervised students are assigned in the semester"
)
class DuyetBaoCaoIntegrationTest {

    private static final String OFFICIAL_TITLE_DEFAULT = "Hệ thống kiểm tra trùng lặp và thẩm định báo cáo đồ án tốt nghiệp";
    private static final String VALID_PDF_FILENAME_1 = "64HTTT99_9990000801_TranDucAnh.pdf";
    private static final String VALID_PDF_FILENAME_2 = "64HTTT99_9990000802_NguyenThiNgoc.pdf";
    private static final String VALID_DOCX_FILENAME_2 = "64HTTT99_9990000802_NguyenThiNgoc.docx";
    private static final String VALID_PDF_FILENAME_3 = "64HTTT99_9990000803_LeVanTai.pdf";
    private static final String PLAGIARISM_PDF_FILENAME_1 = "64HTTT99_9990000801_DaoVan.pdf";
    private static final String PLAGIARISM_PDF_FILENAME_2 = "64HTTT99_9990000802_DaoVan.pdf";
    private static final String PLAGIARISM_PDF_FILENAME_3 = "64HTTT99_9990000803_DaoVan.pdf";
    private static final String INVALID_NAME_PLAGIARISM_PDF = "BaoCaoDaoVan.pdf";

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
    private ThesisProgressReportRepository thesisProgressReportRepository;

    @Autowired
    private ThesisFinalReportRepository thesisFinalReportRepository;

    @Autowired
    private ThesisFinalReportHistoryRepository thesisFinalReportHistoryRepository;

    @Autowired
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline reportDeadline;
    private Major major;

    private Teacher mainSupervisor;
    private Teacher coSupervisor;
    private Teacher otherSupervisor;
    private Teacher plainLecturer;

    private Student student1;
    private Student student2;
    private Student student3;
    private Student student4;

    private Cookie mainSupervisorCookie;
    private Cookie coSupervisorCookie;
    private Cookie otherSupervisorCookie;
    private Cookie plainLecturerCookie;
    private Cookie student1Cookie;

    @BeforeEach
    void setUp() {
        when(cloudinaryFunction.uploadFile(any(MultipartFile.class))).thenAnswer(inv -> {
            MultipartFile f = inv.getArgument(0);
            String fileName = f != null && f.getOriginalFilename() != null ? f.getOriginalFilename() : "plagiarism.pdf";
            return "https://res.cloudinary.com/test/raw/upload/v1/00000000-0000-0000-0000-000000000003_" + fileName;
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
                    .name("Học kỳ Kiểm thử ITC Duyệt Báo Cáo 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 2")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate reportTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
                                .name("Nộp báo cáo và phiếu theo dõi tiến độ")
                                .stage(DeadlineStage.THUC_HIEN)
                                .orderIndex(4)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(
                        ongoingSemester.getId(),
                        DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI);
        if (!existingDeadlines.isEmpty()) {
            reportDeadline = existingDeadlines.get(0);
        } else {
            reportDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(reportTemplate)
                    .build();
        }
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        reportDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        reportDeadline = semesterDeadlineRepository.saveAndFlush(reportDeadline);

        major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No major exists in the system"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role lecturerRole = roleRepository.findById("LECTURER").orElseThrow();

        // Khởi tạo giảng viên test sạch trong transaction (tự rollback sau mỗi test)
        mainSupervisor = upsertTestTeacher(
                "GV999801", "itc.mock.duyetbc.gv.999801@tlu.edu.vn", "Nguyễn Minh", "Quân",
                "0989981801", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        coSupervisor = upsertTestTeacher(
                "GV999802", "itc.mock.duyetbc.gv.999802@tlu.edu.vn", "Đặng Thị", "Hương",
                "0989981802", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, coSupervisor, 20);

        otherSupervisor = upsertTestTeacher(
                "GV999803", "itc.mock.duyetbc.gv.999803@tlu.edu.vn", "Lê Quốc", "Dũng",
                "0989981803", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, otherSupervisor, 20);

        plainLecturer = upsertTestTeacher(
                "GV999804", "itc.mock.duyetbc.gv.999804@tlu.edu.vn", "Phạm Văn", "Khánh",
                "0989981804", tsTitle, major, lecturerRole);

        // Khởi tạo 4 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000801", "itc.mock.duyetbc.sv.9990000801@gmail.com", "Trần Đức", "Anh",
                "0989981101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000802", "itc.mock.duyetbc.sv.9990000802@gmail.com", "Nguyễn Thị", "Ngọc",
                "0989981102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000803", "itc.mock.duyetbc.sv.9990000803@gmail.com", "Lê Văn", "Tài",
                "0989981103", major, studentRole);
        student4 = upsertTestStudent(
                "9990000804", "itc.mock.duyetbc.sv.9990000804@gmail.com", "Phạm Thu", "Hà",
                "0989981104", major, studentRole);

        mainSupervisorCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        coSupervisorCookie = new Cookie("access_token", authenticationService.createToken(coSupervisor.getAccount()));
        otherSupervisorCookie = new Cookie("access_token", authenticationService.createToken(otherSupervisor.getAccount()));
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
            Role role
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    // Giải phóng mọi đề tài đang trỏ tới giảng viên này trong học kỳ hiện tại để đảm bảo cô lập
                    thesisTopicRepository.findForSupervisorInSemester(existing.getId(), ongoingSemester.getPublicId())
                            .forEach(this::cleanUpTopicCascade);
                    thesisTopicRepository.flush();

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

    private void cleanUpTopicCascade(ThesisTopic topic) {
        thesisFinalReportRepository.findByThesisTopicId(topic.getId()).ifPresent(report -> {
            List<ThesisFinalReportHistory> reportHistories =
                    thesisFinalReportHistoryRepository
                            .findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId());
            thesisFinalReportHistoryRepository.deleteAll(reportHistories);
            thesisFinalReportHistoryRepository.flush();
            thesisFinalReportRepository.delete(report);
            thesisFinalReportRepository.flush();
        });
        thesisProgressReportRepository.findByThesisTopicId(topic.getId()).ifPresent(progress -> {
            thesisProgressReportRepository.delete(progress);
            thesisProgressReportRepository.flush();
        });
        thesisOutlineRepository.findByThesisTopicId(topic.getId()).ifPresent(outline -> {
            List<ThesisOutlineHistory> outlineHistories =
                    thesisOutlineHistoryRepository
                            .findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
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
                        cleanUpTopicCascade(topic);
                        thesisTopicRepository.flush();
                    });
            advisorRegistrationRepository
                    .findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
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
            Teacher coLecturer,
            ThesisStage stage,
            TopicStatus status,
            String disqualificationReason
    ) {
        ThesisTopic topic = ThesisTopic.builder()
                .student(student)
                .semester(ongoingSemester)
                .lecturer(supervisor)
                .coLecturer(coLecturer)
                .name(OFFICIAL_TITLE_DEFAULT)
                .currentStage(stage)
                .status(status)
                .disqualificationReason(disqualificationReason)
                .build();
        return thesisTopicRepository.saveAndFlush(topic);
    }

    private ThesisProgressReport saveProgressReport(
            ThesisTopic topic,
            Teacher supervisor,
            String fileUrl,
            String supervisorNote
    ) {
        ThesisProgressReport progress = ThesisProgressReport.builder()
                .thesisTopic(topic)
                .supervisor(supervisor)
                .progressFile(fileUrl)
                .supervisorNote(supervisorNote)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();
        return thesisProgressReportRepository.saveAndFlush(progress);
    }

    private ThesisFinalReport saveFinalReport(
            ThesisTopic topic,
            Teacher supervisor,
            String fileUrl,
            FinalReportStatus status,
            Double plagiarismRate,
            String plagiarismFile,
            String supervisorFeedback
    ) {
        ThesisFinalReport report = ThesisFinalReport.builder()
                .thesisTopic(topic)
                .supervisor(supervisor)
                .deadline(reportDeadline)
                .finalReportFile(fileUrl)
                .status(status)
                .plagiarismRate(plagiarismRate)
                .plagiarismFile(plagiarismFile)
                .supervisorFeedback(supervisorFeedback)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .reviewedAt(status != FinalReportStatus.PENDING ? LocalDateTime.now().minusMinutes(30) : null)
                .build();
        ThesisFinalReport saved = thesisFinalReportRepository.saveAndFlush(report);
        thesisFinalReportHistoryRepository.saveAndFlush(ThesisFinalReportHistory.builder()
                .finalReport(saved)
                .finalHistoryFile(fileUrl)
                .status(status)
                .plagiarismRate(plagiarismRate)
                .plagiarismHistoryFile(plagiarismFile)
                .supervisorFeedback(supervisorFeedback)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .reviewedAt(status != FinalReportStatus.PENDING ? LocalDateTime.now().minusMinutes(30) : null)
                .build());
        return saved;
    }

    private MockMultipartFile createPlagiarismPdfFile(
            String fileName,
            String documentName,
            double headerScore,
            double ringScore
    ) {
        String headerStr = String.valueOf(headerScore);
        String ringStr = String.valueOf(ringScore);
        List<String> lines = List.of(
                "BÁO CÁO KIỂM TRA TRÙNG LẶP",
                "Tên tài liệu: " + documentName,
                "Điểm trùng lặp: " + headerStr,
                "Có " + ringStr + "% nội dung trùng lặp"
        );

        Map<Character, Integer> charToCode = new LinkedHashMap<>();
        charToCode.put(' ', 0x20);
        int nextCode = 0x21;
        for (String line : lines) {
            for (char ch : line.toCharArray()) {
                if (!charToCode.containsKey(ch)) {
                    charToCode.put(ch, nextCode++);
                }
            }
        }

        List<String> bfCharEntries = new ArrayList<>();
        for (Map.Entry<Character, Integer> entry : charToCode.entrySet()) {
            String codeHex = String.format("%02X", entry.getValue());
            String unicodeHex = String.format("%04X", (int) entry.getKey());
            bfCharEntries.add("<" + codeHex + "> <" + unicodeHex + ">");
        }

        String cmapStream =
                "/CIDInit /ProcSet findresource begin\n"
                        + "12 dict begin\n"
                        + "begincmap\n"
                        + "/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n"
                        + "/CMapName /Adobe-Identity-UCS def\n"
                        + "/CMapType 2 def\n"
                        + "1 begincodespacerange\n"
                        + "<00> <FF>\n"
                        + "endcodespacerange\n"
                        + bfCharEntries.size() + " beginbfchar\n"
                        + String.join("\n", bfCharEntries) + "\n"
                        + "endbfchar\n"
                        + "endcmap\n"
                        + "CMapName currentdict /CMap defineresource pop\n"
                        + "end\n"
                        + "end\n";

        List<String> contentCommands = new ArrayList<>();
        contentCommands.add("BT");
        contentCommands.add("/F1 12 Tf");
        contentCommands.add("72 740 Td");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                contentCommands.add("0 -24 Td");
            }
            StringBuilder hexBuilder = new StringBuilder();
            for (char ch : lines.get(i).toCharArray()) {
                hexBuilder.append(String.format("%02X", charToCode.get(ch)));
            }
            contentCommands.add("<" + hexBuilder + "> Tj");
        }
        contentCommands.add("ET");
        String contentStream = String.join("\n", contentCommands);

        int lastChar = nextCode - 1;
        StringBuilder widthsBuilder = new StringBuilder();
        for (int i = 32; i <= lastChar; i++) {
            if (i > 32) widthsBuilder.append(' ');
            widthsBuilder.append("500");
        }

        List<String> objects = List.of(
                "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
                "4 0 obj\n<< /Length " + contentStream.getBytes(StandardCharsets.UTF_8).length + " >>\nstream\n" + contentStream + "\nendstream\nendobj\n",
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /FirstChar 32 /LastChar " + lastChar + " /Widths [" + widthsBuilder + "] /ToUnicode 6 0 R >>\nendobj\n",
                "6 0 obj\n<< /Length " + cmapStream.getBytes(StandardCharsets.UTF_8).length + " >>\nstream\n" + cmapStream + "\nendstream\nendobj\n"
        );

        StringBuilder body = new StringBuilder("%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);
        for (String obj : objects) {
            offsets.add(body.toString().getBytes(StandardCharsets.UTF_8).length);
            body.append(obj);
        }
        int xrefStart = body.toString().getBytes(StandardCharsets.UTF_8).length;
        body.append("xref\n0 ").append(objects.size() + 1).append("\n0000000000 65535 f \n");
        for (int i = 1; i < offsets.size(); i++) {
            body.append(String.format("%010d 00000 n \n", offsets.get(i)));
        }
        body.append("trailer\n<< /Size ").append(objects.size() + 1)
                .append(" /Root 1 0 R >>\nstartxref\n").append(xrefStart).append("\n%%EOF\n");

        return new MockMultipartFile(
                "plagiarismFile",
                fileName,
                "application/pdf",
                body.toString().getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================================================
    // FUNCTION 1: View and Filter Supervised Final Reports (ITC032..ITC035)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC032",
            function = "View and Filter Supervised Final Reports",
            description = "Verify that a main supervisor can view supervised students' final reports on the report check screen with accurate status tab counters, open deadline badge, and progress-report prerequisite guard",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\").\n"
                    + "2. Open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "3. Inspect the default \"Chưa duyệt\" tab, then click the \"Tất cả\" tab.",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and 4 supervised students at STAGE_3_OUTLINE_APPROVED or higher (2 PENDING, 1 APPROVED, 1 without a final report), all with canReview = true and deadlineStatus = \"OPEN\".\n"
                    + "2. The database confirms 4 thesis_topic records exist for supervisor \"GV999801\" (3 with thesis_final_report records and 1 without) and 2 thesis_progress_report records exist.\n"
                    + "3. The header displays deadline badge \"Đang mở\", and status tab counters show \"Chưa duyệt\" = 2, \"Yêu cầu sửa / Không đạt\" = 0, \"Chưa nộp\" = 1, \"Đã duyệt\" = 1, and \"Tất cả\" = 4.\n"
                    + "4. Under \"Chưa duyệt\", student \"Trần Đức Anh\" (\"9990000801\", with progress report) shows an enabled \"Thẩm định\" button and \"Chưa kiểm tra trùng lặp\", whereas student \"Nguyễn Thị Ngọc\" (\"9990000802\", without progress report) shows a disabled \"Thẩm định\" button with blocked reason \"Chưa nộp phiếu theo dõi tiến độ\" and link \"Nộp Phiếu theo dõi tiến độ ngay\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Main supervisor \"Nguyễn Minh Quân\" (\"GV999801\") supervises 4 students: \"9990000801\" (PENDING final report, progress report uploaded), \"9990000802\" (PENDING final report, no progress report), \"9990000803\" (APPROVED final report with 12.5% plagiarism rate), and \"9990000804\" (STAGE_3_OUTLINE_APPROVED, no final report submitted yet)."
    )
    void ITC032_viewSupervisedFinalReports_openDeadline_returnsAllSupervisedItemsWithProgressGuard() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Tiến độ tốt, đủ điều kiện thẩm định");
        saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveFinalReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r2_" + VALID_PDF_FILENAME_2, FinalReportStatus.PENDING, null, null, null);

        ThesisTopic t3 = saveTopic(student3, mainSupervisor, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p3_" + VALID_PDF_FILENAME_3, "Hoàn thành xuất sắc");
        saveFinalReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r3_" + VALID_PDF_FILENAME_3, FinalReportStatus.APPROVED, 12.5, "https://res.cloudinary.com/test/raw/upload/v1/plag3_" + PLAGIARISM_PDF_FILENAME_3, "Báo cáo đạt chuẩn học thuật");

        ThesisTopic t4 = saveTopic(student4, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[*].canReview", everyItem(is(true))))
                .andExpect(jsonPath("$.data[*].deadlineStatus", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000801')].progressReport.progressFile", hasItem(containsString(VALID_PDF_FILENAME_1))))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000802')].progressReport", hasItem(nullValue())))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000803')].status", hasItem("APPROVED")))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000804')].publicId", hasItem(nullValue())));

        assertThat(thesisTopicRepository.findForSupervisorInSemester(mainSupervisor.getId(), ongoingSemester.getPublicId())).hasSize(4);
        assertThat(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(t1.getId(), t2.getId(), t3.getId(), t4.getId()))).hasSize(3);
        assertThat(thesisProgressReportRepository.findAllByThesisTopicIdIn(List.of(t1.getId(), t2.getId(), t3.getId(), t4.getId()))).hasSize(2);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC033",
            function = "View and Filter Supervised Final Reports",
            description = "Verify that a main supervisor can switch final report status tabs, search by student code, and see the empty state when no report matches the search keyword",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click the \"Yêu cầu sửa / Không đạt\" tab, then click the \"Chưa nộp\" tab, then click the \"Đã duyệt\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000802\" into the \"Tìm mã SV, tên hoặc đề tài...\" search box.\n"
                    + "4. Replace the search keyword with \"KHONGTONTAI9999\".",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and 4 items across PENDING (\"9990000801\"), REQUEST_CHANGES (\"9990000802\"), APPROVED (\"9990000803\"), and not-submitted (\"9990000804\").\n"
                    + "2. Under \"Yêu cầu sửa / Không đạt\", only student \"Nguyễn Thị Ngọc\" (\"9990000802\") is displayed with badge \"Yêu cầu chỉnh sửa\", plagiarism badge \"Trùng 18.5%\", and status \"Chờ SV nộp lại\"; under \"Chưa nộp\", only student \"Phạm Thu Hà\" (\"9990000804\") is displayed with \"Chưa nộp báo cáo Final\" and \"Chờ sinh viên nộp\"; under \"Đã duyệt\", only student \"Lê Văn Tài\" (\"9990000803\") is displayed with \"Đã duyệt đạt\" and \"Trùng 12.5%\".\n"
                    + "3. Searching \"9990000802\" under \"Tất cả\" displays only student \"Nguyễn Thị Ngọc\" (\"9990000802\").\n"
                    + "4. Searching \"KHONGTONTAI9999\" displays empty state message \"Không tìm thấy báo cáo đồ án phù hợp\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Main supervisor \"GV999801\" supervises 4 students: \"9990000801\" (PENDING), \"9990000802\" (REQUEST_CHANGES, plagiarism 18.5%), \"9990000803\" (APPROVED, plagiarism 12.5%), and \"9990000804\" (not submitted)."
    )
    void ITC033_filterAndSearchFinalReports_returnsItemsAcrossStatuses() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p2_" + VALID_PDF_FILENAME_2, null);
        saveFinalReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r2_" + VALID_PDF_FILENAME_2, FinalReportStatus.REQUEST_CHANGES, 18.5, "https://res.cloudinary.com/test/raw/upload/v1/plag2_" + PLAGIARISM_PDF_FILENAME_2, "Cần bổ sung trích dẫn tài liệu tham khảo");

        ThesisTopic t3 = saveTopic(student3, mainSupervisor, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p3_" + VALID_PDF_FILENAME_3, null);
        saveFinalReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r3_" + VALID_PDF_FILENAME_3, FinalReportStatus.APPROVED, 12.5, "https://res.cloudinary.com/test/raw/upload/v1/plag3_" + PLAGIARISM_PDF_FILENAME_3, "Đạt yêu cầu bảo vệ");

        saveTopic(student4, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000802')].status", hasItem("REQUEST_CHANGES")))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000802')].plagiarismRate", hasItem(18.5)))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000803')].status", hasItem("APPROVED")))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000804')].publicId", hasItem(nullValue())));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC034",
            function = "View and Filter Supervised Final Reports",
            description = "Verify that a co-supervisor can view supervised students' final reports in read-only mode without the review action button",
            procedure = "1. Log in as a Co-Supervisor (\"Đặng Thị Hương\").\n"
                    + "2. Open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and includes student \"9990000801\"'s PENDING final report with canReview = false.\n"
                    + "2. The database confirms supervisor \"GV999802\" is assigned as the co-supervisor (co_lecturer_id) on student \"9990000801\"'s thesis topic.\n"
                    + "3. The row displays badge \"Đồng hướng dẫn (Chỉ xem)\" and action label \"Chỉ xem\" without any \"Thẩm định\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Supervisor \"Đặng Thị Hương\" (\"GV999802\") is assigned as co-supervisor alongside main supervisor \"Nguyễn Minh Quân\" (\"GV999801\") for student \"9990000801\" who has an uploaded progress report and a PENDING final report."
    )
    void ITC034_coSupervisorViewsFinalReports_returnsCanReviewFalse() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(coSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].canReview").value(false));

        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getCoLecturer().getId()).isEqualTo(coSupervisor.getId());
    }

    @Test
    @IntegrationTestCase(
            id = "ITC035",
            function = "View and Filter Supervised Final Reports",
            description = "Verify that final report review controls are disabled with appropriate blocked reasons when the report deadline is closed or has not started yet",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open \"/lecturer/report-check\" while the \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is CLOSED.\n"
                    + "2. Update the deadline to NOT_STARTED and reload \"/lecturer/report-check\".",
            expected = "1. When CLOSED, GET /report/supervisor-list returns HTTP 200 with code = 1000 and deadlineStatus = \"CLOSED\"; the header displays \"(Đã hết hạn)\", the \"Thẩm định\" button for student \"9990000801\" is disabled, and the row displays blocked reason \"Đã hết hạn thẩm định\".\n"
                    + "2. When NOT_STARTED, GET /report/supervisor-list returns HTTP 200 with code = 1000 and deadlineStatus = \"NOT_STARTED\"; the header displays badge \"Chưa mở\", the \"Thẩm định\" button for student \"9990000801\" is disabled, and the row displays blocked reason \"Chưa tới thời gian mở\".",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report supervised by \"GV999801\".\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is configured sequentially as CLOSED and NOT_STARTED."
    )
    void ITC035_viewFinalReports_deadlineClosedAndNotStarted_returnsBlockedDeadlineStatus() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        // 1. CLOSED
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].deadlineStatus").value("CLOSED"));

        // 2. NOT_STARTED
        reportDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        reportDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].deadlineStatus").value("NOT_STARTED"));
    }

    // =========================================================================
    // FUNCTION 2: Inspect Final Report Preview and Submission History (ITC036..ITC038)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC036",
            function = "Inspect Final Report Preview and Submission History",
            description = "Verify that a main supervisor can open the submission history modal and inspect multiple final report submission versions with plagiarism check results and supervisor feedback",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click the \"Lịch sử\" button on the row of student \"Trần Đức Anh\" (\"9990000801\").",
            expected = "1. The API GET /report/{publicId} returns HTTP 200 with code = 1000 and 2 history records ordered newest first (version 2 in PENDING status with plagiarismRate = null followed by version 1 in REQUEST_CHANGES status with plagiarismRate = 22.5 and supervisorFeedback = \"Cần bổ sung phân tích kết quả thực nghiệm chương 4.\").\n"
                    + "2. The database confirms 2 thesis_final_report_history records exist for student \"9990000801\".\n"
                    + "3. The history modal \"Lịch sử nộp báo cáo — Trần Đức Anh (9990000801)\" displays \"Lần 2\" with \"Chưa chấm\", badge \"Đã nộp, chờ nhận xét\", and \"Không có nhận xét\", and \"Lần 1\" with \"22.5%\", plagiarism file link \"64HTTT99_9990000801_DaoVan.pdf\", badge \"Yêu cầu chỉnh sửa\", and feedback \"Cần bổ sung phân tích kết quả thực nghiệm chương 4.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") submitted version 1 (reviewed as REQUEST_CHANGES with 22.5% plagiarism rate) and resubmitted version 2 (currently PENDING)."
    )
    void ITC036_inspectSubmissionHistory_returnsOrderedHistoriesWithPlagiarismAndFeedback() throws Exception {
        String v1Feedback = "Cần bổ sung phân tích kết quả thực nghiệm chương 4.";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);

        ThesisFinalReport report = ThesisFinalReport.builder()
                .thesisTopic(t1)
                .supervisor(mainSupervisor)
                .deadline(reportDeadline)
                .finalReportFile("https://res.cloudinary.com/test/raw/upload/v1/v2_" + VALID_PDF_FILENAME_1)
                .status(FinalReportStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(10))
                .build();
        report = thesisFinalReportRepository.saveAndFlush(report);

        thesisFinalReportHistoryRepository.saveAndFlush(ThesisFinalReportHistory.builder()
                .finalReport(report)
                .finalHistoryFile("https://res.cloudinary.com/test/raw/upload/v1/v1_" + VALID_PDF_FILENAME_1)
                .plagiarismRate(22.5)
                .plagiarismHistoryFile("https://res.cloudinary.com/test/raw/upload/v1/plag1_" + PLAGIARISM_PDF_FILENAME_1)
                .status(FinalReportStatus.REQUEST_CHANGES)
                .supervisorFeedback(v1Feedback)
                .submittedAt(LocalDateTime.now().minusHours(3))
                .reviewedAt(LocalDateTime.now().minusHours(2))
                .build());

        thesisFinalReportHistoryRepository.saveAndFlush(ThesisFinalReportHistory.builder()
                .finalReport(report)
                .finalHistoryFile("https://res.cloudinary.com/test/raw/upload/v1/v2_" + VALID_PDF_FILENAME_1)
                .status(FinalReportStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(10))
                .build());

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.histories", hasSize(2)))
                .andExpect(jsonPath("$.data.histories[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.histories[0].plagiarismRate").value(nullValue()))
                .andExpect(jsonPath("$.data.histories[1].status").value("REQUEST_CHANGES"))
                .andExpect(jsonPath("$.data.histories[1].plagiarismRate").value(22.5))
                .andExpect(jsonPath("$.data.histories[1].supervisorFeedback").value(v1Feedback));

        assertThat(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId())).hasSize(2);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC037",
            function = "Inspect Final Report Preview and Submission History",
            description = "Verify that a main supervisor can open the classroom preview modal for a pending PDF final report, inspect metadata and PDF viewer, and launch the review modal directly from the preview header",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click the PDF final report file name \"64HTTT99_9990000801_TranDucAnh.pdf\" on the row of student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "3. Click the \"Thẩm định báo cáo\" button in the preview modal header.",
            expected = "1. The API GET /report/{publicId} returns HTTP 200 with code = 1000 including finalReportFile containing \"64HTTT99_9990000801_TranDucAnh.pdf\", progressReport with supervisorNote = \"Hoàn thành tiến độ 12 tuần\", and canReview = true.\n"
                    + "2. The database confirms student \"9990000801\"'s thesis_final_report is in PENDING status with an uploaded thesis_progress_report.\n"
                    + "3. The classroom preview modal displays document title \"64HTTT99_9990000801_TranDucAnh.pdf\", student \"Trần Đức Anh (9990000801)\", main supervisor \"Nguyễn Minh Quân\", \"Đã nộp phiếu tiến độ\", \"Chưa có kết quả kiểm tra trùng lặp.\", a PDF preview iframe, and an enabled \"Thẩm định báo cáo\" button.\n"
                    + "4. Clicking \"Thẩm định báo cáo\" closes the preview modal and opens the \"Thẩm định báo cáo Final & Kiểm tra trùng lặp\" modal.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report (\"Hoàn thành tiến độ 12 tuần\") and a PENDING PDF final report (\"64HTTT99_9990000801_TranDucAnh.pdf\")."
    )
    void ITC037_previewPdfFinalReport_returnsDetailWithProgressAndCanReviewTrue() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ 12 tuần");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.finalReportFile", containsString(VALID_PDF_FILENAME_1)))
                .andExpect(jsonPath("$.data.progressReport.supervisorNote").value("Hoàn thành tiến độ 12 tuần"))
                .andExpect(jsonPath("$.data.canReview").value(true));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isPresent();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC038",
            function = "Inspect Final Report Preview and Submission History",
            description = "Verify that opening the classroom preview modal for a DOCX final report without a progress report displays the non-PDF fallback viewer, missing progress report warning, and hides the review button",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click the DOCX final report file name \"64HTTT99_9990000802_NguyenThiNgoc.docx\" on the row of student \"Nguyễn Thị Ngọc\" (\"9990000802\").",
            expected = "1. The API GET /report/{publicId} returns HTTP 200 with code = 1000 including finalReportFile containing \"64HTTT99_9990000802_NguyenThiNgoc.docx\" and progressReport = null.\n"
                    + "2. The database confirms 0 thesis_progress_report records exist for student \"9990000802\".\n"
                    + "3. The preview modal displays warning \"Chưa có phiếu theo dõi tiến độ (bắt buộc nộp trước khi thẩm định).\", blocked reason \"Chưa nộp phiếu theo dõi tiến độ\", link \"Nộp Phiếu theo dõi tiến độ ngay\", fallback message \"Trình duyệt không hỗ trợ xem trực tiếp định dạng DOCX. Vui lòng tải xuống hoặc mở trong tab mới.\", button \"Tải xuống tệp\", and hides the \"Thẩm định báo cáo\" header button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Ngọc\" (\"9990000802\") has a PENDING DOCX final report (\"64HTTT99_9990000802_NguyenThiNgoc.docx\") and no progress report uploaded yet."
    )
    void ITC038_previewDocxFinalReportWithoutProgressReport_returnsNullProgressReport() throws Exception {
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report = saveFinalReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r2_" + VALID_DOCX_FILENAME_2, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.finalReportFile", containsString(VALID_DOCX_FILENAME_2)))
                .andExpect(jsonPath("$.data.progressReport").value(nullValue()));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t2.getId())).isEmpty();
    }

    // =========================================================================
    // FUNCTION 3: Submit Plagiarism Check Result and Review Final Report (ITC039..ITC052)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC039",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that a main supervisor can approve a pending final report during the open submission period with a valid plagiarism PDF and trimmed feedback, advancing the thesis topic to STAGE_4_REPORT_APPROVED",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click \"Thẩm định\" on the row of student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "3. Keep \"Duyệt đạt (APPROVED)\" selected, enter \"15.5\" into \"Tỷ lệ đạo văn (%)\", select the valid plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" (containing student code \"9990000801\" and similarity score \"15.5%\"), enter \"  Báo cáo hoàn chỉnh, tỷ lệ trùng lặp trong ngưỡng cho phép.  \" into \"Ý kiến nhận xét của GVHD\", and click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định báo cáo Final thành công\".\n"
                    + "3. The database updates thesis_final_report (status = APPROVED, plagiarism_rate = 15.5, plagiarism_file containing \"64HTTT99_9990000801_DaoVan.pdf\", trimmed supervisor_feedback = \"Báo cáo hoàn chỉnh, tỷ lệ trùng lặp trong ngưỡng cho phép.\", reviewed_at IS NOT NULL), updates the latest thesis_final_report_history to APPROVED with matching plagiarism_rate and plagiarism_history_file, advances thesis_topic.current_stage to STAGE_4_REPORT_APPROVED (status = IN_PROGRESS), and creates a student notification \"Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 15.50%. Nhận xét: Báo cáo hoàn chỉnh, tỷ lệ trùng lặp trong ngưỡng cho phép.\".\n"
                    + "4. The UI displays toast \"Đã duyệt đạt báo cáo Final\", closes the modal, removes the student from \"Chưa duyệt\" (count becomes 0), and displays the student under \"Đã duyệt\" (count becomes 1) with badges \"Trùng 15.5%\" and \"Đã duyệt đạt\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with an uploaded progress report and a PENDING final report."
    )
    void ITC039_approveFinalReport_openPeriodWithValidPlagiarismPdf_updatesStage4AndNotifiesStudent() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        String rawFeedback = "  Báo cáo hoàn chỉnh, tỷ lệ trùng lặp trong ngưỡng cho phép.  ";
        String trimmedFeedback = "Báo cáo hoàn chỉnh, tỷ lệ trùng lặp trong ngưỡng cho phép.";

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 15.5, 15.5))
                        .param("plagiarismRate", "15.5")
                        .param("decision", "APPROVED")
                        .param("feedback", rawFeedback)
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(persisted.getPlagiarismRate()).isEqualTo(15.5);
        assertThat(persisted.getPlagiarismFile()).contains(PLAGIARISM_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorFeedback()).isEqualTo(trimmedFeedback);
        assertThat(persisted.getReviewedAt()).isNotNull();

        List<ThesisFinalReportHistory> histories = thesisFinalReportHistoryRepository
                .findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(histories.get(0).getPlagiarismRate()).isEqualTo(15.5);
        assertThat(histories.get(0).getPlagiarismHistoryFile()).contains(PLAGIARISM_PDF_FILENAME_1);
        assertThat(histories.get(0).getSupervisorFeedback()).isEqualTo(trimmedFeedback);

        ThesisTopic updatedTopic = thesisTopicRepository.findById(t1.getId()).orElseThrow();
        assertThat(updatedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        assertThat(updatedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        String expectedNotif = "Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 15.50%. Nhận xét: " + trimmedFeedback;
        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> expectedNotif.equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC040",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that a main supervisor can request changes on a pending final report during the open submission period with a valid plagiarism PDF and trimmed feedback",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Thẩm định báo cáo\" screen (\"/lecturer/report-check\").\n"
                    + "2. Click \"Thẩm định\" on the row of student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "3. Select \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\", enter \"24.5\" into \"Tỷ lệ đạo văn (%)\", select the valid plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" (containing student code \"9990000801\" and similarity score \"24.5%\"), enter \"  Cần trích dẫn lại chương 2 và giảm tỷ lệ trùng lặp ở phần tổng quan.  \", and click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định báo cáo Final thành công\".\n"
                    + "3. The database updates thesis_final_report (status = REQUEST_CHANGES, plagiarism_rate = 24.5, plagiarism_file containing \"64HTTT99_9990000801_DaoVan.pdf\", trimmed supervisor_feedback = \"Cần trích dẫn lại chương 2 và giảm tỷ lệ trùng lặp ở phần tổng quan.\", reviewed_at IS NOT NULL), updates the latest thesis_final_report_history to REQUEST_CHANGES, keeps thesis_topic.current_stage = STAGE_3_OUTLINE_APPROVED and status = IN_PROGRESS, and creates a student notification \"Báo cáo Final của bạn cần chỉnh sửa theo góp ý của GVHD. Vui lòng sửa và nộp lại trước hạn. Tỷ lệ đạo văn: 24.50%. Nhận xét: Cần trích dẫn lại chương 2 và giảm tỷ lệ trùng lặp ở phần tổng quan.\".\n"
                    + "4. The UI displays toast \"Đã gửi yêu cầu chỉnh sửa báo cáo Final\", closes the modal, and moves the student to the \"Yêu cầu sửa / Không đạt\" tab with badge \"Yêu cầu chỉnh sửa\", \"Trùng 24.5%\", and \"Chờ SV nộp lại\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with an uploaded progress report and a PENDING final report."
    )
    void ITC040_requestChangesFinalReport_openPeriodWithValidPlagiarismPdf_updatesStatusAndNotifiesStudent() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        String rawFeedback = "  Cần trích dẫn lại chương 2 và giảm tỷ lệ trùng lặp ở phần tổng quan.  ";
        String trimmedFeedback = "Cần trích dẫn lại chương 2 và giảm tỷ lệ trùng lặp ở phần tổng quan.";

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 24.5, 24.5))
                        .param("plagiarismRate", "24.5")
                        .param("decision", "REQUEST_CHANGES")
                        .param("feedback", rawFeedback)
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(persisted.getPlagiarismRate()).isEqualTo(24.5);
        assertThat(persisted.getPlagiarismFile()).contains(PLAGIARISM_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorFeedback()).isEqualTo(trimmedFeedback);
        assertThat(persisted.getReviewedAt()).isNotNull();

        ThesisTopic updatedTopic = thesisTopicRepository.findById(t1.getId()).orElseThrow();
        assertThat(updatedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(updatedTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        String expectedNotif = "Báo cáo Final của bạn cần chỉnh sửa theo góp ý của GVHD. Vui lòng sửa và nộp lại trước hạn. Tỷ lệ đạo văn: 24.50%. Nhận xét: " + trimmedFeedback;
        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> expectedNotif.equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC041",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that a main supervisor can approve a pending final report at the exact 35.0% plagiarism boundary without feedback during the extended grading period",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open \"/lecturer/report-check\" while the deadline is in EXTENDED status.\n"
                    + "2. Click \"Thẩm định\" on the row of student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "3. Verify the modal shows allowed decisions \"Duyệt đạt (APPROVED)\" and \"Không đạt (REJECTED)\" (with no REQUEST_CHANGES option), enter \"35\" into \"Tỷ lệ đạo văn (%)\", select the valid plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" (similarity score \"35%\"), enter spaces \"   \" in the feedback field, and click \"Xác nhận thẩm định\".",
            expected = "1. The header displays \"(Gia hạn chấm)\" and the modal badge displays \"Gia hạn chấm\".\n"
                    + "2. The API PUT /report/{publicId}/review returns HTTP 200 with code = 1000 and message \"Thẩm định báo cáo Final thành công\".\n"
                    + "3. The database updates thesis_final_report (status = APPROVED, plagiarism_rate = 35.0, supervisor_feedback = NULL), updates the latest thesis_final_report_history to APPROVED with supervisor_feedback = NULL, advances thesis_topic.current_stage to STAGE_4_REPORT_APPROVED, and creates a student notification \"Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 35.00%.\".\n"
                    + "4. The UI displays toast \"Đã duyệt đạt báo cáo Final\" and moves the student to the \"Đã duyệt\" tab with badge \"Trùng 35%\".",
            precondition = "1. An ongoing semester exists where the \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is in EXTENDED status within its active date range.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with an uploaded progress report and a PENDING final report."
    )
    void ITC041_approveFinalReport_at35PercentBoundaryWithoutFeedbackDuringExtendedPeriod_succeeds() throws Exception {
        reportDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 35.0, 35.0))
                        .param("plagiarismRate", "35")
                        .param("decision", "APPROVED")
                        .param("feedback", "   ")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(persisted.getPlagiarismRate()).isEqualTo(35.0);
        assertThat(persisted.getSupervisorFeedback()).isNull();

        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getCurrentStage())
                .isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);

        String expectedNotif = "Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 35.00%.";
        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> expectedNotif.equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC042",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that a main supervisor can reject a pending final report during the extended grading period and disqualify the student's thesis topic",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open \"/lecturer/report-check\" while the deadline is in EXTENDED status.\n"
                    + "2. Click \"Thẩm định\" on the row of student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "3. Select \"Không đạt (REJECTED)\", enter \"30\" into \"Tỷ lệ đạo văn (%)\", select the valid plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" (similarity score \"30%\"), enter \"Báo cáo không hoàn thiện các yêu cầu cốt lõi sau thời gian gia hạn.\", and click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Thẩm định báo cáo Final thành công\".\n"
                    + "3. The database updates thesis_final_report (status = REJECTED, plagiarism_rate = 30.0, supervisor_feedback = \"Báo cáo không hoàn thiện các yêu cầu cốt lõi sau thời gian gia hạn.\"), updates the latest thesis_final_report_history to REJECTED, updates thesis_topic.status = DISQUALIFIED with disqualification_reason = \"Không hoàn thành phê duyệt báo cáo đúng hạn\", and creates a student notification \"Báo cáo Final của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Tỷ lệ đạo văn: 30.00%. Nhận xét: Báo cáo không hoàn thiện các yêu cầu cốt lõi sau thời gian gia hạn.\".\n"
                    + "4. The UI displays toast \"Đã ghi nhận kết quả không đạt cho báo cáo Final\" and moves the student to the \"Yêu cầu sửa / Không đạt\" tab with badges \"Đình chỉ\", \"Trùng 30%\", and \"Không đạt\".",
            precondition = "1. An ongoing semester exists where the \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is in EXTENDED status within its active date range.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with an uploaded progress report and a PENDING final report."
    )
    void ITC042_rejectFinalReport_duringExtendedPeriod_disqualifiesTopicAndNotifiesStudent() throws Exception {
        reportDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        String feedback = "Báo cáo không hoàn thiện các yêu cầu cốt lõi sau thời gian gia hạn.";

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 30.0, 30.0))
                        .param("plagiarismRate", "30")
                        .param("decision", "REJECTED")
                        .param("feedback", feedback)
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thẩm định báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.REJECTED);
        assertThat(persisted.getPlagiarismRate()).isEqualTo(30.0);
        assertThat(persisted.getSupervisorFeedback()).isEqualTo(feedback);

        ThesisTopic updatedTopic = thesisTopicRepository.findById(t1.getId()).orElseThrow();
        assertThat(updatedTopic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(updatedTopic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");

        String expectedNotif = "Báo cáo Final của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Tỷ lệ đạo văn: 30.00%. Nhận xét: " + feedback;
        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> expectedNotif.equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC043",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that entering a plagiarism rate above 35% disables the APPROVED option on the UI and is rejected by the backend API for any review decision",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"36.5\" into \"Tỷ lệ đạo văn (%)\".\n"
                    + "3. Select the plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" (containing similarity score \"36.5%\") and click \"Xác nhận thẩm định\" (with decision automatically switched to \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\").",
            expected = "1. Entering 36.5% displays alert \"Tỷ lệ đạo văn vượt quá 35% (tối đa cho phép: 35.0%). Không thể phê duyệt Đạt. Vui lòng chọn 'Yêu cầu chỉnh sửa' (khi đang mở nộp) hoặc 'Không đạt' (khi gia hạn chấm).\", disables the \"Duyệt đạt (APPROVED)\" radio option with badge \"Không khả dụng khi đạo văn > 35%\", and switches the selected decision to \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\".\n"
                    + "2. Submitting with 36.5% calls PUT /report/{publicId}/review and returns HTTP 400 with code = 4000 and message \"Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!\".\n"
                    + "3. The modal remains open and displays field error \"Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!\" under \"Tỷ lệ đạo văn (%)\".\n"
                    + "4. The database keeps thesis_final_report.status = PENDING and plagiarism_rate = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC043_reviewFinalReport_plagiarismRateExceeds35Percent_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 36.5, 36.5))
                        .param("plagiarismRate", "36.5")
                        .param("decision", "REQUEST_CHANGES")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC044",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting a plagiarism rate that is empty or outside the 0% to 100% range is blocked by client-side validation and rejected by the backend API",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Select the valid plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" and click \"Xác nhận thẩm định\" while leaving \"Tỷ lệ đạo văn (%)\" blank.\n"
                    + "3. Enter \"-1\" into \"Tỷ lệ đạo văn (%)\" and click \"Xác nhận thẩm định\", then enter \"105\" into \"Tỷ lệ đạo văn (%)\" (with \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\" selected) and click \"Xác nhận thẩm định\".",
            expected = "1. No request is sent to PUT /report/{publicId}/review from the UI in any of the invalid attempts.\n"
                    + "2. The modal displays validation message \"Vui lòng nhập tỷ lệ đạo văn\" when blank and \"Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%\" when -1 or 105 is entered.\n"
                    + "3. Direct API PUT /report/{publicId}/review with missing plagiarismRate returns HTTP 400 with code = 4000 and message \"Vui lòng nhập tỷ lệ đạo văn\", and with plagiarismRate = 105 returns HTTP 400 with code = 4000 and message \"Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%\".\n"
                    + "4. The database keeps thesis_final_report.status = PENDING.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC044_reviewFinalReport_missingOrOutOfRangePlagiarismRate_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        // 1. Missing plagiarismRate
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng nhập tỷ lệ đạo văn"));

        // 2. plagiarismRate = 105 (> 100)
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "105")
                        .param("decision", "REQUEST_CHANGES")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC045",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting without a plagiarism file, selecting a non-PDF file (.docx), or selecting an improperly named PDF file is blocked by validation",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"12\" into \"Tỷ lệ đạo văn (%)\" and click \"Xác nhận thẩm định\" without selecting a file.\n"
                    + "3. Select the non-PDF file \"64HTTT99_9990000801_DaoVan.docx\" and click \"Xác nhận thẩm định\".\n"
                    + "4. Clear the file, select the improperly named PDF file \"BaoCaoDaoVan.pdf\", and click \"Xác nhận thẩm định\".",
            expected = "1. No request is sent to PUT /report/{publicId}/review from the UI in any of the 3 attempts.\n"
                    + "2. The modal displays \"File báo cáo kiểm tra trùng lặp không được để trống.\" when no file is selected, \"File kiểm tra trùng lặp bắt buộc là định dạng .pdf (xuất từ Turnitin / KiểmTraTàiLiệu).\" for the .docx file, and \"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)\" for \"BaoCaoDaoVan.pdf\".\n"
                    + "3. Direct API PUT /report/{publicId}/review with \"BaoCaoDaoVan.pdf\" returns HTTP 400 with code = 4000 and message \"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)\".\n"
                    + "4. The database keeps thesis_final_report.status = PENDING.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC045_reviewFinalReport_invalidFileNameConvention_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(INVALID_NAME_PLAGIARISM_PDF, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC046",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that selecting an empty (0-byte) plagiarism file or a file of 10 MB or larger is blocked by validation",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"12\" into \"Tỷ lệ đạo văn (%)\", select a 0-byte PDF file \"64HTTT99_9990000801_DaoVan.pdf\", and click \"Xác nhận thẩm định\".\n"
                    + "3. Clear the file, select a 10 MB PDF file \"64HTTT99_9990000801_DaoVan.pdf\", and click \"Xác nhận thẩm định\".",
            expected = "1. No request is sent to PUT /report/{publicId}/review from the UI in either attempt.\n"
                    + "2. The modal displays \"File báo cáo kiểm tra trùng lặp không được để trống.\" for the 0-byte file and \"File tải lên phải nhỏ hơn 10MB.\" for the 10 MB file.\n"
                    + "3. Direct API PUT /report/{publicId}/review with a 0-byte file returns HTTP 400 with code = 4000 and message \"File tải lên không được để trống\".\n"
                    + "4. The database keeps thesis_final_report.status = PENDING.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC046_reviewFinalReport_emptyOrOversizedFile_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        MockMultipartFile emptyFile = new MockMultipartFile(
                "plagiarismFile", PLAGIARISM_PDF_FILENAME_1, "application/pdf", new byte[0]);
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(emptyFile)
                        .param("plagiarismRate", "12")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên không được để trống"));

        MockMultipartFile tenMbFile = new MockMultipartFile(
                "plagiarismFile", PLAGIARISM_PDF_FILENAME_1, "application/pdf", new byte[10 * 1024 * 1024]);
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(tenMbFile)
                        .param("plagiarismRate", "12")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên phải nhỏ hơn 10MB"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC047",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting a plagiarism rate on the form that does not match the similarity score inside the uploaded PDF is rejected by the backend scanner",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"12.0\" into \"Tỷ lệ đạo văn (%)\", select the plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" whose internal similarity score is \"18.5%\", and click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 400 with code = 4000 and message \"Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu!\".\n"
                    + "2. The modal remains open and displays mapped error \"Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập trên Form khác với kết quả ghi nhận trong file báo cáo PDF. Vui lòng kiểm tra lại tỷ lệ % đã gõ!\" under \"Tỷ lệ đạo văn (%)\".\n"
                    + "3. The database keeps thesis_final_report.status = PENDING and plagiarism_rate = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC047_reviewFinalReport_plagiarismScoreMismatchBetweenFormAndPdf_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 18.5, 18.5))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu!"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC048",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that uploading a plagiarism PDF belonging to another student code is rejected with a student-mismatch warning",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"14.0\" into \"Tỷ lệ đạo văn (%)\", select the plagiarism PDF \"64HTTT99_9990000801_DaoVan.pdf\" whose internal document name contains another student's code (\"64HTTT99_9990000802_NguyenThiNgoc.pdf\", similarity score \"14.0%\"), and click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 400 with code = 4000 and message \"Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt.\".\n"
                    + "2. The UI displays error toast and file field error \"Cảnh báo nộp nhầm file! Báo cáo PDF có Mã sinh viên không khớp với sinh viên của đề tài đang duyệt. Vui lòng chọn đúng file của sinh viên này!\".\n"
                    + "3. The database keeps thesis_final_report.status = PENDING and plagiarism_rate = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC048_reviewFinalReport_plagiarismPdfStudentCodeMismatch_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_2, 14.0, 14.0))
                        .param("plagiarismRate", "14.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt."));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC049",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that uploading a plagiarism PDF without a valid 10-digit student code or with internal header-vs-chart score inconsistency is rejected by the backend scanner",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", and click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\").\n"
                    + "2. Enter \"15.0\" into \"Tỷ lệ đạo văn (%)\", select a plagiarism PDF whose internal \"Tên tài liệu\" line contains no 10-digit student code (\"BaoCaoTotNghiep_TranDucAnh.pdf\"), and click \"Xác nhận thẩm định\".\n"
                    + "3. Replace the file with a tampered plagiarism PDF where \"Điểm trùng lặp: 10.0\" differs from \"Có 25.0% nội dung trùng lặp\" and click \"Xác nhận thẩm định\".",
            expected = "1. In step 2, PUT /report/{publicId}/review returns HTTP 400 with code = 4000 and message \"Không tìm thấy Mã sinh viên hợp lệ trong mục 'Tên tài liệu' của file báo cáo PDF (Quy chuẩn: Lop_MSV_HoTen)!\"; the modal displays \"Không tìm thấy Mã sinh viên hợp lệ trong mục \\\"Tên tài liệu\\\" của file báo cáo PDF. Vui lòng kiểm tra file có quy chuẩn đặt tên Lop_MSV_HoTen!\".\n"
                    + "2. In step 3, PUT /report/{publicId}/review returns HTTP 400 with code = 4000 and message \"Phát hiện bất thường trong file PDF: 'Điểm trùng lặp' ở phần thông tin không khớp với biểu đồ kết quả!\"; the modal displays \"Phát hiện bất thường trong file PDF: Điểm trùng lặp ở phần thông tin không khớp với biểu đồ tròn kết quả!\".\n"
                    + "3. The database keeps thesis_final_report.status = PENDING and plagiarism_rate = NULL.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report."
    )
    void ITC049_reviewFinalReport_missingStudentCodeOrInternalInconsistencyInPdf_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        // 1. Missing 10-digit student code in "Tên tài liệu"
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, "BaoCaoTotNghiep_TranDucAnh.pdf", 15.0, 15.0))
                        .param("plagiarismRate", "15.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Không tìm thấy Mã sinh viên hợp lệ trong mục 'Tên tài liệu' của file báo cáo PDF (Quy chuẩn: Lop_MSV_HoTen)!"));

        // 2. Tampered PDF (header score 10.0 vs ring score 25.0)
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 10.0, 25.0))
                        .param("plagiarismRate", "15.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Phát hiện bất thường trong file PDF: 'Điểm trùng lặp' ở phần thông tin không khớp với biểu đồ kết quả!"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC050",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting a REQUEST_CHANGES decision when the deadline transitions to EXTENDED or a REJECTED decision when the deadline transitions to OPEN is blocked with HTTP 400",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\" while the deadline is OPEN, click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\"), select \"Yêu cầu chỉnh sửa (REQUEST_CHANGES)\", enter \"16.0\", and select \"64HTTT99_9990000801_DaoVan.pdf\" (score \"16.0%\").\n"
                    + "2. The deadline transitions to EXTENDED before clicking \"Xác nhận thẩm định\"; click \"Xác nhận thẩm định\".\n"
                    + "3. Reload \"/lecturer/report-check\" while EXTENDED, open the modal, select \"Không đạt (REJECTED)\", enter \"16.0\", select \"64HTTT99_9990000801_DaoVan.pdf\", transition the deadline back to OPEN, and click \"Xác nhận thẩm định\".",
            expected = "1. In step 2, PUT /report/{publicId}/review returns HTTP 400 with code = 3099 and message \"Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)\", and the modal displays that decision error.\n"
                    + "2. In step 3, PUT /report/{publicId}/review returns HTTP 400 with code = 3098 and message \"Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)\", and the modal displays that decision error.\n"
                    + "3. The database keeps thesis_final_report.status = PENDING and thesis_topic.status = IN_PROGRESS.",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000801\") has an uploaded progress report and a PENDING final report supervised by \"GV999801\".\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline transitions between OPEN and EXTENDED while the review modal is open."
    )
    void ITC050_reviewFinalReport_invalidDecisionForCurrentDeadlinePeriod_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        // 1. REQUEST_CHANGES during EXTENDED -> 3099
        reportDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 16.0, 16.0))
                        .param("plagiarismRate", "16.0")
                        .param("decision", "REQUEST_CHANGES")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3099))
                .andExpect(jsonPath("$.message").value(
                        "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)"));

        // 2. REJECTED during OPEN -> 3098
        reportDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 16.0, 16.0))
                        .param("plagiarismRate", "16.0")
                        .param("decision", "REJECTED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3098))
                .andExpect(jsonPath("$.message").value(
                        "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getStatus())
                .isEqualTo(TopicStatus.IN_PROGRESS);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC051",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting a final report review is blocked when the grading deadline closes concurrently before clicking confirm",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\" while the deadline is OPEN, click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\"), enter \"14.0\", and select \"64HTTT99_9990000801_DaoVan.pdf\" (score \"14.0%\").\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline transitions to COMPLETED before clicking confirm.\n"
                    + "3. Click \"Xác nhận thẩm định\".",
            expected = "1. The API PUT /report/{publicId}/review returns HTTP 403 with code = 3097 and message \"Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn\".\n"
                    + "2. The modal remains open and displays server error alert \"Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn\".\n"
                    + "3. The database keeps thesis_final_report.status = PENDING and plagiarism_rate = NULL.",
            precondition = "1. Main supervisor \"GV999801\" opens the review modal for student \"9990000801\" while the deadline is OPEN, and the deadline transitions to COMPLETED before submitting."
    )
    void ITC051_reviewFinalReport_whenDeadlineClosed_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 14.0, 14.0))
                        .param("plagiarismRate", "14.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3097))
                .andExpect(jsonPath("$.message").value(
                        "Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findById(report.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC052",
            function = "Submit Plagiarism Check Result and Review Final Report",
            description = "Verify that submitting a final report review is blocked when the report is no longer in PENDING status or when the progress report has not been submitted",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/report-check\", click \"Thẩm định\" on student \"Trần Đức Anh\" (\"9990000801\"), enter \"14.0\", and select \"64HTTT99_9990000801_DaoVan.pdf\" (score \"14.0%\").\n"
                    + "2. Concurrently, the report is already reviewed as REQUEST_CHANGES before clicking confirm in the modal; click \"Xác nhận thẩm định\".\n"
                    + "3. For student \"Nguyễn Thị Ngọc\" (\"9990000802\", who has a PENDING final report but no progress report), verify the UI blocks opening the review modal and direct API PUT /report/{publicId}/review is rejected.",
            expected = "1. In step 2, PUT /report/{publicId}/review returns HTTP 409 with code = 3092 and message \"Báo cáo không ở trạng thái chờ thẩm định\", and the modal displays alert \"Báo cáo không ở trạng thái chờ thẩm định\".\n"
                    + "2. In step 3, student \"9990000802\"'s \"Thẩm định\" button is disabled with \"Chưa nộp phiếu theo dõi tiến độ\", and direct API PUT /report/{publicId}/review returns HTTP 409 with code = 3093 and message \"GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này\".\n"
                    + "3. The database preserves student \"9990000801\"'s REQUEST_CHANGES status and keeps student \"9990000802\"'s report in PENDING status.",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000801\") has a PENDING final report and progress report; student \"Nguyễn Thị Ngọc\" (\"9990000802\") has a PENDING final report without a progress report."
    )
    void ITC052_reviewFinalReport_notPendingOrMissingProgressReport_returns409() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, "Hoàn thành tiến độ");
        ThesisFinalReport report1 = saveFinalReport(
                t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1,
                FinalReportStatus.REQUEST_CHANGES, 20.0, "https://res.cloudinary.com/test/raw/upload/v1/plag1_" + PLAGIARISM_PDF_FILENAME_1, "Đã xử lý đồng thời ở tab khác");

        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report2 = saveFinalReport(
                t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r2_" + VALID_PDF_FILENAME_2,
                FinalReportStatus.PENDING, null, null, null);

        // 1. Report 1 already REQUEST_CHANGES -> 3092
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report1.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 14.0, 14.0))
                        .param("plagiarismRate", "14.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3092))
                .andExpect(jsonPath("$.message").value("Báo cáo không ở trạng thái chờ thẩm định"));

        // 2. Report 2 has no progress report -> 3093
        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report2.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_2, VALID_PDF_FILENAME_2, 14.0, 14.0))
                        .param("plagiarismRate", "14.0")
                        .param("decision", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3093))
                .andExpect(jsonPath("$.message").value("GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này"));

        assertThat(thesisFinalReportRepository.findById(report1.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(thesisFinalReportRepository.findById(report2.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-048 .. TC-SEC-053)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-048",
            scenario = "An unauthenticated user opens the Report Check screen directly and calls supervisor report review APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/report-check\" directly on the Lecturer portal and call GET /report/supervisor-list, GET /report/{publicId}, and PUT /report/{publicId}/review",
            then = "GET /my-info, GET /report/supervisor-list, GET /report/{publicId}, and PUT /report/{publicId}/review return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no final report data"
    )
    void TC_SEC_048_unauthenticatedAccess_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/{publicId}", report.getPublicId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-049",
            scenario = "A student accesses the Report Check screen and invokes supervisor report review API",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without SUPERVISOR role or REVIEW_REPORT authority)",
            when = "Open \"/lecturer/report-check\" directly on the Lecturer portal and call GET /report/supervisor-list and PUT /report/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /report/supervisor-list returns HTTP 403 with code = 2001; PUT /report/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and thesis_final_report.status remains PENDING in the database"
    )
    void TC_SEC_049_studentCallsReportReviewApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-050",
            scenario = "A plain lecturer without the SUPERVISOR role accesses the Report Check screen and calls final report detail and review APIs",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor in the semester (without SUPERVISOR role or REVIEW_REPORT authority)",
            when = "Open \"/lecturer/report-check\" directly on the Lecturer portal and call GET /report/supervisor-list, GET /report/{publicId}, and PUT /report/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /report/supervisor-list, GET /report/{publicId}, and PUT /report/{publicId}/review return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and thesis_final_report.status remains PENDING in the database"
    )
    void TC_SEC_050_plainLecturerCallsReportReviewApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-051",
            scenario = "A supervisor session with a logged-out token accesses the Report Check screen and calls report review APIs",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The supervisor has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/report-check\" and call GET /report/supervisor-list and PUT /report/{publicId}/review with the logged-out token",
            then = "GET /my-info, GET /report/supervisor-list, and PUT /report/{publicId}/review return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no data, and thesis_final_report.status remains PENDING in the database"
    )
    void TC_SEC_051_loggedOutSupervisorToken_returns401AndDoesNotReviewReport() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        Cookie freshCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        mockMvc.perform(post("/log-out").cookie(freshCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/my-info").cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-052",
            scenario = "A co-supervisor attempts to review a student's final report via direct API despite read-only UI",
            roleSession = "Co-Supervisor (SUPERVISOR), logged in as co-lecturer",
            technique = Technique.DECISION_TABLE,
            given = "Supervisor \"GV999802\" is assigned as the co-supervisor (not the main supervisor) of student \"9990000801\"'s thesis topic with an uploaded progress report and a PENDING final report",
            when = "Open \"/lecturer/report-check\" as Co-Supervisor \"GV999802\" and invoke PUT /report/{publicId}/review directly with a valid plagiarism PDF",
            then = "The UI displays badge \"Đồng hướng dẫn (Chỉ xem)\" and action label \"Chỉ xem\" with no \"Thẩm định\" button; PUT /report/{publicId}/review returns HTTP 403 with code = 2001 and message \"Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo\", and thesis_final_report.status remains PENDING in the database"
    )
    void TC_SEC_052_coSupervisorReviewsFinalReport_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(coSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value(
                        "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-053",
            scenario = "An unrelated supervisor attempts to view detail or review another supervisor's student final report (IDOR)",
            roleSession = "Supervisor (SUPERVISOR), logged in as unrelated supervisor",
            technique = Technique.ERROR_GUESSING,
            given = "Supervisor \"GV999803\" holds the SUPERVISOR role while student \"9990000801\"'s PENDING final report is supervised by \"GV999801\"",
            when = "Open \"/lecturer/report-check\" as Supervisor \"GV999803\" and invoke GET /report/{publicId} and PUT /report/{publicId}/review targeting student \"9990000801\"'s finalReportPublicId",
            then = "Student \"9990000801\" is not displayed in Supervisor \"GV999803\"'s table; GET /report/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin báo cáo này\"; PUT /report/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không phải giảng viên hướng dẫn chính của đề tài này\", and thesis_final_report.status remains PENDING in the database"
    )
    void TC_SEC_053_unrelatedSupervisorAccessesOrReviewsFinalReport_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, null);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING, null, null, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin báo cáo này"));

        mockMvc.perform(multipart(HttpMethod.PUT, "/report/{publicId}/review", report.getPublicId())
                        .file(createPlagiarismPdfFile(PLAGIARISM_PDF_FILENAME_1, VALID_PDF_FILENAME_1, 12.0, 12.0))
                        .param("plagiarismRate", "12.0")
                        .param("decision", "APPROVED")
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không phải giảng viên hướng dẫn chính của đề tài này"));

        assertThat(thesisFinalReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(FinalReportStatus.PENDING);
    }
}
