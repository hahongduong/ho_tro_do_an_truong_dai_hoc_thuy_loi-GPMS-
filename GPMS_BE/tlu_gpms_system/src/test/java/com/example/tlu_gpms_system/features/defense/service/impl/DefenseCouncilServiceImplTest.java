package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest.MemberSlotDto;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.TransferAssignmentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateDefenseDateRequest;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseCouncilServiceImplTest {

    private static final String SEMESTER_NAME = "Học kỳ 1 năm học 2025-2026";
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 10, 8, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 1, 12, 17, 0);

    @Mock DefenseCouncilRepository councilRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock ExaminerAssignmentRepository examinerAssignmentRepository;
    @Mock AccountQueryService accountQueryService;
    @Mock AccountRoleService accountRoleService;
    @Mock ThesisTopicService thesisTopicService;
    @Mock SemesterService semesterService;
    @Mock MajorService majorService;
    @Mock MajorScopeResolver majorScopeResolver;
    @Mock AuthenticationService authenticationService;
    @Mock DefenseCouncilMapping defenseCouncilMapping;

    @Mock
    DefenseLockService defenseLockService;
    @Mock
    DefenseScheduleGuardService scheduleGuardService;
    @Mock
    DeadlineCheckService deadlineCheckService;
    @Mock
    DefenseSessionRepository sessionRepository;
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks DefenseCouncilServiceImpl councilService;

    @Captor ArgumentCaptor<DefenseCouncil> councilCaptor;
    @Captor ArgumentCaptor<List<DefenseCouncilMember>> membersCaptor;
    @Captor ArgumentCaptor<DefenseAssignment> assignmentCaptor;

    // ===================== Dữ liệu dùng chung =====================

    private static Major major(Long id, String code, String name) {
        return Major.builder().id(id).code(code).name(name).build();
    }

    private static Major ktpm() {
        return major(5L, "KTPM", "Kỹ thuật phần mềm");
    }

    private static Semester semester() {
        return Semester.builder().id(10L).name(SEMESTER_NAME).academicYear("2025-2026")
                .startDate(LocalDate.of(2025, 8, 1)).build();
    }

    private static Account account(Long id, String first, String last, boolean status) {
        return Account.builder().id(id).email(last.toLowerCase() + "@tlu.edu.vn").firstName(first).lastName(last)
                .status(status).build();
    }

    private static Account admin() {
        return account(1L, "Quản trị", "Viên", true);
    }

    private static DefenseCouncil council(Long id, CouncilStatus status) {
        return DefenseCouncil.builder().id(id).semester(semester()).major(ktpm()).code("KTPM2025" + String.format("%02d", id))
                .name("HD KTPM " + String.format("%02d", id)).location("P.301")
                .defenseStartTime(START).defenseEndTime(END).status(status).build();
    }

    private static Teacher teacher(Long id, String first, String last, String org, Major major, String code) {
        return Teacher.builder().id(id).account(account(1000 + id, first, last, true)).organization(org)
                .major(major).teacherCode(code)
                .academicTitle(AcademicTitle.builder().id(3L).abbreviation("TS.").build()).build();
    }

    private static Teacher simpleTeacher(Long id) {
        return teacher(id, "Giảng", "Viên" + id, TeacherOrganization.TLU_NAME, ktpm(), "GV" + id);
    }

    private static DefenseCouncilMember member(Long id, DefenseCouncil council, Teacher teacher, CouncilMemberRole role) {
        return DefenseCouncilMember.builder().id(id).council(council).teacher(teacher).role(role).build();
    }

    private static MemberSlotDto slot(Long teacherId, CouncilMemberRole role) {
        return new MemberSlotDto(teacherId, role);
    }

    private static ThesisTopic topic(Long id, Major studentMajor, ThesisStage stage, TopicStatus status) {
        Student student = Student.builder().id(100L + id).studentCode("225117" + id).major(studentMajor).build();
        return ThesisTopic.builder().id(id).student(student).semester(semester()).currentStage(stage)
                .status(status).build();
    }

    private static ThesisTopic eligibleTopic(Long id) {
        return topic(id, ktpm(), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
    }

    private static DefenseCouncilResponse responseOf(DefenseCouncil c) {
        return new DefenseCouncilResponse(c.getPublicId(), c.getCode(), c.getName(), null, null, c.getLocation(),
                c.getDefenseStartTime(), c.getDefenseEndTime(), c.getStatus(), 0, 0, List.of());
    }

    private static void assertAppError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(code.getMessage())
                .extracting("errorCode")
                .isEqualTo(code);
    }

    private static void assertAppError(ThrowingCallable call, ErrorCode code, String message) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(message)
                .extracting("errorCode")
                .isEqualTo(code);
    }

    private void stubSemesterAndMajor() {
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(ktpm());
    }

    /** Mốc tổ chức bảo vệ của học kỳ: 00:00 01/01/2026 - 23:59 28/02/2026 (chứa mọi ngày bảo vệ hợp lệ của test). */
    private void stubDefenseDeadline() {
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(SemesterDeadline.builder()
                .startDate(LocalDateTime.of(2026, 1, 1, 0, 0))
                .endDate(LocalDateTime.of(2026, 2, 28, 23, 59))
                .build()));
    }

    private void stubMajorNotAllowed(Major major) {
        willThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).given(majorScopeResolver).requireAllows(major);
    }

    // ===== getCouncilOverview =====

    // getCouncilOverview(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCouncilOverview", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC001_getCouncilOverview_majorOutOfScope_throwAppException() {
        Major ktpm = ktpm();
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(ktpm);
        stubMajorNotAllowed(ktpm);

        assertAppError(() -> councilService.getCouncilOverview("10", "5"), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(councilRepository, never()).findAllBySemesterIdAndMajorIdOrderByCodeAsc(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getCouncilOverview", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm has no defense council in Học kỳ 1 năm học 2025-2026 and 4 students are waiting to be assigned to a council",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "The overview contains no council, 0 incomplete councils and 4 students waiting for a council")
    void UTC002_getCouncilOverview_noCouncil_returnEmptyOverview() {
        stubSemesterAndMajor();
        given(thesisTopicService.countWaitingTopicsForDefense(10L, 5L)).willReturn(4L);
        CouncilOverviewResponse overview = new CouncilOverviewResponse(List.of(), 0, 4);
        given(defenseCouncilMapping.toOverviewResponse(List.of(), 0L, 4L)).willReturn(overview);

        CouncilOverviewResponse result = councilService.getCouncilOverview("10", "5");

        assertThat(result).isSameAs(overview);
        verify(memberRepository, never()).findAllByCouncilIdInWithTeacherDetails(any());
        verify(assignmentRepository, never()).findAllByCouncilIdIn(any());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getCouncilOverview", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has 3 councils in Học kỳ 1 năm học 2025-2026: council 1 is published with 5 members and 3 students; council 2 is still a draft with 5 members; council 3 is published but has only 4 members. 4 students are waiting to be assigned",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "The overview lists the 3 councils with their own members and student counts (3, 0 and 0 students), 2 incomplete councils (council 2 is not published, council 3 has fewer than 5 members) and 4 students waiting for a council")
    void UTC003_getCouncilOverview_threeCouncils_countIncompleteAndWaiting() {
        stubSemesterAndMajor();
        DefenseCouncil c1 = council(1L, CouncilStatus.PUBLISHED);
        DefenseCouncil c2 = council(2L, CouncilStatus.DRAFT);
        DefenseCouncil c3 = council(3L, CouncilStatus.PUBLISHED);
        List<DefenseCouncilMember> m1 = membersOf(c1, 5, 0L);
        List<DefenseCouncilMember> m2 = membersOf(c2, 5, 10L);
        List<DefenseCouncilMember> m3 = membersOf(c3, 4, 20L);
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(10L, 5L)).willReturn(List.of(c1, c2, c3));
        List<DefenseCouncilMember> all = new java.util.ArrayList<>(m1);
        all.addAll(m2);
        all.addAll(m3);
        given(memberRepository.findAllByCouncilIdInWithTeacherDetails(List.of(1L, 2L, 3L))).willReturn(all);
        given(assignmentRepository.findAllByCouncilIdIn(List.of(1L, 2L, 3L))).willReturn(List.of(
                DefenseAssignment.builder().council(c1).build(),
                DefenseAssignment.builder().council(c1).build(),
                DefenseAssignment.builder().council(c1).build()));
        given(thesisTopicService.countWaitingTopicsForDefense(10L, 5L)).willReturn(4L);
        DefenseCouncilResponse r1 = responseOf(c1);
        DefenseCouncilResponse r2 = responseOf(c2);
        DefenseCouncilResponse r3 = responseOf(c3);
        given(defenseCouncilMapping.toResponse(c1, m1, 3)).willReturn(r1);
        given(defenseCouncilMapping.toResponse(c2, m2, 0)).willReturn(r2);
        given(defenseCouncilMapping.toResponse(c3, m3, 0)).willReturn(r3);
        CouncilOverviewResponse overview = new CouncilOverviewResponse(List.of(r1, r2, r3), 2, 4);
        given(defenseCouncilMapping.toOverviewResponse(List.of(r1, r2, r3), 2L, 4L)).willReturn(overview);

        CouncilOverviewResponse result = councilService.getCouncilOverview("10", "5");

        assertThat(result).isSameAs(overview);
    }

    private static List<DefenseCouncilMember> membersOf(DefenseCouncil council, int count, long idBase) {
        java.util.ArrayList<DefenseCouncilMember> list = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(member(idBase + i, council, simpleTeacher(idBase + i),
                    CouncilMemberRole.COUNCIL_MEMBER));
        }
        return list;
    }

    // ===== batchCreateCouncils =====

    // batchCreateCouncils(BatchCreateCouncilRequest req)
    @Test
    @UnitTestCase(id = "UTC004", method = "batchCreateCouncils", type = Type.BOUNDARY,
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 3, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-10 08:00 (same as the start)}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC004_batchCreateCouncils_endEqualsStart_throwAppException() {
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 3, START, START);

        assertAppError(() -> councilService.batchCreateCouncils(req), ErrorCode.COUNCIL_DATES_INVALID);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "batchCreateCouncils", type = Type.ABNORMAL,
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 3, defenseStartTime: 2026-01-12 17:00, defenseEndTime: 2026-01-10 08:00 (before the start)}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC005_batchCreateCouncils_endBeforeStart_throwAppException() {
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 3, END, START);

        assertAppError(() -> councilService.batchCreateCouncils(req), ErrorCode.COUNCIL_DATES_INVALID);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "batchCreateCouncils", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 3, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC006_batchCreateCouncils_majorOutOfScope_throwAppException() {
        Major ktpm = ktpm();
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(ktpm);
        stubMajorNotAllowed(ktpm);
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 3, START, END);

        assertAppError(() -> councilService.batchCreateCouncils(req), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm already has 2 councils in Học kỳ 1 năm học 2025-2026",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 2 (equal to the existing number), defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            exception = "Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (2)")
    void UTC007_batchCreateCouncils_quantityNotGreaterThanExisting_throwAppException() {
        stubSemesterAndMajor();
        given(councilRepository.countBySemesterIdAndMajorId(10L, 5L)).willReturn(2);
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 2, START, END);

        assertAppError(() -> councilService.batchCreateCouncils(req), ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING,
                "Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (2)");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "batchCreateCouncils", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm (code KTPM) has no council in Học kỳ 1 năm học 2025-2026 (academic year 2025-2026)",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 3, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "3 draft councils are created with the codes KTPM202501, KTPM202502, KTPM202503 and the names \"HD KTPM 01\", \"HD KTPM 02\", \"HD KTPM 03\", all with the defense time from 2026-01-10 08:00 to 2026-01-12 17:00, created by the current administrator. The 3 councils are returned without members and without students")
    void UTC008_batchCreateCouncils_noExisting_createAll() {
        stubDefenseDeadline();
        stubSemesterAndMajor();
        Account creator = admin();
        given(authenticationService.getAccountInfo()).willReturn(creator);
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), anyList(), anyInt()))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 3, START, END);

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(req);

        verify(councilRepository, times(3)).save(councilCaptor.capture());
        List<DefenseCouncil> saved = councilCaptor.getAllValues();
        assertThat(saved).extracting(DefenseCouncil::getCode)
                .containsExactly("KTPM202501", "KTPM202502", "KTPM202503");
        assertThat(saved).extracting(DefenseCouncil::getName)
                .containsExactly("HD KTPM 01", "HD KTPM 02", "HD KTPM 03");
        assertThat(saved).allSatisfy(c -> {
            assertThat(c.getStatus()).isEqualTo(CouncilStatus.DRAFT);
            assertThat(c.getDefenseStartTime()).isEqualTo(START);
            assertThat(c.getDefenseEndTime()).isEqualTo(END);
            assertThat(c.getCreatedBy()).isSameAs(creator);
            assertThat(c.getMajor().getId()).isEqualTo(5L);
            assertThat(c.getSemester().getId()).isEqualTo(10L);
        });
        assertThat(result).extracting(DefenseCouncilResponse::code)
                .containsExactly("KTPM202501", "KTPM202502", "KTPM202503");
        verify(defenseCouncilMapping, times(3)).toResponse(any(DefenseCouncil.class), eq(List.of()), eq(0));
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "batchCreateCouncils", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm (code KTPM) already has 2 councils in Học kỳ 1 năm học 2025-2026",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 5, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "Only the 3 missing councils are created, numbered after the existing ones: codes KTPM202503, KTPM202504, KTPM202505 and names \"HD KTPM 03\", \"HD KTPM 04\", \"HD KTPM 05\"")
    void UTC009_batchCreateCouncils_hasExisting_createOnlyMissing() {
        stubDefenseDeadline();
        stubSemesterAndMajor();
        given(councilRepository.countBySemesterIdAndMajorId(10L, 5L)).willReturn(2);
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), anyList(), anyInt()))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 5, START, END);

        List<DefenseCouncilResponse> result = councilService.batchCreateCouncils(req);

        verify(councilRepository, times(3)).save(councilCaptor.capture());
        assertThat(councilCaptor.getAllValues()).extracting(DefenseCouncil::getCode)
                .containsExactly("KTPM202503", "KTPM202504", "KTPM202505");
        assertThat(councilCaptor.getAllValues()).extracting(DefenseCouncil::getName)
                .containsExactly("HD KTPM 03", "HD KTPM 04", "HD KTPM 05");
        assertThat(result).hasSize(3);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm (code KTPM) has no council, but a council with the code KTPM202501 already exists in the semester (created by another way)",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 2, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "The taken code is skipped: 2 councils are created with the codes KTPM202502 and KTPM202503")
    void UTC010_batchCreateCouncils_codeTaken_skipToNextNumber() {
        stubDefenseDeadline();
        stubSemesterAndMajor();
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.existsBySemesterIdAndCode(10L, "KTPM202501")).willReturn(true);
        given(councilRepository.existsBySemesterIdAndCode(10L, "KTPM202502")).willReturn(false);
        given(councilRepository.existsBySemesterIdAndCode(10L, "KTPM202503")).willReturn(false);
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), anyList(), anyInt()))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 2, START, END);

        councilService.batchCreateCouncils(req);

        verify(councilRepository, times(2)).save(councilCaptor.capture());
        assertThat(councilCaptor.getAllValues()).extracting(DefenseCouncil::getCode)
                .containsExactly("KTPM202502", "KTPM202503");
        assertThat(councilCaptor.getAllValues()).extracting(DefenseCouncil::getName)
                .containsExactly("HD KTPM 02", "HD KTPM 03");
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "The major code is \"KTPM01\" (ends with digits) and the academic year of the semester is 2025-2026",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "The trailing digits of the major code are removed: the council gets the code KTPM202501 and the name \"HD KTPM 01\"")
    void UTC011_batchCreateCouncils_majorCodeEndsWithDigits_digitsRemoved() {
        stubDefenseDeadline();
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(major(5L, "ktpm01", "Kỹ thuật phần mềm"));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), anyList(), anyInt()))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 1, START, END);

        councilService.batchCreateCouncils(req);

        verify(councilRepository).save(councilCaptor.capture());
        assertThat(councilCaptor.getValue().getCode()).isEqualTo("KTPM202501");
        assertThat(councilCaptor.getValue().getName()).isEqualTo("HD KTPM 01");
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "The major has no code and the semester has no academic year but starts on 2026-02-01",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "The prefix HD is used for the missing major code and the year of the semester start date is used: the council gets the code HD202601 and the name \"HD HD 01\"")
    void UTC012_batchCreateCouncils_noMajorCodeNoAcademicYear_useFallback() {
        stubDefenseDeadline();
        Semester sem = Semester.builder().id(10L).name(SEMESTER_NAME).startDate(LocalDate.of(2026, 2, 1)).build();
        given(semesterService.resolveSemesterEntity("10")).willReturn(sem);
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(major(5L, null, "Kỹ thuật phần mềm"));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), anyList(), anyInt()))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 1, START, END);

        councilService.batchCreateCouncils(req);

        verify(councilRepository).save(councilCaptor.capture());
        assertThat(councilCaptor.getValue().getCode()).isEqualTo("HD202601");
        assertThat(councilCaptor.getValue().getName()).isEqualTo("HD HD 01");
    }

    // ===== updateCouncil =====

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest req)
    @Test
    @UnitTestCase(id = "UTC013", method = "updateCouncil", type = Type.ABNORMAL,
            input = "councilPublicId = non-existent council identifier\n" +
                    "req = {location: \"P.302\", defenseStartTime: null, defenseEndTime: null}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC013_updateCouncil_notFound_throwAppException() {
        UpdateCouncilRequest req = new UpdateCouncilRequest("P.302", null, null);

        assertAppError(() -> councilService.updateCouncil(UUID.randomUUID(), req), ErrorCode.COUNCIL_NOT_FOUND);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 belongs to major Kỹ thuật phần mềm and the logged-in head of another major cannot manage it",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: \"P.302\", defenseStartTime: null, defenseEndTime: null}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC014_updateCouncil_majorOutOfScope_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMajorNotAllowed(council.getMajor());
        UpdateCouncilRequest req = new UpdateCouncilRequest("P.302", null, null);

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is completed",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: \"P.302\", defenseStartTime: null, defenseEndTime: null}",
            exception = "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy")
    void UTC015_updateCouncil_completedCouncil_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        UpdateCouncilRequest req = new UpdateCouncilRequest("P.302", null, null);

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is cancelled",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: \"P.302\", defenseStartTime: null, defenseEndTime: null}",
            exception = "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy")
    void UTC016_updateCouncil_cancelledCouncil_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.CANCELLED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        UpdateCouncilRequest req = new UpdateCouncilRequest("P.302", null, null);

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft whose defense starts on 2026-01-10 08:00",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: null, defenseEndTime: 2026-01-09 17:00 (before the current start)}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC017_updateCouncil_newEndBeforeExistingStart_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        UpdateCouncilRequest req = new UpdateCouncilRequest(null, null, LocalDateTime.of(2026, 1, 9, 17, 0));

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.COUNCIL_DATES_INVALID);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "updateCouncil", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is a draft",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: 2026-02-01 08:00, defenseEndTime: 2026-02-01 08:00 (same as the start)}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC018_updateCouncil_endEqualsStart_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        LocalDateTime same = LocalDateTime.of(2026, 2, 1, 8, 0);
        UpdateCouncilRequest req = new UpdateCouncilRequest(null, same, same);

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.COUNCIL_DATES_INVALID);

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "updateCouncil", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft with 2 members and 3 assigned students",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: \"  P.302 \", defenseStartTime: 2026-02-01 08:00, defenseEndTime: 2026-02-03 17:00}",
            returns = "The council is saved with the room \"P.302\" (surrounding spaces removed) and the new defense time from 2026-02-01 08:00 to 2026-02-03 17:00. The updated council is returned with its 2 members and 3 students")
    void UTC019_updateCouncil_allFields_updated() {
        stubDefenseDeadline();
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(councilRepository.save(council)).willReturn(council);
        List<DefenseCouncilMember> members = membersOf(council, 2, 30L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        given(assignmentRepository.countByCouncilId(1L)).willReturn(3);
        DefenseCouncilResponse response = responseOf(council);
        given(defenseCouncilMapping.toResponse(council, members, 3)).willReturn(response);
        LocalDateTime newStart = LocalDateTime.of(2026, 2, 1, 8, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 2, 3, 17, 0);

        DefenseCouncilResponse result = councilService.updateCouncil(council.getPublicId(),
                new UpdateCouncilRequest("  P.302 ", newStart, newEnd));

        assertThat(result).isSameAs(response);
        assertThat(council.getLocation()).isEqualTo("P.302");
        assertThat(council.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(council.getDefenseEndTime()).isEqualTo(newEnd);
        // Đổi phòng thì mọi sinh viên chưa bảo vệ xong (kể cả ca đã xếp) dùng phòng mới
        verify(scheduleGuardService).applyCouncilRoom(council);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "updateCouncil", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is published with the room P.301 and the defense time from 2026-01-10 08:00 to 2026-01-12 17:00",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: null, defenseEndTime: null}",
            returns = "Nothing is changed: the room and the defense time stay the same and the council is returned")
    void UTC020_updateCouncil_noChange_keepOldValues() {
        DefenseCouncil council = council(1L, CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(councilRepository.save(council)).willReturn(council);
        DefenseCouncilResponse response = responseOf(council);
        given(defenseCouncilMapping.toResponse(council, List.of(), 0)).willReturn(response);

        DefenseCouncilResponse result = councilService.updateCouncil(council.getPublicId(),
                new UpdateCouncilRequest(null, null, null));

        assertThat(result).isSameAs(response);
        assertThat(council.getLocation()).isEqualTo("P.301");
        assertThat(council.getDefenseStartTime()).isEqualTo(START);
        assertThat(council.getDefenseEndTime()).isEqualTo(END);
    }

    // ===== Khung bảo vệ của Hội đồng phải nằm trong mốc tổ chức bảo vệ =====

    @Test
    @UnitTestCase(id = "UTC066", method = "batchCreateCouncils", type = Type.ABNORMAL,
            precondition = "Major Kỹ thuật phần mềm has no council. The defense organization milestone runs from 00:00 01/01/2026 to 23:59 28/02/2026",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 3, defenseStartTime: 2026-02-27 08:00, defenseEndTime: 2026-03-02 17:00 (after the milestone)}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026")
    void UTC066_batchCreateCouncils_outOfDefenseDeadline_throwAppException() {
        stubSemesterAndMajor();
        stubDefenseDeadline();
        BatchCreateCouncilRequest req = new BatchCreateCouncilRequest("10", "5", 3,
                LocalDateTime.of(2026, 2, 27, 8, 0), LocalDateTime.of(2026, 3, 2, 17, 0));

        assertAppError(() -> councilService.batchCreateCouncils(req), ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC067", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The defense organization milestone runs from 00:00 01/01/2026 to 23:59 28/02/2026",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: 2025-12-31 08:00 (before the milestone), defenseEndTime: 2026-01-02 17:00}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026")
    void UTC067_updateCouncil_timeOutOfDefenseDeadline_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubDefenseDeadline();
        UpdateCouncilRequest req = new UpdateCouncilRequest(null,
                LocalDateTime.of(2025, 12, 31, 8, 0), LocalDateTime.of(2026, 1, 2, 17, 0));

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(), req), ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
        assertThat(council.getDefenseStartTime()).isEqualTo(START);
    }

    @Test
    @UnitTestCase(id = "UTC068", method = "updateCouncil", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft with the room P.301. The semester has not set the defense organization milestone",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: \"P.302\", defenseStartTime: null, defenseEndTime: null}",
            returns = "Only the room changes, so the milestone is not checked: the council is saved with the room P.302")
    void UTC068_updateCouncil_roomOnly_skipDefenseDeadline() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(councilRepository.save(council)).willReturn(council);
        given(defenseCouncilMapping.toResponse(council, List.of(), 0)).willReturn(responseOf(council));

        councilService.updateCouncil(council.getPublicId(), new UpdateCouncilRequest("P.302", null, null));

        assertThat(council.getLocation()).isEqualTo("P.302");
        verify(deadlineCheckService, never()).getToChucHoiDongBaoVeDeadline(any());
    }

    // ===== getCandidateTeachers =====

    // Giảng viên ứng viên: An (trong bộ môn KTPM, đã vào hội đồng KTPM202501), Bình (trong trường, bộ môn khác),
    // Cường (ngoài trường)
    private List<Teacher> stubCandidateTeachers() {
        stubSemesterAndMajor();
        Teacher an = teacher(101L, "Nguyễn Văn", "An", TeacherOrganization.TLU_NAME, ktpm(), "GV001");
        Teacher binh = teacher(102L, "Trần Thị", "Bình", TeacherOrganization.TLU_NAME,
                major(6L, "HTTT", "Hệ thống thông tin"), "GV002");
        Teacher cuong = teacher(103L, "Lê Văn", "Cường", "Đại học Bách Khoa", null, "GV003");
        cuong.getAccount().setEmail("cuong@gmail.com");
        DefenseCouncil assignedCouncil = council(1L, CouncilStatus.PUBLISHED);
        given(memberRepository.findAllByCouncilSemesterId(10L))
                .willReturn(List.of(member(1L, assignedCouncil, an, CouncilMemberRole.CHAIRPERSON)));
        given(accountQueryService.findAllTeachersWithDetails()).willReturn(List.of(an, binh, cuong));
        // lenient: case lọc không còn giảng viên nào thì mapper không được gọi
        lenient().doAnswer(inv -> {
            Teacher t = inv.getArgument(0);
            String fullName = t.getAccount().getFirstName() + " " + t.getAccount().getLastName();
            return new TeacherCandidateResponse(t.getId(), null, t.getTeacherCode(), fullName, null, null,
                    "TS.", t.getOrganization(), null, inv.getArgument(1), true, inv.getArgument(2),
                    inv.getArgument(3));
        }).when(defenseCouncilMapping).toTeacherCandidateResponse(any(Teacher.class), anyString(), anyBoolean(), anyList());
        return List.of(an, binh, cuong);
    }

    // getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
    @Test
    @UnitTestCase(id = "UTC021", method = "getCandidateTeachers", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = null",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC021_getCandidateTeachers_majorOutOfScope_throwAppException() {
        Major ktpm = ktpm();
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(ktpm);
        stubMajorNotAllowed(ktpm);

        assertAppError(() -> councilService.getCandidateTeachers("10", "5", null, false, null),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(accountQueryService, never()).findAllTeachersWithDetails();
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "3 lecturers exist: Nguyễn Văn An (inside major Kỹ thuật phần mềm, already a member of council KTPM202501), Trần Thị Bình (inside the university, another major) and Lê Văn Cường (outside the university)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = null",
            returns = "The 3 lecturers are returned sorted by full name: Lê Văn Cường (outside the university, not assigned), Nguyễn Văn An (inside the major, assigned to council KTPM202501), Trần Thị Bình (inside the university but outside the major, not assigned)")
    void UTC022_getCandidateTeachers_noFilter_returnAllSortedByName() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName)
                .containsExactly("Lê Văn Cường", "Nguyễn Văn An", "Trần Thị Bình");
        assertThat(result).extracting(TeacherCandidateResponse::scope)
                .containsExactly("EXTERNAL", "IN_MAJOR", "OUT_MAJOR");
        assertThat(result).extracting(TeacherCandidateResponse::isAssigned)
                .containsExactly(false, true, false);
        assertThat(result.get(1).assignedCouncilCodes()).containsExactly("KTPM202501");
        assertThat(result.get(0).assignedCouncilCodes()).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "3 lecturers exist: Nguyễn Văn An (inside major Kỹ thuật phần mềm), Trần Thị Bình (another major) and Lê Văn Cường (outside the university)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = \" in_major \"\n" +
                    "assignedOnly = false\n" +
                    "keyword = null",
            returns = "Only lecturer Nguyễn Văn An (inside the major) is returned (the scope ignores letter case and surrounding spaces)")
    void UTC023_getCandidateTeachers_scopeInMajor_returnInMajorOnly() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", " in_major ", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName).containsExactly("Nguyễn Văn An");
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "3 lecturers exist: Nguyễn Văn An (inside major Kỹ thuật phần mềm), Trần Thị Bình (another major of the university) and Lê Văn Cường (outside the university)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = \"OUT_MAJOR\"\n" +
                    "assignedOnly = false\n" +
                    "keyword = null",
            returns = "Only lecturer Trần Thị Bình (inside the university but outside the major) is returned")
    void UTC024_getCandidateTeachers_scopeOutMajor_returnOutMajorOnly() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", "OUT_MAJOR", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName).containsExactly("Trần Thị Bình");
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "3 lecturers exist: Nguyễn Văn An (inside major Kỹ thuật phần mềm), Trần Thị Bình (another major of the university) and Lê Văn Cường (outside the university)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = \"EXTERNAL\"\n" +
                    "assignedOnly = false\n" +
                    "keyword = null",
            returns = "Only lecturer Lê Văn Cường (outside the university) is returned")
    void UTC025_getCandidateTeachers_scopeExternal_returnExternalOnly() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", "EXTERNAL", false, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName).containsExactly("Lê Văn Cường");
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Only lecturer Nguyễn Văn An is already a member of a council in this semester",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = true\n" +
                    "keyword = null",
            returns = "Only lecturer Nguyễn Văn An (already assigned to council KTPM202501) is returned")
    void UTC026_getCandidateTeachers_assignedOnly_returnAssignedOnly() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, true, null);

        assertThat(result).extracting(TeacherCandidateResponse::fullName).containsExactly("Nguyễn Văn An");
        assertThat(result.get(0).isAssigned()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "3 lecturers exist: Nguyễn Văn An, Trần Thị Bình and Lê Văn Cường",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"  CƯỜNG \"",
            returns = "Only lecturer Lê Văn Cường is returned (the search ignores letter case and surrounding spaces)")
    void UTC027_getCandidateTeachers_keyword_filterByName() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "  CƯỜNG ");

        assertThat(result).extracting(TeacherCandidateResponse::fullName).containsExactly("Lê Văn Cường");
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "getCandidateTeachers", type = Type.BOUNDARY,
            precondition = "3 lecturers exist: Nguyễn Văn An (teacher code GV001), Trần Thị Bình (GV002) and Lê Văn Cường (GV003)",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"không có ai\"",
            returns = "The returned list is empty")
    void UTC028_getCandidateTeachers_keywordNoMatch_returnEmpty() {
        stubCandidateTeachers();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "không có ai");

        assertThat(result).isEmpty();
    }

    // ===== assignCouncilMembers =====

    // assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest req)
    @Test
    @UnitTestCase(id = "UTC029", method = "assignCouncilMembers", type = Type.ABNORMAL,
            input = "councilPublicId = non-existent council identifier\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC029_assignCouncilMembers_notFound_throwAppException() {
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(UUID.randomUUID(), req), ErrorCode.COUNCIL_NOT_FOUND);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 belongs to major Kỹ thuật phần mềm and the logged-in head of another major cannot manage it",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC030_assignCouncilMembers_majorOutOfScope_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMajorNotAllowed(council.getMajor());
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is completed",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            exception = "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy")
    void UTC031_assignCouncilMembers_completedCouncil_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 102 as Chủ tịch]}",
            exception = "Hội đồng chỉ được có tối đa 1 Chủ tịch")
    void UTC032_assignCouncilMembers_twoChairpersons_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Thư ký, teacher 102 as Thư ký]}",
            exception = "Hội đồng chỉ được có tối đa 1 Thư ký")
    void UTC033_assignCouncilMembers_twoSecretaries_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.SECRETARY), slot(102L, CouncilMemberRole.SECRETARY)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_SECRETARY_LIMIT_EXCEEDED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "assignCouncilMembers", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is a draft",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [4 different teachers, all as Ủy viên]}",
            exception = "Hội đồng chỉ được có tối đa 3 Ủy viên")
    void UTC034_assignCouncilMembers_fourMembers_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.COUNCIL_MEMBER), slot(102L, CouncilMemberRole.COUNCIL_MEMBER),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_MEMBER_LIMIT_EXCEEDED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 101 as Thư ký]}",
            exception = "Một giảng viên không thể giữ nhiều vai trò trong cùng một Hội đồng")
    void UTC035_assignCouncilMembers_duplicateTeacher_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(101L, CouncilMemberRole.SECRETARY)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_DUPLICATE_TEACHER);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is already published",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [1 Chủ tịch, 1 Thư ký, 2 Ủy viên] (only 4 members)}",
            exception = "Hội đồng đã công bố chỉ được thay thế thành viên, phải giữ đủ 1 Chủ tịch, 1 Thư ký và 3 Ủy viên")
    void UTC036_assignCouncilMembers_publishedWithFewerMembers_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_PUBLISHED_REQUIRES_FULL_MEMBERS);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 has a member (teacher 109) who is already assigned as an examiner of a student",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch] (teacher 109 is removed)}",
            exception = "Không thể thay thành viên đã được phân công phản biện hoặc đã có phiếu chấm Hội đồng")
    void UTC037_assignCouncilMembers_removeMemberWhoIsExaminer_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        DefenseCouncilMember existing = member(9L, council, simpleTeacher(109L), CouncilMemberRole.COUNCIL_MEMBER);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(existing));
        given(examinerAssignmentRepository.existsByCouncilMemberId(9L)).willReturn(true);
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_MEMBER_CANNOT_BE_REPLACED);

        verify(memberRepository, never()).deleteAll(any());
        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 has a member (teacher 109) who has already submitted a council evaluation sheet",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch] (teacher 109 is removed)}",
            exception = "Không thể thay thành viên đã được phân công phản biện hoặc đã có phiếu chấm Hội đồng")
    void UTC038_assignCouncilMembers_removeMemberWithSheet_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        DefenseCouncilMember existing = member(9L, council, simpleTeacher(109L), CouncilMemberRole.COUNCIL_MEMBER);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(existing));
        given(examinerAssignmentRepository.existsByCouncilMemberId(9L)).willReturn(false);
        given(memberRepository.existsCouncilSheetByTeacherInCouncil(1L, 109L)).willReturn(true);
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_MEMBER_CANNOT_BE_REPLACED);

        verify(memberRepository, never()).deleteAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft without member. Teacher 101 does not exist in the system",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [non-existent teacher 101 as Chủ tịch]}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC039_assignCouncilMembers_teacherNotFound_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req), ErrorCode.TEACHER_NOT_FOUND);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "assignCouncilMembers", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft without member and without student. 5 lecturers with active accounts exist",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 102 as Thư ký, teachers 103, 104, 105 as Ủy viên]}",
            returns = "The 5 members are saved with their roles and the council becomes published (a publishing time is recorded). The council is returned with 5 members and 0 students")
    void UTC040_assignCouncilMembers_fiveMembers_councilPublished() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        for (long id = 101L; id <= 105L; id++) {
            given(accountQueryService.findTeacherById(id)).willReturn(Optional.of(simpleTeacher(id)));
        }
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
        given(councilRepository.save(council)).willReturn(council);
        DefenseCouncilResponse response = responseOf(council);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(0))).willReturn(response);
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER),
                slot(105L, CouncilMemberRole.COUNCIL_MEMBER)));

        DefenseCouncilResponse result = councilService.assignCouncilMembers(council.getPublicId(), req);

        assertThat(result).isSameAs(response);
        verify(defenseCouncilMapping).toResponse(eq(council), membersCaptor.capture(), eq(0));
        assertThat(membersCaptor.getValue()).hasSize(5);
        assertThat(membersCaptor.getValue()).extracting(m -> m.getTeacher().getId())
                .containsExactly(101L, 102L, 103L, 104L, 105L);
        assertThat(membersCaptor.getValue()).extracting(DefenseCouncilMember::getRole).containsExactly(
                CouncilMemberRole.CHAIRPERSON, CouncilMemberRole.SECRETARY, CouncilMemberRole.COUNCIL_MEMBER,
                CouncilMemberRole.COUNCIL_MEMBER, CouncilMemberRole.COUNCIL_MEMBER);
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.PUBLISHED);
        assertThat(council.getPublishedAt()).isNotNull();
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "assignCouncilMembers", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is a draft without member. 3 lecturers with active accounts exist",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 102 as Thư ký, teacher 103 as Ủy viên]}",
            returns = "The 3 members are saved but the council stays a draft (fewer than 5 members) and no publishing time is recorded")
    void UTC041_assignCouncilMembers_threeMembers_councilStaysDraft() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        for (long id = 101L; id <= 103L; id++) {
            given(accountQueryService.findTeacherById(id)).willReturn(Optional.of(simpleTeacher(id)));
        }
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
        given(councilRepository.save(council)).willReturn(council);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(0))).willReturn(responseOf(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER)));

        councilService.assignCouncilMembers(council.getPublicId(), req);

        verify(defenseCouncilMapping).toResponse(eq(council), membersCaptor.capture(), eq(0));
        assertThat(membersCaptor.getValue()).hasSize(3);
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.DRAFT);
        assertThat(council.getPublishedAt()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "assignCouncilMembers", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft without member. The account of lecturer 101 is locked",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            returns = "The locked account of lecturer 101 is activated automatically and the lecturer is added to the council as Chủ tịch")
    void UTC042_assignCouncilMembers_lockedAccount_accountActivated() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Teacher locked = simpleTeacher(101L);
        locked.getAccount().setStatus(false);
        given(accountQueryService.findTeacherById(101L)).willReturn(Optional.of(locked));
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
        given(councilRepository.save(council)).willReturn(council);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(0))).willReturn(responseOf(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        councilService.assignCouncilMembers(council.getPublicId(), req);

        verify(accountRoleService).activateAccount(1101L);
        verify(memberRepository).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "assignCouncilMembers", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is published with 5 members (teachers 101 to 105). The member teacher 105 has no examiner assignment and no evaluation sheet. Lecturer 106 exists",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teachers 101 to 104 with the same roles, teacher 106 as Ủy viên replacing teacher 105]}",
            returns = "Teacher 105 is removed and teacher 106 is added as Ủy viên. The 4 other members are kept unchanged. The council stays published with its original publishing time and 5 members")
    void UTC043_assignCouncilMembers_publishedReplaceOneMember_replacedAndStillPublished() {
        DefenseCouncil council = council(1L, CouncilStatus.PUBLISHED);
        LocalDateTime publishedAt = LocalDateTime.of(2025, 12, 1, 9, 0);
        council.setPublishedAt(publishedAt);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        DefenseCouncilMember m1 = member(1L, council, simpleTeacher(101L), CouncilMemberRole.CHAIRPERSON);
        DefenseCouncilMember m2 = member(2L, council, simpleTeacher(102L), CouncilMemberRole.SECRETARY);
        DefenseCouncilMember m3 = member(3L, council, simpleTeacher(103L), CouncilMemberRole.COUNCIL_MEMBER);
        DefenseCouncilMember m4 = member(4L, council, simpleTeacher(104L), CouncilMemberRole.COUNCIL_MEMBER);
        DefenseCouncilMember m5 = member(5L, council, simpleTeacher(105L), CouncilMemberRole.COUNCIL_MEMBER);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(m1, m2, m3, m4, m5));
        given(accountQueryService.findTeacherById(106L)).willReturn(Optional.of(simpleTeacher(106L)));
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
        given(councilRepository.save(council)).willReturn(council);
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(2))).willReturn(responseOf(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER),
                slot(106L, CouncilMemberRole.COUNCIL_MEMBER)));

        councilService.assignCouncilMembers(council.getPublicId(), req);

        verify(memberRepository).deleteAll(List.of(m5));
        verify(memberRepository).flush();
        verify(defenseCouncilMapping).toResponse(eq(council), membersCaptor.capture(), eq(2));
        assertThat(membersCaptor.getValue()).extracting(m -> m.getTeacher().getId())
                .containsExactly(101L, 102L, 103L, 104L, 106L);
        assertThat(membersCaptor.getValue().subList(0, 4)).containsExactly(m1, m2, m3, m4);
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.PUBLISHED);
        assertThat(council.getPublishedAt()).isEqualTo(publishedAt);
    }

    @Test
    @UnitTestCase(id = "UTC044", method = "assignCouncilMembers", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft with 1 member: teacher 101 as Ủy viên",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            returns = "The existing member teacher 101 is kept (no new record) and its role becomes Chủ tịch. No member is removed")
    void UTC044_assignCouncilMembers_existingMemberRoleChanged_roleUpdated() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        DefenseCouncilMember existing = member(1L, council, simpleTeacher(101L), CouncilMemberRole.COUNCIL_MEMBER);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(existing));
        given(memberRepository.save(existing)).willReturn(existing);
        given(councilRepository.save(council)).willReturn(council);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(0))).willReturn(responseOf(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)));

        councilService.assignCouncilMembers(council.getPublicId(), req);

        assertThat(existing.getRole()).isEqualTo(CouncilMemberRole.CHAIRPERSON);
        verify(memberRepository).save(existing);
        verify(memberRepository, never()).deleteAll(any());
        verify(accountQueryService, never()).findTeacherById(any());
    }

    // ===== getEligibleStudents =====

    // getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC045", method = "getEligibleStudents", type = Type.ABNORMAL,
            precondition = "The head of another major (not Kỹ thuật phần mềm) is logged in",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "assigned = false\n" +
                    "pageable = page 0, size 10",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC045_getEligibleStudents_majorOutOfScope_throwAppException() {
        Major ktpm = ktpm();
        given(semesterService.resolveSemesterEntity("10")).willReturn(semester());
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(ktpm);
        stubMajorNotAllowed(ktpm);

        assertAppError(() -> councilService.getEligibleStudents("10", "5", false, PageRequest.of(0, 10)),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(thesisTopicService, never()).getEligibleTopicsForDefense(any(), any(), anyBoolean(), any());
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "getEligibleStudents", type = Type.NORMAL,
            precondition = "2 students are eligible for the defense in Học kỳ 1 năm học 2025-2026 of major Kỹ thuật phần mềm: the first one is already assigned to council HD KTPM 01, the second one is not assigned yet",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "assigned = false\n" +
                    "pageable = page 0, size 10",
            returns = "The first page contains 2 students: the first one with its council assignment (council HD KTPM 01) and the second one without any council")
    void UTC046_getEligibleStudents_twoTopics_mapWithAssignments() {
        stubSemesterAndMajor();
        Pageable pageable = PageRequest.of(0, 10);
        ThesisTopic t1 = eligibleTopic(1L);
        ThesisTopic t2 = eligibleTopic(2L);
        given(thesisTopicService.getEligibleTopicsForDefense(10L, 5L, false, pageable))
                .willReturn(new PageImpl<>(List.of(t1, t2), pageable, 2));
        DefenseAssignment a1 = DefenseAssignment.builder().council(council(1L, CouncilStatus.DRAFT)).thesisTopic(t1).build();
        given(assignmentRepository.findByThesisTopicId(1L)).willReturn(Optional.of(a1));
        given(assignmentRepository.findByThesisTopicId(2L)).willReturn(Optional.empty());
        EligibleStudentTopicResponse r1 = new EligibleStudentTopicResponse(a1.getPublicId(), t1.getPublicId(), "2251171",
                "Sinh viên 1", "64KTPM1", "Đề tài 1", "GV", "GV001", true, "KTPM202501", "HD KTPM 01");
        EligibleStudentTopicResponse r2 = new EligibleStudentTopicResponse(null, t2.getPublicId(), "2251172",
                "Sinh viên 2", "64KTPM1", "Đề tài 2", "GV", "GV001", false, null, null);
        given(defenseCouncilMapping.toEligibleStudentTopicResponse(t1, a1)).willReturn(r1);
        given(defenseCouncilMapping.toEligibleStudentTopicResponse(t2, null)).willReturn(r2);

        Page<EligibleStudentTopicResponse> result = councilService.getEligibleStudents("10", "5", false, pageable);

        assertThat(result.getContent()).containsExactly(r1, r2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent().get(0).councilCode()).isEqualTo("KTPM202501");
        assertThat(result.getContent().get(1).isAssigned()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "getEligibleStudents", type = Type.BOUNDARY,
            precondition = "No student has been assigned to a council in Học kỳ 1 năm học 2025-2026 of major Kỹ thuật phần mềm",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "assigned = true\n" +
                    "pageable = page 0, size 10",
            returns = "Only students already assigned to a council are searched and the returned page is empty")
    void UTC047_getEligibleStudents_assignedTrueNoStudent_returnEmptyPage() {
        stubSemesterAndMajor();
        Pageable pageable = PageRequest.of(0, 10);
        given(thesisTopicService.getEligibleTopicsForDefense(10L, 5L, true, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<EligibleStudentTopicResponse> result = councilService.getEligibleStudents("10", "5", true, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(thesisTopicService).getEligibleTopicsForDefense(eq(10L), eq(5L), eq(true), eq(pageable));
    }

    // ===== assignStudentsToCouncil =====

    // assignStudentsToCouncil(UUID councilPublicId, AssignStudentsRequest req)
    @Test
    @UnitTestCase(id = "UTC048", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            input = "councilPublicId = non-existent council identifier\n" +
                    "req = {thesisTopicPublicIds: [topic of student 2251171]}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC048_assignStudentsToCouncil_councilNotFound_throwAppException() {
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(UUID.randomUUID()));

        assertAppError(() -> councilService.assignStudentsToCouncil(UUID.randomUUID(), req), ErrorCode.COUNCIL_NOT_FOUND);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 belongs to major Kỹ thuật phần mềm and the logged-in head of another major cannot manage it",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of student 2251171]}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC049_assignStudentsToCouncil_majorOutOfScope_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubMajorNotAllowed(council.getMajor());
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(UUID.randomUUID()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is completed",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of student 2251171]}",
            exception = "Chỉ được gán sinh viên vào Hội đồng ở trạng thái Bản nháp hoặc Đã công bố")
    void UTC050_assignStudentsToCouncil_completedCouncil_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(UUID.randomUUID()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.COUNCIL_NOT_ACCEPTING_STUDENTS);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The selected thesis topic does not exist",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [non-existent thesis topic]}",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC051_assignStudentsToCouncil_topicNotFound_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(UUID.randomUUID()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.THESIS_TOPIC_NOT_FOUND);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 belongs to major Kỹ thuật phần mềm. The student of the selected thesis topic belongs to another major",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of a student of another major]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC052_assignStudentsToCouncil_otherMajor_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = topic(1L, major(6L, "HTTT", "Hệ thống thông tin"),
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC053", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 belongs to Học kỳ 1 năm học 2025-2026. The selected thesis topic belongs to another semester",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of another semester]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC053_assignStudentsToCouncil_otherSemester_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = eligibleTopic(1L);
        topic.setSemester(Semester.builder().id(11L).name("Học kỳ 2 năm học 2025-2026").build());
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The student of the selected thesis topic has not yet had the report approved (stage Đã duyệt đề cương)",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic whose report is not approved]}",
            exception = "Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ")
    void UTC054_assignStudentsToCouncil_reportNotApproved_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = topic(1L, ktpm(), ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC055", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The student of the selected thesis topic has been disqualified in this semester",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of a disqualified student]}",
            exception = "Sinh viên đang bị đình chỉ trong học kỳ này")
    void UTC055_assignStudentsToCouncil_studentDisqualified_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = topic(1L, ktpm(), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.DISQUALIFIED);
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_STUDENT_SUSPENDED);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The selected thesis topic has been cancelled",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [cancelled topic]}",
            exception = "Sinh viên đang bị đình chỉ trong học kỳ này")
    void UTC056_assignStudentsToCouncil_topicCancelled_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = topic(1L, ktpm(), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.CANCELLED);
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_STUDENT_SUSPENDED);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "assignStudentsToCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft. The selected student is already assigned to another council",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic already assigned to a council]}",
            exception = "Đề tài đã được gán vào một Hội đồng khác")
    void UTC057_assignStudentsToCouncil_alreadyAssigned_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic topic = eligibleTopic(1L);
        given(thesisTopicService.getTopicByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        given(assignmentRepository.existsByThesisTopicId(1L)).willReturn(true);
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(topic.getPublicId()));

        assertAppError(() -> councilService.assignStudentsToCouncil(council.getPublicId(), req),
                ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "assignStudentsToCouncil", type = Type.NORMAL,
            precondition = "Council HD KTPM 01 is a draft in room P.301 with 5 members. 2 students of major Kỹ thuật phần mềm have their report approved and are not assigned to any council",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of student 1, topic of student 2]}",
            returns = "The 2 students are assigned to the council with the status Đã gán vào hội đồng, the room P.301 of the council, assigned by the current administrator. The council is returned with its members and its student count")
    void UTC058_assignStudentsToCouncil_validTopics_assignmentsSaved() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Account creator = admin();
        given(authenticationService.getAccountInfo()).willReturn(creator);
        ThesisTopic t1 = eligibleTopic(1L);
        ThesisTopic t2 = eligibleTopic(2L);
        given(thesisTopicService.getTopicByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(thesisTopicService.getTopicByPublicId(t2.getPublicId())).willReturn(Optional.of(t2));
        given(assignmentRepository.existsByThesisTopicId(1L)).willReturn(false);
        given(assignmentRepository.existsByThesisTopicId(2L)).willReturn(false);
        List<DefenseCouncilMember> members = membersOf(council, 5, 40L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);
        DefenseCouncilResponse response = responseOf(council);
        given(defenseCouncilMapping.toResponse(council, members, 2)).willReturn(response);
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(t1.getPublicId(), t2.getPublicId()));

        DefenseCouncilResponse result = councilService.assignStudentsToCouncil(council.getPublicId(), req);

        assertThat(result).isSameAs(response);
        verify(assignmentRepository, times(2)).save(assignmentCaptor.capture());
        List<DefenseAssignment> saved = assignmentCaptor.getAllValues();
        assertThat(saved).extracting(DefenseAssignment::getThesisTopic).containsExactly(t1, t2);
        assertThat(saved).allSatisfy(a -> {
            assertThat(a.getCouncil()).isSameAs(council);
            assertThat(a.getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
            assertThat(a.getRoom()).isEqualTo("P.301");
            assertThat(a.getAssignedBy()).isSameAs(creator);
            assertThat(a.getAssignedAt()).isNotNull();
        });
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "assignStudentsToCouncil", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is already published. 1 student of major Kỹ thuật phần mềm has the report approved and is not assigned to any council",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {thesisTopicPublicIds: [topic of student 1]}",
            returns = "The student is also accepted by a published council and is assigned to it with the status Đã gán vào hội đồng")
    void UTC059_assignStudentsToCouncil_publishedCouncil_assignmentSaved() {
        DefenseCouncil council = council(1L, CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        ThesisTopic t1 = eligibleTopic(1L);
        given(thesisTopicService.getTopicByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(assignmentRepository.existsByThesisTopicId(1L)).willReturn(false);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), anyInt())).willReturn(responseOf(council));
        AssignStudentsRequest req = new AssignStudentsRequest(List.of(t1.getPublicId()));

        councilService.assignStudentsToCouncil(council.getPublicId(), req);

        verify(assignmentRepository).save(assignmentCaptor.capture());
        assertThat(assignmentCaptor.getValue().getThesisTopic()).isSameAs(t1);
        assertThat(assignmentCaptor.getValue().getDefenseStatus()).isEqualTo(DefenseStatus.ASSIGNED_TO_COUNCIL);
    }

    // ===== removeStudentAssignment =====

    // removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    private DefenseAssignment assignment(DefenseStatus status) {
        DefenseCouncil council = council(1L, CouncilStatus.PUBLISHED);
        return DefenseAssignment.builder().id(7L).council(council).thesisTopic(eligibleTopic(1L))
                .defenseStatus(status).build();
    }

    @Test
    @UnitTestCase(id = "UTC060", method = "removeStudentAssignment", type = Type.ABNORMAL,
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = non-existent assignment of a student",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC060_removeStudentAssignment_notFound_throwAppException() {
        assertAppError(() -> councilService.removeStudentAssignment(UUID.randomUUID(), UUID.randomUUID()),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(assignmentRepository, never()).delete(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "The student is assigned to council HD KTPM 01 of major Kỹ thuật phần mềm and the logged-in head of another major cannot manage it",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = assignment of student 1",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC061_removeStudentAssignment_majorOutOfScope_throwAppException() {
        DefenseAssignment assignment = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = assignment.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignment.getPublicId(), councilId))
                .willReturn(Optional.of(assignment));
        stubMajorNotAllowed(assignment.getCouncil().getMajor());

        assertAppError(() -> councilService.removeStudentAssignment(councilId, assignment.getPublicId()),
                ErrorCode.MAJOR_NOT_IN_SCOPE);

        verify(assignmentRepository, never()).delete(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC062", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "The student already has a scheduled defense slot",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = assignment of student 1",
            exception = "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ")
    void UTC062_removeStudentAssignment_alreadyScheduled_throwAppException() {
        DefenseAssignment assignment = assignment(DefenseStatus.SCHEDULED);
        UUID councilId = assignment.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignment.getPublicId(), councilId))
                .willReturn(Optional.of(assignment));

        assertAppError(() -> councilService.removeStudentAssignment(councilId, assignment.getPublicId()),
                ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);

        verify(assignmentRepository, never()).delete(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC063", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "The student is already assigned to an examiner",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = assignment of student 1",
            exception = "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ")
    void UTC063_removeStudentAssignment_hasExaminer_throwAppException() {
        DefenseAssignment assignment = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = assignment.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignment.getPublicId(), councilId))
                .willReturn(Optional.of(assignment));
        given(examinerAssignmentRepository.existsByDefenseAssignmentId(7L)).willReturn(true);

        assertAppError(() -> councilService.removeStudentAssignment(councilId, assignment.getPublicId()),
                ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);

        verify(assignmentRepository, never()).delete(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC064", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "The student has no examiner assignment but an examiner evaluation sheet already exists for the thesis topic",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = assignment of student 1",
            exception = "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ")
    void UTC064_removeStudentAssignment_hasExaminerSheet_throwAppException() {
        DefenseAssignment assignment = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = assignment.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignment.getPublicId(), councilId))
                .willReturn(Optional.of(assignment));
        given(examinerAssignmentRepository.existsByDefenseAssignmentId(7L)).willReturn(false);
        given(assignmentRepository.existsExaminerSheetByTopicId(1L)).willReturn(true);

        assertAppError(() -> councilService.removeStudentAssignment(councilId, assignment.getPublicId()),
                ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);

        verify(assignmentRepository, never()).delete(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC065", method = "removeStudentAssignment", type = Type.NORMAL,
            precondition = "The student is assigned to council HD KTPM 01 with no examiner, no examiner sheet and no scheduled defense slot",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "assignmentPublicId = assignment of student 1",
            returns = "The student is removed from the council")
    void UTC065_removeStudentAssignment_valid_assignmentDeleted() {
        DefenseAssignment assignment = assignment(DefenseStatus.ASSIGNED_TO_COUNCIL);
        UUID councilId = assignment.getCouncil().getPublicId();
        given(assignmentRepository.findByPublicIdAndCouncilPublicId(assignment.getPublicId(), councilId))
                .willReturn(Optional.of(assignment));

        councilService.removeStudentAssignment(councilId, assignment.getPublicId());

        verify(assignmentRepository).delete(assignment);
    }

    // ===== transferAssignments =====

    // Sinh viên đang ở Hội đồng nguồn KTPM202501 (id 1), chưa có GVPB / phiếu chấm phản biện
    private DefenseAssignment assignedStudent(Long id, DefenseCouncil source, ThesisTopic topic) {
        return DefenseAssignment.builder().id(id).council(source).thesisTopic(topic).room(source.getLocation())
                .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL).build();
    }

    private DefenseCouncil targetCouncil(CouncilStatus status) {
        DefenseCouncil target = council(2L, status);
        target.setLocation("P.402");
        return target;
    }

    // transferAssignments(UUID targetCouncilPublicId, TransferAssignmentsRequest req)
    @Test
    @UnitTestCase(id = "UTC069", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The target council does not exist",
            input = "targetCouncilPublicId = non-existent council\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC069_transferAssignments_targetNotFound_throwAppException() {
        UUID targetId = UUID.randomUUID();
        UUID assignmentId = UUID.randomUUID();
        given(defenseLockService.lockForTransfer(targetId, List.of(assignmentId))).willReturn(Set.of());
        given(councilRepository.findByPublicId(targetId)).willReturn(Optional.empty());

        assertAppError(() -> councilService.transferAssignments(targetId,
                new TransferAssignmentsRequest(List.of(assignmentId))), ErrorCode.COUNCIL_NOT_FOUND);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC070", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The target council KTPM202502 has already finished (Đã kết thúc)",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Chỉ được gán sinh viên vào Hội đồng ở trạng thái Bản nháp hoặc Đã công bố")
    void UTC070_transferAssignments_targetCompleted_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.COMPLETED);
        UUID assignmentId = UUID.randomUUID();
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(assignmentId))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(assignmentId))), ErrorCode.COUNCIL_NOT_ACCEPTING_STUDENTS);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC071", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The target council KTPM202502 is published; the selected student assignment no longer exists",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [non-existent assignment]}",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC071_transferAssignments_assignmentNotFound_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        UUID assignmentId = UUID.randomUUID();
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(assignmentId))).willReturn(Set.of(2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(assignmentId)).willReturn(Optional.empty());

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(assignmentId))), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC072", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "Student 1 is already in the target council KTPM202502",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Sinh viên đã thuộc Hội đồng KTPM202502")
    void UTC072_transferAssignments_alreadyInTarget_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        DefenseAssignment a = assignedStudent(7L, target, eligibleTopic(1L));
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                        new TransferAssignmentsRequest(List.of(a.getPublicId()))),
                ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID, "Sinh viên đã thuộc Hội đồng KTPM202502");

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC073", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "While the list was open, student 1 was moved by another user from council KTPM202501 to council KTPM202503",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Sinh viên vừa được người khác chuyển Hội đồng, vui lòng tải lại danh sách")
    void UTC073_transferAssignments_movedByOtherUser_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        DefenseAssignment a = assignedStudent(7L, council(3L, CouncilStatus.PUBLISHED), eligibleTopic(1L));
        // Lúc khóa, sinh viên còn ở Hội đồng 1 nên chỉ Hội đồng 1 và 2 bị khóa
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                        new TransferAssignmentsRequest(List.of(a.getPublicId()))),
                ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID,
                "Sinh viên vừa được người khác chuyển Hội đồng, vui lòng tải lại danh sách");

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC074", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "Student 1 of council KTPM202501 already has a scheduled defense slot",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ")
    void UTC074_transferAssignments_alreadyScheduled_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        DefenseAssignment a = assignedStudent(7L, council(1L, CouncilStatus.PUBLISHED), eligibleTopic(1L));
        a.setDefenseStatus(DefenseStatus.SCHEDULED);
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(a.getPublicId()))), ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC075", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "Student 1 of council KTPM202501 (major Kỹ thuật phần mềm) has no examiner yet, "
                    + "but the target council KTPM202502 belongs to major Hệ thống thông tin",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC075_transferAssignments_targetOtherMajor_throwAppException() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        target.setMajor(major(6L, "HTTT", "Hệ thống thông tin"));
        DefenseAssignment a = assignedStudent(7L, council(1L, CouncilStatus.PUBLISHED), eligibleTopic(1L));
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(a.getPublicId()))), ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }

    @Test
    @UnitTestCase(id = "UTC076", method = "transferAssignments", type = Type.NORMAL,
            precondition = "The target council KTPM202502 (room \"P.402\") is published and has 4 students. "
                    + "Students 1 and 2 of council KTPM202501 (room \"P.301\") have an approved report, no examiner and no examiner sheet. "
                    + "The administrator is logged in",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1, assignment of student 2, assignment of student 1 again]}",
            returns = "Students 1 and 2 are moved to council KTPM202502 once each, use room \"P.402\" and are recorded as assigned by the administrator; "
                    + "the council KTPM202502 is returned with 4 students")
    void UTC076_transferAssignments_twoStudentsWithDuplicate_moveEachOnce() {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        DefenseCouncil source = council(1L, CouncilStatus.PUBLISHED);
        DefenseAssignment a1 = assignedStudent(7L, source, eligibleTopic(1L));
        DefenseAssignment a2 = assignedStudent(8L, source, eligibleTopic(2L));
        List<UUID> distinct = List.of(a1.getPublicId(), a2.getPublicId());
        given(defenseLockService.lockForTransfer(target.getPublicId(), distinct)).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a1.getPublicId())).willReturn(Optional.of(a1));
        given(assignmentRepository.findByPublicId(a2.getPublicId())).willReturn(Optional.of(a2));
        Account admin = admin();
        given(authenticationService.getAccountInfo()).willReturn(admin);
        List<DefenseCouncilMember> members = membersOf(target, 5, 50L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(members);
        given(assignmentRepository.countByCouncilId(2L)).willReturn(4);
        DefenseCouncilResponse response = responseOf(target);
        given(defenseCouncilMapping.toResponse(target, members, 4)).willReturn(response);

        DefenseCouncilResponse result = councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(a1.getPublicId(), a2.getPublicId(), a1.getPublicId())));

        assertThat(result).isSameAs(response);
        verify(defenseLockService).lockForTransfer(eq(target.getPublicId()), eq(distinct));
        verify(assignmentRepository, times(2)).save(assignmentCaptor.capture());
        assertThat(assignmentCaptor.getAllValues()).containsExactly(a1, a2);
        for (DefenseAssignment moved : List.of(a1, a2)) {
            assertThat(moved.getCouncil()).isSameAs(target);
            assertThat(moved.getRoom()).isEqualTo("P.402");
            assertThat(moved.getAssignedBy()).isSameAs(admin);
            assertThat(moved.getAssignedAt()).isNotNull();
        }
    }

    @Test
    @UnitTestCase(id = "UTC077", method = "transferAssignments", type = Type.NORMAL,
            precondition = "The target council KTPM202502 is still a draft (Bản nháp) with no student. "
                    + "Student 1 of council KTPM202501 has an approved report, no examiner and no examiner sheet",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            returns = "Student 1 is moved to the draft council KTPM202502 with room \"P.402\"")
    void UTC077_transferAssignments_draftTarget_studentMoved() {
        DefenseCouncil target = targetCouncil(CouncilStatus.DRAFT);
        DefenseAssignment a = assignedStudent(7L, council(1L, CouncilStatus.PUBLISHED), eligibleTopic(1L));
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(2L)).willReturn(1);

        councilService.transferAssignments(target.getPublicId(), new TransferAssignmentsRequest(List.of(a.getPublicId())));

        verify(assignmentRepository).save(a);
        assertThat(a.getCouncil()).isSameAs(target);
        assertThat(a.getRoom()).isEqualTo("P.402");
    }

    // ===== updateCommonDefenseDate =====

    private DefenseCouncil councilAt(Long id, CouncilStatus status, LocalDateTime start, LocalDateTime end) {
        DefenseCouncil c = council(id, status);
        c.setDefenseStartTime(start);
        c.setDefenseEndTime(end);
        return c;
    }

    // updateCommonDefenseDate(UpdateDefenseDateRequest req)
    @Test
    @UnitTestCase(id = "UTC078", method = "updateCommonDefenseDate", type = Type.ABNORMAL,
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 20/01/2026 08:00, defenseEndTime: 20/01/2026 08:00}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC078_updateCommonDefenseDate_endEqualsStart_throwAppException() {
        LocalDateTime at = LocalDateTime.of(2026, 1, 20, 8, 0);

        assertAppError(() -> councilService.updateCommonDefenseDate(new UpdateDefenseDateRequest("10", "5", at, at)),
                ErrorCode.COUNCIL_DATES_INVALID);

        verifyNoInteractions(councilRepository, scheduleGuardService);
    }

    @Test
    @UnitTestCase(id = "UTC079", method = "updateCommonDefenseDate", type = Type.ABNORMAL,
            precondition = "The logged-in head of major is not in charge of major Kỹ thuật phần mềm",
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 20/01/2026 07:00, defenseEndTime: 20/01/2026 17:00}",
            exception = "Bạn không có quyền thao tác trên ngành này")
    void UTC079_updateCommonDefenseDate_majorOutOfScope_throwAppException() {
        stubSemesterAndMajor();
        willThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).given(majorScopeResolver).requireAllows(any(Major.class));

        assertAppError(() -> councilService.updateCommonDefenseDate(new UpdateDefenseDateRequest("10", "5",
                LocalDateTime.of(2026, 1, 20, 7, 0), LocalDateTime.of(2026, 1, 20, 17, 0))), ErrorCode.MAJOR_NOT_IN_SCOPE);

        verifyNoInteractions(councilRepository, scheduleGuardService);
    }

    @Test
    @UnitTestCase(id = "UTC080", method = "updateCommonDefenseDate", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm in " + SEMESTER_NAME + " (defense period 01/01/2026 - 28/02/2026) has 7 councils: "
                    + "KTPM202501 (published, 10/01/2026 08:00 - 12/01/2026 17:00); "
                    + "KTPM202502 (draft, start 10/01/2026 13:00 but no end); "
                    + "KTPM202503 (finished); KTPM202504 (cancelled); "
                    + "KTPM202505 (draft, no time yet); "
                    + "KTPM202506 (published, already on 20/01/2026 07:30 - 20/01/2026 11:30); "
                    + "KTPM202507 (published, 20/01/2026 07:30 - 21/01/2026 11:30)",
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 20/01/2026 07:00, defenseEndTime: 20/01/2026 17:00}",
            returns = "Only the 5 councils that are not finished or cancelled are updated and returned: "
                    + "KTPM202501 keeps its own hours on the new date (20/01/2026 08:00 - 17:00); "
                    + "KTPM202502 and KTPM202505 take the requested time 20/01/2026 07:00 - 17:00; "
                    + "KTPM202506 is unchanged; KTPM202507 ends on 20/01/2026 11:30. "
                    + "The defense slots of KTPM202501, KTPM202502, KTPM202505 and KTPM202507 are moved to the new date")
    void UTC080_updateCommonDefenseDate_mixedCouncils_moveDateKeepHours() {
        stubSemesterAndMajor();
        stubDefenseDeadline();
        LocalDateTime newStart = LocalDateTime.of(2026, 1, 20, 7, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 1, 20, 17, 0);
        DefenseCouncil c1 = councilAt(1L, CouncilStatus.PUBLISHED, START, END);
        DefenseCouncil c2 = councilAt(2L, CouncilStatus.DRAFT, LocalDateTime.of(2026, 1, 10, 13, 0), null);
        DefenseCouncil c3 = councilAt(3L, CouncilStatus.COMPLETED, START, END);
        DefenseCouncil c4 = councilAt(4L, CouncilStatus.CANCELLED, START, END);
        DefenseCouncil c5 = councilAt(5L, CouncilStatus.DRAFT, null, null);
        DefenseCouncil c6 = councilAt(6L, CouncilStatus.PUBLISHED, LocalDateTime.of(2026, 1, 20, 7, 30),
                LocalDateTime.of(2026, 1, 20, 11, 30));
        DefenseCouncil c7 = councilAt(7L, CouncilStatus.PUBLISHED, LocalDateTime.of(2026, 1, 20, 7, 30),
                LocalDateTime.of(2026, 1, 21, 11, 30));
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(10L, 5L))
                .willReturn(List.of(c1, c2, c3, c4, c5, c6, c7));
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(anyLong())).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(anyLong())).willReturn(0);
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), eq(List.of()), eq(0)))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));

        List<DefenseCouncilResponse> result = councilService.updateCommonDefenseDate(
                new UpdateDefenseDateRequest("10", "5", newStart, newEnd));

        assertThat(result).extracting(DefenseCouncilResponse::code)
                .containsExactly("KTPM202501", "KTPM202502", "KTPM202505", "KTPM202506", "KTPM202507");
        assertThat(c1.getDefenseStartTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 8, 0));
        assertThat(c1.getDefenseEndTime()).isEqualTo(newEnd);
        assertThat(c2.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(c2.getDefenseEndTime()).isEqualTo(newEnd);
        assertThat(c5.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(c5.getDefenseEndTime()).isEqualTo(newEnd);
        assertThat(c6.getDefenseStartTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 7, 30));
        assertThat(c6.getDefenseEndTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 11, 30));
        assertThat(c7.getDefenseEndTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 11, 30));
        assertThat(c3.getDefenseStartTime()).isEqualTo(START);
        verify(councilRepository, never()).save(c3);
        verify(councilRepository, never()).save(c4);
        verify(defenseLockService).lockSemesterForMajorReschedule(10L, 5L);
        ArgumentCaptor<List<DefenseScheduleGuardService.CouncilTimeChange>> changes = ArgumentCaptor.forClass(List.class);
        verify(scheduleGuardService).moveSchedules(changes.capture());
        assertThat(changes.getValue()).extracting(DefenseScheduleGuardService.CouncilTimeChange::council)
                .containsExactly(c1, c2, c5, c7);
        assertThat(changes.getValue()).extracting(DefenseScheduleGuardService.CouncilTimeChange::oldStart)
                .containsExactly(START, LocalDateTime.of(2026, 1, 10, 13, 0), null, LocalDateTime.of(2026, 1, 20, 7, 30));
    }

    @Test
    @UnitTestCase(id = "UTC081", method = "updateCommonDefenseDate", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm in " + SEMESTER_NAME + " has 1 published council KTPM202501 already on 20/01/2026 08:00 - 17:00",
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 20/01/2026 07:00, defenseEndTime: 20/01/2026 17:00}",
            returns = "Council KTPM202501 is returned unchanged and no defense slot is moved")
    void UTC081_updateCommonDefenseDate_alreadyOnDate_noSlotMoved() {
        stubSemesterAndMajor();
        stubDefenseDeadline();
        DefenseCouncil c1 = councilAt(1L, CouncilStatus.PUBLISHED, LocalDateTime.of(2026, 1, 20, 8, 0),
                LocalDateTime.of(2026, 1, 20, 17, 0));
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(10L, 5L)).willReturn(List.of(c1));
        given(councilRepository.save(c1)).willReturn(c1);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);
        DefenseCouncilResponse response = responseOf(c1);
        given(defenseCouncilMapping.toResponse(c1, List.of(), 2)).willReturn(response);

        List<DefenseCouncilResponse> result = councilService.updateCommonDefenseDate(new UpdateDefenseDateRequest("10", "5",
                LocalDateTime.of(2026, 1, 20, 7, 0), LocalDateTime.of(2026, 1, 20, 17, 0)));

        assertThat(result).containsExactly(response);
        assertThat(c1.getDefenseStartTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 8, 0));
        verifyNoInteractions(scheduleGuardService);
    }

    @Test
    @UnitTestCase(id = "UTC082", method = "updateCommonDefenseDate", type = Type.ABNORMAL,
            precondition = "The defense period of " + SEMESTER_NAME + " is 01/01/2026 00:00 - 28/02/2026 23:59. "
                    + "Major Kỹ thuật phần mềm has 1 published council KTPM202501",
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 05/03/2026 07:00, defenseEndTime: 05/03/2026 17:00}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026")
    void UTC082_updateCommonDefenseDate_outsideDefensePeriod_throwAppException() {
        stubSemesterAndMajor();
        stubDefenseDeadline();
        DefenseCouncil c1 = councilAt(1L, CouncilStatus.PUBLISHED, START, END);
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(10L, 5L)).willReturn(List.of(c1));

        assertAppError(() -> councilService.updateCommonDefenseDate(new UpdateDefenseDateRequest("10", "5",
                        LocalDateTime.of(2026, 3, 5, 7, 0), LocalDateTime.of(2026, 3, 5, 17, 0))),
                ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
        verifyNoInteractions(scheduleGuardService);
    }

    @Test
    @UnitTestCase(id = "UTC110", method = "updateCommonDefenseDate", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm in " + SEMESTER_NAME + " (defense period 01/01/2026 - 28/02/2026) has 2 councils: "
                    + "KTPM202501 (published, 10/01/2026 08:00 - 12/01/2026 17:00); KTPM202502 (draft, no time yet)",
            input = "req = {semesterId: \"10\", majorId: \"5\", defenseStartTime: 20/01/2026 07:00, defenseEndTime: 22/01/2026 17:00}",
            returns = "Both councils keep the full 3-day range: KTPM202501 keeps its own hours (20/01/2026 08:00 - 22/01/2026 17:00); "
                    + "KTPM202502 takes the requested time (20/01/2026 07:00 - 22/01/2026 17:00). The defense slots of both councils are moved")
    void UTC110_updateCommonDefenseDate_multiDayRange_keepFullRange() {
        stubSemesterAndMajor();
        stubDefenseDeadline();
        LocalDateTime newStart = LocalDateTime.of(2026, 1, 20, 7, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 1, 22, 17, 0);
        DefenseCouncil c1 = councilAt(1L, CouncilStatus.PUBLISHED, START, END);
        DefenseCouncil c2 = councilAt(2L, CouncilStatus.DRAFT, null, null);
        given(councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(10L, 5L)).willReturn(List.of(c1, c2));
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(anyLong())).willReturn(List.of());
        given(assignmentRepository.countByCouncilId(anyLong())).willReturn(0);
        given(defenseCouncilMapping.toResponse(any(DefenseCouncil.class), eq(List.of()), eq(0)))
                .willAnswer(inv -> responseOf(inv.getArgument(0)));

        councilService.updateCommonDefenseDate(new UpdateDefenseDateRequest("10", "5", newStart, newEnd));

        assertThat(c1.getDefenseStartTime()).isEqualTo(LocalDateTime.of(2026, 1, 20, 8, 0));
        assertThat(c1.getDefenseEndTime()).isEqualTo(LocalDateTime.of(2026, 1, 22, 17, 0));
        assertThat(c2.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(c2.getDefenseEndTime()).isEqualTo(newEnd);
        verify(scheduleGuardService).moveSchedules(anyList());
    }

    // ===== deleteCouncil =====

    // deleteCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC083", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "The council does not exist",
            input = "councilPublicId = non-existent council",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC083_deleteCouncil_notFound_throwAppException() {
        UUID id = UUID.randomUUID();
        given(councilRepository.findByPublicId(id)).willReturn(Optional.empty());

        assertAppError(() -> councilService.deleteCouncil(id), ErrorCode.COUNCIL_NOT_FOUND);

        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC084", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Council KTPM202501 has already finished (Đã kết thúc)",
            input = "councilPublicId = council KTPM202501",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC084_deleteCouncil_completed_throwAppException() {
        DefenseCouncil c = council(1L, CouncilStatus.COMPLETED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertAppError(() -> councilService.deleteCouncil(c.getPublicId()), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC085", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Council KTPM202501 has been cancelled (Đã hủy)",
            input = "councilPublicId = council KTPM202501",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC085_deleteCouncil_cancelled_throwAppException() {
        DefenseCouncil c = council(1L, CouncilStatus.CANCELLED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));

        assertAppError(() -> councilService.deleteCouncil(c.getPublicId()), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC086", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Published council KTPM202501 already has 2 students",
            input = "councilPublicId = council KTPM202501",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC086_deleteCouncil_hasStudents_throwAppException() {
        DefenseCouncil c = council(1L, CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(2);

        assertAppError(() -> councilService.deleteCouncil(c.getPublicId()), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC087", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Published council KTPM202501 has no student, but its 2nd member is still assigned as an examiner",
            input = "councilPublicId = council KTPM202501",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC087_deleteCouncil_memberIsExaminer_throwAppException() {
        DefenseCouncil c = council(1L, CouncilStatus.PUBLISHED);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);
        List<DefenseCouncilMember> members = membersOf(c, 2, 50L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        given(examinerAssignmentRepository.existsByCouncilMemberId(members.get(0).getId())).willReturn(false);
        given(memberRepository.existsCouncilSheetByTeacherInCouncil(1L, members.get(0).getTeacher().getId())).willReturn(false);
        given(examinerAssignmentRepository.existsByCouncilMemberId(members.get(1).getId())).willReturn(true);

        assertAppError(() -> councilService.deleteCouncil(c.getPublicId()), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(memberRepository, never()).deleteAll(any());
        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC088", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Draft council KTPM202501 has no student and no examiner, but its member already has a council score sheet",
            input = "councilPublicId = council KTPM202501",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC088_deleteCouncil_memberHasCouncilSheet_throwAppException() {
        DefenseCouncil c = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);
        List<DefenseCouncilMember> members = membersOf(c, 1, 50L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        given(examinerAssignmentRepository.existsByCouncilMemberId(members.get(0).getId())).willReturn(false);
        given(memberRepository.existsCouncilSheetByTeacherInCouncil(1L, members.get(0).getTeacher().getId())).willReturn(true);

        assertAppError(() -> councilService.deleteCouncil(c.getPublicId()), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(councilRepository, never()).delete(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC089", method = "deleteCouncil", type = Type.NORMAL,
            precondition = "Draft council KTPM202501 has 5 members, 1 empty defense session, no student, no examiner and no score sheet",
            input = "councilPublicId = council KTPM202501",
            returns = "The 5 members, the empty defense session and the council are deleted")
    void UTC089_deleteCouncil_empty_deleted() {
        DefenseCouncil c = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(c.getPublicId())).willReturn(Optional.of(c));
        given(assignmentRepository.countByCouncilId(1L)).willReturn(0);
        List<DefenseCouncilMember> members = membersOf(c, 5, 50L);
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(members);
        List<DefenseSession> sessions = List.of(DefenseSession.builder().id(30L).council(c).name("Ca sáng").build());
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(sessions);

        councilService.deleteCouncil(c.getPublicId());

        verify(defenseLockService).lockCouncil(c.getPublicId());
        verify(memberRepository).deleteAll(members);
        verify(sessionRepository).deleteAll(sessions);
        verify(councilRepository).delete(c);
    }

    // ===== getCandidateTeachers: dữ liệu thiếu thông tin và tìm theo từng trường =====

    // 6 giảng viên: An (TLU, KTPM), Bình (TLU, HTTT), Cường (ngoài trường, email gmail),
    // Dũng (tổ chức "Viện Toán học" nhưng email @tlu.edu.vn, chưa có ngành / mã / học hàm, SĐT 0912345678),
    // Em (chưa có tổ chức, chưa có tài khoản, mã GV005), Giang (Công ty FPT, tài khoản chưa có email / SĐT, mã GV006),
    // GV007 (tổ chức "Viện Toán học", chưa có tài khoản)
    private void stubEdgeCandidates() {
        stubSemesterAndMajor();
        Teacher an = teacher(101L, "Nguyễn Văn", "An", TeacherOrganization.TLU_NAME, ktpm(), "GV001");
        Teacher binh = teacher(102L, "Trần Thị", "Bình", TeacherOrganization.TLU_NAME,
                major(6L, "HTTT", "Hệ thống thông tin"), "GV002");
        Teacher cuong = teacher(103L, "Lê Văn", "Cường", "Đại học Bách Khoa", null, "GV003");
        cuong.getAccount().setEmail("cuong@gmail.com");
        Teacher dung = Teacher.builder().id(104L).organization("Viện Toán học")
                .account(Account.builder().id(1104L).firstName("Phạm Văn").lastName("Dũng")
                        .email("dung@tlu.edu.vn").phone("0912345678").status(true).build()).build();
        Teacher em = Teacher.builder().id(105L).teacherCode("GV005").build();
        Teacher giang = teacher(106L, "Hoàng Thị", "Giang", "Công ty FPT", null, "GV006");
        giang.getAccount().setEmail(null);
        Teacher noAccount = Teacher.builder().id(107L).organization("Viện Toán học").teacherCode("GV007").build();
        given(memberRepository.findAllByCouncilSemesterId(10L)).willReturn(List.of());
        given(accountQueryService.findAllTeachersWithDetails()).willReturn(List.of(an, binh, cuong, dung, em, giang, noAccount));
        lenient().doAnswer(inv -> {
            Teacher t = inv.getArgument(0);
            String fullName = t.getAccount() == null ? ""
                    : t.getAccount().getFirstName() + " " + t.getAccount().getLastName();
            return new TeacherCandidateResponse(t.getId(), null, t.getTeacherCode(), fullName, null, null,
                    null, t.getOrganization(), null, inv.getArgument(1), true, inv.getArgument(2), inv.getArgument(3));
        }).when(defenseCouncilMapping).toTeacherCandidateResponse(any(Teacher.class), anyString(), anyBoolean(), anyList());
    }

    @Test
    @UnitTestCase(id = "UTC090", method = "getCandidateTeachers", type = Type.BOUNDARY,
            precondition = "7 lecturers exist: Nguyễn Văn An (inside major Kỹ thuật phần mềm), Trần Thị Bình (inside the university, another major), "
                    + "Lê Văn Cường (outside, gmail), Phạm Văn Dũng (organization \"Viện Toán học\" but a @tlu.edu.vn email, no major), "
                    + "a lecturer GV005 without organization and without account, Hoàng Thị Giang (Công ty FPT, no email), "
                    + "a lecturer GV007 of \"Viện Toán học\" without account",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = \"  \"\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"   \"",
            returns = "A blank scope and a blank keyword do not filter: all 7 lecturers are returned; An is inside the major, "
                    + "Bình and Dũng are inside the university but outside the major, Cường, GV005, Giang and GV007 are outside the university")
    void UTC090_getCandidateTeachers_blankScopeAndKeyword_returnAllWithScopes() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", "  ", false, "   ");

        assertThat(result).hasSize(7);
        assertThat(result).filteredOn(r -> r.teacherId().equals(101L)).extracting(TeacherCandidateResponse::scope).containsExactly("IN_MAJOR");
        assertThat(result).filteredOn(r -> r.teacherId().equals(102L) || r.teacherId().equals(104L))
                .extracting(TeacherCandidateResponse::scope).containsOnly("OUT_MAJOR");
        assertThat(result).filteredOn(r -> r.teacherId().equals(103L) || r.teacherId().equals(105L) || r.teacherId().equals(106L) || r.teacherId().equals(107L))
                .extracting(TeacherCandidateResponse::scope).containsOnly("EXTERNAL");
    }

    @Test
    @UnitTestCase(id = "UTC091", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Same 7 lecturers as UTC090; only Phạm Văn Dũng has the phone number 0912345678",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"0912\"",
            returns = "Only Phạm Văn Dũng is returned (matched by phone number)")
    void UTC091_getCandidateTeachers_keywordPhone_matchDung() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "0912");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(104L);
    }

    @Test
    @UnitTestCase(id = "UTC092", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Same 7 lecturers as UTC090",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"gv005\"",
            returns = "Only lecturer GV005 is returned (matched by lecturer code)")
    void UTC092_getCandidateTeachers_keywordTeacherCode_matchGv005() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "gv005");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(105L);
    }

    @Test
    @UnitTestCase(id = "UTC093", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Same 7 lecturers as UTC090",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"dung@tlu\"",
            returns = "Only Phạm Văn Dũng is returned (matched by email)")
    void UTC093_getCandidateTeachers_keywordEmail_matchDung() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "dung@tlu");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(104L);
    }

    @Test
    @UnitTestCase(id = "UTC094", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Same 7 lecturers as UTC090",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"FPT\"",
            returns = "Only Hoàng Thị Giang is returned (matched by organization)")
    void UTC094_getCandidateTeachers_keywordOrganization_matchGiang() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "FPT");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactly(106L);
    }

    @Test
    @UnitTestCase(id = "UTC095", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Same 7 lecturers as UTC090; An, Bình, Cường and Giang have the academic title TS., Dũng and GV005 have no title",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "scope = null\n" +
                    "assignedOnly = false\n" +
                    "keyword = \"ts.\"",
            returns = "An, Bình, Cường and Giang are returned (matched by academic title)")
    void UTC095_getCandidateTeachers_keywordAcademicTitle_matchFour() {
        stubEdgeCandidates();

        List<TeacherCandidateResponse> result = councilService.getCandidateTeachers("10", "5", null, false, "ts.");

        assertThat(result).extracting(TeacherCandidateResponse::teacherId).containsExactlyInAnyOrder(101L, 102L, 103L, 106L);
    }

    // ===== assignCouncilMembers: Hội đồng đã hủy, giới hạn giảng viên ngoài trường =====

    @Test
    @UnitTestCase(id = "UTC096", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 has been cancelled (Đã hủy)",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch]}",
            exception = "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy")
    void UTC096_assignCouncilMembers_cancelledCouncil_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.CANCELLED);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(),
                new AssignCouncilMembersRequest(List.of(slot(101L, CouncilMemberRole.CHAIRPERSON)))),
                ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
    }

    @Test
    @UnitTestCase(id = "UTC097", method = "assignCouncilMembers", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft without member. Lecturer 101 belongs to Trường Đại học Thủy lợi; "
                    + "lecturer 102 works at \"Viện Toán học\" but has a @tlu.edu.vn email (inside the university); "
                    + "lecturer 103 has no organization; lecturer 104 works at Công ty FPT and has no account; "
                    + "lecturer 105 works at Công ty FPT and has no email (3 lecturers outside the university)",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 102 as Thư ký, teachers 103, 104, 105 as Ủy viên]}",
            exception = "Số giảng viên ngoài trường phải ít hơn 1/2 tổng số thành viên Hội đồng (tối đa 2/5)")
    void UTC097_assignCouncilMembers_threeExternal_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Teacher internalByEmail = teacher(102L, "Phạm Văn", "Dũng", "Viện Toán học", null, "GV102");
        Teacher noOrganization = teacher(103L, "Lê", "Hà", null, null, "GV103");
        Teacher noAccount = Teacher.builder().id(104L).organization("Công ty FPT").build();
        Teacher noEmail = teacher(105L, "Hoàng", "Giang", "Công ty FPT", null, "GV105");
        noEmail.getAccount().setEmail(null);
        given(accountQueryService.findTeacherById(101L)).willReturn(Optional.of(simpleTeacher(101L)));
        given(accountQueryService.findTeacherById(102L)).willReturn(Optional.of(internalByEmail));
        given(accountQueryService.findTeacherById(103L)).willReturn(Optional.of(noOrganization));
        given(accountQueryService.findTeacherById(104L)).willReturn(Optional.of(noAccount));
        given(accountQueryService.findTeacherById(105L)).willReturn(Optional.of(noEmail));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER),
                slot(105L, CouncilMemberRole.COUNCIL_MEMBER)));

        assertAppError(() -> councilService.assignCouncilMembers(council.getPublicId(), req),
                ErrorCode.COUNCIL_EXTERNAL_MEMBER_LIMIT_EXCEEDED);

        verify(memberRepository, never()).save(any(DefenseCouncilMember.class));
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.DRAFT);
    }

    @Test
    @UnitTestCase(id = "UTC098", method = "assignCouncilMembers", type = Type.BOUNDARY,
            precondition = "Council HD KTPM 01 is a draft without member. Lecturers 101 and 103 belong to Trường Đại học Thủy lợi; "
                    + "lecturer 102 works at \"Viện Toán học\" with a @tlu.edu.vn email; lecturer 104 works at Công ty FPT and has no account; "
                    + "lecturer 105 works at Đại học Bách Khoa with a gmail address (exactly 2 lecturers outside the university)",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {members: [teacher 101 as Chủ tịch, teacher 102 as Thư ký, teachers 103, 104, 105 as Ủy viên]}",
            returns = "2 outside lecturers out of 5 are allowed: the 5 members are saved and the council becomes published; "
                    + "no account needs to be activated")
    void UTC098_assignCouncilMembers_twoExternal_published() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        Teacher internalByEmail = teacher(102L, "Phạm Văn", "Dũng", "Viện Toán học", null, "GV102");
        Teacher noAccount = Teacher.builder().id(104L).organization("Công ty FPT").build();
        Teacher gmail = teacher(105L, "Lê Văn", "Cường", "Đại học Bách Khoa", null, "GV105");
        gmail.getAccount().setEmail("cuong@gmail.com");
        given(accountQueryService.findTeacherById(101L)).willReturn(Optional.of(simpleTeacher(101L)));
        given(accountQueryService.findTeacherById(102L)).willReturn(Optional.of(internalByEmail));
        given(accountQueryService.findTeacherById(103L)).willReturn(Optional.of(simpleTeacher(103L)));
        given(accountQueryService.findTeacherById(104L)).willReturn(Optional.of(noAccount));
        given(accountQueryService.findTeacherById(105L)).willReturn(Optional.of(gmail));
        given(memberRepository.save(any(DefenseCouncilMember.class))).willAnswer(inv -> inv.getArgument(0));
        given(councilRepository.save(council)).willReturn(council);
        given(defenseCouncilMapping.toResponse(eq(council), anyList(), eq(0))).willReturn(responseOf(council));
        AssignCouncilMembersRequest req = new AssignCouncilMembersRequest(List.of(
                slot(101L, CouncilMemberRole.CHAIRPERSON), slot(102L, CouncilMemberRole.SECRETARY),
                slot(103L, CouncilMemberRole.COUNCIL_MEMBER), slot(104L, CouncilMemberRole.COUNCIL_MEMBER),
                slot(105L, CouncilMemberRole.COUNCIL_MEMBER)));

        councilService.assignCouncilMembers(council.getPublicId(), req);

        verify(memberRepository, times(5)).save(any(DefenseCouncilMember.class));
        assertThat(council.getStatus()).isEqualTo(CouncilStatus.PUBLISHED);
        verify(accountRoleService, never()).activateAccount(any());
    }

    // ===== batchCreateCouncils: mốc tổ chức bảo vệ và cách sinh mã =====

    @Test
    @UnitTestCase(id = "UTC099", method = "batchCreateCouncils", type = Type.ABNORMAL,
            precondition = "The semester has not set the milestone \"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\"",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            exception = "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ")
    void UTC099_batchCreateCouncils_defenseMilestoneNotSet_throwAppException() {
        stubSemesterAndMajor();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.empty());

        assertAppError(() -> councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1, START, END)),
                ErrorCode.DEADLINE_NOT_CONFIGURED, "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC100", method = "batchCreateCouncils", type = Type.ABNORMAL,
            precondition = "The defense organization milestone has no start date and ends at 23:59 28/02/2026",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: chưa đặt - 23:59 28/02/2026")
    void UTC100_batchCreateCouncils_milestoneWithoutStart_throwAppException() {
        stubSemesterAndMajor();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(SemesterDeadline.builder()
                .endDate(LocalDateTime.of(2026, 2, 28, 23, 59)).build()));

        assertAppError(() -> councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1, START, END)),
                ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: chưa đặt - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC101", method = "batchCreateCouncils", type = Type.ABNORMAL,
            precondition = "The defense organization milestone starts at 00:00 01/01/2026 and has no end date",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2025-12-31 08:00, defenseEndTime: 2026-01-02 17:00}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - chưa đặt hạn cuối")
    void UTC101_batchCreateCouncils_beforeOpenEndedMilestone_throwAppException() {
        stubSemesterAndMajor();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(SemesterDeadline.builder()
                .startDate(LocalDateTime.of(2026, 1, 1, 0, 0)).build()));

        assertAppError(() -> councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1,
                        LocalDateTime.of(2025, 12, 31, 8, 0), LocalDateTime.of(2026, 1, 2, 17, 0))),
                ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - chưa đặt hạn cuối");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC102", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "The defense organization milestone starts at 00:00 01/01/2026 and has no end date. Major Kỹ thuật phần mềm has no council",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-03-10 08:00, defenseEndTime: 2026-03-12 17:00}",
            returns = "A milestone without end date does not limit the later side: council KTPM202501 is created from 2026-03-10 08:00 to 2026-03-12 17:00")
    void UTC102_batchCreateCouncils_openEndedMilestone_created() {
        stubSemesterAndMajor();
        given(deadlineCheckService.getToChucHoiDongBaoVeDeadline(10L)).willReturn(Optional.of(SemesterDeadline.builder()
                .startDate(LocalDateTime.of(2026, 1, 1, 0, 0)).build()));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));
        LocalDateTime start = LocalDateTime.of(2026, 3, 10, 8, 0);
        LocalDateTime end = LocalDateTime.of(2026, 3, 12, 17, 0);

        councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1, start, end));

        verify(councilRepository).save(councilCaptor.capture());
        assertThat(councilCaptor.getValue().getCode()).isEqualTo("KTPM202501");
        assertThat(councilCaptor.getValue().getDefenseStartTime()).isEqualTo(start);
        assertThat(councilCaptor.getValue().getDefenseEndTime()).isEqualTo(end);
    }

    @Test
    @UnitTestCase(id = "UTC103", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "The major code is \"2024\" (only digits). The academic year of the semester is written as \"Năm học mới\" (no year number) "
                    + "and the semester starts on 2026-02-01",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "The major code is kept because removing digits would leave it empty, and the year of the semester start date is used: "
                    + "the council gets the code 2024202601 and the name \"HD 2024 01\"")
    void UTC103_batchCreateCouncils_digitOnlyMajorCodeNoYearInAcademicYear_useFallbacks() {
        stubDefenseDeadline();
        Semester sem = Semester.builder().id(10L).name(SEMESTER_NAME).academicYear("Năm học mới")
                .startDate(LocalDate.of(2026, 2, 1)).build();
        given(semesterService.resolveSemesterEntity("10")).willReturn(sem);
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(major(5L, "2024", "Kỹ thuật phần mềm"));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));

        councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1, START, END));

        verify(councilRepository).save(councilCaptor.capture());
        assertThat(councilCaptor.getValue().getCode()).isEqualTo("2024202601");
        assertThat(councilCaptor.getValue().getName()).isEqualTo("HD 2024 01");
    }

    @Test
    @UnitTestCase(id = "UTC104", method = "batchCreateCouncils", type = Type.BOUNDARY,
            precondition = "The major code is blank (\"  \"), the academic year of the semester is blank and the semester has no start date",
            input = "req = {semesterId: Học kỳ 1 năm học 2025-2026, majorId: Kỹ thuật phần mềm, quantity: 1, defenseStartTime: 2026-01-10 08:00, defenseEndTime: 2026-01-12 17:00}",
            returns = "The prefix HD and the current year are used: the council gets the code HD<current year>01 and the name \"HD HD 01\"")
    void UTC104_batchCreateCouncils_blankMajorCodeNoSemesterYear_useCurrentYear() {
        stubDefenseDeadline();
        Semester sem = Semester.builder().id(10L).name(SEMESTER_NAME).academicYear("  ").build();
        given(semesterService.resolveSemesterEntity("10")).willReturn(sem);
        given(majorService.getMajorEntityByIdOrCode("5")).willReturn(major(5L, "  ", "Kỹ thuật phần mềm"));
        given(authenticationService.getAccountInfo()).willReturn(admin());
        given(councilRepository.save(any(DefenseCouncil.class))).willAnswer(inv -> inv.getArgument(0));

        councilService.batchCreateCouncils(new BatchCreateCouncilRequest("10", "5", 1, START, END));

        verify(councilRepository).save(councilCaptor.capture());
        assertThat(councilCaptor.getValue().getCode()).isEqualTo("HD" + LocalDate.now().getYear() + "01");
        assertThat(councilCaptor.getValue().getName()).isEqualTo("HD HD 01");
    }

    // ===== updateCouncil: Hội đồng còn thiếu giờ bắt đầu / kết thúc =====

    @Test
    @UnitTestCase(id = "UTC105", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft that starts at 2026-01-10 08:00 but has no end time. "
                    + "The defense organization milestone runs from 00:00 01/01/2026 to 23:59 28/02/2026",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: 2026-01-11 08:00, defenseEndTime: null}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026")
    void UTC105_updateCouncil_changeStartWithoutEnd_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        council.setDefenseEndTime(null);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubDefenseDeadline();

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(),
                        new UpdateCouncilRequest(null, LocalDateTime.of(2026, 1, 11, 8, 0), null)),
                ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    @Test
    @UnitTestCase(id = "UTC106", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "Council HD KTPM 01 is a draft without start time that ends at 2026-01-12 17:00. "
                    + "The defense organization milestone runs from 00:00 01/01/2026 to 23:59 28/02/2026",
            input = "councilPublicId = council HD KTPM 01\n" +
                    "req = {location: null, defenseStartTime: null, defenseEndTime: 2026-01-13 17:00}",
            exception = "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026")
    void UTC106_updateCouncil_changeEndWithoutStart_throwAppException() {
        DefenseCouncil council = council(1L, CouncilStatus.DRAFT);
        council.setDefenseStartTime(null);
        given(councilRepository.findByPublicId(council.getPublicId())).willReturn(Optional.of(council));
        stubDefenseDeadline();

        assertAppError(() -> councilService.updateCouncil(council.getPublicId(),
                        new UpdateCouncilRequest(null, null, LocalDateTime.of(2026, 1, 13, 17, 0))),
                ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE,
                "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/01/2026 - 23:59 28/02/2026");

        verify(councilRepository, never()).save(any(DefenseCouncil.class));
    }

    // ===== transferAssignments: đề tài thiếu thông tin ngành / học kỳ =====

    @Test
    @UnitTestCase(id = "UTC107", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The topic of the selected assignment has no student information",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of that topic]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC107_transferAssignments_topicWithoutStudent_throwAppException() {
        ThesisTopic topic = eligibleTopic(1L);
        topic.setStudent(null);
        assertTransferMismatch(topic);
    }

    @Test
    @UnitTestCase(id = "UTC108", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The student of the selected assignment has no major",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC108_transferAssignments_studentWithoutMajor_throwAppException() {
        ThesisTopic topic = eligibleTopic(1L);
        topic.getStudent().setMajor(null);
        assertTransferMismatch(topic);
    }

    @Test
    @UnitTestCase(id = "UTC109", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "The topic of student 1 has no semester",
            input = "targetCouncilPublicId = council KTPM202502\n" +
                    "req = {assignmentPublicIds: [assignment of student 1]}",
            exception = "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng")
    void UTC109_transferAssignments_topicWithoutSemester_throwAppException() {
        ThesisTopic topic = eligibleTopic(1L);
        topic.setSemester(null);
        assertTransferMismatch(topic);
    }

    private void assertTransferMismatch(ThesisTopic topic) {
        DefenseCouncil target = targetCouncil(CouncilStatus.PUBLISHED);
        DefenseAssignment a = assignedStudent(7L, council(1L, CouncilStatus.PUBLISHED), topic);
        given(defenseLockService.lockForTransfer(target.getPublicId(), List.of(a.getPublicId()))).willReturn(Set.of(1L, 2L));
        given(councilRepository.findByPublicId(target.getPublicId())).willReturn(Optional.of(target));
        given(assignmentRepository.findByPublicId(a.getPublicId())).willReturn(Optional.of(a));

        assertAppError(() -> councilService.transferAssignments(target.getPublicId(),
                new TransferAssignmentsRequest(List.of(a.getPublicId()))), ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);

        verify(assignmentRepository, never()).save(any(DefenseAssignment.class));
    }
}
