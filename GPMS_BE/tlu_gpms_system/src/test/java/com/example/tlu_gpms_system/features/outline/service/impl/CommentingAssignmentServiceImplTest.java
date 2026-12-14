package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.mapper.CommentingLecturerMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class CommentingAssignmentServiceImplTest {

    // Khóa học kỳ truyền vào service (học kỳ được mock trả về từ SemesterService)
    private static final String SEMESTER_KEY = "sem-2025-1";

    @Mock SemesterService semesterService;
    @Mock AdvisorService advisorService;
    @Mock TeacherRepository teacherRepository;
    @Mock ThesisTopicRepository thesisTopicRepository;
    @Mock ThesisOutlineRepository thesisOutlineRepository;
    @Mock CommentingLecturerMapping commentingLecturerMapping;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock AccountRoleService accountRoleService;
    @Mock NotificationService notificationService;
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks CommentingAssignmentServiceImpl service;

    private Semester semester;
    private Teacher an;      // Nguyễn Văn An (id 1)
    private Teacher binh;    // Trần Thị Bình (id 2)
    private Teacher cuong;   // Lê Minh Cường (id 3)

    @BeforeEach
    void setUp() {
        semester = Semester.builder().id(10L).name("Học kỳ 1 năm học 2025-2026").build();
        an = teacher(1L, "Nguyễn Văn", "An", null);
        binh = teacher(2L, "Trần Thị", "Bình", null);
        cuong = teacher(3L, "Lê Minh", "Cường", null);
    }

    // ===================== helpers =====================

    private Teacher teacher(Long id, String first, String last, Major major) {
        Account account = Account.builder().id(100 + id).firstName(first).lastName(last).build();
        return Teacher.builder().id(id).account(account).major(major).build();
    }

    private Major major(Long id, String code) {
        return Major.builder().id(id).code(code).name("Ngành " + code).build();
    }

    private SemesterAdvisor advisor(Teacher t) {
        return SemesterAdvisor.builder().teacher(t).status(ActiveStatus.ACTIVE).build();
    }

    // Đề tài có sinh viên, GVHD, trạng thái IN_PROGRESS, giai đoạn STAGE_2_TOPIC_CONFIRMED, chưa có GVNX
    private ThesisTopic topic(Long id, Teacher supervisor) {
        return ThesisTopic.builder()
                .id(id)
                .student(Student.builder().id(500 + id).build())
                .lecturer(supervisor)
                .status(TopicStatus.IN_PROGRESS)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .build();
    }

    private ThesisTopic withReviewer(ThesisTopic topic, Teacher reviewer) {
        ThesisOutline outline = ThesisOutline.builder().thesisTopic(topic).reviewer(reviewer).build();
        topic.setOutline(outline);
        return topic;
    }

    private Tuple tuple(Long lecturerId, Long count) {
        Tuple tuple = org.mockito.Mockito.mock(Tuple.class);
        given(tuple.get("lecturerId", Long.class)).willReturn(lecturerId);
        given(tuple.get("topicCount", Long.class)).willReturn(count);
        return tuple;
    }

    // Mapper giả: dựng DTO GVNX đủ tên và số lượng để kiểm tra sắp xếp
    private void stubLecturerDto() {
        given(commentingLecturerMapping.toLecturerDto(any(Teacher.class), any(Long.class))).willAnswer(inv -> {
            Teacher t = inv.getArgument(0);
            return CommentingLecturerResponseDTO.builder()
                    .id(t.getId())
                    .fullName(t.getAccount().getFirstName() + " " + t.getAccount().getLastName())
                    .currentCommentingCount(inv.getArgument(1))
                    .build();
        });
    }

    // Mapper giả: DTO sinh viên mang theo id đề tài và id GVNX được chọn
    private void stubStudentDto() {
        given(commentingLecturerMapping.toStudentDto(any(ThesisTopic.class), any(Teacher.class))).willAnswer(inv -> {
            ThesisTopic t = inv.getArgument(0);
            Teacher c = inv.getArgument(1);
            return StudentAssignmentResponseDTO.builder().topicId(t.getId()).commentingLecturerId(c.getId()).build();
        });
    }

    private void stubSemester() {
        given(semesterService.resolveSemesterEntity(SEMESTER_KEY)).willReturn(semester);
    }

    private ManualAssignCommentingLecturerRequest manualRequest(Long lecturerId, UUID lecturerPublicId,
                                                               List<Long> ids, List<UUID> publicIds) {
        return ManualAssignCommentingLecturerRequest.builder()
                .commentingLecturerId(lecturerId)
                .commentingLecturerPublicId(lecturerPublicId)
                .studentOrTopicIds(ids)
                .publicIds(publicIds)
                .build();
    }

    private AutoAssignCommentingLecturerRequest autoRequest(String semesterId, String departmentId, Boolean preview) {
        return AutoAssignCommentingLecturerRequest.builder()
                .semesterId(semesterId).departmentId(departmentId).preview(preview).build();
    }

    private void assertAppError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }

    // ===================== getCommentingLecturersWithWorkload =====================

    // getCommentingLecturersWithWorkload(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCommentingLecturersWithWorkload", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are supervisors in the semester, each supervising students. Lecturer Trần Thị Bình already reviews 1 outline",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The list contains 2 lecturers. Lecturer Nguyễn Văn An (0 outlines under review) is listed before lecturer Trần Thị Bình (1 outline under review)")
    void UTC001_getCommentingLecturersWithWorkload_twoSupervisors_sortedByWorkload() {
        stubSemester();
        stubLecturerDto();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binh), advisor(an)));
        ThesisTopic t1 = withReviewer(topic(1L, an), binh);
        ThesisTopic t2 = topic(2L, binh);
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2));

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(0).getCurrentCommentingCount()).isEqualTo(0L);
        assertThat(result.get(1).getId()).isEqualTo(2L);
        assertThat(result.get(1).getCurrentCommentingCount()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getCommentingLecturersWithWorkload", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are supervisors with students. Lecturer Trần Thị Bình has 1 outline under review on the topic list, but the outline statistics show 3 outlines",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "Lecturer Trần Thị Bình is shown with 3 outlines under review (the larger figure is used) and is listed after lecturer Nguyễn Văn An (0 outlines)")
    void UTC002_getCommentingLecturersWithWorkload_statisticsLargerThanTopicList_useLargerCount() {
        stubSemester();
        stubLecturerDto();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L))
                .willReturn(List.of(withReviewer(topic(1L, an), binh), topic(2L, binh)));
        Tuple stats = tuple(2L, 3L);
        given(thesisOutlineRepository.countCommentingStudentsByLecturer(10L)).willReturn(List.of(stats));

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).extracting(CommentingLecturerResponseDTO::getId).containsExactly(1L, 2L);
        assertThat(result.get(1).getCurrentCommentingCount()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getCommentingLecturersWithWorkload", type = Type.BOUNDARY,
            precondition = "Lecturer Lê Minh Cường is only the co-supervisor of 1 student's topic and is a supervisor in the semester",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The list contains lecturer Lê Minh Cường with 0 outlines under review, because co-supervised students are counted as supervised students")
    void UTC003_getCommentingLecturersWithWorkload_coSupervisorOnly_included() {
        stubSemester();
        stubLecturerDto();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(cuong)));
        ThesisTopic t1 = topic(1L, an);
        t1.setCoLecturer(cuong);
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1));

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(3L);
        assertThat(result.get(0).getCurrentCommentingCount()).isEqualTo(0L);
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getCommentingLecturersWithWorkload", type = Type.BOUNDARY,
            precondition = "The semester has no supervisor assigned",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list is empty")
    void UTC004_getCommentingLecturersWithWorkload_noAdvisors_returnEmpty() {
        stubSemester();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of());

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository, never()).findAllWithAllDetailsBySemesterId(any());
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getCommentingLecturersWithWorkload", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An is a supervisor in the semester but supervises 0 students",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list is empty")
    void UTC005_getCommentingLecturersWithWorkload_supervisorWithoutStudents_excluded() {
        stubSemester();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of());

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getCommentingLecturersWithWorkload", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn An appears twice in the supervisor list of the semester and supervises 1 student",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The list contains lecturer Nguyễn Văn An only once")
    void UTC006_getCommentingLecturersWithWorkload_duplicateAdvisor_listedOnce() {
        stubSemester();
        stubLecturerDto();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(an)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(topic(1L, an)));

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getCommentingLecturersWithWorkload", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is a supervisor with 1 student. The outline statistics cannot be loaded",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The list still contains lecturer Nguyễn Văn An with 0 outlines under review, and no error is shown")
    void UTC007_getCommentingLecturersWithWorkload_statisticsFail_stillReturnList() {
        stubSemester();
        stubLecturerDto();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(topic(1L, an)));
        given(thesisOutlineRepository.countCommentingStudentsByLecturer(10L)).willThrow(new RuntimeException("db error"));

        List<CommentingLecturerResponseDTO> result = service.getCommentingLecturersWithWorkload(SEMESTER_KEY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCurrentCommentingCount()).isEqualTo(0L);
    }

    // ===================== getUnassignedStudents =====================

    // getUnassignedStudents(String semesterId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getUnassignedStudents", type = Type.NORMAL,
            precondition = "2 students in the semester do not have a commenting lecturer yet",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list contains the 2 students without a commenting lecturer")
    void UTC008_getUnassignedStudents_hasUnassigned_returnMappedList() {
        stubSemester();
        List<ThesisTopic> topics = List.of(topic(1L, an), topic(2L, binh));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(topics);
        List<StudentAssignmentResponseDTO> dtos = List.of(
                StudentAssignmentResponseDTO.builder().topicId(1L).build(),
                StudentAssignmentResponseDTO.builder().topicId(2L).build());
        given(commentingLecturerMapping.toListStudentDto(topics)).willReturn(dtos);

        List<StudentAssignmentResponseDTO> result = service.getUnassignedStudents(SEMESTER_KEY);

        assertThat(result).extracting(StudentAssignmentResponseDTO::getTopicId).containsExactly(1L, 2L);
    }

    // ===================== getAllStudents =====================

    // Bộ dữ liệu dùng chung: tA đã có GVNX; tB chưa có GVNX nhưng đủ điều kiện; tC chưa chốt tên; tD bị đình chỉ
    private ThesisTopic tA, tB, tC, tD;

    private void prepareAllStudentsData() {
        stubSemester();
        tA = withReviewer(topic(1L, an), binh);
        tA.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        tB = topic(2L, an);
        tC = topic(3L, an);
        tC.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        tD = topic(4L, an);
        tD.setStatus(TopicStatus.DISQUALIFIED);
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(tA, tB, tC, tD));
    }

    @SuppressWarnings("unchecked")
    private List<ThesisTopic> captureMappedTopics() {
        ArgumentCaptor<List<ThesisTopic>> captor = ArgumentCaptor.forClass(List.class);
        verify(commentingLecturerMapping).toListStudentDto(captor.capture());
        return captor.getValue();
    }

    // getAllStudents(String semesterId, String status)
    @Test
    @UnitTestCase(id = "UTC009", method = "getAllStudents", type = Type.NORMAL,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null",
            returns = "The list shows student 1 (has a commenting lecturer) and student 2 (eligible for assignment). Students 3 and 4 are hidden")
    void UTC009_getAllStudents_noStatus_showAssignedAndEligible() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, null);

        assertThat(captureMappedTopics()).containsExactly(tA, tB);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "getAllStudents", type = Type.NORMAL,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"all\"",
            returns = "The list shows student 1 and student 2 (no extra filtering by status)")
    void UTC010_getAllStudents_statusAll_noExtraFilter() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, "all");

        assertThat(captureMappedTopics()).containsExactly(tA, tB);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "getAllStudents", type = Type.NORMAL,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"unassigned\"",
            returns = "The list shows only student 2, who has no commenting lecturer yet")
    void UTC011_getAllStudents_statusUnassigned_onlyWithoutLecturer() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, "unassigned");

        assertThat(captureMappedTopics()).containsExactly(tB);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "getAllStudents", type = Type.NORMAL,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"ASSIGNED\"",
            returns = "The list shows only student 1, who already has a commenting lecturer")
    void UTC012_getAllStudents_statusAssigned_onlyWithLecturer() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, "ASSIGNED");

        assertThat(captureMappedTopics()).containsExactly(tA);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"   \"",
            returns = "A status containing only spaces is treated as empty: the list shows student 1 and student 2")
    void UTC013_getAllStudents_blankStatus_noExtraFilter() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, "   ");

        assertThat(captureMappedTopics()).containsExactly(tA, tB);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "The semester has 4 students: student 1 already has a commenting lecturer; student 2 is in progress with the topic name confirmed and has no commenting lecturer; student 3 has not had the topic name confirmed; student 4 is disqualified",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"XYZ\"",
            returns = "An unrecognized status is ignored: the list shows student 1 and student 2")
    void UTC014_getAllStudents_unknownStatus_noExtraFilter() {
        prepareAllStudentsData();

        service.getAllStudents(SEMESTER_KEY, "XYZ");

        assertThat(captureMappedTopics()).containsExactly(tA, tB);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "The semester has 1 student whose topic name has been confirmed exactly at the second stage, in progress, with no commenting lecturer",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null",
            returns = "The list shows that student (the confirmed-topic stage is the lowest eligible stage)")
    void UTC015_getAllStudents_exactlyConfirmedStage_eligible() {
        stubSemester();
        ThesisTopic t = topic(1L, an);
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t));

        service.getAllStudents(SEMESTER_KEY, null);

        assertThat(captureMappedTopics()).containsExactly(t);
    }

    // ===================== assignCommentingLecturerManual =====================

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC016_assignCommentingLecturerManual_nullRequest_throwAppException() {
        assertAppError(() -> service.assignCommentingLecturerManual(null), ErrorCode.INVALID_REQUEST);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "No lecturer exists with the given identifier",
            input = "request = {commentingLecturerId: non-existent lecturer, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Không tìm thấy giảng viên nhận xét")
    void UTC017_assignCommentingLecturerManual_lecturerIdNotFound_throwAppException() {
        given(teacherRepository.findById(99L)).willReturn(Optional.empty());

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(99L, null, List.of(1L), null)), ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "No lecturer exists with the given internal identifier or the given public identifier",
            input = "request = {commentingLecturerId: non-existent lecturer, commentingLecturerPublicId: non-existent lecturer, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Không tìm thấy giảng viên nhận xét")
    void UTC018_assignCommentingLecturerManual_lecturerIdAndPublicIdNotFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        given(teacherRepository.findById(99L)).willReturn(Optional.empty());
        given(teacherRepository.findByPublicId(publicId)).willReturn(Optional.empty());

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(99L, publicId, List.of(1L), null)), ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = {commentingLecturerId: null, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Không tìm thấy giảng viên nhận xét")
    void UTC019_assignCommentingLecturerManual_noLecturerIdentifier_throwAppException() {
        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(null, null, List.of(1L), null)), ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình exists",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [], publicIds: null}",
            exception = "Danh sách sinh viên hoặc đề tài không được để trống")
    void UTC020_assignCommentingLecturerManual_emptyStudentList_throwAppException() {
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(2L, null, List.of(), null)), ErrorCode.STUDENT_OR_TOPIC_LIST_EMPTY);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình exists. No topic or student matches the given identifiers",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [non-existent student], publicIds: null}",
            exception = "Danh sách sinh viên hoặc đề tài không được để trống")
    void UTC021_assignCommentingLecturerManual_noMatchingTopic_throwAppException() {
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(777L))).willReturn(List.of());
        given(thesisTopicRepository.findAllByStudentIdIn(List.of(777L))).willReturn(List.of());

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(2L, null, List.of(777L), null)), ErrorCode.STUDENT_OR_TOPIC_LIST_EMPTY);
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình exists. The topic of student 1 has been disqualified",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC022_assignCommentingLecturerManual_topicNotInProgress_throwAppException() {
        ThesisTopic t = topic(1L, an);
        t.setStatus(TopicStatus.DISQUALIFIED);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(2L, null, List.of(1L), null)), ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình exists. The topic of student 1 is in progress but has no stage recorded",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Chỉ phân công giảng viên nhận xét cho đề tài đã chốt tên (từ giai đoạn 2 trở lên)")
    void UTC023_assignCommentingLecturerManual_noStage_throwAppException() {
        ThesisTopic t = topic(1L, an);
        t.setCurrentStage(null);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(2L, null, List.of(1L), null)), ErrorCode.COMMENTING_TOPIC_NOT_CONFIRMED);
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình exists. The topic of student 1 is in progress and is still at the stage where the supervisor has just been assigned (topic name not confirmed)",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Chỉ phân công giảng viên nhận xét cho đề tài đã chốt tên (từ giai đoạn 2 trở lên)")
    void UTC024_assignCommentingLecturerManual_stageBelowConfirmed_throwAppException() {
        ThesisTopic t = topic(1L, an);
        t.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(2L, null, List.of(1L), null)), ErrorCode.COMMENTING_TOPIC_NOT_CONFIRMED);
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is the supervisor of the topic of student 1",
            input = "request = {commentingLecturerId: lecturer Nguyễn Văn An, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên")
    void UTC025_assignCommentingLecturerManual_sameAsSupervisor_throwAppException() {
        given(teacherRepository.findById(1L)).willReturn(Optional.of(an));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(topic(1L, an)));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(1L, null, List.of(1L), null)), ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Minh Cường is the co-supervisor of the topic of student 1",
            input = "request = {commentingLecturerId: lecturer Lê Minh Cường, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            exception = "Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên")
    void UTC026_assignCommentingLecturerManual_sameAsCoSupervisor_throwAppException() {
        ThesisTopic t = topic(1L, an);
        t.setCoLecturer(cuong);
        given(teacherRepository.findById(3L)).willReturn(Optional.of(cuong));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        assertAppError(() -> service.assignCommentingLecturerManual(
                manualRequest(3L, null, List.of(1L), null)), ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "Lecturer Trần Thị Bình exists. The topic of student 1 (supervisor Nguyễn Văn An, topic name confirmed) has no outline yet",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            returns = "A new outline is created for the topic of student 1 with lecturer Trần Thị Bình as the commenting lecturer, and lecturer Trần Thị Bình is given the commenting lecturer role")
    void UTC027_assignCommentingLecturerManual_topicWithoutOutline_createOutlineAndGrantRole() {
        ThesisTopic t = topic(1L, an);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));
        given(thesisTopicRepository.findById(1L)).willReturn(Optional.of(t));

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(1L), null));

        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getThesisTopic()).isSameAs(t);
        assertThat(saved.get(0).getReviewer()).isSameAs(binh);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "The public identifier of lecturer Trần Thị Bình exists. The topic of student 1 (topic name confirmed) is found by its public identifier",
            input = "request = {commentingLecturerId: null, commentingLecturerPublicId: lecturer Trần Thị Bình, studentOrTopicIds: null, publicIds: [topic of student 1]}",
            returns = "Lecturer Trần Thị Bình is found by public identifier and becomes the commenting lecturer of the topic of student 1")
    void UTC028_assignCommentingLecturerManual_byPublicIds_assigned() {
        UUID lecturerPublicId = UUID.randomUUID();
        UUID topicPublicId = UUID.randomUUID();
        ThesisTopic t = topic(1L, an);
        given(teacherRepository.findByPublicId(lecturerPublicId)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllByPublicIdIn(List.of(topicPublicId))).willReturn(List.of(t));
        given(thesisTopicRepository.findById(1L)).willReturn(Optional.of(t));

        service.assignCommentingLecturerManual(manualRequest(null, lecturerPublicId, null, List.of(topicPublicId)));

        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getReviewer()).isSameAs(binh);
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "Lecturer Trần Thị Bình exists. The given number is not a topic identifier but is the identifier of student 1, whose topic name is confirmed",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [student 1], publicIds: null}",
            returns = "The topic of student 1 is found through the student identifier and lecturer Trần Thị Bình becomes its commenting lecturer")
    void UTC029_assignCommentingLecturerManual_studentIdFallback_assigned() {
        ThesisTopic t = topic(1L, an);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(501L))).willReturn(List.of());
        given(thesisTopicRepository.findAllByStudentIdIn(List.of(501L))).willReturn(List.of(t));
        given(thesisTopicRepository.findById(1L)).willReturn(Optional.of(t));

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(501L), null));

        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getReviewer()).isSameAs(binh);
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "assignCommentingLecturerManual", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Thị Bình exists. The topic of student 1 is confirmed exactly at the second stage and in progress, with an existing outline without a commenting lecturer",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            returns = "The existing outline is updated with lecturer Trần Thị Bình as the commenting lecturer. No lecturer role is revoked")
    void UTC030_assignCommentingLecturerManual_existingOutlineNoReviewer_updated() {
        ThesisTopic t = withReviewer(topic(1L, an), null);
        ThesisOutline outline = t.getOutline();
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(1L), null));

        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).containsExactly(outline);
        assertThat(outline.getReviewer()).isSameAs(binh);
        verify(thesisTopicRepository, never()).findById(any());
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService, never()).revokeRole(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "The outline of student 1 is loaded separately (not attached to the topic) and has lecturer Lê Minh Cường as commenting lecturer. Lecturer Lê Minh Cường has no other outline under review in an ongoing semester",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            returns = "The outline is changed to lecturer Trần Thị Bình. Lecturer Trần Thị Bình is given the commenting lecturer role and lecturer Lê Minh Cường loses it")
    void UTC031_assignCommentingLecturerManual_replaceReviewerNoOtherOutline_revokeOldRole() {
        ThesisTopic t = topic(1L, an);
        ThesisOutline outline = ThesisOutline.builder().thesisTopic(t).reviewer(cuong).build();
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(List.of(1L))).willReturn(List.of(outline));
        given(thesisOutlineRepository.existsActiveByReviewerId(eq(3L), any(LocalDate.class))).willReturn(false);

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(1L), null));

        assertThat(outline.getReviewer()).isSameAs(binh);
        assertThat(captureSavedOutlines()).containsExactly(outline);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService).revokeRole(eq(103L), eq(Role.COMMENTING_LECTURER));
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "The topic of student 1 currently has lecturer Lê Minh Cường as commenting lecturer. Lecturer Lê Minh Cường still reviews another outline in an ongoing semester",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            returns = "The outline is changed to lecturer Trần Thị Bình. Lecturer Lê Minh Cường keeps the commenting lecturer role")
    void UTC032_assignCommentingLecturerManual_replaceReviewerStillHasOutline_keepOldRole() {
        ThesisTopic t = withReviewer(topic(1L, an), cuong);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));
        given(thesisOutlineRepository.existsActiveByReviewerId(eq(3L), any(LocalDate.class))).willReturn(true);

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(1L), null));

        assertThat(t.getOutline().getReviewer()).isSameAs(binh);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService, never()).revokeRole(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "assignCommentingLecturerManual", type = Type.BOUNDARY,
            precondition = "The topic of student 1 already has lecturer Trần Thị Bình as commenting lecturer",
            input = "request = {commentingLecturerId: lecturer Trần Thị Bình, commentingLecturerPublicId: null, studentOrTopicIds: [topic of student 1], publicIds: null}",
            returns = "The outline keeps lecturer Trần Thị Bình as the commenting lecturer and no lecturer loses the commenting lecturer role")
    void UTC033_assignCommentingLecturerManual_sameReviewer_noRoleRevoked() {
        ThesisTopic t = withReviewer(topic(1L, an), binh);
        given(teacherRepository.findById(2L)).willReturn(Optional.of(binh));
        given(thesisTopicRepository.findAllById(List.of(1L))).willReturn(List.of(t));

        service.assignCommentingLecturerManual(manualRequest(2L, null, List.of(1L), null));

        assertThat(t.getOutline().getReviewer()).isSameAs(binh);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService, never()).revokeRole(any(), any());
        verify(thesisOutlineRepository, never()).existsActiveByReviewerId(any(), any());
    }

    // ===================== distributeCommentingLecturersEqually =====================

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            input = "request = null",
            exception = "Mã học kỳ không được để trống")
    void UTC034_distribute_nullRequest_throwAppException() {
        assertAppError(() -> service.distributeCommentingLecturersEqually(null), ErrorCode.SEMESTER_ID_REQUIRED);
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            input = "request = {semesterId: \"   \", departmentId: null, preview: false}",
            exception = "Mã học kỳ không được để trống")
    void UTC035_distribute_blankSemesterId_throwAppException() {
        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest("   ", null, false)),
                ErrorCode.SEMESTER_ID_REQUIRED);
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "The semester has no supervisor assigned",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            exception = "Không có giảng viên nhận xét hợp lệ để phân công")
    void UTC036_distribute_noAdvisors_throwAppException() {
        stubSemester();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of());

        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false)),
                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is a supervisor in the semester but supervises 0 students",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            exception = "Không có giảng viên nhận xét hợp lệ để phân công")
    void UTC037_distribute_advisorWithoutStudents_throwAppException() {
        stubSemester();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of());

        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false)),
                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Lecturer Nguyễn Văn An is the only eligible lecturer and is also the supervisor of a student who has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            exception = "Không có giảng viên nhận xét hợp lệ để phân công")
    void UTC038_distribute_onlyLecturerIsSupervisor_throwAppException() {
        stubSemester();
        ThesisTopic t1 = topic(1L, an);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false)),
                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are eligible, but every student has already been given a commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            exception = "Không còn sinh viên nào cần phân công giảng viên nhận xét")
    void UTC039_distribute_noUnassignedStudents_throwAppException() {
        stubSemester();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L))
                .willReturn(List.of(withReviewer(topic(1L, an), binh), withReviewer(topic(2L, binh), an)));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of());

        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false)),
                ErrorCode.NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE);
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are the only eligible lecturers. A student without a commenting lecturer is supervised by lecturer Nguyễn Văn An and co-supervised by lecturer Trần Thị Bình",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            exception = "Không có giảng viên nhận xét hợp lệ để phân công")
    void UTC040_distribute_noCandidateForTopic_throwAppException() {
        stubSemester();
        ThesisTopic t1 = topic(1L, an);
        t1.setCoLecturer(binh);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        assertAppError(() -> service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false)),
                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An, Trần Thị Bình and Lê Minh Cường each supervise students. Lecturer Lê Minh Cường already reviews 1 outline. 3 students supervised by Nguyễn Văn An have no commenting lecturer (students 1, 2, 3, in that order)",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: true}",
            returns = "The preview shows student 1 → Trần Thị Bình, student 2 → Trần Thị Bình, student 3 → Lê Minh Cường (lecturer with the fewest outlines first, lower ID on ties). Nothing is saved")
    void UTC041_distribute_preview_balanceWorkloadAndNotSave() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, an);
        ThesisTopic t3 = topic(3L, an);
        ThesisTopic t4 = topic(4L, binh);
        ThesisTopic t5 = withReviewer(topic(5L, cuong), cuong);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh), advisor(cuong)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3, t4, t5));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, true));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getTopicId).containsExactly(1L, 2L, 3L);
        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(2L, 2L, 3L);
        verify(thesisOutlineRepository, never()).saveAll(any());
        verify(accountRoleService, never()).grantRole(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Lecturers Trần Thị Bình and Lê Minh Cường are eligible. Lecturer Trần Thị Bình has 1 outline under review on the topic list while the outline statistics show 2. A student supervised by Nguyễn Văn An (not an eligible lecturer) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: true}",
            returns = "The student is assigned to lecturer Lê Minh Cường, who has fewer outlines (0) than lecturer Trần Thị Bình (2, the larger figure is used)")
    void UTC042_distribute_statisticsRaiseWorkload_chooseLessLoaded() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, binh);
        ThesisTopic t3 = withReviewer(topic(3L, cuong), binh);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binh), advisor(cuong)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));
        Tuple stats = tuple(2L, 2L);
        given(thesisOutlineRepository.countCommentingStudentsByLecturer(10L)).willReturn(List.of(stats));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, true));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCommentingLecturerId()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Lecturer Lê Minh Cường is the only eligible lecturer and supervises a student. A student supervised by Nguyễn Văn An (not an eligible lecturer) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: true}",
            returns = "The student is assigned to lecturer Lê Minh Cường (a single eligible lecturer is allowed when not in conflict)")
    void UTC043_distribute_singleLecturerNoConflict_assigned() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, cuong);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(cuong)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, true));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCommentingLecturerId()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "The head of the major is in charge of the major Kỹ thuật phần mềm. Lecturer Trần Thị Bình belongs to that major and has 1 outline under review; lecturer Lê Minh Cường belongs to another major and has none. Student 1 (supervised by Nguyễn Văn An) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: true}",
            returns = "The student is assigned to lecturer Trần Thị Bình, because lecturers inside the head of major's own major are preferred over workload")
    void UTC044_distribute_scopeMajorPreferred_chooseLecturerInScope() {
        stubSemester();
        stubStudentDto();
        Major se = major(10L, "SE");
        Major other = major(20L, "IS");
        Teacher binhSe = teacher(2L, "Trần Thị", "Bình", se);
        Teacher cuongOther = teacher(3L, "Lê Minh", "Cường", other);
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = withReviewer(topic(2L, binhSe), binhSe);
        ThesisTopic t3 = topic(3L, cuongOther);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binhSe), advisor(cuongOther)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(10L)));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, true));

        assertThat(result.get(0).getCommentingLecturerId()).isEqualTo(2L);
    }

    @Test
    @UnitTestCase(id = "UTC045", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Administrator performs the assignment (all majors). Lecturer Trần Thị Bình belongs to the major code \"SE\" and has no outline under review; lecturer Lê Minh Cường belongs to the major code \"IS\" and has 1 outline under review. Student 1 (supervised by Nguyễn Văn An) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: \" is \", preview: true}",
            returns = "The student is assigned to lecturer Lê Minh Cường, because the requested department \"IS\" (matched by major code, ignoring case and spaces) is preferred over workload")
    void UTC045_distribute_departmentFilterByCode_chooseLecturerInDepartment() {
        stubSemester();
        stubStudentDto();
        Teacher binhSe = teacher(2L, "Trần Thị", "Bình", major(10L, "SE"));
        Teacher cuongIs = teacher(3L, "Lê Minh", "Cường", major(20L, "IS"));
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, binhSe);
        ThesisTopic t3 = withReviewer(topic(3L, cuongIs), cuongIs);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binhSe), advisor(cuongIs)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, " is ", true));

        assertThat(result.get(0).getCommentingLecturerId()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Administrator performs the assignment (all majors). Student 1 studies in the major code \"IS\" and has no commenting lecturer. Lecturer Trần Thị Bình belongs to the major \"SE\" with no outline under review; lecturer Lê Minh Cường belongs to the major \"IS\" with 1 outline under review",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: \"all\", preview: true}",
            returns = "The student is assigned to lecturer Lê Minh Cường, who belongs to the same major as the student, even though lecturer Trần Thị Bình has fewer outlines")
    void UTC046_distribute_allDepartments_preferLecturerInStudentMajor() {
        stubSemester();
        stubStudentDto();
        Major is = major(20L, "IS");
        Teacher binhSe = teacher(2L, "Trần Thị", "Bình", major(10L, "SE"));
        Teacher cuongIs = teacher(3L, "Lê Minh", "Cường", is);
        ThesisTopic t1 = topic(1L, an);
        t1.getStudent().setMajor(is);
        ThesisTopic t2 = topic(2L, binhSe);
        ThesisTopic t3 = withReviewer(topic(3L, cuongIs), cuongIs);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binhSe), advisor(cuongIs)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, "all", true));

        assertThat(result.get(0).getCommentingLecturerId()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are eligible. Student 1 (supervised by Nguyễn Văn An) has no outline yet; student 2 (supervised by Trần Thị Bình) has an outline without a commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            returns = "Student 1 is assigned to Trần Thị Bình (a new outline is created) and student 2 is assigned to Nguyễn Văn An (existing outline updated). Both lecturers receive the commenting lecturer role. The returned list has 2 students")
    void UTC047_distribute_notPreview_saveOutlinesAndGrantRoles() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = withReviewer(topic(2L, binh), null);
        ThesisOutline existing = t2.getOutline();
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1, t2));
        given(thesisTopicRepository.findById(1L)).willReturn(Optional.of(t1));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(2L, 1L);
        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getThesisTopic()).isSameAs(t1);
        assertThat(saved.get(0).getReviewer()).isSameAs(binh);
        assertThat(saved.get(1)).isSameAs(existing);
        assertThat(existing.getReviewer()).isSameAs(an);
        verify(accountRoleService).grantRole(eq(101L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
    }

    @Test
    @UnitTestCase(id = "UTC048", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are eligible. Student 1 (supervised by Nguyễn Văn An) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: null}",
            returns = "A missing preview flag is treated as saving: the student is assigned to Trần Thị Bình and the assignment is saved")
    void UTC048_distribute_previewNull_treatedAsSave() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, binh);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));
        given(thesisTopicRepository.findById(1L)).willReturn(Optional.of(t1));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, null));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(2L);
        List<ThesisOutline> saved = captureSavedOutlines();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getReviewer()).isSameAs(binh);
    }

    // ===================== revokeExpiredCommentingLecturerRoles =====================

    // revokeExpiredCommentingLecturerRoles()
    @Test
    @UnitTestCase(id = "UTC049", method = "revokeExpiredCommentingLecturerRoles", type = Type.NORMAL,
            precondition = "2 lecturer accounts only have outlines under review in finished semesters",
            input = "N/A",
            returns = "The commenting lecturer role is revoked from both accounts and the number 2 is returned")
    void UTC049_revokeExpiredCommentingLecturerRoles_twoAccounts_revokeBoth() {
        given(thesisOutlineRepository.findAccountIdsToRevokeCommentingRole(any(LocalDate.class)))
                .willReturn(List.of(102L, 103L));

        int result = service.revokeExpiredCommentingLecturerRoles();

        assertThat(result).isEqualTo(2);
        verify(accountRoleService).revokeRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(accountRoleService).revokeRole(eq(103L), eq(Role.COMMENTING_LECTURER));
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "revokeExpiredCommentingLecturerRoles", type = Type.BOUNDARY,
            precondition = "No lecturer account has only outlines in finished semesters",
            input = "N/A",
            returns = "No role is revoked and the number 0 is returned")
    void UTC050_revokeExpiredCommentingLecturerRoles_noAccount_returnZero() {
        given(thesisOutlineRepository.findAccountIdsToRevokeCommentingRole(any(LocalDate.class)))
                .willReturn(List.of());

        int result = service.revokeExpiredCommentingLecturerRoles();

        assertThat(result).isEqualTo(0);
        verify(accountRoleService, never()).revokeRole(any(), any());
    }

    // Lấy danh sách outline được lưu qua saveAll
    @SuppressWarnings("unchecked")
    private List<ThesisOutline> captureSavedOutlines() {
        ArgumentCaptor<List<ThesisOutline>> captor = ArgumentCaptor.forClass(List.class);
        verify(thesisOutlineRepository).saveAll(captor.capture());
        return new ArrayList<>(captor.getValue());
    }

    // ===================== Bổ sung độ bao phủ =====================

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC051", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "The current user's major scope cannot be read and the outline statistics cannot be loaded. Lecturer Trần Thị Bình belongs to major 10 (SE) and has no outline under review; lecturer Lê Minh Cường belongs to major 20 (IS) and has 1 outline under review. Student 1 (supervised by Nguyễn Văn An) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: \"20\", preview: true}",
            returns = "Both errors are ignored (scope treated as all majors). The student is assigned to lecturer Lê Minh Cường, because the requested department is matched by the major identifier 20")
    void UTC051_distribute_departmentByMajorId_scopeAndStatisticsFail_chooseLecturerInDepartment() {
        stubSemester();
        stubStudentDto();
        Teacher binhSe = teacher(2L, "Trần Thị", "Bình", major(10L, "SE"));
        Teacher cuongIs = teacher(3L, "Lê Minh", "Cường", major(20L, "IS"));
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = topic(2L, binhSe);
        ThesisTopic t3 = withReviewer(topic(3L, cuongIs), cuongIs);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binhSe), advisor(cuongIs)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));
        given(thesisOutlineRepository.countCommentingStudentsByLecturer(10L)).willThrow(new RuntimeException("db down"));
        given(majorScopeResolver.current()).willThrow(new RuntimeException("no authentication"));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, "20", true));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(3L);
        verify(thesisOutlineRepository, never()).saveAll(any());
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC052", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Administrator performs the assignment (all majors). Lecturer Trần Thị Bình belongs to major SE and has 1 outline under review; lecturer Lê Minh Cường belongs to major IS and has no outline under review. Student 1 (supervised by Nguyễn Văn An) has no commenting lecturer",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: public identifier of major SE, preview: true}",
            returns = "The student is assigned to lecturer Trần Thị Bình, because the requested department is matched by the major public identifier, even though she has more outlines")
    void UTC052_distribute_departmentByMajorPublicId_chooseLecturerInDepartment() {
        stubSemester();
        stubStudentDto();
        Major se = major(10L, "SE");
        se.setPublicId(UUID.fromString("10101010-1010-1010-1010-101010101010"));
        Teacher binhSe = teacher(2L, "Trần Thị", "Bình", se);
        Teacher cuongIs = teacher(3L, "Lê Minh", "Cường", major(20L, "IS"));
        ThesisTopic t1 = topic(1L, an);
        ThesisTopic t2 = withReviewer(topic(2L, binhSe), binhSe);
        ThesisTopic t3 = topic(3L, cuongIs);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(binhSe), advisor(cuongIs)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t3));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        List<StudentAssignmentResponseDTO> result = service.distributeCommentingLecturersEqually(
                autoRequest(SEMESTER_KEY, "10101010-1010-1010-1010-101010101010", true));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(2L);
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC053", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are eligible (both supervise students). Students 1 and 2 (both supervised by Nguyễn Văn An) are waiting for redistribution; their outlines still record Lê Minh Cường as commenting lecturer. Lê Minh Cường has no other outline in an unfinished semester",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            returns = "Both outlines are reassigned to Trần Thị Bình and saved. Trần Thị Bình receives the commenting lecturer role once; the role of Lê Minh Cường is checked and revoked only once")
    void UTC053_distribute_replaceSameOldReviewerTwice_revokeOnce() {
        stubSemester();
        stubStudentDto();
        ThesisTopic t1 = withReviewer(topic(1L, an), cuong);
        ThesisTopic t2 = withReviewer(topic(2L, an), cuong);
        ThesisTopic t4 = topic(4L, binh);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t2, t4));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1, t2));

        List<StudentAssignmentResponseDTO> result =
                service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false));

        assertThat(result).extracting(StudentAssignmentResponseDTO::getCommentingLecturerId).containsExactly(2L, 2L);
        assertThat(captureSavedOutlines()).extracting(ThesisOutline::getReviewer).containsExactly(binh, binh);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(thesisOutlineRepository).existsActiveByReviewerId(eq(3L), any());
        verify(accountRoleService).revokeRole(eq(103L), eq(Role.COMMENTING_LECTURER));
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC054", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Lecturers Nguyễn Văn An and Trần Thị Bình are eligible (both supervise students). Student 1 (supervised by Nguyễn Văn An) is waiting for redistribution; the outline still records lecturer Lê Minh Cường, whose login account no longer exists",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, departmentId: null, preview: false}",
            returns = "The outline is reassigned to Trần Thị Bình and saved; Trần Thị Bình receives the commenting lecturer role. No role check or revoke is done for Lê Minh Cường because he has no account")
    void UTC054_distribute_replacedReviewerWithoutAccount_skipRevoke() {
        stubSemester();
        stubStudentDto();
        Teacher cuongNoAccount = Teacher.builder().id(3L).build();
        ThesisTopic t1 = withReviewer(topic(1L, an), cuongNoAccount);
        ThesisTopic t4 = topic(4L, binh);
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an), advisor(binh)));
        given(thesisTopicRepository.findAllWithAllDetailsBySemesterId(10L)).willReturn(List.of(t1, t4));
        given(thesisTopicRepository.findUnassignedTopicsBySemesterId(10L)).willReturn(List.of(t1));

        service.distributeCommentingLecturersEqually(autoRequest(SEMESTER_KEY, null, false));

        assertThat(t1.getOutline().getReviewer()).isSameAs(binh);
        verify(accountRoleService).grantRole(eq(102L), eq(Role.COMMENTING_LECTURER));
        verify(thesisOutlineRepository, never()).existsActiveByReviewerId(any(), any());
        verify(accountRoleService, never()).revokeRole(any(), any());
    }
}
