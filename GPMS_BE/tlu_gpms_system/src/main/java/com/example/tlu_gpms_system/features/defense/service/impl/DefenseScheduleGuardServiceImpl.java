package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DefenseScheduleGuardServiceImpl implements DefenseScheduleGuardService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseSessionRepository sessionRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void requireNoCrossCouncilConflict(DefenseCouncil council, LocalDateTime start, LocalDateTime end, String room) {
        List<DefenseAssignment> overlaps = assignmentRepository.findOverlapsInOtherCouncils(council.getId(), start, end);
        if (overlaps.isEmpty()) {
            return;
        }
        Set<Long> myTeacherIds = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId()).stream()
                .map(m -> m.getTeacher().getId())
                .collect(Collectors.toSet());

        for (DefenseAssignment other : overlaps) {
            String when = String.format("Hội đồng %s, %s - %s", other.getCouncil().getCode(),
                    format(other.getDefenseStartTime()), format(other.getDefenseEndTime()));
            if (sameRoom(room, other.getRoom())) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_ROOM_CONFLICT,
                        String.format("Phòng %s đã có ca bảo vệ trùng giờ (%s)", room.trim(), when));
            }
            for (DefenseCouncilMember member : memberRepository.findAllByCouncilIdWithTeacherDetails(other.getCouncil().getId())) {
                if (myTeacherIds.contains(member.getTeacher().getId())) {
                    throw new AppException(ErrorCode.DEFENSE_SLOT_MEMBER_CONFLICT,
                            String.format("Giảng viên %s đã có ca bảo vệ trùng giờ (%s)",
                                    fullName(member.getTeacher().getAccount()), when));
                }
            }
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void moveSchedules(List<CouncilTimeChange> changes) {
        List<Moved> moved = new ArrayList<>();
        // Lượt 1: dời toàn bộ trước, để kiểm tra trùng lịch ở lượt 2 dùng vị trí MỚI của mọi Hội đồng
        for (CouncilTimeChange change : changes) {
            moved.add(moveOne(change));
        }
        for (Moved m : moved) {
            for (DefenseAssignment a : m.slots()) {
                requireNoCrossCouncilConflict(m.council(), a.getDefenseStartTime(), a.getDefenseEndTime(), a.getRoom());
            }
        }
        moved.forEach(this::notifyMoved);
    }

    // slots: các ca đã thực sự đổi ngày
    private record Moved(DefenseCouncil council, List<DefenseAssignment> slots) {
    }

    private Moved moveOne(CouncilTimeChange change) {
        DefenseCouncil council = change.council();
        long days = change.oldStart() == null || council.getDefenseStartTime() == null ? 0
                : ChronoUnit.DAYS.between(change.oldStart().toLocalDate(), council.getDefenseStartTime().toLocalDate());

        List<DefenseAssignment> all = assignmentRepository.findAllByCouncilId(council.getId());
        List<DefenseAssignment> scheduled = all.stream()
                .filter(a -> a.getDefenseStatus() == DefenseStatus.SCHEDULED
                        && a.getDefenseStartTime() != null && a.getDefenseEndTime() != null)
                .toList();
        List<DefenseSession> sessions =
                sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId());
        if (scheduled.isEmpty() && sessions.isEmpty()) {
            return new Moved(council, List.of());
        }

        // Ca của sinh viên đã bảo vệ xong là lịch sử: không dời, nên ca nhóm đang chứa họ cũng giữ nguyên ngày
        Set<Long> frozenSessionIds = all.stream()
                .filter(a -> a.getDefenseStatus() == DefenseStatus.COMPLETED && a.getDefenseSession() != null)
                .map(a -> a.getDefenseSession().getId())
                .collect(Collectors.toSet());

        SemesterDeadline deadline = deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                .orElse(null);
        List<String> invalid = new ArrayList<>();

        for (DefenseSession session : sessions) {
            if (frozenSessionIds.contains(session.getId())) {
                continue;
            }
            if (days != 0) {
                session.setSessionDate(session.getSessionDate().plusDays(days));
                sessionRepository.save(session);
            }
            if (!isAllowed(session.getSessionDate().atTime(session.getStartTime()),
                    session.getSessionDate().atTime(session.getEndTime()), council, deadline)) {
                invalid.add("ca \"" + session.getName() + "\"");
            }
        }

        for (DefenseAssignment a : scheduled) {
            if (days != 0) {
                a.setDefenseStartTime(a.getDefenseStartTime().plusDays(days));
                a.setDefenseEndTime(a.getDefenseEndTime().plusDays(days));
                // Ca nhóm giữ ngày cũ (có sinh viên đã bảo vệ): sinh viên được dời không còn thuộc ca đó
                if (a.getDefenseSession() != null && frozenSessionIds.contains(a.getDefenseSession().getId())) {
                    a.setDefenseSession(null);
                }
                assignmentRepository.save(a);
            }
            boolean overlapsCompleted = days != 0 && all.stream()
                    .filter(c -> c.getDefenseStatus() == DefenseStatus.COMPLETED
                            && c.getDefenseStartTime() != null && c.getDefenseEndTime() != null)
                    .anyMatch(c -> a.getDefenseStartTime().isBefore(c.getDefenseEndTime())
                            && c.getDefenseStartTime().isBefore(a.getDefenseEndTime()));
            if (overlapsCompleted || !isAllowed(a.getDefenseStartTime(), a.getDefenseEndTime(), council, deadline)) {
                invalid.add(String.format("ca số %s của sinh viên %s (%s)", a.getSlotOrder(),
                        a.getThesisTopic().getStudent().getStudentCode(), format(a.getDefenseStartTime())));
            }
        }

        if (!invalid.isEmpty()) {
            throw new AppException(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID, String.format(
                    "Không thể đổi lịch Hội đồng %s vì các ca sau nằm ngoài khung Hội đồng / mốc tổ chức bảo vệ "
                            + "hoặc trùng ca đã bảo vệ: %s. Hãy gỡ hoặc xếp lại ca trước.",
                    council.getCode(), String.join("; ", invalid)));
        }
        return new Moved(council, days != 0 ? scheduled : List.of());
    }

    // Trong khung Hội đồng và trong mốc TO_CHUC_HOI_DONG_BAO_VE
    private boolean isAllowed(LocalDateTime start, LocalDateTime end, DefenseCouncil council, SemesterDeadline deadline) {
        return deadline != null
                && isWithin(start, end, council.getDefenseStartTime(), council.getDefenseEndTime())
                && isWithin(start, end, deadline.getStartDate(), deadline.getEndDate());
    }

    private boolean isWithin(LocalDateTime start, LocalDateTime end, LocalDateTime from, LocalDateTime to) {
        return from != null && to != null && !start.isBefore(from) && !end.isAfter(to);
    }

    private void notifyMoved(Moved moved) {
        if (moved.slots().isEmpty()) {
            return;
        }
        for (DefenseAssignment a : moved.slots()) {
            notify(a.getThesisTopic().getStudent().getAccount(), String.format(
                    "Lịch bảo vệ đồ án của bạn đã được dời sang %s, tại %s (Hội đồng %s).",
                    format(a.getDefenseStartTime()), a.getRoom(), moved.council().getCode()));
        }
        String message = String.format("Hội đồng %s đã đổi ngày bảo vệ, %d ca bảo vệ được dời theo ngày mới.",
                moved.council().getCode(), moved.slots().size());
        for (DefenseCouncilMember member : memberRepository.findAllByCouncilIdWithTeacherDetails(moved.council().getId())) {
            notify(member.getTeacher().getAccount(), message);
        }
    }

    private void notify(Account recipient, String message) {
        if (recipient != null) {
            notificationService.pushNotification(message, recipient);
        }
    }

    private boolean sameRoom(String a, String b) {
        return a != null && b != null && !a.isBlank() && a.trim().equalsIgnoreCase(b.trim());
    }

    private String format(LocalDateTime time) {
        return time != null ? time.format(DATE_TIME_FORMATTER) : "";
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }
}
