package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.event.DefenseRevisionEvent;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseRevisionRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseNotificationService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nội dung thông báo theo inter_3.md Bước 14 – Pha 3 / 3b. Không đưa điểm từng thành viên vào thông báo.
 * Chạy sau commit trong transaction riêng: lưu Notification phải commit được (không "dính" transaction đã kết thúc).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseNotificationServiceImpl implements DefenseNotificationService {

    private static final DateTimeFormatter DEADLINE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String SUBMIT_PATH = "GPMS > Đồ án của tôi > Nộp báo cáo sau bảo vệ";
    private static final String DEADLINE_LATER = "sẽ được thông báo sau";

    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseRevisionRepository revisionRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final EvaluationSheetManageService evaluationSheetService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    // Gửi email kèm thông báo (sau commit, luồng nền); tắt chung bằng gpms.mail.enabled=false
    private final NotificationMailSender notificationMailSender;

    private static final String RESULT_MAIL_TITLE = "[GPMS] Kết quả bảo vệ ĐATN";
    private static final String APPROVED_MAIL_TITLE = "[GPMS] Bản sửa báo cáo ĐATN sau bảo vệ đã được duyệt";
    private static final String SUBMITTED_MAIL_TITLE = "[GPMS] Sinh viên đã nộp bản sửa báo cáo ĐATN sau bảo vệ";

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void notifyDefenseCompleted(Long defenseAssignmentId) {
        DefenseAssignment a = assignmentRepository.findByIdWithTopicDetails(defenseAssignmentId).orElse(null);
        if (a == null) {
            return;
        }
        ThesisTopic topic = a.getThesisTopic();
        String councilCode = a.getCouncil().getCode();
        String student = studentLabel(topic);

        if (topic.getStatus() == TopicStatus.DISQUALIFIED) {
            String studentMessage = String.format(
                    "Kết quả bảo vệ đồ án \"%s\" tại Hội đồng %s: Không đạt (điểm trung bình Hội đồng dưới %s). "
                            + "Theo quy chế, bạn cần đăng ký làm ĐATN với đề tài khác ở lần sau.",
                    topic.getName(), councilCode, ScoreConstants.PASS_SCORE);
            pushAndMailStudent(topic.getStudent().getAccount(), RESULT_MAIL_TITLE, studentMessage, studentMessage);
            String supervisorMessage = String.format(
                    "Sinh viên %s đã bảo vệ tại Hội đồng %s. Kết quả: Không đạt (điểm trung bình Hội đồng dưới %s).",
                    student, councilCode, ScoreConstants.PASS_SCORE);
            pushAndMailTeachers(supervisorsOf(topic), RESULT_MAIL_TITLE, supervisorMessage, supervisorMessage);
            return;
        }

        ThesisScore score = evaluationSheetService.findThesisScore(topic.getId()).orElse(null);
        String finalScore = score != null && score.getFinalScore() != null ? score.getFinalScore().toPlainString() : "";
        String studentMessage = String.format(
                "Chúc mừng! Bạn đã hoàn thành bảo vệ đồ án \"%s\" tại Hội đồng %s. Kết quả: Đạt, điểm tổng kết ĐATN: %s.",
                topic.getName(), councilCode, finalScore);
        pushAndMailStudent(topic.getStudent().getAccount(), RESULT_MAIL_TITLE, studentMessage, studentMessage);
        String supervisorMessage = String.format(
                "Sinh viên %s đã hoàn thành bảo vệ tại Hội đồng %s. Kết quả: Đạt, điểm tổng kết ĐATN: %s.",
                student, councilCode, finalScore);
        pushAndMailTeachers(supervisorsOf(topic), RESULT_MAIL_TITLE, supervisorMessage, supervisorMessage);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void notifyRevisionEvent(Long revisionId, DefenseRevisionEvent.Type type) {
        DefenseRevision r = revisionRepository.findByIdWithDetails(revisionId).orElse(null);
        if (r == null) {
            return;
        }
        DefenseAssignment a = r.getDefenseAssignment();
        DefenseCouncil council = a.getCouncil();
        ThesisTopic topic = a.getThesisTopic();
        Account studentAccount = topic.getStudent().getAccount();
        List<Account> supervisors = supervisorsOf(topic);
        String student = studentLabel(topic);
        SemesterDeadline deadline = deadlineCheckService
                .getHoanThienHoSoSauBaoVeDeadline(council.getSemester().getId())
                .orElse(null);
        LocalDateTime end = deadline != null ? deadline.getEndDate() : null;
        String deadlineText = end != null ? end.format(DEADLINE_FORMATTER) : DEADLINE_LATER;

        switch (type) {
            case REQUIRED, DEADLINE_ANNOUNCED -> {
                String title = type == DefenseRevisionEvent.Type.REQUIRED
                        ? "[GPMS] Yêu cầu chỉnh sửa và nộp lại báo cáo ĐATN sau bảo vệ"
                        : "[GPMS] Thông báo hạn nộp lại báo cáo ĐATN sau bảo vệ";
                String content = String.format("""
                        Bạn đã hoàn thành bảo vệ đồ án "%s" tại Hội đồng %s.
                        Hội đồng yêu cầu bạn chỉnh sửa và nộp lại báo cáo cuối cùng.
                        Nội dung cần chỉnh sửa: %s
                        Hạn nộp: %s
                        Hồ sơ cần nộp: báo cáo đã chỉnh sửa + bản giải trình chỉnh sửa.
                        Nộp tại: %s.""",
                        topic.getName(), council.getCode(), r.getRequirement(), deadlineText, SUBMIT_PATH);
                // Thông báo hệ thống bản ngắn (cột content 255 ký tự); nội dung yêu cầu xem ở màn nộp báo cáo
                pushAndMailStudent(studentAccount, title, String.format(
                        "Hội đồng %s yêu cầu bạn chỉnh sửa và nộp lại báo cáo cuối cùng sau bảo vệ. Hạn nộp: %s. "
                                + "Xem nội dung yêu cầu và nộp tại: %s.",
                        council.getCode(), deadlineText, SUBMIT_PATH), content);
                String supervisorMessage = String.format(
                        "Sinh viên %s đã hoàn thành bảo vệ tại Hội đồng %s và được yêu cầu chỉnh sửa, nộp lại báo cáo cuối cùng. Hạn nộp: %s.",
                        student, council.getCode(), deadlineText);
                pushAndMailTeachers(supervisors, title, supervisorMessage, supervisorMessage
                            + "\nKính nhờ Thầy/Cô hỗ trợ sinh viên chỉnh sửa và nộp lại đúng hạn.");
            }
            case REMINDER_D3, REMINDER_D1 -> {
                String content = String.format("""
                        Sắp hết hạn nộp lại báo cáo cuối cùng sau bảo vệ đồ án "%s" (còn %s).
                        Hạn nộp: %s
                        Trạng thái hiện tại: %s.
                        Nộp tại: %s.""",
                        topic.getName(), remaining(end), deadlineText, r.getStatus().getDescription(), SUBMIT_PATH);
                pushAndMailStudent(studentAccount, "[GPMS] Nhắc hạn nộp lại báo cáo ĐATN sau bảo vệ", String.format(
                        "Còn %s đến hạn nộp lại báo cáo cuối cùng sau bảo vệ (hạn %s). Nộp tại: %s.",
                        remaining(end), deadlineText, SUBMIT_PATH), content);
            }
            case SUBMITTED -> {
                String content = String.format(
                        "Sinh viên %s đã nộp bản sửa báo cáo sau bảo vệ (Hội đồng %s), đang chờ duyệt.",
                        student, council.getCode());
                Map<Long, Account> recipients = new LinkedHashMap<>();
                for (DefenseCouncilMember m : memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId())) {
                    if (m.getRole() == CouncilMemberRole.SECRETARY && m.getTeacher().getAccount() != null) {
                        recipients.put(m.getTeacher().getAccount().getId(), m.getTeacher().getAccount());
                    }
                }
                for (Account supervisor : supervisors) {
                    recipients.putIfAbsent(supervisor.getId(), supervisor);
                }
                pushAndMailTeachers(recipients.values(), SUBMITTED_MAIL_TITLE, content,
                        content + "\nKính nhờ Thầy/Cô xem và duyệt bản sửa trên hệ thống.");
            }
            case RETURNED -> {
                String remain = end == null ? deadlineText
                        : LocalDateTime.now().isAfter(end)
                        ? String.format("%s (đã hết hạn, chỉ nộp lại được khi mốc được gia hạn)", deadlineText)
                        : String.format("%s (còn %s)", deadlineText, remaining(end));
                String content = String.format("""
                        Bản sửa báo cáo cuối cùng của đồ án "%s" đã bị trả lại.
                        Lý do: %s
                        Hạn nộp: %s
                        Vui lòng chỉnh sửa và nộp lại tại: %s.""",
                        topic.getName(), r.getReviewNote(), remain, SUBMIT_PATH);
                String title = "[GPMS] Bản sửa báo cáo ĐATN sau bảo vệ bị trả lại";
                pushAndMailStudent(studentAccount, title, String.format(
                        "Bản sửa báo cáo sau bảo vệ bị trả lại (hạn nộp: %s). Lý do: %s",
                        remain, r.getReviewNote()), content);
                String supervisorContent = String.format(
                        "Bản sửa báo cáo sau bảo vệ của sinh viên %s (Hội đồng %s) bị trả lại.%nLý do: %s%nHạn nộp: %s",
                        student, council.getCode(), r.getReviewNote(), remain);
                pushAndMailTeachers(supervisors, title, supervisorContent, supervisorContent);
            }
            case APPROVED -> {
                String studentMessage = String.format(
                        "Bản sửa báo cáo cuối cùng của đồ án \"%s\" đã được duyệt. Đồ án của bạn đã hoàn thành.", topic.getName());
                pushAndMailStudent(studentAccount, APPROVED_MAIL_TITLE, studentMessage, studentMessage);
                String supervisorMessage = String.format(
                        "Bản sửa báo cáo sau bảo vệ của sinh viên %s (Hội đồng %s) đã được duyệt, đồ án đã hoàn thành.",
                        student, council.getCode());
                pushAndMailTeachers(supervisors, APPROVED_MAIL_TITLE, supervisorMessage, supervisorMessage);
            }
            case OVERDUE -> {
                String title = "[GPMS] Quá hạn nộp lại báo cáo ĐATN sau bảo vệ";
                String overdueContent = String.format("""
                        Đã hết hạn nộp lại báo cáo cuối cùng sau bảo vệ đồ án "%s" (hạn %s) mà bản sửa chưa được nộp / chưa được duyệt.
                        Đồ án được ghi nhận Không đạt (bị đình chỉ). Nếu mốc nộp được gia hạn, bạn có thể nộp lại.
                        Vui lòng liên hệ Thư ký Hội đồng %s hoặc Giảng viên hướng dẫn.""",
                        topic.getName(), deadlineText, council.getCode());
                pushAndMailStudent(studentAccount, title, overdueContent, overdueContent);
                String staffContent = String.format(
                        "Sinh viên %s (Hội đồng %s) quá hạn nộp lại báo cáo sau bảo vệ (hạn %s), bản sửa chưa được nộp / chưa được duyệt.",
                        student, council.getCode(), deadlineText);
                Map<Long, Account> staff = new LinkedHashMap<>();
                for (Account supervisor : supervisors) {
                    staff.put(supervisor.getId(), supervisor);
                }
                Account head = council.getMajor().getHead();
                if (head != null) {
                    staff.putIfAbsent(head.getId(), head);
                }
                pushAndMailTeachers(staff.values(), title, staffContent, staffContent);
            }
        }
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    // Cột notification.content là VARCHAR(255): cắt bớt để không lỗi "Data too long" làm mất thông báo
    private static final int NOTIFICATION_MAX_LENGTH = 255;

    private void push(Account recipient, String message) {
        if (recipient != null) {
            String content = message.length() > NOTIFICATION_MAX_LENGTH
                    ? message.substring(0, NOTIFICATION_MAX_LENGTH - 3) + "..."
                    : message;
            notificationService.pushNotification(content, recipient);
        }
    }

    // Thông báo trong hệ thống (bản ngắn) + email (bản đầy đủ) cho sinh viên; email gửi sau commit, lỗi chỉ ghi WARN
    private void pushAndMailStudent(Account recipient, String title, String systemMessage, String emailContent) {
        if (recipient == null) {
            return;
        }
        push(recipient, systemMessage);
        notificationMailSender.sendToStudent(recipient, title, emailContent);
    }

    // Cùng một nội dung cho nhiều giảng viên (GVHD + GV đồng HD, Thư ký, TBM): thông báo từng người
    // + 1 email gửi hàng loạt qua SendGrid (chỉ 1 người nhận thì gửi mail riêng có họ tên)
    private void pushAndMailTeachers(Collection<Account> recipients, String title, String systemMessage, String emailContent) {
        List<Account> accounts = new ArrayList<>();
        for (Account recipient : recipients) {
            if (recipient != null) {
                push(recipient, systemMessage);
                accounts.add(recipient);
            }
        }
        notificationMailSender.sendBulkToTeachers(accounts, title, emailContent);
    }

    private List<Account> supervisorsOf(ThesisTopic topic) {
        List<Account> result = new ArrayList<>(2);
        if (topic.getLecturer() != null && topic.getLecturer().getAccount() != null) {
            result.add(topic.getLecturer().getAccount());
        }
        if (topic.getCoLecturer() != null && topic.getCoLecturer().getAccount() != null
                && result.stream().noneMatch(acc -> acc.getId().equals(topic.getCoLecturer().getAccount().getId()))) {
            result.add(topic.getCoLecturer().getAccount());
        }
        return result;
    }

    private String studentLabel(ThesisTopic topic) {
        return String.format("%s (%s)", fullName(topic.getStudent().getAccount()), topic.getStudent().getStudentCode());
    }

    // Thời gian còn lại đến hạn, dạng "2 ngày 5 giờ" / "5 giờ"
    private String remaining(LocalDateTime end) {
        if (end == null) {
            return "";
        }
        Duration left = Duration.between(LocalDateTime.now(), end);
        if (left.isNegative()) {
            return "0 giờ";
        }
        long days = left.toDays();
        long hours = left.minusDays(days).toHours();
        return days > 0 ? String.format("%d ngày %d giờ", days, hours) : String.format("%d giờ", hours);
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
