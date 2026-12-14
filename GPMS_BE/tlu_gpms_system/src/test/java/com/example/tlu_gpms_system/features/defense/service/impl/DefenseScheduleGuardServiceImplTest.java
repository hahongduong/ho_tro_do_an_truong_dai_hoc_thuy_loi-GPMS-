package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService.CouncilTimeChange;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScheduleGuardServiceImplTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 21, 8, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 11, 21, 8, 45);

    @Mock DefenseAssignmentRepository assignmentRepository;
    @Mock DefenseSessionRepository sessionRepository;
    @Mock DefenseCouncilMemberRepository memberRepository;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock NotificationService notificationService;
    @Mock NotificationMailSender notificationMailSender;
    @InjectMocks DefenseScheduleGuardServiceImpl guardService;

    private DefenseCouncil council;
    private Account studentAccount;

    @BeforeEach
    void setUp() {
        council = DefenseCouncil.builder().id(1L).code("KTPM202601").location("301")
                .defenseStartTime(LocalDateTime.of(2026, 11, 21, 7, 0))
                .defenseEndTime(LocalDateTime.of(2026, 11, 23, 17, 0)).build();
        studentAccount = Account.builder().id(500L).firstName("Nguyễn Hoàng").lastName("An").build();
    }

    private DefenseAssignment assignment(Long id, DefenseStatus status, String room, boolean hasTime) {
        Student student = Student.builder().id(100L + id).studentCode("22511900" + id).account(studentAccount).build();
        return DefenseAssignment.builder().id(id).council(council)
                .thesisTopic(ThesisTopic.builder().id(200L + id).student(student).build())
                .defenseStatus(status).room(room)
                .defenseStartTime(hasTime ? START : null).defenseEndTime(hasTime ? END : null)
                .build();
    }

    @Test
    @UnitTestCase(id = "UTC001", method = "applyCouncilRoom", type = Type.NORMAL,
            precondition = "Council KTPM202601 changes its room to \"301\". Student 225119001 has a defense slot on 21/11/2026 08:00 - 08:45 in \"P.302 – Nhà C1\" (Đã xếp ca); student 225119002 is waiting for a slot; student 225119003 has finished the defense in \"P.302 – Nhà C1\"",
            input = "council = KTPM202601 with location \"301\"",
            returns = "The scheduled student and the waiting student get the room \"301\"; the finished student keeps \"P.302 – Nhà C1\"",
            log = "Student 225119001: \"Phòng bảo vệ đồ án của bạn đã đổi sang 301, thời gian giữ nguyên 08:00 21/11/2026 (Hội đồng KTPM202601).\"")
    void UTC001_applyCouncilRoom_scheduledAndWaiting_useNewRoom() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseAssignment waiting = assignment(2L, DefenseStatus.READY_FOR_DEFENSE, null, false);
        DefenseAssignment completed = assignment(3L, DefenseStatus.COMPLETED, "P.302 – Nhà C1", true);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled, waiting, completed));

        guardService.applyCouncilRoom(council);

        assertThat(scheduled.getRoom()).isEqualTo("301");
        assertThat(waiting.getRoom()).isEqualTo("301");
        assertThat(completed.getRoom()).isEqualTo("P.302 – Nhà C1");
        verify(assignmentRepository, never()).save(completed);
        verify(notificationService).pushNotification(
                eq("Phòng bảo vệ đồ án của bạn đã đổi sang 301, thời gian giữ nguyên 08:00 21/11/2026 (Hội đồng KTPM202601)."),
                eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "applyCouncilRoom", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 changes its room to \"301\". Its student 225119001 has a defense slot on 21/11/2026 08:00 - 08:45; council KTPM202602 already has a slot in room \"301\" at an overlapping time",
            input = "council = KTPM202601 with location \"301\"",
            exception = "Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC002_applyCouncilRoom_roomTakenByOtherCouncil_throwAppException() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseCouncil other = DefenseCouncil.builder().id(2L).code("KTPM202602").build();
        DefenseAssignment otherSlot = DefenseAssignment.builder().id(9L).council(other).room(" 301 ")
                .defenseStartTime(LocalDateTime.of(2026, 11, 21, 8, 30))
                .defenseEndTime(LocalDateTime.of(2026, 11, 21, 9, 15)).build();
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END)).willReturn(List.of(otherSlot));

        assertThatThrownBy(() -> guardService.applyCouncilRoom(council))
                .isInstanceOf(AppException.class)
                .hasMessage("Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT);
        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "applyCouncilRoom", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 clears its room (blank). Student 225119001 has a defense slot in \"P.302 – Nhà C1\"; student 225119002 is waiting for a slot in \"P.302 – Nhà C1\"",
            input = "council = KTPM202601 with location \"\"",
            returns = "The scheduled slot keeps \"P.302 – Nhà C1\" (a scheduled slot must have a room); the waiting student follows the blank room; nobody is notified")
    void UTC003_applyCouncilRoom_blankRoom_keepScheduledRoom() {
        council.setLocation("");
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", true);
        DefenseAssignment waiting = assignment(2L, DefenseStatus.READY_FOR_DEFENSE, "P.302 – Nhà C1", false);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled, waiting));

        guardService.applyCouncilRoom(council);

        assertThat(scheduled.getRoom()).isEqualTo("P.302 – Nhà C1");
        assertThat(waiting.getRoom()).isEmpty();
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "applyCouncilRoom", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 changes its room to \"301\". Student 225119001 has a defense slot already in room \" 301 \" (same room written with spaces)",
            input = "council = KTPM202601 with location \"301\"",
            returns = "The slot is already in the same room: nothing is saved and the student is not notified")
    void UTC004_applyCouncilRoom_sameRoom_noChange() {
        DefenseAssignment scheduled = assignment(1L, DefenseStatus.SCHEDULED, " 301 ", true);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));

        guardService.applyCouncilRoom(council);

        verify(assignmentRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // ===== Dữ liệu dùng chung cho requireNoCrossCouncilConflict / moveSchedules =====

    private static final LocalDateTime OTHER_START = LocalDateTime.of(2026, 11, 21, 8, 30);
    private static final LocalDateTime OTHER_END = LocalDateTime.of(2026, 11, 21, 9, 15);

    private DefenseCouncilMember member(Long teacherId, Account account) {
        return DefenseCouncilMember.builder().teacher(Teacher.builder().id(teacherId).account(account).build()).build();
    }

    private DefenseAssignment otherCouncilSlot(Long councilId, String code, String room) {
        DefenseCouncil other = DefenseCouncil.builder().id(councilId).code(code).build();
        return DefenseAssignment.builder().id(900L + councilId).council(other).room(room)
                .defenseStartTime(OTHER_START).defenseEndTime(OTHER_END).build();
    }

    // Sinh viên đã xếp ca trong Hội đồng KTPM202601
    private DefenseAssignment slot(Long id, Integer slotOrder, DefenseStatus status, LocalDateTime start,
                                   LocalDateTime end, DefenseSession session, Account account) {
        Student student = Student.builder().id(100L + id).studentCode("22511900" + id).account(account).build();
        return DefenseAssignment.builder().id(id).council(council).slotOrder(slotOrder).room("301")
                .thesisTopic(ThesisTopic.builder().id(200L + id).student(student).build())
                .defenseStatus(status).defenseStartTime(start).defenseEndTime(end).defenseSession(session)
                .build();
    }

    private DefenseSession session(Long id, String name, LocalDate date, int startHour, int endHour) {
        return DefenseSession.builder().id(id).council(council).name(name).sessionDate(date)
                .startTime(LocalTime.of(startHour, 0)).endTime(LocalTime.of(endHour, 0)).build();
    }

    // ===== requireNoCrossCouncilConflict =====

    // requireNoCrossCouncilConflict(DefenseCouncil council, LocalDateTime start, LocalDateTime end, String room)
    @Test
    @UnitTestCase(id = "UTC005", method = "requireNoCrossCouncilConflict", type = Type.BOUNDARY,
            precondition = "No other council has a defense slot overlapping 21/11/2026 08:00 - 08:45",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = \"301\"",
            returns = "The slot is accepted without checking council members")
    void UTC005_requireNoCrossCouncilConflict_noOverlap_accepted() {
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END)).willReturn(List.of());

        guardService.requireNoCrossCouncilConflict(council, START, END, "301");

        verify(assignmentRepository).findOverlapsInOtherCouncils(eq(1L), eq(START), eq(END));
        verifyNoInteractions(memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "requireNoCrossCouncilConflict", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Văn Bình is a member of council KTPM202601 and of council KTPM202602. "
                    + "Council KTPM202602 has a slot in room \"P.205\" on 21/11/2026 08:30 - 09:15",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = \"301\"",
            exception = "Giảng viên Trần Văn Bình đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC006_requireNoCrossCouncilConflict_sharedMember_throwAppException() {
        Account binh = Account.builder().id(61L).firstName("Trần Văn").lastName("Bình").build();
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END))
                .willReturn(List.of(otherCouncilSlot(2L, "KTPM202602", "P.205")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L))
                .willReturn(List.of(member(6L, binh), member(7L, null)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of(member(8L, null), member(6L, binh)));

        assertThatThrownBy(() -> guardService.requireNoCrossCouncilConflict(council, START, END, "301"))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên Trần Văn Bình đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_MEMBER_CONFLICT);
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "requireNoCrossCouncilConflict", type = Type.BOUNDARY,
            precondition = "The slot has no room yet. Council KTPM202602 (slot without room) and council KTPM202603 "
                    + "(slot with a blank room) both have slots on 21/11/2026 08:30 - 09:15, and share no lecturer with council KTPM202601",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = \"  \"",
            returns = "The slot is accepted: a missing or blank room never counts as the same room")
    void UTC007_requireNoCrossCouncilConflict_blankRoomNoSharedMember_accepted() {
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END)).willReturn(List.of(
                otherCouncilSlot(2L, "KTPM202602", null), otherCouncilSlot(3L, "KTPM202603", "  ")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(member(6L, null)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of(member(8L, null)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(3L)).willReturn(List.of(member(9L, null)));

        guardService.requireNoCrossCouncilConflict(council, START, END, "  ");

        verify(memberRepository).findAllByCouncilIdWithTeacherDetails(eq(2L));
        verify(memberRepository).findAllByCouncilIdWithTeacherDetails(eq(3L));
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "requireNoCrossCouncilConflict", type = Type.ABNORMAL,
            precondition = "The slot has no room yet. Council KTPM202602 has a slot in room \"301\" on 21/11/2026 08:30 - 09:15; "
                    + "lecturer Bình (only the last name is recorded) is a member of both councils",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = null",
            exception = "Giảng viên Bình đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC008_requireNoCrossCouncilConflict_nullRoomSharedMemberLastNameOnly_throwAppException() {
        Account binh = Account.builder().id(61L).firstName(null).lastName("Bình").build();
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END))
                .willReturn(List.of(otherCouncilSlot(2L, "KTPM202602", "301")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(member(6L, binh)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of(member(6L, binh)));

        assertThatThrownBy(() -> guardService.requireNoCrossCouncilConflict(council, START, END, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên Bình đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_MEMBER_CONFLICT);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "requireNoCrossCouncilConflict", type = Type.ABNORMAL,
            precondition = "Council KTPM202602 has a slot in room \"P.205\" on 21/11/2026 08:30 - 09:15; "
                    + "lecturer Trần Văn (only the first name is recorded) is a member of both councils",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = \"301\"",
            exception = "Giảng viên Trần Văn đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC009_requireNoCrossCouncilConflict_sharedMemberFirstNameOnly_throwAppException() {
        Account tran = Account.builder().id(61L).firstName("Trần Văn").lastName(null).build();
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END))
                .willReturn(List.of(otherCouncilSlot(2L, "KTPM202602", "P.205")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(member(6L, tran)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of(member(6L, tran)));

        assertThatThrownBy(() -> guardService.requireNoCrossCouncilConflict(council, START, END, "301"))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên Trần Văn đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_MEMBER_CONFLICT);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "requireNoCrossCouncilConflict", type = Type.ABNORMAL,
            precondition = "Council KTPM202602 has a slot in room \"P.205\" on 21/11/2026 08:30 - 09:15; "
                    + "a lecturer without account information is a member of both councils",
            input = "council = KTPM202601\n" +
                    "start = 21/11/2026 08:00\n" +
                    "end = 21/11/2026 08:45\n" +
                    "room = \"301\"",
            exception = "Giảng viên  đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
    void UTC010_requireNoCrossCouncilConflict_sharedMemberWithoutAccount_throwAppException() {
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, START, END))
                .willReturn(List.of(otherCouncilSlot(2L, "KTPM202602", "P.205")));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(member(6L, null)));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(2L)).willReturn(List.of(member(6L, null)));

        assertThatThrownBy(() -> guardService.requireNoCrossCouncilConflict(council, START, END, "301"))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên  đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 21/11/2026 - 09:15 21/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_MEMBER_CONFLICT);
    }

    // ===== moveSchedules =====

    // moveSchedules(List<CouncilTimeChange> changes)
    @Test
    @UnitTestCase(id = "UTC011", method = "moveSchedules", type = Type.NORMAL,
            precondition = "Council KTPM202601 moves its defense period from 21/11/2026 to 23/11/2026 - 25/11/2026 (2 days later). "
                    + "It has group session \"Ca sáng\" on 21/11/2026 08:00 - 11:00; student 225119001 (Nguyễn Hoàng An) is scheduled "
                    + "on 21/11/2026 08:00 - 08:45 in room \"301\"; student 225119002 is marked scheduled but has no time yet; "
                    + "student 225119003 is waiting for a slot. No other council uses the new time. "
                    + "The council has 2 members: Trần Văn Bình and a member without account information",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            returns = "\"Ca sáng\" moves to 23/11/2026 and student 225119001 moves to 23/11/2026 08:00 - 08:45; the other students are untouched",
            log = "Student 225119001: \"Lịch bảo vệ đồ án của bạn đã được dời sang 08:00 23/11/2026, tại 301 (Hội đồng KTPM202601).\"; "
                    + "Trần Văn Bình: \"Hội đồng KTPM202601 đã đổi ngày bảo vệ, 1 ca bảo vệ được dời theo ngày mới.\"")
    void UTC011_moveSchedules_twoDaysLater_moveSessionAndSlotAndNotify() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 23, 7, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 25, 17, 0));
        DefenseSession morning = session(10L, "Ca sáng", LocalDate.of(2026, 11, 21), 8, 11);
        DefenseAssignment scheduled = slot(1L, 1, DefenseStatus.SCHEDULED, START, END, morning, studentAccount);
        DefenseAssignment noTime = slot(2L, 2, DefenseStatus.SCHEDULED, START, null, null, studentAccount);
        DefenseAssignment waiting = slot(3L, null, DefenseStatus.READY_FOR_DEFENSE, null, null, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled, noTime, waiting));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(morning));
        LocalDateTime newStart = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 11, 23, 8, 45);
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, newStart, newEnd)).willReturn(List.of());
        Account binh = Account.builder().id(61L).firstName("Trần Văn").lastName("Bình").build();
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of(member(6L, binh), member(7L, null)));

        guardService.moveSchedules(List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0))));

        assertThat(morning.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(scheduled.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(scheduled.getDefenseEndTime()).isEqualTo(newEnd);
        assertThat(scheduled.getDefenseSession()).isSameAs(morning);
        assertThat(noTime.getDefenseStartTime()).isEqualTo(START);
        assertThat(waiting.getDefenseStartTime()).isNull();
        verify(sessionRepository).save(morning);
        verify(assignmentRepository).save(scheduled);
        verify(assignmentRepository, never()).save(noTime);
        verify(assignmentRepository, never()).save(waiting);
        verify(notificationService).pushNotification(
                eq("Lịch bảo vệ đồ án của bạn đã được dời sang 08:00 23/11/2026, tại 301 (Hội đồng KTPM202601)."),
                eq(studentAccount));
        verify(notificationService).pushNotification(
                eq("Hội đồng KTPM202601 đã đổi ngày bảo vệ, 1 ca bảo vệ được dời theo ngày mới."), eq(binh));
        verify(notificationService, times(2)).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "moveSchedules", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 (defense period 21/11/2026 - 23/11/2026) previously had no defense start date. "
                    + "Student 225119001 is scheduled on 21/11/2026 08:00 - 08:45 inside the period",
            input = "changes = [council KTPM202601, previous start = null]",
            returns = "No slot is moved and nobody is notified")
    void UTC012_moveSchedules_noPreviousStart_nothingMoved() {
        DefenseAssignment scheduled = slot(1L, 1, DefenseStatus.SCHEDULED, START, END, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of());

        guardService.moveSchedules(List.of(new CouncilTimeChange(council, null)));

        assertThat(scheduled.getDefenseStartTime()).isEqualTo(START);
        verify(assignmentRepository, never()).save(any());
        verifyNoInteractions(notificationService, memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "moveSchedules", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 moves its defense period 2 days later but has no group session and no scheduled student "
                    + "(student 225119003 is still waiting for a slot)",
            input = "changes = [council KTPM202601, previous start 19/11/2026 07:00]",
            returns = "Nothing is moved and nobody is notified")
    void UTC013_moveSchedules_noSlotNoSession_nothingMoved() {
        DefenseAssignment waiting = slot(3L, null, DefenseStatus.READY_FOR_DEFENSE, null, null, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(waiting));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of());

        guardService.moveSchedules(List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 19, 7, 0))));

        verify(assignmentRepository, never()).save(any());
        verify(sessionRepository, never()).save(any());
        verifyNoInteractions(notificationService, memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 moves its defense period 2 days later to 23/11/2026 07:00 - 10:00. "
                    + "Group session \"Ca chiều\" is on 21/11/2026 13:00 - 17:00 and student 225119003 is scheduled on 21/11/2026 13:00 - 13:45 (slot 3); "
                    + "after the move both are outside the new period",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            exception = "Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                    + "ca \"Ca chiều\"; ca số 3 của sinh viên 225119003 (13:00 23/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
    void UTC014_moveSchedules_slotOutsideNewPeriod_throwAppException() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 23, 7, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 23, 10, 0));
        DefenseSession afternoon = session(11L, "Ca chiều", LocalDate.of(2026, 11, 21), 13, 17);
        DefenseAssignment late = slot(3L, 3, DefenseStatus.SCHEDULED, LocalDateTime.of(2026, 11, 21, 13, 0),
                LocalDateTime.of(2026, 11, 21, 13, 45), afternoon, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(late));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(afternoon));

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                        + "ca \"Ca chiều\"; ca số 3 của sinh viên 225119003 (13:00 23/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
                .extracting("errorCode").isEqualTo(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID);
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 moves its defense period 1 day earlier, from 22/11/2026 to 21/11/2026 07:00 - 22/11/2026 17:00. "
                    + "Group session \"Ca sáng\" contains student 225119001, who has already defended on 21/11/2026 08:00 - 08:45, "
                    + "and student 225119002 scheduled on 22/11/2026 08:00 - 08:45 (slot 2)",
            input = "changes = [council KTPM202601, previous start 22/11/2026 07:00]",
            exception = "Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                    + "ca số 2 của sinh viên 225119002 (08:00 21/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
    void UTC015_moveSchedules_overlapDefendedSlot_throwAppException() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 21, 7, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 22, 17, 0));
        DefenseSession morning = session(10L, "Ca sáng", LocalDate.of(2026, 11, 21), 8, 11);
        DefenseAssignment defended = slot(1L, 1, DefenseStatus.COMPLETED, START, END, morning, studentAccount);
        DefenseAssignment next = slot(2L, 2, DefenseStatus.SCHEDULED, START.plusDays(1), END.plusDays(1), morning, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(defended, next));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(morning));

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 22, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                        + "ca số 2 của sinh viên 225119002 (08:00 21/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
                .extracting("errorCode").isEqualTo(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID);
        assertThat(morning.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 21));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "moveSchedules", type = Type.NORMAL,
            precondition = "Council KTPM202601 moves its defense period 1 day later to 22/11/2026 - 23/11/2026. "
                    + "Group session \"Ca sáng\" (21/11/2026 08:00 - 11:00) contains student 225119001, who has already defended on 21/11/2026 08:00 - 08:45, "
                    + "and student 225119002 scheduled on 21/11/2026 09:00 - 09:45. Group session \"Ca chiều\" (21/11/2026 13:00 - 17:00) has no defended student. "
                    + "Student 225119004 is recorded as defended without a defense time. No other council uses the new time",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            returns = "\"Ca sáng\" keeps 21/11/2026 because it holds a defended student; \"Ca chiều\" moves to 22/11/2026. "
                    + "Student 225119002 moves to 22/11/2026 09:00 - 09:45 and is no longer part of \"Ca sáng\"",
            log = "Student 225119002: \"Lịch bảo vệ đồ án của bạn đã được dời sang 09:00 22/11/2026, tại 301 (Hội đồng KTPM202601).\"")
    void UTC016_moveSchedules_sessionWithDefendedStudent_keepSessionMoveStudentOut() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 22, 7, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 23, 17, 0));
        DefenseSession morning = session(10L, "Ca sáng", LocalDate.of(2026, 11, 21), 8, 11);
        DefenseSession afternoon = session(11L, "Ca chiều", LocalDate.of(2026, 11, 21), 13, 17);
        DefenseAssignment defended = slot(1L, 1, DefenseStatus.COMPLETED, START, END, morning, studentAccount);
        Account nextAccount = Account.builder().id(502L).firstName("Lê").lastName("Hà").build();
        DefenseAssignment next = slot(2L, 2, DefenseStatus.SCHEDULED, LocalDateTime.of(2026, 11, 21, 9, 0),
                LocalDateTime.of(2026, 11, 21, 9, 45), morning, nextAccount);
        DefenseAssignment defendedNoTime = slot(4L, 4, DefenseStatus.COMPLETED, null, null, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(defended, next, defendedNoTime));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L))
                .willReturn(List.of(morning, afternoon));
        LocalDateTime newStart = LocalDateTime.of(2026, 11, 22, 9, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 11, 22, 9, 45);
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, newStart, newEnd)).willReturn(List.of());
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        guardService.moveSchedules(List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0))));

        assertThat(morning.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 21));
        assertThat(afternoon.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(next.getDefenseStartTime()).isEqualTo(newStart);
        assertThat(next.getDefenseEndTime()).isEqualTo(newEnd);
        assertThat(next.getDefenseSession()).isNull();
        assertThat(defended.getDefenseStartTime()).isEqualTo(START);
        verify(sessionRepository, never()).save(morning);
        verify(sessionRepository).save(afternoon);
        verify(notificationService).pushNotification(
                eq("Lịch bảo vệ đồ án của bạn đã được dời sang 09:00 22/11/2026, tại 301 (Hội đồng KTPM202601)."),
                eq(nextAccount));
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 has its defense period cleared (no start and no end). "
                    + "Student 225119001 is scheduled on 21/11/2026 08:00 - 08:45 (slot 1)",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            exception = "Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                    + "ca số 1 của sinh viên 225119001 (08:00 21/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
    void UTC017_moveSchedules_councilPeriodCleared_throwAppException() {
        council.setDefenseStartTime(null);
        council.setDefenseEndTime(null);
        DefenseAssignment scheduled = slot(1L, 1, DefenseStatus.SCHEDULED, START, END, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of());

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                        + "ca số 1 của sinh viên 225119001 (08:00 21/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
                .extracting("errorCode").isEqualTo(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 moves its defense period 2 days later to 23/11/2026 - 25/11/2026. "
                    + "Student 225119001 is scheduled on 21/11/2026 08:00 - 08:45 in room \"301\"; "
                    + "council KTPM202602 already has a slot in room \"301\" on 23/11/2026 08:30 - 09:15",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            exception = "Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 23/11/2026 - 09:15 23/11/2026)")
    void UTC018_moveSchedules_newTimeRoomTakenByOtherCouncil_throwAppException() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 23, 7, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 25, 17, 0));
        DefenseAssignment scheduled = slot(1L, 1, DefenseStatus.SCHEDULED, START, END, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of());
        LocalDateTime newStart = LocalDateTime.of(2026, 11, 23, 8, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 11, 23, 8, 45);
        DefenseAssignment otherSlot = DefenseAssignment.builder().id(9L)
                .council(DefenseCouncil.builder().id(2L).code("KTPM202602").build()).room("301")
                .defenseStartTime(OTHER_START.plusDays(2)).defenseEndTime(OTHER_END.plusDays(2)).build();
        given(assignmentRepository.findOverlapsInOtherCouncils(1L, newStart, newEnd)).willReturn(List.of(otherSlot));
        given(memberRepository.findAllByCouncilIdWithTeacherDetails(1L)).willReturn(List.of());

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Phòng 301 đã có ca bảo vệ trùng giờ (Hội đồng KTPM202602, 08:30 23/11/2026 - 09:15 23/11/2026)")
                .extracting("errorCode").isEqualTo(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT);
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "applyCouncilRoom", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 has no room. Student 225119001 is marked scheduled in \"P.302 – Nhà C1\" but has no start time; "
                    + "student 225119002 is marked scheduled in \"P.302 – Nhà C1\" but has no end time",
            input = "council = KTPM202601 with location = null",
            returns = "Both students are treated as not yet scheduled and follow the council (no room); nobody is notified")
    void UTC019_applyCouncilRoom_noRoomIncompleteSlots_followCouncil() {
        council.setLocation(null);
        DefenseAssignment noStart = assignment(1L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", false);
        noStart.setDefenseEndTime(END);
        DefenseAssignment noEnd = assignment(2L, DefenseStatus.SCHEDULED, "P.302 – Nhà C1", false);
        noEnd.setDefenseStartTime(START);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(noStart, noEnd));

        guardService.applyCouncilRoom(council);

        assertThat(noStart.getRoom()).isNull();
        assertThat(noEnd.getRoom()).isNull();
        verify(assignmentRepository).save(noStart);
        verify(assignmentRepository).save(noEnd);
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "moveSchedules", type = Type.BOUNDARY,
            precondition = "Council KTPM202601 changes only the start hour on the same day 21/11/2026 (07:00 to 07:30), period until 23/11/2026. "
                    + "It has group session \"Ca sáng\" on 21/11/2026 08:00 - 11:00 and no scheduled student "
                    + "(student 225119001 is marked scheduled but has no start time)",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            returns = "The date does not change, so nothing is moved or saved and nobody is notified")
    void UTC020_moveSchedules_sameDay_nothingMoved() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 21, 7, 30));
        DefenseSession morning = session(10L, "Ca sáng", LocalDate.of(2026, 11, 21), 8, 11);
        DefenseAssignment noStart = slot(1L, 1, DefenseStatus.SCHEDULED, null, END, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(noStart));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(morning));

        guardService.moveSchedules(List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0))));

        assertThat(morning.getSessionDate()).isEqualTo(LocalDate.of(2026, 11, 21));
        verify(sessionRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
        verifyNoInteractions(notificationService, memberRepository);
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 moves its defense start 2 days later to 23/11/2026 07:00 but its end time has been cleared. "
                    + "Student 225119001 is scheduled on 21/11/2026 08:00 - 08:45 (slot 1)",
            input = "changes = [council KTPM202601, previous start 21/11/2026 07:00]",
            exception = "Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                    + "ca số 1 của sinh viên 225119001 (08:00 23/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
    void UTC021_moveSchedules_councilEndCleared_throwAppException() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 23, 7, 0));
        council.setDefenseEndTime(null);
        DefenseAssignment scheduled = slot(1L, 1, DefenseStatus.SCHEDULED, START, END, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(scheduled));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of());

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 21, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                        + "ca số 1 của sinh viên 225119001 (08:00 23/11/2026). Hãy gỡ hoặc xếp lại ca trước.")
                .extracting("errorCode").isEqualTo(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID);
        verifyNoInteractions(notificationService);
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "moveSchedules", type = Type.ABNORMAL,
            precondition = "Council KTPM202601 moves its defense period 1 day earlier, from 22/11/2026 to 21/11/2026 09:00 - 22/11/2026 17:00. "
                    + "Group session \"Ca sáng\" is on 22/11/2026 08:00 - 11:00 (so it would start at 08:00, before the new period). "
                    + "Student 225119002 is scheduled on 22/11/2026 09:30 - 10:15 (slot 2). Student 225119001 has already defended on 21/11/2026 13:00 - 13:45 "
                    + "and student 225119003 is recorded as defended with a start time but no end time",
            input = "changes = [council KTPM202601, previous start 22/11/2026 07:00]",
            exception = "Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                    + "ca \"Ca sáng\". Hãy gỡ hoặc xếp lại ca trước.")
    void UTC022_moveSchedules_sessionStartsBeforeNewPeriod_throwAppException() {
        council.setDefenseStartTime(LocalDateTime.of(2026, 11, 21, 9, 0));
        council.setDefenseEndTime(LocalDateTime.of(2026, 11, 22, 17, 0));
        DefenseSession morning = session(10L, "Ca sáng", LocalDate.of(2026, 11, 22), 8, 11);
        DefenseAssignment defendedAfternoon = slot(1L, 1, DefenseStatus.COMPLETED, LocalDateTime.of(2026, 11, 21, 13, 0),
                LocalDateTime.of(2026, 11, 21, 13, 45), null, studentAccount);
        DefenseAssignment next = slot(2L, 2, DefenseStatus.SCHEDULED, LocalDateTime.of(2026, 11, 22, 9, 30),
                LocalDateTime.of(2026, 11, 22, 10, 15), null, studentAccount);
        DefenseAssignment defendedNoEnd = slot(3L, 3, DefenseStatus.COMPLETED, START, null, null, studentAccount);
        given(assignmentRepository.findAllByCouncilId(1L)).willReturn(List.of(defendedAfternoon, next, defendedNoEnd));
        given(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(1L)).willReturn(List.of(morning));

        assertThatThrownBy(() -> guardService.moveSchedules(
                List.of(new CouncilTimeChange(council, LocalDateTime.of(2026, 11, 22, 7, 0)))))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể đổi lịch Hội đồng KTPM202601 vì các ca sau nằm ngoài khung Hội đồng hoặc trùng ca đã bảo vệ: "
                        + "ca \"Ca sáng\". Hãy gỡ hoặc xếp lại ca trước.")
                .extracting("errorCode").isEqualTo(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID);
        verifyNoInteractions(notificationService);
    }
}
