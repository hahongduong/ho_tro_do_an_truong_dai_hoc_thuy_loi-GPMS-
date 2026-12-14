package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.AssignAdvisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.AssignStudentRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ApproveRegistrationsRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ChangeCoSupervisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ChangeSupervisorRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.RejectRegistrationsRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.ToggleLockAssignmentRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorAssignmentWorkspaceResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.LecturerAssignmentItemResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.StudentAssignmentItemResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorAssignmentLock;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorAssignmentMapping;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorAssignmentLockRepository;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorAssignmentServiceImplTest {

    // Khóa học kỳ truyền vào service (học kỳ được mock trả về từ SemesterService)
    private static final String SEM = "sem-2025-1";

    // Chuỗi mô tả dùng chung trong annotation báo cáo
    private static final String PRE_OPEN = "The advisor list of Học kỳ 1 năm học 2025-2026 is not locked, the student registration period has ended and the head of major's assignment period is open";
    private static final String IN_SEM = "semesterIdStr = Học kỳ 1 năm học 2025-2026\n";
    private static final String IN_SEM_ONLY = "semesterIdStr = Học kỳ 1 năm học 2025-2026";
    private static final String PRE_STUDENTS = "Students Phạm Văn Hùng (2251172001) and Ngô Thị Lan (2251172002) study in the major Kỹ thuật phần mềm managed by the head of major";

    private static final String MSG_LOCKED = "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa";
    private static final String MSG_SCOPE = "Bạn không có quyền thao tác trên ngành này";
    private static final String MSG_NO_STUDENT = "Danh sách sinh viên không được để trống";
    private static final String MSG_NO_REG = "Danh sách đơn đăng ký không được để trống";
    private static final String MSG_REG_NOT_FOUND = "Không tìm thấy đơn đăng ký giáo viên hướng dẫn";
    private static final String MSG_STUDENT_NOT_IN_SEM = "Sinh viên không có trong học kỳ này";
    private static final String MSG_QUOTA_STATIC = "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ";

    private static final LocalDateTime T = LocalDateTime.of(2025, 9, 1, 8, 0);

    @Mock AdvisorRegistrationRepository advisorRegistrationRepository;
    @Mock ThesisTopicService thesisTopicService;
    @Mock AdvisorService advisorService;
    @Mock SemesterService semesterService;
    @Mock TeacherService teacherService;
    @Mock AuthenticationService authenticationService;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock AdvisorAssignmentMapping advisorAssignmentMapping;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock SemesterAdvisorRepository semesterAdvisorRepository;
    @Mock NotificationService notificationService;
    @Mock AdvisorAssignmentLockService advisorAssignmentLockService;
    @Mock AdvisorAssignmentLockRepository advisorAssignmentLockRepository;
    @Mock MajorRepository majorRepository;
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks AdvisorAssignmentServiceImpl service;

    private Semester semester;
    private Major se;
    private Major other;
    private MajorScope scope;
    private Teacher an;      // TS. Nguyễn Văn An
    private Teacher binh;    // ThS. Trần Thị Bình
    private Teacher cuong;   // PGS. Lê Minh Cường
    private Student s1;      // Phạm Văn Hùng
    private Student s2;      // Ngô Thị Lan

    @BeforeEach
    void setUp() {
        semester = Semester.builder().id(10L).name("Học kỳ 1 năm học 2025-2026")
                .academicYear("2025-2026").term("Học kỳ 1").build();
        se = Major.builder().id(1L).code("SE").name("Kỹ thuật phần mềm").build();
        other = Major.builder().id(2L).code("IS").name("Hệ thống thông tin").build();
        scope = MajorScope.of(Set.of(1L));
        an = teacher(1L, "Nguyễn Văn", "An", "GV001");
        binh = teacher(2L, "Trần Thị", "Bình", "GV002");
        cuong = teacher(3L, "Lê Minh", "Cường", "GV003");
        s1 = student(501L, "2251172001", "Phạm Văn", "Hùng", se);
        s2 = student(502L, "2251172002", "Ngô Thị", "Lan", se);
    }

    // ===================== helpers =====================

    private Teacher teacher(Long id, String first, String last, String code) {
        Account account = Account.builder().id(100 + id).firstName(first).lastName(last).build();
        return Teacher.builder().id(id).teacherCode(code).account(account).build();
    }

    private Student student(Long id, String code, String first, String last, Major major) {
        Account account = Account.builder().id(200 + id).firstName(first).lastName(last).build();
        return Student.builder().id(id).studentCode(code).major(major).account(account).build();
    }

    private ThesisTopic topic(Long id, Student student, Teacher lecturer) {
        return ThesisTopic.builder().id(id).student(student).lecturer(lecturer).semester(semester).build();
    }

    private AdvisorRegistration reg(Long id, Student student, Teacher lecturer, RegistrationStatus status) {
        return AdvisorRegistration.builder().id(id).student(student).lecturer(lecturer).semester(semester)
                .status(status).build();
    }

    private SemesterAdvisor advisor(Teacher t, Integer max, ActiveStatus status) {
        return SemesterAdvisor.builder().teacher(t).maxStudents(max).status(status).build();
    }

    private void stubSemester() {
        given(semesterService.resolveSemesterEntity(SEM)).willReturn(semester);
    }

    private void stubScope() {
        given(majorScopeResolver.current()).willReturn(scope);
    }

    // Kỳ không khóa, hạn đăng ký GVHD của sinh viên đã kết thúc, TBM đang trong thời hạn phân công
    private void stubPeriodOk() {
        given(deadlineCheckService.getDangKyGvhdDeadline(10L)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(LocalDateTime.now().minusDays(30))
                        .endDate(LocalDateTime.now().minusDays(1)).build()));
    }

    private void stubAll() {
        stubSemester();
        stubPeriodOk();
        stubScope();
    }

    // Ngành đã chốt danh sách phân công GVHD trong học kỳ (bảng advisor_assignment_lock)
    private AdvisorAssignmentLock lock(Major major, Account locker, LocalDateTime at) {
        return AdvisorAssignmentLock.builder().semester(semester).major(major).lockedBy(locker).lockedAt(at).build();
    }

    private void stubLocks(AdvisorAssignmentLock... locks) {
        given(advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(locks));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<AdvisorAssignmentLock> savedLocks() {
        ArgumentCaptor<Iterable> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(advisorAssignmentLockRepository).saveAll(captor.capture());
        List<AdvisorAssignmentLock> list = new ArrayList<>();
        captor.getValue().forEach(l -> list.add((AdvisorAssignmentLock) l));
        return list;
    }

    // Ngành của sinh viên đã chốt danh sách phân công -> mọi thao tác trên sinh viên này bị chặn
    private void stubMajorLocked(Major major) {
        doThrow(new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED))
                .when(advisorAssignmentLockService).requireNotLocked(10L, major);
    }

    private void stubTopics(ThesisTopic... topics) {
        given(thesisTopicService.getTopicsInSemesterWithDetails(10L)).willReturn(List.of(topics));
    }

    private void stubFullName(Teacher t, String name) {
        given(advisorAssignmentMapping.mapTeacherFullName(t)).willReturn(name);
    }

    private void assertAppError(Runnable action, ErrorCode expected, String message) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
        assertThatThrownBy(action::run).hasMessage(message);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<List<AdvisorRegistration>> savedRegBatches(int times) {
        ArgumentCaptor<Iterable> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(advisorRegistrationRepository, times(times)).saveAll(captor.capture());
        List<List<AdvisorRegistration>> batches = new ArrayList<>();
        for (Iterable batch : captor.getAllValues()) {
            List<AdvisorRegistration> list = new ArrayList<>();
            batch.forEach(r -> list.add((AdvisorRegistration) r));
            batches.add(list);
        }
        return batches;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<ThesisTopic> savedTopicBatch() {
        ArgumentCaptor<java.util.Collection> captor = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(thesisTopicService).saveAll(captor.capture());
        return new ArrayList<ThesisTopic>(captor.getValue());
    }

    private List<String> codes(List<LecturerAssignmentItemResponse> items) {
        return items.stream().map(LecturerAssignmentItemResponse::getTeacherCode).toList();
    }

    // Mapper giả: item sinh viên mang mã SV, trạng thái hiển thị và thời điểm phân công theo bảng cho trước
    private void stubStudentItems(Map<String, LocalDateTime> assignedAtByCode) {
        given(advisorAssignmentMapping.toStudentItem(any(ThesisTopic.class),
                nullable(AdvisorRegistration.class), anyString(), eq(scope))).willAnswer(inv -> {
            ThesisTopic t = inv.getArgument(0);
            String code = t.getStudent().getStudentCode();
            return StudentAssignmentItemResponse.builder()
                    .studentCode(code)
                    .status(inv.getArgument(2))
                    .assignedAt(assignedAtByCode.get(code))
                    .build();
        });
    }

    // Ba giảng viên với số suất khác nhau để kiểm tra bộ lọc
    private LecturerAssignmentItemResponse itemAn;
    private LecturerAssignmentItemResponse itemBinh;
    private LecturerAssignmentItemResponse itemCuong;

    private void prepareLecturers() {
        stubSemester();
        stubScope();
        given(teacherService.getAllActiveTeacherEntities()).willReturn(List.of(an, binh, cuong));
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(advisor(an, 5, ActiveStatus.ACTIVE)));
        given(advisorRegistrationRepository.countAssignedGroupedByLecturer(eq(10L), eq(List.of(
                RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(List.<Object[]>of(new Object[]{1L, 2L}));
        ThesisTopic coTopic = topic(1L, s1, binh);
        coTopic.setCoLecturer(an);
        stubTopics(coTopic);
        given(advisorService.resolveQuota(eq(binh), eq(semester), isNull())).willReturn(4);

        itemAn = LecturerAssignmentItemResponse.builder().teacherCode("GV001").fullName("TS. Nguyễn Văn An")
                .email("an@tlu.edu.vn").department("Bộ môn Kỹ thuật phần mềm").organization("Trường Đại học Thủy lợi")
                .majorId(1L).majorPublicId(UUID.fromString("11111111-1111-1111-1111-111111111111")).majorCode("SE")
                .majorName("Kỹ thuật phần mềm").category("INTERNAL").quota(5).assignedCount(3).build();
        itemBinh = LecturerAssignmentItemResponse.builder().teacherCode("GV002").fullName("ThS. Trần Thị Bình")
                .email("binh@tlu.edu.vn").department("Bộ môn Hệ thống thông tin").organization("Trường Đại học Thủy lợi")
                .majorId(2L).majorCode("IS").majorName("Hệ thống thông tin").category("DEPT_EXT")
                .quota(4).assignedCount(0).build();
        itemCuong = LecturerAssignmentItemResponse.builder().teacherCode("GV003").fullName("PGS. Lê Minh Cường")
                .email("cuong@vnu.edu.vn").organization("Đại học Quốc gia Hà Nội").category("UNIV_EXT")
                .quota(0).assignedCount(0).build();
        given(advisorAssignmentMapping.toLecturerItem(eq(an), eq(5), eq(3), eq(scope))).willReturn(itemAn);
        given(advisorAssignmentMapping.toLecturerItem(eq(binh), eq(4), eq(0), eq(scope))).willReturn(itemBinh);
        given(advisorAssignmentMapping.toLecturerItem(eq(cuong), eq(0), eq(0), eq(scope))).willReturn(itemCuong);
    }

    // ===================== getWorkspace =====================

    // getWorkspace(String semesterIdStr, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC001", method = "getWorkspace", type = Type.NORMAL,
            precondition = "The head of major manages the major Kỹ thuật phần mềm. Student 2251172001 has a supervisor approved by the head of major (assigned on 2025-09-01); student 2251172002 has a supervisor accepted by the lecturer only; student 2251172003 has no registration; student 2251172004 already has a supervisor on the topic (assigned on 2025-09-02)",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "The counts are: 1 received, 1 unassigned, 2 approved. The students are listed in the order 2251172002 (received), 2251172003 (unassigned), then the approved students from newest assignment to oldest: 2251172004, 2251172001. The semester is shown as not locked")
    void UTC001_getWorkspace_mixedStatuses_countAndSort() {
        stubSemester();
        stubScope();
        Student s3 = student(503L, "2251172003", "Đỗ Minh", "Quân", se);
        Student s4 = student(504L, "2251172004", "Vũ Hải", "Nam", se);
        ThesisTopic tp1 = topic(1L, s1, null);
        ThesisTopic tp2 = topic(2L, s2, null);
        ThesisTopic tp3 = topic(3L, s3, null);
        ThesisTopic tp4 = topic(4L, s4, binh);
        stubTopics(tp1, tp2, tp3, tp4);
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        AdvisorRegistration r2 = reg(2L, s2, an, RegistrationStatus.TEACHER_APPROVED);
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1, r2));
        Map<String, LocalDateTime> assigned = new HashMap<>();
        assigned.put("2251172001", T);
        assigned.put("2251172004", T.plusDays(1));
        stubStudentItems(assigned);

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getCounts().getReceived()).isEqualTo(1);
        assertThat(result.getCounts().getUnassigned()).isEqualTo(1);
        assertThat(result.getCounts().getApproved()).isEqualTo(2);
        assertThat(result.getStudents()).extracting(StudentAssignmentItemResponse::getStudentCode)
                .containsExactly("2251172002", "2251172003", "2251172004", "2251172001");
        assertThat(result.getStudents()).extracting(StudentAssignmentItemResponse::getStatus)
                .containsExactly("RECEIVED", "UNASSIGNED", "APPROVED", "APPROVED");
        assertThat(result.isLocked()).isFalse();
        assertThat(result.getLockedByName()).isNull();
        assertThat(result.getSemesterName()).isEqualTo("Học kỳ 1 năm học 2025-2026");
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getWorkspace", type = Type.NORMAL,
            precondition = "The advisor list of the major Kỹ thuật phần mềm (managed by the head of major) has been locked by Trần Thị Bình on 2025-09-01. The semester has no students",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "The semester is shown as locked on 2025-09-01 by \"Trần Thị Bình\". The student list and the lecturer list are empty")
    void UTC002_getWorkspace_lockedSemester_showLockInfo() {
        stubSemester();
        stubScope();
        Account locker = Account.builder().id(7L).firstName("Trần Thị").lastName("Bình").build();
        stubLocks(lock(se, locker, T));
        stubTopics();
        given(advisorAssignmentMapping.mapAccountName(locker)).willReturn("Trần Thị Bình");

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.isLocked()).isTrue();
        assertThat(result.getLockedAt()).isEqualTo(T);
        assertThat(result.getLockedByName()).isEqualTo("Trần Thị Bình");
        assertThat(result.getStudents()).isEmpty();
        assertThat(result.getLecturers()).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getWorkspace", type = Type.BOUNDARY,
            precondition = "The head of major manages the major Kỹ thuật phần mềm only. The semester has student 2251172001 of that major, a student of the major Hệ thống thông tin and a student without any major",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only student 2251172001 is listed (unassigned). The counts are: 0 received, 1 unassigned, 0 approved")
    void UTC003_getWorkspace_studentsOutsideScope_excluded() {
        stubSemester();
        stubScope();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        Student noMajor = student(506L, "2251172006", "Lý Thanh", "Hà", null);
        stubTopics(topic(1L, s1, null), topic(2L, outside, null), topic(3L, noMajor, null));
        stubStudentItems(new HashMap<>());

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getStudents()).extracting(StudentAssignmentItemResponse::getStudentCode)
                .containsExactly("2251172001");
        assertThat(result.getCounts().getReceived()).isEqualTo(0);
        assertThat(result.getCounts().getUnassigned()).isEqualTo(1);
        assertThat(result.getCounts().getApproved()).isEqualTo(0);
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getWorkspace", type = Type.BOUNDARY,
            precondition = "Student 2251172001 has two approved registrations: one approved by the head of major on 2025-09-01 and a newer one assigned by the head of major on 2025-09-02",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Student 2251172001 is shown as approved using the newest registration (assigned on 2025-09-02)")
    void UTC004_getWorkspace_twoApprovedRegistrations_useNewest() {
        stubSemester();
        stubScope();
        ThesisTopic tp1 = topic(1L, s1, null);
        stubTopics(tp1);
        AdvisorRegistration older = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        older.setProcessedAt(T);
        AdvisorRegistration newer = reg(2L, s1, binh, RegistrationStatus.ASSIGNED_BY_HOD);
        newer.setProcessedAt(T.plusDays(1));
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(older, newer));
        StudentAssignmentItemResponse expected = StudentAssignmentItemResponse.builder().studentCode("2251172001").build();
        given(advisorAssignmentMapping.toStudentItem(eq(tp1), eq(newer), eq("APPROVED"), eq(scope))).willReturn(expected);

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getStudents()).containsExactly(expected);
        assertThat(result.getCounts().getApproved()).isEqualTo(1);
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getWorkspace", type = Type.BOUNDARY,
            precondition = "Student 2251172001 has no supervisor. All the student's registrations were rejected, the latest one being the 7th registration",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Student 2251172001 is shown as unassigned together with the latest registration")
    void UTC005_getWorkspace_noSupervisor_showLatestRegistration() {
        stubSemester();
        stubScope();
        ThesisTopic tp1 = topic(1L, s1, null);
        stubTopics(tp1);
        AdvisorRegistration r3 = reg(3L, s1, an, RegistrationStatus.REJECTED);
        AdvisorRegistration r7 = reg(7L, s1, binh, RegistrationStatus.HOD_REJECTED);
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r7, r3));
        StudentAssignmentItemResponse expected = StudentAssignmentItemResponse.builder().studentCode("2251172001").build();
        given(advisorAssignmentMapping.toStudentItem(eq(tp1), eq(r7), eq("UNASSIGNED"), eq(scope))).willReturn(expected);

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getStudents()).containsExactly(expected);
        assertThat(result.getCounts().getUnassigned()).isEqualTo(1);
    }

    // ===================== getLecturers =====================

    // getLecturers(String semesterIdStr, String majorId, String unitType, String category, String keyword)
    private static final String PRE_LECTURERS = "Three lecturers exist: TS. Nguyễn Văn An (major Kỹ thuật phần mềm, code SE, internal to the university, supervisor with a limit of 5 students and 3 students already counted), ThS. Trần Thị Bình (major Hệ thống thông tin, code IS, internal to the university, default limit 4 students) and PGS. Lê Minh Cường (external university, no major, limit 0)";

    @Test
    @UnitTestCase(id = "UTC006", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "All 3 lecturers are returned: TS. Nguyễn Văn An (5 slots, 3 used), ThS. Trần Thị Bình (4 slots, 0 used) and PGS. Lê Minh Cường (0 slots, 0 used)")
    void UTC006_getLecturers_noFilter_returnAllWithQuota() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, null, null);

        assertThat(codes(result)).containsExactly("GV001", "GV002", "GV003");
        assertThat(result.get(0).getQuota()).isEqualTo(5);
        assertThat(result.get(0).getAssignedCount()).isEqualTo(3);
        assertThat(result.get(1).getQuota()).isEqualTo(4);
        assertThat(result.get(2).getQuota()).isEqualTo(0);
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = \"  NGUYỄN \"",
            returns = "Only TS. Nguyễn Văn An is returned (the keyword is trimmed and compared without case)")
    void UTC007_getLecturers_keywordByName_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, null, "  NGUYỄN ");

        assertThat(codes(result)).containsExactly("GV001");
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = \"vnu.edu\"",
            returns = "Only PGS. Lê Minh Cường is returned (the keyword matches the email)")
    void UTC008_getLecturers_keywordByEmail_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, null, "vnu.edu");

        assertThat(codes(result)).containsExactly("GV003");
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getLecturers", type = Type.ABNORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = \"Lê Văn Zzz\"",
            returns = "The returned list is empty")
    void UTC009_getLecturers_keywordNoMatch_returnEmpty() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, null, "Lê Văn Zzz");

        assertThat(result).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = \"all\"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "All 3 lecturers are returned (\"all\" means no filtering by major)")
    void UTC010_getLecturers_majorAll_returnAll() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, "all", null, null, null);

        assertThat(codes(result)).containsExactly("GV001", "GV002", "GV003");
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = \" is \"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only ThS. Trần Thị Bình is returned (the major code IS is matched without case)")
    void UTC011_getLecturers_majorByCode_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, " is ", null, null, null);

        assertThat(codes(result)).containsExactly("GV002");
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = \"1\"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only TS. Nguyễn Văn An is returned (the major is matched by its internal number)")
    void UTC012_getLecturers_majorById_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, "1", null, null, null);

        assertThat(codes(result)).containsExactly("GV001");
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = \"hệ thống thông tin\"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only ThS. Trần Thị Bình is returned (the major is matched by its name without case)")
    void UTC013_getLecturers_majorByName_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, "hệ thống thông tin", null, null, null);

        assertThat(codes(result)).containsExactly("GV002");
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = \"11111111-1111-1111-1111-111111111111\"\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only TS. Nguyễn Văn An is returned (the major is matched by its public identifier)")
    void UTC014_getLecturers_majorByPublicId_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, "11111111-1111-1111-1111-111111111111", null, null, null);

        assertThat(codes(result)).containsExactly("GV001");
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = \"INTERNAL\"\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "TS. Nguyễn Văn An and ThS. Trần Thị Bình are returned (lecturers of Trường Đại học Thủy lợi or with an @tlu.edu.vn email)")
    void UTC015_getLecturers_unitTypeInternal_returnInternalLecturers() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, "INTERNAL", null, null);

        assertThat(codes(result)).containsExactly("GV001", "GV002");
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = \"Ngoài trường\"\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Only PGS. Lê Minh Cường is returned (lecturer from outside the university)")
    void UTC016_getLecturers_unitTypeExternal_returnExternalLecturers() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, "Ngoài trường", null, null);

        assertThat(codes(result)).containsExactly("GV003");
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "getLecturers", type = Type.BOUNDARY,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = \"XYZ\"\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "All 3 lecturers are returned (an unrecognized unit type is ignored)")
    void UTC017_getLecturers_unitTypeUnknown_returnAll() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, "XYZ", null, null);

        assertThat(codes(result)).containsExactly("GV001", "GV002", "GV003");
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = \"Trong bộ môn\"\n" +
                    "keyword = null",
            returns = "Only TS. Nguyễn Văn An is returned (lecturer inside the head of major's own department)")
    void UTC018_getLecturers_categoryInternal_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, "Trong bộ môn", null);

        assertThat(codes(result)).containsExactly("GV001");
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = \"dept_ext\"\n" +
                    "keyword = null",
            returns = "Only ThS. Trần Thị Bình is returned (lecturer from another department of the university)")
    void UTC019_getLecturers_categoryDeptExt_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, "dept_ext", null);

        assertThat(codes(result)).containsExactly("GV002");
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "getLecturers", type = Type.NORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = \"external\"\n" +
                    "keyword = null",
            returns = "Only PGS. Lê Minh Cường is returned (lecturer from outside the university)")
    void UTC020_getLecturers_categoryUnivExt_returnMatching() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, "external", null);

        assertThat(codes(result)).containsExactly("GV003");
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "getLecturers", type = Type.ABNORMAL,
            precondition = PRE_LECTURERS,
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = \"Other\"\n" +
                    "keyword = null",
            returns = "The returned list is empty (no lecturer belongs to the category \"Other\")")
    void UTC021_getLecturers_categoryUnknown_returnEmpty() {
        prepareLecturers();

        List<LecturerAssignmentItemResponse> result = service.getLecturers(SEM, null, null, "Other", null);

        assertThat(result).isEmpty();
    }

    // ===================== approveRegistrations =====================

    // approveRegistrations(String semesterIdStr, ApproveRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "The advisor list of the major Kỹ thuật phần mềm in Học kỳ 1 năm học 2025-2026 has been locked. Student 2251172001 (Kỹ thuật phần mềm) has a registration accepted by the lecturer",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = MSG_LOCKED)
    void UTC022_approveRegistrations_locked_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));
        stubMajorLocked(se);

        assertAppError(() -> service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(id)).build()),
                ErrorCode.ASSIGNMENT_ALREADY_LOCKED, MSG_LOCKED);
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "The advisor list is not locked. The deadline for students to register supervisors has not been set for the semester",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Thời hạn 'Đăng kí giáo viên hướng dẫn' chưa được thiết lập cho học kỳ này")
    void UTC023_approveRegistrations_deadlineNotConfigured_throwAppException() {
        stubSemester();
        given(deadlineCheckService.getDangKyGvhdDeadline(10L)).willReturn(Optional.empty());

        assertAppError(() -> service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(UUID.randomUUID())).build()),
                ErrorCode.DEADLINE_NOT_CONFIGURED,
                "Thời hạn 'Đăng kí giáo viên hướng dẫn' chưa được thiết lập cho học kỳ này");
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "approveRegistrations", type = Type.BOUNDARY,
            precondition = "The advisor list is not locked. The deadline for students to register supervisors has started and has no end date yet",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "The registration period is still active")
    void UTC024_approveRegistrations_deadlineWithoutEndDate_throwAppException() {
        stubSemester();
        given(deadlineCheckService.getDangKyGvhdDeadline(10L)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(LocalDateTime.now().minusDays(5)).endDate(null).build()));

        assertThatThrownBy(() -> service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(UUID.randomUUID())).build()))
                .extracting("errorCode").isEqualTo(ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = "The advisor list is not locked. The student registration period for supervisors is still open",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Thời hạn đăng ký GVHD của sinh viên chưa kết thúc, không thể thực hiện thao tác này")
    void UTC025_approveRegistrations_registrationPeriodOpen_throwAppException() {
        stubSemester();
        stubPeriodOk();
        given(deadlineCheckService.isDangKyGvhdOpen(semester)).willReturn(true);

        assertAppError(() -> service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(UUID.randomUUID())).build()),
                ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE,
                "Thời hạn đăng ký GVHD của sinh viên chưa kết thúc, không thể thực hiện thao tác này");
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "approveRegistrations", type = Type.BOUNDARY,
            precondition = "The advisor list is not locked. The student registration period for supervisors ends tomorrow (not yet ended)",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Thời hạn đăng ký GVHD của sinh viên chưa kết thúc, không thể thực hiện thao tác này")
    void UTC026_approveRegistrations_endDateInFuture_throwAppException() {
        stubSemester();
        given(deadlineCheckService.getDangKyGvhdDeadline(10L)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(LocalDateTime.now().minusDays(30))
                        .endDate(LocalDateTime.now().plusDays(1)).build()));

        assertAppError(() -> service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(UUID.randomUUID())).build()),
                ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE,
                "Thời hạn đăng ký GVHD của sinh viên chưa kết thúc, không thể thực hiện thao tác này");
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN,
            input = IN_SEM +
                    "request = null",
            exception = MSG_NO_REG)
    void UTC027_approveRegistrations_nullRequest_throwAppException() {
        stubAll();

        assertAppError(() -> service.approveRegistrations(SEM, null), ErrorCode.REGISTRATION_LIST_EMPTY, MSG_NO_REG);
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN,
            input = IN_SEM +
                    "request = {registrationPublicIds: []}",
            exception = MSG_NO_REG)
    void UTC028_approveRegistrations_emptyList_throwAppException() {
        stubAll();

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of()).build()),
                ErrorCode.REGISTRATION_LIST_EMPTY, MSG_NO_REG);
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". No registration matches the given identifiers",
            input = IN_SEM +
                    "request = {registrationPublicIds: [non-existent registration]}",
            exception = MSG_REG_NOT_FOUND)
    void UTC029_approveRegistrations_registrationNotFound_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of());

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.REGISTRATION_NOT_FOUND, MSG_REG_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 belongs to another semester",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = MSG_REG_NOT_FOUND)
    void UTC030_approveRegistrations_registrationOfOtherSemester_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        r.setSemester(Semester.builder().id(99L).build());
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.REGISTRATION_NOT_FOUND, MSG_REG_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student Bùi An Khang of the major Hệ thống thông tin, which the head of major does not manage, has a registration accepted by the lecturer",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student Bùi An Khang]}",
            exception = MSG_SCOPE)
    void UTC031_approveRegistrations_studentOutsideScope_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, outside, an, RegistrationStatus.TEACHER_APPROVED)));

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.MAJOR_NOT_IN_SCOPE, MSG_SCOPE);
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 is still waiting for the lecturer's decision",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Đơn đăng ký của sinh viên 2251172001 đang ở trạng thái Chờ duyệt, chỉ đơn ở trạng thái 'GV đã chấp thuận' (TEACHER_APPROVED) mới được phép phê duyệt.")
    void UTC032_approveRegistrations_statusNotTeacherApproved_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.PENDING)));

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.REGISTRATION_STATUS_INVALID,
                "Đơn đăng ký của sinh viên 2251172001 đang ở trạng thái Chờ duyệt, chỉ đơn ở trạng thái 'GV đã chấp thuận' (TEACHER_APPROVED) mới được phép phê duyệt.");
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The accepted registration of student 2251172001 has no supervisor information",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Đơn đăng ký chưa có thông tin giảng viên hướng dẫn")
    void UTC033_approveRegistrations_noLecturer_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, s1, null, RegistrationStatus.TEACHER_APPROVED)));

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.ADVISOR_NOT_FOUND, "Đơn đăng ký chưa có thông tin giảng viên hướng dẫn");
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 is accepted by TS. Nguyễn Văn An, who is not on the supervisor list of the semester",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Giảng viên TS. Nguyễn Văn An chưa được phân công làm GVHD trong học kỳ này")
    void UTC034_approveRegistrations_lecturerNotAdvisor_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED)));
        stubTopics();
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 1L)).willReturn(Optional.empty());
        stubFullName(an, "TS. Nguyễn Văn An");

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER,
                "Giảng viên TS. Nguyễn Văn An chưa được phân công làm GVHD trong học kỳ này");
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "approveRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 2 students, 1 student officially assigned and 1 student as co-supervisor. The head of major approves 1 more registration for TS. Nguyễn Văn An",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Giảng viên TS. Nguyễn Văn An hiện đã có 2 SV được phân công chính thức. Phê duyệt thêm 1 đơn sẽ vượt quá chỉ tiêu tối đa (2 SV) trong học kỳ.")
    void UTC035_approveRegistrations_quotaExceeded_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED)));
        ThesisTopic coTopic = topic(9L, s2, binh);
        coTopic.setCoLecturer(an);
        stubTopics(coTopic);
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 1L))
                .willReturn(Optional.of(advisor(an, 2, ActiveStatus.ACTIVE)));
        given(advisorRegistrationRepository.countAssignedByLecturer(eq(10L), eq(1L),
                eq(List.of(RegistrationStatus.HOD_APPROVED, RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(1L);
        stubFullName(an, "TS. Nguyễn Văn An");

        assertAppError(() -> service.approveRegistrations(SEM,
                ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                "Giảng viên TS. Nguyễn Văn An hiện đã có 2 SV được phân công chính thức. Phê duyệt thêm 1 đơn sẽ vượt quá chỉ tiêu tối đa (2 SV) trong học kỳ.");
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "approveRegistrations", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 2 students and 1 student officially assigned. Student 2251172001 has no thesis topic record",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            returns = "The registration of student 2251172001 is approved by the head of major (the total reaches exactly the limit of 2 students). No topic is updated")
    void UTC036_approveRegistrations_exactQuota_approvedWithoutTopic() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));
        stubTopics();
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 1L))
                .willReturn(Optional.of(advisor(an, 2, ActiveStatus.ACTIVE)));
        given(advisorRegistrationRepository.countAssignedByLecturer(eq(10L), eq(1L),
                eq(List.of(RegistrationStatus.HOD_APPROVED, RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(1L);

        service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build());

        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);
        assertThat(r.getProcessedAt()).isNotNull();
        assertThat(savedRegBatches(1).get(0)).containsExactly(r);
        verify(thesisTopicService, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "approveRegistrations", type = Type.NORMAL,
            precondition = PRE_OPEN + ". " + PRE_STUDENTS + ". Both registrations are accepted by TS. Nguyễn Văn An, who has a limit of 5 students. Student 2251172001 also has another registration still waiting for a decision",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001, registration of student 2251172002]}",
            returns = "Both registrations become approved by the head of major. The topics of both students get TS. Nguyễn Văn An as supervisor and keep their current stage. The waiting registration of student 2251172001 is rejected")
    void UTC037_approveRegistrations_twoRegistrations_approveAndRejectPending() {
        stubAll();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        AdvisorRegistration r2 = reg(2L, s2, an, RegistrationStatus.TEACHER_APPROVED);
        AdvisorRegistration pending = reg(9L, s1, binh, RegistrationStatus.PENDING);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id1, id2))).willReturn(List.of(r1, r2));
        stubTopics();
        given(semesterAdvisorRepository.findBySemesterIdAndTeacherId(10L, 1L))
                .willReturn(Optional.of(advisor(an, 5, ActiveStatus.ACTIVE)));
        ThesisTopic tp1 = topic(1L, s1, null);
        ThesisTopic tp2 = topic(2L, s2, null);
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 502L)).willReturn(Optional.of(tp2));
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(r1, pending));
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 502L)).willReturn(List.of(r2));

        service.approveRegistrations(SEM, ApproveRegistrationsRequest.builder().registrationPublicIds(List.of(id1, id2)).build());

        assertThat(r1.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);
        assertThat(r2.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);
        assertThat(pending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(r1);
        assertThat(tp2.getLecturer()).isSameAs(an);
        assertThat(tp1.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        List<List<AdvisorRegistration>> batches = savedRegBatches(2);
        assertThat(batches.get(0)).containsExactly(r1, r2);
        assertThat(batches.get(1)).containsExactly(pending);
        assertThat(savedTopicBatch()).containsExactly(tp1, tp2);
    }

    // ===================== rejectRegistrations =====================

    // rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "rejectRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN,
            input = IN_SEM +
                    "request = {registrationPublicIds: []}",
            exception = MSG_NO_REG)
    void UTC038_rejectRegistrations_emptyList_throwAppException() {
        stubAll();

        assertAppError(() -> service.rejectRegistrations(SEM,
                RejectRegistrationsRequest.builder().registrationPublicIds(List.of()).build()),
                ErrorCode.REGISTRATION_LIST_EMPTY, MSG_NO_REG);
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "rejectRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". No registration matches the given identifiers",
            input = IN_SEM +
                    "request = {registrationPublicIds: [non-existent registration]}",
            exception = MSG_REG_NOT_FOUND)
    void UTC039_rejectRegistrations_registrationNotFound_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of());

        assertAppError(() -> service.rejectRegistrations(SEM,
                RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.REGISTRATION_NOT_FOUND, MSG_REG_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "rejectRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student Bùi An Khang of the major Hệ thống thông tin, which the head of major does not manage, has a registration",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student Bùi An Khang]}",
            exception = MSG_SCOPE)
    void UTC040_rejectRegistrations_studentOutsideScope_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id)))
                .willReturn(List.of(reg(1L, outside, an, RegistrationStatus.TEACHER_APPROVED)));

        assertAppError(() -> service.rejectRegistrations(SEM,
                RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.MAJOR_NOT_IN_SCOPE, MSG_SCOPE);
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "rejectRegistrations", type = Type.NORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 is accepted by TS. Nguyễn Văn An, who is already the supervisor on the student's topic",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            returns = "The registration becomes rejected by the head of major. The supervisor and the registration are removed from the topic of student 2251172001")
    void UTC041_rejectRegistrations_sameSupervisorOnTopic_rejectAndClearTopic() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        ThesisTopic tp1 = topic(1L, s1, an);
        tp1.setAdvisorRegistration(r);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));

        service.rejectRegistrations(SEM, RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build());

        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        assertThat(r.getProcessedAt()).isNotNull();
        assertThat(tp1.getLecturer()).isNull();
        assertThat(tp1.getAdvisorRegistration()).isNull();
        verify(thesisTopicService).save(tp1);
        assertThat(savedRegBatches(1).get(0)).containsExactly(r);
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "rejectRegistrations", type = Type.NORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 is accepted by TS. Nguyễn Văn An, but the topic of the student has a different supervisor, ThS. Trần Thị Bình",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            returns = "The registration becomes rejected by the head of major. The topic keeps ThS. Trần Thị Bình as supervisor")
    void UTC042_rejectRegistrations_differentSupervisorOnTopic_topicUnchanged() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        ThesisTopic tp1 = topic(1L, s1, binh);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));

        service.rejectRegistrations(SEM, RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build());

        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        assertThat(tp1.getLecturer()).isSameAs(binh);
        verify(thesisTopicService, never()).save(any());
    }

    // ===================== assignAdvisor =====================

    // assignAdvisor(String semesterIdStr, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN,
            input = IN_SEM +
                    "request = {studentPublicIds: [], teacherPublicId: TS. Nguyễn Văn An}",
            exception = MSG_NO_STUDENT)
    void UTC043_assignAdvisor_emptyStudentList_throwAppException() {
        stubAll();

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of()).teacherPublicId(UUID.randomUUID()).build()),
                ErrorCode.STUDENT_LIST_EMPTY, MSG_NO_STUDENT);
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 1 student and already has 1 student",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An}",
            exception = "Giảng viên TS. Nguyễn Văn An hiện đang nhận 1/1 SV, không thể nhận thêm 1 SV")
    void UTC044_assignAdvisor_quotaExceeded_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        given(advisorRegistrationRepository.countAssignedByLecturer(eq(10L), eq(1L), eq(List.of(
                RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(1L);
        stubTopics();
        stubFullName(an, "TS. Nguyễn Văn An");

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).build()),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED, "Giảng viên TS. Nguyễn Văn An hiện đang nhận 1/1 SV, không thể nhận thêm 1 SV");
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC045", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. The given student is not in the semester",
            input = IN_SEM +
                    "request = {studentPublicIds: [non-existent student], teacherPublicId: TS. Nguyễn Văn An}",
            exception = MSG_STUDENT_NOT_IN_SEM)
    void UTC045_assignAdvisor_studentNotInSemester_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics();

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(UUID.randomUUID())).teacherPublicId(teacherId).build()),
                ErrorCode.STUDENT_NOT_IN_SEMESTER, MSG_STUDENT_NOT_IN_SEM);
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student Bùi An Khang is in the major Hệ thống thông tin, which the head of major does not manage",
            input = IN_SEM +
                    "request = {studentPublicIds: [student Bùi An Khang], teacherPublicId: TS. Nguyễn Văn An}",
            exception = MSG_SCOPE)
    void UTC046_assignAdvisor_studentOutsideScope_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(5L, outside, null));

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(outside.getPublicId())).teacherPublicId(teacherId).build()),
                ErrorCode.MAJOR_NOT_IN_SCOPE, MSG_SCOPE);
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 already has a supervisor accepted by a lecturer",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An}",
            exception = "Sinh viên 2251172001 đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.")
    void UTC047_assignAdvisor_studentAlreadyHasAdvisor_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, null));
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L))
                .willReturn(List.of(reg(1L, s1, binh, RegistrationStatus.TEACHER_APPROVED)));

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).build()),
                ErrorCode.REGISTRATION_STATUS_INVALID,
                "Sinh viên 2251172001 đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.");
    }

    @Test
    @UnitTestCase(id = "UTC048", method = "assignAdvisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 has no registration but already has ThS. Trần Thị Bình as supervisor on the topic",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An}",
            exception = "Sinh viên 2251172001 đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.")
    void UTC048_assignAdvisor_topicAlreadyHasLecturer_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, binh));

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).build()),
                ErrorCode.REGISTRATION_STATUS_INVALID,
                "Sinh viên 2251172001 đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.");
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "assignAdvisor", type = Type.NORMAL,
            precondition = PRE_OPEN + ". " + PRE_STUDENTS + ". TS. Nguyễn Văn An has a limit of 2 students. Student 2251172001 has a waiting registration with the proposed topic \"Hệ thống quản lý thư viện\". Student 2251172002 has no registration and the topic \"Ứng dụng đặt vé\"",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001, student 2251172002], teacherPublicId: TS. Nguyễn Văn An}",
            returns = "The waiting registration of student 2251172001 is rejected. Two new registrations assigned by the head of major are created for TS. Nguyễn Văn An: topic \"Hệ thống quản lý thư viện\" for student 2251172001 and topic \"Ứng dụng đặt vé\" for student 2251172002 (the total reaches exactly the limit of 2 students)")
    void UTC049_assignAdvisor_twoStudents_createAssignedRegistrations() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 2, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, null);
        ThesisTopic tp2 = topic(2L, s2, null);
        tp2.setName("Ứng dụng đặt vé");
        stubTopics(tp1, tp2);
        AdvisorRegistration pending = reg(5L, s1, binh, RegistrationStatus.PENDING);
        pending.setTopicName("Hệ thống quản lý thư viện");
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(pending));

        service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId(), s2.getPublicId())).teacherPublicId(teacherId).build());

        assertThat(pending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        List<List<AdvisorRegistration>> batches = savedRegBatches(2);
        assertThat(batches.get(0)).containsExactly(pending);
        List<AdvisorRegistration> created = batches.get(1);
        assertThat(created).hasSize(2);
        assertThat(created).allSatisfy(r -> {
            assertThat(r.getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
            assertThat(r.getLecturer()).isSameAs(an);
        });
        assertThat(created.get(0).getStudent()).isSameAs(s1);
        assertThat(created.get(0).getTopicName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(created.get(1).getStudent()).isSameAs(s2);
        assertThat(created.get(1).getTopicName()).isEqualTo("Ứng dụng đặt vé");
        assertThat(tp1.getLecturer()).isNull();
    }

    // ===================== changeSupervisor =====================

    // changeSupervisor(String semesterIdStr, UUID studentPublicId, ChangeSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC050", method = "changeSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The given student is not in the semester",
            input = IN_SEM +
                    "studentPublicId = non-existent student\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            exception = MSG_STUDENT_NOT_IN_SEM)
    void UTC050_changeSupervisor_studentNotInSemester_throwAppException() {
        stubAll();
        UUID newId = UUID.randomUUID();
        stubTopics();

        assertAppError(() -> service.changeSupervisor(SEM, UUID.randomUUID(),
                ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build()),
                ErrorCode.STUDENT_NOT_IN_SEMESTER, MSG_STUDENT_NOT_IN_SEM);
        // Sinh viên không hợp lệ thì không thêm giảng viên vào danh sách GVHD của kỳ
        verify(advisorService, never()).ensureSemesterAdvisor(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "changeSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student Bùi An Khang is in the major Hệ thống thông tin, which the head of major does not manage",
            input = IN_SEM +
                    "studentPublicId = student Bùi An Khang\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            exception = MSG_SCOPE)
    void UTC051_changeSupervisor_studentOutsideScope_throwAppException() {
        stubAll();
        UUID newId = UUID.randomUUID();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        stubTopics(topic(5L, outside, null));

        assertAppError(() -> service.changeSupervisor(SEM, outside.getPublicId(),
                ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build()),
                ErrorCode.MAJOR_NOT_IN_SCOPE, MSG_SCOPE);
        verify(advisorService, never()).ensureSemesterAdvisor(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "changeSupervisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An is already the supervisor of student 2251172001 assigned by the head of major",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            returns = "Nothing changes: no registration is saved and the topic is not updated")
    void UTC052_changeSupervisor_sameLecturer_noChange() {
        stubAll();
        UUID newId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, newId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, an));
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.ASSIGNED_BY_HOD)));

        service.changeSupervisor(SEM, s1.getPublicId(), ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build());

        verify(advisorRegistrationRepository, never()).save(any());
        verify(thesisTopicService, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC053", method = "changeSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 is supervised by ThS. Trần Thị Bình. TS. Nguyễn Văn An has a limit of 1 student and already has 1 student",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            exception = "Giảng viên TS. Nguyễn Văn An đã đủ chỉ tiêu (1/1 SV), không thể nhận thêm")
    void UTC053_changeSupervisor_quotaFull_throwAppException() {
        stubAll();
        UUID newId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, newId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, binh));
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L))
                .willReturn(List.of(reg(1L, s1, binh, RegistrationStatus.ASSIGNED_BY_HOD)));
        given(advisorRegistrationRepository.countAssignedByLecturer(eq(10L), eq(1L), eq(List.of(
                RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(1L);
        stubFullName(an, "TS. Nguyễn Văn An");

        assertAppError(() -> service.changeSupervisor(SEM, s1.getPublicId(),
                ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build()),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED, "Giảng viên TS. Nguyễn Văn An đã đủ chỉ tiêu (1/1 SV), không thể nhận thêm");
        verify(advisorRegistrationRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "changeSupervisor", type = Type.NORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 was assigned to ThS. Trần Thị Bình by the head of major and has another registration still waiting. TS. Nguyễn Văn An has a limit of 3 students and 0 students",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            returns = "The existing assignment is changed directly to TS. Nguyễn Văn An (no new registration). The waiting registration is rejected. The topic of student 2251172001 now has TS. Nguyễn Văn An as supervisor")
    void UTC054_changeSupervisor_assignedByHod_overwriteRegistration() {
        stubAll();
        UUID newId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, newId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, binh);
        stubTopics(tp1);
        AdvisorRegistration current = reg(1L, s1, binh, RegistrationStatus.ASSIGNED_BY_HOD);
        AdvisorRegistration pending = reg(2L, s1, cuong, RegistrationStatus.PENDING);
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(current, pending));
        given(advisorRegistrationRepository.save(any(AdvisorRegistration.class))).willAnswer(inv -> inv.getArgument(0));

        service.changeSupervisor(SEM, s1.getPublicId(), ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build());

        assertThat(current.getLecturer()).isSameAs(an);
        assertThat(current.getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        assertThat(pending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(current);
        verify(advisorRegistrationRepository).save(current);
        verify(advisorRegistrationRepository).save(pending);
        verify(thesisTopicService).save(tp1);
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "changeSupervisor", type = Type.NORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 has a registration approved by the head of major for ThS. Trần Thị Bình. TS. Nguyễn Văn An has a limit of 3 students and 0 students",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            returns = "The old registration becomes rejected by the head of major. A new registration assigned by the head of major to TS. Nguyễn Văn An is created without a proposed topic name. The topic of student 2251172001 now has TS. Nguyễn Văn An as supervisor")
    void UTC055_changeSupervisor_hodApproved_rejectOldAndCreateNew() {
        stubAll();
        UUID newId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, newId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, binh);
        stubTopics(tp1);
        AdvisorRegistration current = reg(1L, s1, binh, RegistrationStatus.HOD_APPROVED);
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(current));
        given(advisorRegistrationRepository.save(any(AdvisorRegistration.class))).willAnswer(inv -> inv.getArgument(0));

        service.changeSupervisor(SEM, s1.getPublicId(), ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build());

        assertThat(current.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(advisorRegistrationRepository, times(2)).save(captor.capture());
        AdvisorRegistration created = captor.getAllValues().get(1);
        assertThat(created.getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        assertThat(created.getLecturer()).isSameAs(an);
        assertThat(created.getTopicName()).isNull();
        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(created);
        verify(thesisTopicService).save(tp1);
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "changeSupervisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". Student 2251172001 has no registration and no supervisor on the topic. TS. Nguyễn Văn An has a limit of 3 students and 0 students",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {newTeacherPublicId: TS. Nguyễn Văn An}",
            returns = "A new registration assigned by the head of major to TS. Nguyễn Văn An is created. The topic of student 2251172001 is not updated")
    void UTC056_changeSupervisor_noCurrentSupervisor_createRegistrationOnly() {
        stubAll();
        UUID newId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, newId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, null);
        stubTopics(tp1);
        given(advisorRegistrationRepository.save(any(AdvisorRegistration.class))).willAnswer(inv -> inv.getArgument(0));

        service.changeSupervisor(SEM, s1.getPublicId(), ChangeSupervisorRequest.builder().newTeacherPublicId(newId).build());

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(advisorRegistrationRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        assertThat(captor.getValue().getLecturer()).isSameAs(an);
        assertThat(tp1.getLecturer()).isNull();
        verify(thesisTopicService, never()).save(any());
    }

    // ===================== changeCoSupervisor =====================

    // changeCoSupervisor(String semesterIdStr, UUID studentPublicId, ChangeCoSupervisorRequest request)
    @Test
    @UnitTestCase(id = "UTC057", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The given student is not in the semester",
            input = IN_SEM +
                    "studentPublicId = non-existent student\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            exception = MSG_STUDENT_NOT_IN_SEM)
    void UTC057_changeCoSupervisor_studentNotInSemester_throwAppException() {
        stubAll();
        stubTopics();

        assertAppError(() -> service.changeCoSupervisor(SEM, UUID.randomUUID(),
                ChangeCoSupervisorRequest.builder().coTeacherPublicId(UUID.randomUUID()).build()),
                ErrorCode.STUDENT_NOT_IN_SEMESTER, MSG_STUDENT_NOT_IN_SEM);
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "changeCoSupervisor", type = Type.NORMAL,
            precondition = PRE_OPEN + ". The topic of student 2251172001 has ThS. Trần Thị Bình as co-supervisor",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: null}",
            returns = "The co-supervisor is removed from the topic of student 2251172001")
    void UTC058_changeCoSupervisor_nullCoTeacher_removeCoSupervisor() {
        stubAll();
        ThesisTopic tp1 = topic(1L, s1, an);
        tp1.setCoLecturer(binh);
        stubTopics(tp1);

        service.changeCoSupervisor(SEM, s1.getPublicId(), ChangeCoSupervisorRequest.builder().coTeacherPublicId(null).build());

        assertThat(tp1.getCoLecturer()).isNull();
        verify(thesisTopicService).save(tp1);
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 has no main supervisor",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            exception = "Sinh viên phải có giảng viên hướng dẫn chính trước khi phân công giảng viên phụ")
    void UTC059_changeCoSupervisor_noMainSupervisor_throwAppException() {
        stubAll();
        stubTopics(topic(1L, s1, null));

        assertAppError(() -> service.changeCoSupervisor(SEM, s1.getPublicId(),
                ChangeCoSupervisorRequest.builder().coTeacherPublicId(UUID.randomUUID()).build()),
                ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR,
                "Sinh viên phải có giảng viên hướng dẫn chính trước khi phân công giảng viên phụ");
    }

    @Test
    @UnitTestCase(id = "UTC060", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An is the main supervisor of student 2251172001",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: TS. Nguyễn Văn An}",
            exception = "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính")
    void UTC060_changeCoSupervisor_sameAsMain_throwAppException() {
        stubAll();
        UUID coId = UUID.randomUUID();
        stubTopics(topic(1L, s1, an));
        given(teacherService.getTeacherEntity(coId)).willReturn(an);

        assertAppError(() -> service.changeCoSupervisor(SEM, s1.getPublicId(),
                ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build()),
                ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN, "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính");
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "changeCoSupervisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". ThS. Trần Thị Bình is already the co-supervisor of student 2251172001",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            returns = "Nothing changes: the topic is not saved again")
    void UTC061_changeCoSupervisor_sameCoSupervisor_noChange() {
        stubAll();
        UUID coId = UUID.randomUUID();
        ThesisTopic tp1 = topic(1L, s1, an);
        tp1.setCoLecturer(binh);
        stubTopics(tp1);
        given(teacherService.getTeacherEntity(coId)).willReturn(binh);

        service.changeCoSupervisor(SEM, s1.getPublicId(), ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build());

        verify(thesisTopicService, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An supervises student 2251172001. ThS. Trần Thị Bình is on the supervisor list of the semester but is inactive",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            exception = "Giảng viên chưa được phân công làm GVHD trong học kỳ này")
    void UTC062_changeCoSupervisor_advisorInactive_throwAppException() {
        stubAll();
        UUID coId = UUID.randomUUID();
        stubTopics(topic(1L, s1, an));
        given(teacherService.getTeacherEntity(coId)).willReturn(binh);
        given(advisorService.ensureSemesterAdvisor(10L, coId)).willReturn(advisor(binh, 3, ActiveStatus.INACTIVE));

        assertAppError(() -> service.changeCoSupervisor(SEM, s1.getPublicId(),
                ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build()),
                ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER, "Giảng viên chưa được phân công làm GVHD trong học kỳ này");
    }

    @Test
    @UnitTestCase(id = "UTC063", method = "changeCoSupervisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An supervises student 2251172001. ThS. Trần Thị Bình has a limit of 1 student and already has 1 student",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            exception = "Giảng viên đồng hướng dẫn ThS. Trần Thị Bình đã đủ chỉ tiêu (1/1 SV), không thể nhận thêm")
    void UTC063_changeCoSupervisor_quotaFull_throwAppException() {
        stubAll();
        UUID coId = UUID.randomUUID();
        stubTopics(topic(1L, s1, an));
        given(teacherService.getTeacherEntity(coId)).willReturn(binh);
        given(advisorService.ensureSemesterAdvisor(10L, coId)).willReturn(advisor(binh, 1, ActiveStatus.ACTIVE));
        given(advisorRegistrationRepository.countAssignedByLecturer(eq(10L), eq(2L), eq(List.of(
                RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED,
                RegistrationStatus.ASSIGNED_BY_HOD)))).willReturn(1L);
        stubFullName(binh, "ThS. Trần Thị Bình");

        assertAppError(() -> service.changeCoSupervisor(SEM, s1.getPublicId(),
                ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build()),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                "Giảng viên đồng hướng dẫn ThS. Trần Thị Bình đã đủ chỉ tiêu (1/1 SV), không thể nhận thêm");
        verify(thesisTopicService, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC064", method = "changeCoSupervisor", type = Type.NORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An supervises student 2251172001. ThS. Trần Thị Bình is active with a limit of 3 students and 0 students",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            returns = "ThS. Trần Thị Bình becomes the co-supervisor of student 2251172001")
    void UTC064_changeCoSupervisor_valid_setCoSupervisor() {
        stubAll();
        UUID coId = UUID.randomUUID();
        ThesisTopic tp1 = topic(1L, s1, an);
        stubTopics(tp1);
        given(teacherService.getTeacherEntity(coId)).willReturn(binh);
        given(advisorService.ensureSemesterAdvisor(10L, coId)).willReturn(advisor(binh, 3, ActiveStatus.ACTIVE));

        service.changeCoSupervisor(SEM, s1.getPublicId(), ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build());

        assertThat(tp1.getCoLecturer()).isSameAs(binh);
        verify(thesisTopicService).save(tp1);
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "changeCoSupervisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". The topic of student 2251172001 has no supervisor yet but the student has a registration approved by the head of major for TS. Nguyễn Văn An. ThS. Trần Thị Bình is active with a limit of 3 students",
            input = IN_SEM +
                    "studentPublicId = student 2251172001\n" +
                    "request = {coTeacherPublicId: ThS. Trần Thị Bình}",
            returns = "ThS. Trần Thị Bình becomes the co-supervisor of student 2251172001 (the main supervisor is taken from the approved registration)")
    void UTC065_changeCoSupervisor_mainFromRegistration_setCoSupervisor() {
        stubAll();
        UUID coId = UUID.randomUUID();
        ThesisTopic tp1 = topic(1L, s1, null);
        stubTopics(tp1);
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.HOD_APPROVED)));
        given(teacherService.getTeacherEntity(coId)).willReturn(binh);
        given(advisorService.ensureSemesterAdvisor(10L, coId)).willReturn(advisor(binh, 3, ActiveStatus.ACTIVE));

        service.changeCoSupervisor(SEM, s1.getPublicId(), ChangeCoSupervisorRequest.builder().coTeacherPublicId(coId).build());

        assertThat(tp1.getCoLecturer()).isSameAs(binh);
        verify(thesisTopicService).save(tp1);
    }

    // ===================== toggleLockAssignment =====================

    private static final String PRE_PERIOD_ONLY = "The student registration period for supervisors has ended and the head of major's assignment period is open";

    // toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC066", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm has already been locked. " + PRE_PERIOD_ONLY,
            input = IN_SEM +
                    "request = {isLocked: true}",
            exception = MSG_LOCKED)
    void UTC066_toggleLockAssignment_alreadyLocked_throwAppException() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        stubLocks(lock(se, null, T));

        assertAppError(() -> service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build()),
                ErrorCode.ASSIGNMENT_ALREADY_LOCKED, MSG_LOCKED);
        verify(advisorAssignmentLockRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 still has a registration waiting for a decision",
            input = IN_SEM +
                    "request = {isLocked: true}",
            exception = "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách")
    void UTC067_toggleLockAssignment_pendingRegistration_throwAppException() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.PENDING)));

        assertAppError(() -> service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build()),
                ErrorCode.PENDING_REGISTRATIONS_REMAIN,
                "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách");
    }

    @Test
    @UnitTestCase(id = "UTC068", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". No student of the managed major is in the semester",
            input = IN_SEM +
                    "request = {isLocked: true}",
            exception = "Không có sinh viên nào thuộc ngành trong học kỳ này")
    void UTC068_toggleLockAssignment_noStudents_throwAppException() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        stubTopics();

        assertAppError(() -> service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build()),
                ErrorCode.STUDENT_LIST_EMPTY, "Không có sinh viên nào thuộc ngành trong học kỳ này");
    }

    @Test
    @UnitTestCase(id = "UTC069", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 has no supervisor and no accepted registration",
            input = IN_SEM +
                    "request = {isLocked: true}",
            exception = "Vẫn còn sinh viên chưa có giảng viên hướng dẫn, không thể chốt danh sách")
    void UTC069_toggleLockAssignment_unassignedStudent_throwAppException() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        stubTopics(topic(1L, s1, null));

        assertAppError(() -> service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build()),
                ErrorCode.UNASSIGNED_STUDENTS_REMAIN,
                "Vẫn còn sinh viên chưa có giảng viên hướng dẫn, không thể chốt danh sách");
        verify(advisorAssignmentLockRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC070", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 (no topic name yet, still at the first stage, co-supervised by ThS. Trần Thị Bình) has a registration accepted by TS. Nguyễn Văn An with the proposed topic \"Hệ thống quản lý thư viện\"",
            input = IN_SEM +
                    "request = {isLocked: true}",
            returns = "The registration becomes approved by the head of major. The topic of student 2251172001 gets the name \"Hệ thống quản lý thư viện\", TS. Nguyễn Văn An as supervisor and moves to the stage where the topic name is confirmed. The student receives the notification \"Danh sách phân công GVHD học kỳ Học kỳ 1 năm học 2025-2026 đã được chốt. Bạn đã được phân công GVHD: TS. Nguyễn Văn An.\", TS. Nguyễn Văn An is notified of 1 supervised student and ThS. Trần Thị Bình of 1 co-supervised student. The advisor list of the major Kỹ thuật phần mềm is locked by the current user")
    void UTC070_toggleLockAssignment_lock_approveAndNotify() {
        stubAll();
        Account current = Account.builder().id(7L).build();
        given(authenticationService.getAccountInfo()).willReturn(current);
        ThesisTopic tp1 = topic(1L, s1, null);
        tp1.setCoLecturer(binh);
        stubTopics(tp1);
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.TEACHER_APPROVED);
        r1.setTopicName("Hệ thống quản lý thư viện");
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1));
        given(majorRepository.findAllById(Set.of(1L))).willReturn(List.of(se));
        stubFullName(an, "TS. Nguyễn Văn An");
        given(advisorAssignmentMapping.mapAccountName(s1.getAccount())).willReturn("Phạm Văn Hùng");

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build());

        assertThat(r1.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);
        assertThat(tp1.getName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(r1);
        assertThat(tp1.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(savedRegBatches(1).get(0)).containsExactly(r1);
        assertThat(savedTopicBatch()).containsExactly(tp1);
        verify(notificationService).pushNotification(
                "Danh sách phân công GVHD học kỳ Học kỳ 1 năm học 2025-2026 đã được chốt. Bạn đã được phân công GVHD: TS. Nguyễn Văn An.",
                s1.getAccount());
        verify(notificationService).pushNotification(
                "Danh sách phân công GVHD học kỳ Học kỳ 1 năm học 2025-2026 đã được chốt. Bạn được phân công hướng dẫn 1 sinh viên: Phạm Văn Hùng (2251172001).",
                an.getAccount());
        verify(notificationService).pushNotification(
                "Danh sách phân công GVHD học kỳ Học kỳ 1 năm học 2025-2026 đã được chốt. Bạn được phân công đồng hướng dẫn 1 sinh viên: Phạm Văn Hùng (2251172001).",
                binh.getAccount());
        List<AdvisorAssignmentLock> locks = savedLocks();
        assertThat(locks).hasSize(1);
        assertThat(locks.get(0).getMajor()).isSameAs(se);
        assertThat(locks.get(0).getSemester()).isSameAs(semester);
        assertThat(locks.get(0).getLockedAt()).isNotNull();
        assertThat(locks.get(0).getLockedBy()).isSameAs(current);
        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNotNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isSameAs(current);
        verify(semesterService).saveSemesterEntity(semester);
    }

    @Test
    @UnitTestCase(id = "UTC071", method = "toggleLockAssignment", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". Student 2251172002 has ThS. Trần Thị Bình as supervisor on the topic (no registration) and the topic is already at the outline-approved stage",
            input = IN_SEM +
                    "request = {isLocked: true}",
            returns = "The topic keeps the outline-approved stage (no step back). No registration is saved. The advisor list is locked")
    void UTC071_toggleLockAssignment_topicAlreadyAdvanced_keepStage() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        ThesisTopic tp2 = topic(2L, s2, binh);
        tp2.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        stubTopics(tp2);
        given(majorRepository.findAllById(Set.of(1L))).willReturn(List.of(se));
        stubFullName(binh, "ThS. Trần Thị Bình");
        given(advisorAssignmentMapping.mapAccountName(s2.getAccount())).willReturn("Ngô Thị Lan");

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build());

        assertThat(tp2.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        verify(advisorRegistrationRepository, never()).saveAll(any());
        assertThat(savedTopicBatch()).containsExactly(tp2);
        assertThat(savedLocks()).extracting(AdvisorAssignmentLock::getMajor).containsExactly(se);
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "toggleLockAssignment", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172002 has ThS. Trần Thị Bình as supervisor. Sending notifications fails",
            input = IN_SEM +
                    "request = {isLocked: true}",
            returns = "The advisor list is still locked and no error is shown (notification errors are ignored)")
    void UTC072_toggleLockAssignment_notificationFails_stillLocked() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        stubTopics(topic(2L, s2, binh));
        given(majorRepository.findAllById(Set.of(1L))).willReturn(List.of(se));
        stubFullName(binh, "ThS. Trần Thị Bình");
        given(advisorAssignmentMapping.mapAccountName(s2.getAccount())).willReturn("Ngô Thị Lan");
        doThrow(new RuntimeException("mail down")).when(notificationService).pushNotification(anyString(), any(Account.class));

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build());

        assertThat(savedLocks()).extracting(AdvisorAssignmentLock::getMajor).containsExactly(se);
    }

    @Test
    @UnitTestCase(id = "UTC073", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm has been locked by Trần Thị Bình on 2025-09-01. The major Hệ thống thông tin (not managed) is also locked. " + PRE_PERIOD_ONLY,
            input = IN_SEM +
                    "request = {isLocked: false}",
            returns = "Only the lock of the major Kỹ thuật phần mềm is removed (with its lock time and the person who locked it). The lock of the major Hệ thống thông tin is kept")
    void UTC073_toggleLockAssignment_unlock_clearLockInfo() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        AdvisorAssignmentLock seLock = lock(se, Account.builder().id(8L).build(), T);
        AdvisorAssignmentLock otherLock = lock(other, Account.builder().id(9L).build(), T);
        stubLocks(seLock, otherLock);

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(false).build());

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<Iterable> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(advisorAssignmentLockRepository).deleteAll(captor.capture());
        assertThat(captor.getValue()).containsExactly(seLock);
    }

    // ===================== finalizeSupervisors =====================

    // finalizeSupervisors(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC074", method = "finalizeSupervisors", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 still has a registration waiting for a decision",
            input = IN_SEM_ONLY,
            exception = "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách")
    void UTC074_finalizeSupervisors_notLockedWithPending_throwAppException() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of(reg(1L, s1, an, RegistrationStatus.PENDING)));

        assertAppError(() -> service.finalizeSupervisors(SEM), ErrorCode.PENDING_REGISTRATIONS_REMAIN,
                "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách");
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "finalizeSupervisors", type = Type.NORMAL,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm is already locked. Student 2251172001 has a registration approved by the head of major for TS. Nguyễn Văn An with the proposed topic \"Hệ thống quản lý thư viện\" but has no topic record",
            input = IN_SEM_ONLY,
            returns = "A new topic \"Hệ thống quản lý thư viện\" is created for student 2251172001 with TS. Nguyễn Văn An as supervisor, in progress, at the stage where the topic name is confirmed")
    void UTC075_finalizeSupervisors_noTopic_createTopic() {
        stubSemester();
        stubScope();
        stubLocks(lock(se, null, T));
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        r1.setTopicName("Hệ thống quản lý thư viện");
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.empty());

        service.finalizeSupervisors(SEM);

        ArgumentCaptor<ThesisTopic> captor = ArgumentCaptor.forClass(ThesisTopic.class);
        verify(thesisTopicService).save(captor.capture());
        ThesisTopic created = captor.getValue();
        assertThat(created.getStudent()).isSameAs(s1);
        assertThat(created.getLecturer()).isSameAs(an);
        assertThat(created.getName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(created.getAdvisorRegistration()).isSameAs(r1);
        assertThat(created.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(created.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
    }

    @Test
    @UnitTestCase(id = "UTC076", method = "finalizeSupervisors", type = Type.NORMAL,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm is already locked. Student 2251172001 has a registration assigned by the head of major to TS. Nguyễn Văn An with the proposed topic \"Hệ thống quản lý thư viện\". The topic of the student has no supervisor, a blank name, no registration and is still at the first stage",
            input = IN_SEM_ONLY,
            returns = "The topic of student 2251172001 is updated with TS. Nguyễn Văn An as supervisor, the name \"Hệ thống quản lý thư viện\", the registration, and moves to the stage where the topic name is confirmed")
    void UTC076_finalizeSupervisors_existingTopicOutOfSync_updateTopic() {
        stubSemester();
        stubScope();
        stubLocks(lock(se, null, T));
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.ASSIGNED_BY_HOD);
        r1.setTopicName("Hệ thống quản lý thư viện");
        ThesisTopic tp1 = topic(1L, s1, null);
        tp1.setName("  ");
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));

        service.finalizeSupervisors(SEM);

        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(tp1.getAdvisorRegistration()).isSameAs(r1);
        assertThat(tp1.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisTopicService).save(tp1);
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "finalizeSupervisors", type = Type.BOUNDARY,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm is already locked. The topic of student 2251172001 already matches the approved registration of TS. Nguyễn Văn An (supervisor, name, registration and the stage where the topic name is confirmed)",
            input = IN_SEM_ONLY,
            returns = "The topic is left unchanged and is not saved again")
    void UTC077_finalizeSupervisors_topicInSync_notSaved() {
        stubSemester();
        stubScope();
        stubLocks(lock(se, null, T));
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        r1.setTopicName("Hệ thống quản lý thư viện");
        ThesisTopic tp1 = topic(1L, s1, an);
        tp1.setName("Hệ thống quản lý thư viện");
        tp1.setAdvisorRegistration(r1);
        tp1.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));

        service.finalizeSupervisors(SEM);

        verify(thesisTopicService, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC078", method = "finalizeSupervisors", type = Type.BOUNDARY,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm is already locked. The only approved registration of student 2251172001 has no supervisor information",
            input = IN_SEM_ONLY,
            returns = "The registration is skipped: no topic is looked up, created or saved")
    void UTC078_finalizeSupervisors_registrationWithoutLecturer_skipped() {
        stubSemester();
        stubScope();
        stubLocks(lock(se, null, T));
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of(reg(1L, s1, null, RegistrationStatus.HOD_APPROVED)));

        service.finalizeSupervisors(SEM);

        verify(thesisTopicService, never()).getTopicBySemesterAndStudent(any(), any());
        verify(thesisTopicService, never()).save(any());
    }

    // ===================== assignStudent =====================

    // assignStudent(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC079", method = "assignStudent", type = Type.ABNORMAL,
            input = "request = null",
            exception = MSG_NO_STUDENT)
    void UTC079_assignStudent_nullRequest_throwAppException() {
        assertAppError(() -> service.assignStudent(null), ErrorCode.STUDENT_LIST_EMPTY, MSG_NO_STUDENT);
    }

    @Test
    @UnitTestCase(id = "UTC080", method = "assignStudent", type = Type.ABNORMAL,
            input = "request = {studentPublicId: null, studentPublicIds: [], teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = MSG_NO_STUDENT)
    void UTC080_assignStudent_noStudent_throwAppException() {
        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicIds(List.of()).teacherPublicId(UUID.randomUUID()).semesterId(SEM).build()),
                ErrorCode.STUDENT_LIST_EMPTY, MSG_NO_STUDENT);
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "assignStudent", type = Type.ABNORMAL,
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: null, teacherPublicId: null, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này")
    void UTC081_assignStudent_noTeacher_throwAppException() {
        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).teacherPublicId(null).semesterId(SEM).build()),
                ErrorCode.ADVISOR_NOT_FOUND, "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này");
    }

    @Test
    @UnitTestCase(id = "UTC082", method = "assignStudent", type = Type.ABNORMAL,
            precondition = "The advisor list of the major Kỹ thuật phần mềm in Học kỳ 1 năm học 2025-2026 has been locked. Student 2251172001 (Kỹ thuật phần mềm) has a topic in the semester. TS. Nguyễn Văn An has a limit of 3 students",
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = MSG_LOCKED)
    void UTC082_assignStudent_locked_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, null));
        stubMajorLocked(se);

        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).teacherPublicId(teacherId).semesterId(SEM).build()),
                ErrorCode.ASSIGNMENT_ALREADY_LOCKED, MSG_LOCKED);
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC083", method = "assignStudent", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 1 student and 0 students",
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: [student 2251172001, student 2251172002], teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = "Giảng viên TS. Nguyễn Văn An hiện đang nhận 0/1 SV, không thể nhận thêm 2 SV")
    void UTC083_assignStudent_quotaExceeded_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        stubTopics();
        stubFullName(an, "TS. Nguyễn Văn An");

        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).studentPublicIds(List.of(s1.getPublicId(), s2.getPublicId()))
                .teacherPublicId(teacherId).semesterId(SEM).build()),
                ErrorCode.ADVISOR_QUOTA_EXCEEDED, "Giảng viên TS. Nguyễn Văn An hiện đang nhận 0/1 SV, không thể nhận thêm 2 SV");
    }

    @Test
    @UnitTestCase(id = "UTC084", method = "assignStudent", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. The student is not in the semester topics",
            input = "request = {studentPublicId: non-existent student, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = MSG_STUDENT_NOT_IN_SEM)
    void UTC084_assignStudent_studentNotFound_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics();

        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(studentId).teacherPublicId(teacherId).semesterId(SEM).build()),
                ErrorCode.STUDENT_NOT_IN_SEMESTER, MSG_STUDENT_NOT_IN_SEM);
    }

    @Test
    @UnitTestCase(id = "UTC085", method = "assignStudent", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student Bùi An Khang has a topic in the semester and belongs to the major Hệ thống thông tin, which the head of major does not manage",
            input = "request = {studentPublicId: student Bùi An Khang, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = MSG_SCOPE)
    void UTC085_assignStudent_studentOutsideScope_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(5L, outside, null));

        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(outside.getPublicId()).teacherPublicId(teacherId).semesterId(SEM).build()),
                ErrorCode.MAJOR_NOT_IN_SCOPE, MSG_SCOPE);
    }

    @Test
    @UnitTestCase(id = "UTC086", method = "assignStudent", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 1 student and 0 students. Student 2251172001 exists in the system but has no topic in the semester (not added to the semester)",
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            exception = MSG_STUDENT_NOT_IN_SEM)
    void UTC086_assignStudent_studentWithoutTopic_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        stubTopics();

        assertAppError(() -> service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).teacherPublicId(teacherId).semesterId(SEM).build()),
                ErrorCode.STUDENT_NOT_IN_SEMESTER, MSG_STUDENT_NOT_IN_SEM);
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC087", method = "assignStudent", type = Type.NORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 has a waiting registration with the proposed topic \"Hệ thống quản lý thư viện\" and a topic without supervisor",
            input = "request = {studentPublicId: null, studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "The waiting registration is rejected. A new registration assigned by the head of major to TS. Nguyễn Văn An is created with the topic \"Hệ thống quản lý thư viện\". The topic is not updated because it has no supervisor yet")
    void UTC087_assignStudent_pendingRegistration_rejectAndCreate() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, null));
        AdvisorRegistration pending = reg(5L, s1, binh, RegistrationStatus.PENDING);
        pending.setTopicName("Hệ thống quản lý thư viện");
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(pending));

        service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).semesterId(SEM).build());

        assertThat(pending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        List<List<AdvisorRegistration>> batches = savedRegBatches(2);
        assertThat(batches.get(0)).containsExactly(pending);
        assertThat(batches.get(1)).hasSize(1);
        assertThat(batches.get(1).get(0).getTopicName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(batches.get(1).get(0).getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        verify(thesisTopicService, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC088", method = "assignStudent", type = Type.NORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 was approved by the head of major for ThS. Trần Thị Bình (proposed topic \"Hệ thống quản lý thư viện\") and the topic already has ThS. Trần Thị Bình as supervisor",
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "The old registration becomes rejected by the head of major. A new registration assigned by the head of major to TS. Nguyễn Văn An is created without a proposed topic name. The topic of student 2251172001 now has TS. Nguyễn Văn An as supervisor")
    void UTC088_assignStudent_changeAdvisor_rejectOldAndUpdateTopic() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, binh);
        stubTopics(tp1);
        AdvisorRegistration old = reg(5L, s1, binh, RegistrationStatus.HOD_APPROVED);
        old.setTopicName("Hệ thống quản lý thư viện");
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(old));

        service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).teacherPublicId(teacherId).semesterId(SEM).build());

        assertThat(old.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        List<List<AdvisorRegistration>> batches = savedRegBatches(2);
        AdvisorRegistration created = batches.get(1).get(0);
        assertThat(created.getTopicName()).isNull();
        assertThat(created.getLecturer()).isSameAs(an);
        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(created);
        verify(thesisTopicService).save(tp1);
    }

    // ===================== Ràng buộc bổ sung: trạng thái đơn, GVHD 2, khóa theo ngành =====================

    // rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC089", method = "rejectRegistrations", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 to TS. Nguyễn Văn An is still waiting for the lecturer",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            exception = "Đơn đăng ký của sinh viên 2251172001 đang ở trạng thái Chờ duyệt, chỉ đơn 'GV đã chấp thuận' hoặc 'TBM đã duyệt' mới được phép từ chối.")
    void UTC089_rejectRegistrations_pendingRegistration_throwAppException() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.PENDING);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));

        assertAppError(() -> service.rejectRegistrations(SEM,
                RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build()),
                ErrorCode.REGISTRATION_STATUS_INVALID,
                "Đơn đăng ký của sinh viên 2251172001 đang ở trạng thái Chờ duyệt, chỉ đơn 'GV đã chấp thuận' hoặc 'TBM đã duyệt' mới được phép từ chối.");
        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    // rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request)
    @Test
    @UnitTestCase(id = "UTC090", method = "rejectRegistrations", type = Type.NORMAL,
            precondition = PRE_OPEN + ". The registration of student 2251172001 was approved by the head of major for TS. Nguyễn Văn An, who is the supervisor on the topic; ThS. Trần Thị Bình is the co-supervisor",
            input = IN_SEM +
                    "request = {registrationPublicIds: [registration of student 2251172001]}",
            returns = "The registration becomes rejected by the head of major. The supervisor, the registration and the co-supervisor are removed from the topic of student 2251172001")
    void UTC090_rejectRegistrations_hodApprovedWithCoSupervisor_clearCoSupervisor() {
        stubAll();
        UUID id = UUID.randomUUID();
        AdvisorRegistration r = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        ThesisTopic tp1 = topic(1L, s1, an);
        tp1.setAdvisorRegistration(r);
        tp1.setCoLecturer(binh);
        given(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(id))).willReturn(List.of(r));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.of(tp1));

        service.rejectRegistrations(SEM, RejectRegistrationsRequest.builder().registrationPublicIds(List.of(id)).build());

        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        assertThat(tp1.getLecturer()).isNull();
        assertThat(tp1.getAdvisorRegistration()).isNull();
        assertThat(tp1.getCoLecturer()).isNull();
        verify(thesisTopicService).save(tp1);
    }

    // assignAdvisor(String semesterIdStr, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC091", method = "assignAdvisor", type = Type.BOUNDARY,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 1 student and 0 students. Student 2251172001 has no registration",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001, student 2251172001], teacherPublicId: TS. Nguyễn Văn An}",
            returns = "The duplicated student is counted once: exactly 1 registration assigned by the head of major is created for student 2251172001 (within the limit of 1 student)")
    void UTC091_assignAdvisor_duplicateStudentIds_createOneRegistration() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        stubTopics(topic(1L, s1, null));

        service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId(), s1.getPublicId())).teacherPublicId(teacherId).build());

        List<AdvisorRegistration> created = savedRegBatches(1).get(0);
        assertThat(created).hasSize(1);
        assertThat(created.get(0).getStudent()).isSameAs(s1);
        assertThat(created.get(0).getLecturer()).isSameAs(an);
    }

    // assignAdvisor(String semesterIdStr, AssignAdvisorRequest request)
    @Test
    @UnitTestCase(id = "UTC092", method = "assignAdvisor", type = Type.ABNORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students and is already the co-supervisor on the topic of student 2251172001",
            input = IN_SEM +
                    "request = {studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An}",
            exception = "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính")
    void UTC092_assignAdvisor_teacherIsCoSupervisor_throwAppException() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, null);
        tp1.setCoLecturer(an);
        stubTopics(tp1);

        assertAppError(() -> service.assignAdvisor(SEM, AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).build()),
                ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN, "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính");
        verify(advisorRegistrationRepository, never()).saveAll(any());
    }

    // finalizeSupervisors(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC093", method = "finalizeSupervisors", type = Type.NORMAL,
            precondition = "The advisor list of the managed major Kỹ thuật phần mềm is already locked. Student 2251172001 (Kỹ thuật phần mềm) and student Bùi An Khang (Hệ thống thông tin, not managed) both have a registration approved by the head of major and no topic record",
            input = IN_SEM_ONLY,
            returns = "Only the topic of student 2251172001 is created. The student of the other major is not touched")
    void UTC093_finalizeSupervisors_otherMajor_notSynced() {
        stubSemester();
        stubScope();
        stubLocks(lock(se, null, T));
        Student outside = student(505L, "2251172005", "Bùi An", "Khang", other);
        AdvisorRegistration r1 = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        AdvisorRegistration r2 = reg(2L, outside, binh, RegistrationStatus.HOD_APPROVED);
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(r1, r2));
        given(thesisTopicService.getTopicBySemesterAndStudent(10L, 501L)).willReturn(Optional.empty());

        service.finalizeSupervisors(SEM);

        ArgumentCaptor<ThesisTopic> captor = ArgumentCaptor.forClass(ThesisTopic.class);
        verify(thesisTopicService).save(captor.capture());
        assertThat(captor.getValue().getStudent()).isSameAs(s1);
        verify(thesisTopicService, never()).getTopicBySemesterAndStudent(10L, 505L);
    }

    // toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC094", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = PRE_OPEN + ". The head of major manages both Kỹ thuật phần mềm and Hệ thống thông tin, but only student 2251172001 (Kỹ thuật phần mềm) is in the semester topic list",
            input = IN_SEM +
                    "request = {isLocked: true}",
            returns = "Both managed majors receive AdvisorAssignmentLock records via MajorRepository and Semester.isAdvisorAssignmentLocked is set to true")
    void UTC094_toggleLockAssignment_scopeHasMajorWithoutStudents_locksAllTargetMajors() {
        stubAll();
        given(majorScopeResolver.current()).willReturn(MajorScope.of(Set.of(1L, 2L)));
        Account current = Account.builder().id(7L).build();
        given(authenticationService.getAccountInfo()).willReturn(current);
        stubTopics(topic(1L, s1, an));
        given(majorRepository.findAllById(Set.of(1L, 2L))).willReturn(List.of(se, other));
        stubFullName(an, "TS. Nguyễn Văn An");
        given(advisorAssignmentMapping.mapAccountName(s1.getAccount())).willReturn("Phạm Văn Hùng");

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build());

        assertThat(savedLocks()).extracting(AdvisorAssignmentLock::getMajor).containsExactlyInAnyOrder(se, other);
        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isSameAs(current);
        verify(semesterService).saveSemesterEntity(semester);
    }

    // toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC095", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = "Only Kỹ thuật phần mềm is locked in the semester and Semester.isAdvisorAssignmentLocked is true. " + PRE_PERIOD_ONLY,
            input = IN_SEM +
                    "request = {isLocked: false}",
            returns = "The last lock is deleted and Semester.isAdvisorAssignmentLocked is reset to false with lockedAt and lockedBy cleared")
    void UTC095_toggleLockAssignment_unlockLastMajor_resetSemesterLockFlag() {
        stubAll();
        Account locker = Account.builder().id(8L).build();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        semester.setIsAdvisorAssignmentLocked(true);
        semester.setAdvisorAssignmentLockedAt(T);
        semester.setAdvisorAssignmentLockedBy(locker);
        AdvisorAssignmentLock seLock = lock(se, locker, T);
        given(advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of(seLock))
                .willReturn(List.of());

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(false).build());

        verify(advisorAssignmentLockRepository).deleteAll(List.of(seLock));
        assertThat(semester.getIsAdvisorAssignmentLocked()).isFalse();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isNull();
        verify(semesterService).saveSemesterEntity(semester);
    }

    // finalizeSupervisors(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC096", method = "finalizeSupervisors", type = Type.NORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 has TS. Nguyễn Văn An as supervisor and the major is not locked yet",
            input = IN_SEM_ONLY,
            returns = "finalizeSupervisors locks all target majors, saves AdvisorAssignmentLock, and sets Semester.isAdvisorAssignmentLocked to true")
    void UTC096_finalizeSupervisors_notLocked_locksAndSetsSemesterLockedFlag() {
        stubAll();
        Account current = Account.builder().id(7L).build();
        given(authenticationService.getAccountInfo()).willReturn(current);
        ThesisTopic tp1 = topic(1L, s1, an);
        stubTopics(tp1);
        given(majorRepository.findAllById(Set.of(1L))).willReturn(List.of(se));
        stubFullName(an, "TS. Nguyễn Văn An");
        given(advisorAssignmentMapping.mapAccountName(s1.getAccount())).willReturn("Phạm Văn Hùng");
        AdvisorAssignmentLock savedLock = lock(se, current, T);
        given(advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of())
                .willReturn(List.of())
                .willReturn(List.of(savedLock));

        service.finalizeSupervisors(SEM);

        assertThat(savedLocks()).extracting(AdvisorAssignmentLock::getMajor).containsExactly(se);
        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNotNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isSameAs(current);
        verify(semesterService).saveSemesterEntity(semester);
    }

    // finalizeSupervisors(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC097", method = "finalizeSupervisors", type = Type.BOUNDARY,
            precondition = "AdvisorAssignmentLock already exists for Kỹ thuật phần mềm, but Semester.isAdvisorAssignmentLocked is still false",
            input = IN_SEM_ONLY,
            returns = "Semester.isAdvisorAssignmentLocked is synced to true and Semester is saved")
    void UTC097_finalizeSupervisors_lockExistsButSemesterFlagFalse_syncSemesterFlag() {
        stubSemester();
        stubScope();
        Account current = Account.builder().id(7L).build();
        given(authenticationService.getAccountInfo()).willReturn(current);
        stubTopics(topic(1L, s1, an));
        stubLocks(lock(se, current, T));

        service.finalizeSupervisors(SEM);

        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNotNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isSameAs(current);
        verify(semesterService).saveSemesterEntity(semester);
    }

    // ===================== Bổ sung độ bao phủ =====================

    // getWorkspace(String semesterIdStr, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC098", method = "getWorkspace", type = Type.NORMAL,
            precondition = "The current user is an Admin (all majors). Student 2251172001 has two registrations approved by the head of major: one for TS. Nguyễn Văn An without a processing time but submitted on 2025-09-03, one for ThS. Trần Thị Bình processed on 2025-09-02. Student 2251172002 has two registrations accepted by lecturers: one for TS. Nguyễn Văn An without a processing time, submitted on 2025-09-01, one for PGS. Lê Minh Cường processed on 2025-09-02. TS. Nguyễn Văn An is listed twice as supervisor of the semester without a student limit and has no default limit",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "Counts: 1 approved, 1 received, 0 unassigned. Student 2251172001 is shown with the registration for TS. Nguyễn Văn An (submission time used when there is no processing time), student 2251172002 with the registration for PGS. Lê Minh Cường. TS. Nguyễn Văn An is shown with limit 0. The semester is shown as not locked")
    void UTC098_getWorkspace_adminRegistrationsWithoutProcessedTime_useSubmittedTime() {
        MajorScope admin = MajorScope.allMajors();
        stubSemester();
        given(majorScopeResolver.current()).willReturn(admin);
        ThesisTopic tp1 = topic(1L, s1, null);
        ThesisTopic tp2 = topic(2L, s2, null);
        stubTopics(tp1, tp2);
        AdvisorRegistration rA = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        rA.setSubmittedAt(T.plusDays(2));
        AdvisorRegistration rB = reg(2L, s1, binh, RegistrationStatus.ASSIGNED_BY_HOD);
        rB.setProcessedAt(T.plusDays(1));
        AdvisorRegistration rC = reg(3L, s2, an, RegistrationStatus.TEACHER_APPROVED);
        rC.setSubmittedAt(T);
        AdvisorRegistration rD = reg(4L, s2, cuong, RegistrationStatus.TEACHER_APPROVED);
        rD.setProcessedAt(T.plusDays(1));
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(rA, rB, rC, rD));
        given(advisorAssignmentMapping.toStudentItem(any(ThesisTopic.class), any(AdvisorRegistration.class), anyString(), eq(admin)))
                .willReturn(StudentAssignmentItemResponse.builder().studentCode("x").build());
        given(teacherService.getAllActiveTeacherEntities()).willReturn(List.of(an));
        given(advisorService.getActiveSemesterAdvisors(10L)).willReturn(List.of(
                advisor(an, null, ActiveStatus.ACTIVE), advisor(an, null, ActiveStatus.ACTIVE)));

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getCounts().getApproved()).isEqualTo(1);
        assertThat(result.getCounts().getReceived()).isEqualTo(1);
        assertThat(result.getCounts().getUnassigned()).isEqualTo(0);
        assertThat(result.isLocked()).isFalse();
        assertThat(result.getLecturers()).isEmpty();
        verify(advisorAssignmentMapping).toStudentItem(tp1, rA, "APPROVED", admin);
        verify(advisorAssignmentMapping).toStudentItem(tp2, rD, "RECEIVED", admin);
        verify(advisorAssignmentMapping).toLecturerItem(an, 0, 0, admin);
    }

    // getWorkspace(String semesterIdStr, String majorId, String unitType, String category, String keyword)
    @Test
    @UnitTestCase(id = "UTC099", method = "getWorkspace", type = Type.BOUNDARY,
            precondition = "The current user is an Admin (all majors). No student works on a graduation project in Học kỳ 1 năm học 2025-2026",
            input = IN_SEM +
                    "majorId = null\n" +
                    "unitType = null\n" +
                    "category = null\n" +
                    "keyword = null",
            returns = "No students and all counts are 0. The semester is shown as not locked, without lock time or locker")
    void UTC099_getWorkspace_adminNoStudents_notLocked() {
        stubSemester();
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());

        AdvisorAssignmentWorkspaceResponse result = service.getWorkspace(SEM, null, null, null, null);

        assertThat(result.getStudents()).isEmpty();
        assertThat(result.getCounts().getApproved()).isEqualTo(0);
        assertThat(result.isLocked()).isFalse();
        assertThat(result.getLockedAt()).isNull();
        assertThat(result.getLockedByName()).isNull();
        verify(advisorAssignmentLockRepository, never()).findAllWithDetailsBySemesterId(any());
    }

    // toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC100", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = PRE_OPEN + ". Student 2251172001 (co-supervised by ThS. Trần Thị Bình) has two registrations approved by the head of major: one for TS. Nguyễn Văn An without a processing time but submitted on 2025-09-03, one for PGS. Lê Minh Cường processed on 2025-09-02. Sending the notification to ThS. Trần Thị Bình fails",
            input = IN_SEM +
                    "request = {isLocked: true}",
            returns = "TS. Nguyễn Văn An (newest registration by submission time) becomes the supervisor on the topic; no registration needs to be re-saved. The failed notification to the co-supervisor is ignored and the advisor list of the major Kỹ thuật phần mềm is still locked")
    void UTC100_toggleLockAssignment_coSupervisorNotificationFails_stillLocked() {
        stubAll();
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        ThesisTopic tp1 = topic(1L, s1, null);
        tp1.setCoLecturer(binh);
        stubTopics(tp1);
        AdvisorRegistration rA = reg(1L, s1, an, RegistrationStatus.HOD_APPROVED);
        rA.setSubmittedAt(T.plusDays(2));
        AdvisorRegistration rB = reg(2L, s1, cuong, RegistrationStatus.HOD_APPROVED);
        rB.setProcessedAt(T.plusDays(1));
        given(advisorRegistrationRepository.findAllWithDetailsBySemesterId(10L)).willReturn(List.of(rA, rB));
        given(majorRepository.findAllById(Set.of(1L))).willReturn(List.of(se));
        stubFullName(an, "TS. Nguyễn Văn An");
        given(advisorAssignmentMapping.mapAccountName(s1.getAccount())).willReturn("Phạm Văn Hùng");
        doAnswer(inv -> {
            if (inv.getArgument(1) == binh.getAccount()) {
                throw new RuntimeException("mail down");
            }
            return null;
        }).when(notificationService).pushNotification(anyString(), any(Account.class));

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(true).build());

        assertThat(tp1.getLecturer()).isSameAs(an);
        assertThat(tp1.getAdvisorRegistration()).isSameAs(rA);
        verify(advisorRegistrationRepository, never()).saveAll(any());
        verify(notificationService).pushNotification(
                "Danh sách phân công GVHD học kỳ Học kỳ 1 năm học 2025-2026 đã được chốt. Bạn được phân công đồng hướng dẫn 1 sinh viên: Phạm Văn Hùng (2251172001).",
                binh.getAccount());
        assertThat(savedLocks()).extracting(AdvisorAssignmentLock::getMajor).containsExactly(se);
        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
    }

    // toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)
    @Test
    @UnitTestCase(id = "UTC101", method = "toggleLockAssignment", type = Type.NORMAL,
            precondition = "The current user is an Admin (all majors). The advisor lists of the majors Kỹ thuật phần mềm and Hệ thống thông tin are both locked; student 2251172001 of Kỹ thuật phần mềm works on a project in the semester. " + PRE_PERIOD_ONLY,
            input = IN_SEM +
                    "request = {isLocked: false}",
            returns = "All locks of the semester (Kỹ thuật phần mềm and Hệ thống thông tin) are removed and the semester is marked as not locked, without lock time or locker")
    void UTC101_toggleLockAssignment_adminUnlock_removeAllLocks() {
        stubSemester();
        stubPeriodOk();
        given(majorScopeResolver.current()).willReturn(MajorScope.allMajors());
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(7L).build());
        stubTopics(topic(1L, s1, null));
        AdvisorAssignmentLock seLock = lock(se, Account.builder().id(8L).build(), T);
        AdvisorAssignmentLock otherLock = lock(other, Account.builder().id(9L).build(), T);
        semester.setIsAdvisorAssignmentLocked(true);
        semester.setAdvisorAssignmentLockedAt(T);
        given(advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(10L))
                .willReturn(List.of(seLock, otherLock), List.of(seLock, otherLock), List.of());

        service.toggleLockAssignment(SEM, ToggleLockAssignmentRequest.builder().isLocked(false).build());

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<Iterable> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(advisorAssignmentLockRepository).deleteAll(captor.capture());
        assertThat(captor.getValue()).containsExactly(seLock, otherLock);
        assertThat(semester.getIsAdvisorAssignmentLocked()).isFalse();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isNull();
        verify(semesterService).saveSemesterEntity(semester);
    }

    // assignStudent(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC102", method = "assignStudent", type = Type.NORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 has no registration and a topic named \"Hệ thống bán vé trực tuyến\" without supervisor",
            input = "request = {studentPublicId: null, studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "A new registration assigned by the head of major to TS. Nguyễn Văn An is created with the topic name \"Hệ thống bán vé trực tuyến\" taken from the student's topic. No old registration is changed and the topic is not updated")
    void UTC102_assignStudent_noRegistration_takeTopicNameFromTopic() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, null);
        tp1.setName("Hệ thống bán vé trực tuyến");
        stubTopics(tp1);

        service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).semesterId(SEM).build());

        List<List<AdvisorRegistration>> batches = savedRegBatches(1);
        assertThat(batches.get(0)).hasSize(1);
        assertThat(batches.get(0).get(0).getTopicName()).isEqualTo("Hệ thống bán vé trực tuyến");
        assertThat(batches.get(0).get(0).getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        assertThat(batches.get(0).get(0).getLecturer()).isSameAs(an);
        verify(thesisTopicService, never()).save(any());
    }

    // assignStudent(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC103", method = "assignStudent", type = Type.BOUNDARY,
            precondition = "The semester Học kỳ 1 năm học 2025-2026 is returned without an internal identifier (not saved yet). TS. Nguyễn Văn An has a limit of 1 student. Student 2251172001 has a topic without supervisor and no registration",
            input = "request = {studentPublicId: null, studentPublicIds: [student 2251172001], teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "The deadline checks are skipped and the lecturer is counted as having 0 students, so 1 new registration assigned by the head of major to TS. Nguyễn Văn An is created")
    void UTC103_assignStudent_semesterWithoutId_skipPeriodAndQuotaCount() {
        semester.setId(null);
        stubSemester();
        stubScope();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(null, teacherId)).willReturn(advisor(an, 1, ActiveStatus.ACTIVE));
        given(thesisTopicService.getTopicsInSemesterWithDetails(null)).willReturn(List.of(topic(1L, s1, null)));

        service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicIds(List.of(s1.getPublicId())).teacherPublicId(teacherId).semesterId(SEM).build());

        List<List<AdvisorRegistration>> batches = savedRegBatches(1);
        assertThat(batches.get(0)).hasSize(1);
        assertThat(batches.get(0).get(0).getLecturer()).isSameAs(an);
        verifyNoInteractions(deadlineCheckService);
        verify(advisorRegistrationRepository, never()).countAssignedByLecturer(any(), any(), any());
    }

    // assignStudent(AssignStudentRegistrationRequest request)
    @Test
    @UnitTestCase(id = "UTC104", method = "assignStudent", type = Type.NORMAL,
            precondition = PRE_OPEN + ". TS. Nguyễn Văn An has a limit of 3 students. Student 2251172001 was assigned by the head of major to ThS. Trần Thị Bình and the topic already has ThS. Trần Thị Bình as supervisor; a rejected registration to PGS. Lê Minh Cường also exists",
            input = "request = {studentPublicId: student 2251172001, studentPublicIds: null, teacherPublicId: TS. Nguyễn Văn An, semesterId: Học kỳ 1 năm học 2025-2026}",
            returns = "The registration assigned to ThS. Trần Thị Bình becomes rejected by the head of major; the rejected registration is not changed. A new registration assigned by the head of major to TS. Nguyễn Văn An is created and the topic now has TS. Nguyễn Văn An as supervisor")
    void UTC104_assignStudent_reassignFromAssignedByHod_rejectOldAndUpdateTopic() {
        stubAll();
        UUID teacherId = UUID.randomUUID();
        given(advisorService.ensureSemesterAdvisor(10L, teacherId)).willReturn(advisor(an, 3, ActiveStatus.ACTIVE));
        ThesisTopic tp1 = topic(1L, s1, binh);
        stubTopics(tp1);
        AdvisorRegistration old = reg(5L, s1, binh, RegistrationStatus.ASSIGNED_BY_HOD);
        AdvisorRegistration rejected = reg(4L, s1, cuong, RegistrationStatus.REJECTED);
        given(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(10L, 501L)).willReturn(List.of(rejected, old));

        service.assignStudent(AssignStudentRegistrationRequest.builder()
                .studentPublicId(s1.getPublicId()).teacherPublicId(teacherId).semesterId(SEM).build());

        assertThat(old.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        assertThat(rejected.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        List<List<AdvisorRegistration>> batches = savedRegBatches(2);
        assertThat(batches.get(0)).containsExactly(old);
        AdvisorRegistration created = batches.get(1).get(0);
        assertThat(created.getLecturer()).isSameAs(an);
        assertThat(tp1.getLecturer()).isSameAs(an);
        verify(thesisTopicService).save(tp1);
    }
}
