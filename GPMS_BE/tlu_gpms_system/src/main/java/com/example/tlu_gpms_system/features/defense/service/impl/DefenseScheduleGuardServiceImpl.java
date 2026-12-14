package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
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
    private final NotificationService notificationService;
    private final NotificationMailSender notificationMailSender;

    // Tiêu đề email gửi kèm thông báo đổi lịch / phòng bảo vệ
    private static final String MAIL_TITLE = "[GPMS] Thay đổi lịch bảo vệ ĐATN";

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

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void applyCouncilRoom(DefenseCouncil council) {
        String room = council.getLocation() != null && !council.getLocation().isBlank()
                ? council.getLocation().trim() : null;
        List<DefenseAssignment> moved = new ArrayList<>();
        for (DefenseAssignment a : assignmentRepository.findAllByCouncilId(council.getId())) {
            // Sinh viên đã bảo vệ xong là lịch sử: giữ phòng cũ
            if (a.getDefenseStatus() == DefenseStatus.COMPLETED) {
                continue;
            }
            boolean isScheduled = a.getDefenseStatus() == DefenseStatus.SCHEDULED
                    && a.getDefenseStartTime() != null && a.getDefenseEndTime() != null;
            if (!isScheduled) {
                a.setRoom(council.getLocation());
                assignmentRepository.save(a);
                continue;
            }
            // Ca đã xếp bắt buộc có phòng: Hội đồng xóa trống phòng thì giữ phòng đang ghi trên ca
            if (room == null || sameRoom(room, a.getRoom())) {
                continue;
            }
            requireNoCrossCouncilConflict(council, a.getDefenseStartTime(), a.getDefenseEndTime(), room);
            a.setRoom(room);
            assignmentRepository.save(a);
            moved.add(a);
        }
        for (DefenseAssignment a : moved) {
            notifyStudent(a.getThesisTopic().getStudent().getAccount(), String.format(
                    "Phòng bảo vệ đồ án của bạn đã đổi sang %s, thời gian giữ nguyên %s (Hội đồng %s).",
                    room, format(a.getDefenseStartTime()), council.getCode()));
        }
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

        List<String> invalid = new ArrayList<>();

        for (DefenseSession session : sessions) {
            if (frozenSessionIds.contains(session.getId())) {
                continue;
            }
            if (days != 0) {
                session.setSessionDate(session.getSessionDate().plusDays(days));
                sessionRepository.save(session);
            }
            if (!isWithinCouncil(session.getSessionDate().atTime(session.getStartTime()),
                    session.getSessionDate().atTime(session.getEndTime()), council)) {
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
            if (overlapsCompleted || !isWithinCouncil(a.getDefenseStartTime(), a.getDefenseEndTime(), council)) {
                invalid.add(String.format("ca số %s của sinh viên %s (%s)", a.getSlotOrder(),
                        a.getThesisTopic().getStudent().getStudentCode(), format(a.getDefenseStartTime())));
            }
        }

        if (!invalid.isEmpty()) {
            throw new AppException(ErrorCode.COUNCIL_SCHEDULE_MOVE_INVALID, String.format(
                    "Không thể đổi lịch Hội đồng %s vì các ca sau nằm ngoài khung Hội đồng "
                            + "hoặc trùng ca đã bảo vệ: %s. Hãy gỡ hoặc xếp lại ca trước.",
                    council.getCode(), String.join("; ", invalid)));
        }
        return new Moved(council, days != 0 ? scheduled : List.of());
    }

    // Ca chỉ cần nằm trong khung lịch bảo vệ của Hội đồng (không kiểm tra mốc tổ chức bảo vệ)
    private boolean isWithinCouncil(LocalDateTime start, LocalDateTime end, DefenseCouncil council) {
        LocalDateTime from = council.getDefenseStartTime();
        LocalDateTime to = council.getDefenseEndTime();
        return from != null && to != null && !start.isBefore(from) && !end.isAfter(to);
    }

    private void notifyMoved(Moved moved) {
        if (moved.slots().isEmpty()) {
            return;
        }
        for (DefenseAssignment a : moved.slots()) {
            notifyStudent(a.getThesisTopic().getStudent().getAccount(), String.format(
                    "Lịch bảo vệ đồ án của bạn đã được dời sang %s, tại %s (Hội đồng %s).",
                    format(a.getDefenseStartTime()), a.getRoom(), moved.council().getCode()));
        }
        String message = String.format("Hội đồng %s đã đổi ngày bảo vệ, %d ca bảo vệ được dời theo ngày mới.",
                moved.council().getCode(), moved.slots().size());
        notifyMembers(memberRepository.findAllByCouncilIdWithTeacherDetails(moved.council().getId()), message);
    }

    // Thông báo trong hệ thống + email cùng nội dung (email gửi sau commit, lỗi không ảnh hưởng nghiệp vụ)
    private void notifyStudent(Account recipient, String message) {
        if (recipient != null) {
            notificationService.pushNotification(message, recipient);
            notificationMailSender.sendToStudent(recipient, MAIL_TITLE, message);
        }
    }

    // Cùng một nội dung cho mọi thành viên Hội đồng: thông báo từng người + 1 email gửi hàng loạt (SendGrid)
    private void notifyMembers(List<DefenseCouncilMember> members, String message) {
        List<Account> accounts = new ArrayList<>();
        for (DefenseCouncilMember member : members) {
            Account account = member.getTeacher() != null ? member.getTeacher().getAccount() : null;
            if (account != null) {
                notificationService.pushNotification(message, account);
                accounts.add(account);
            }
        }
        notificationMailSender.sendBulkToTeachers(accounts, MAIL_TITLE, message);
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
