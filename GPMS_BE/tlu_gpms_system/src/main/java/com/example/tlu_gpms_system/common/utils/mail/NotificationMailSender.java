package com.example.tlu_gpms_system.common.utils.mail;

import com.example.tlu_gpms_system.common.utils.mail.impl.SendGridMailService;
import com.example.tlu_gpms_system.features.account.entity.Account;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Gửi email kèm theo thông báo trong hệ thống. Mọi email đều gửi qua SendGrid ({@link SendGridMailService}):
 * <ul>
 *   <li><b>Nội dung riêng cho từng người</b> ({@link #sendToTeacher}, {@link #sendToStudent}, {@link #send}):
 *       mỗi người một email, lời chào có họ tên người nhận.</li>
 *   <li><b>Cùng một nội dung cho nhiều người</b> ({@link #sendBulkToTeachers}, {@link #sendBulkToStudents}):
 *       gửi 1 lần cho cả danh sách, lời chào chung, người nhận không thấy email của nhau.
 *       Chỉ có 1 người nhận thì gửi như mail riêng (có họ tên).</li>
 * </ul>
 * Quy tắc chung:
 * <ul>
 *   <li>Đang trong transaction thì chỉ gửi sau khi commit: rollback không gửi mail "ma".</li>
 *   <li>Gửi trên một luồng nền riêng: mail chậm không làm chậm request của người dùng.</li>
 *   <li>Gửi lỗi chỉ ghi WARN (không log email người nhận), không ảnh hưởng nghiệp vụ.</li>
 * </ul>
 * Tắt toàn bộ bằng cấu hình {@code gpms.mail.enabled=false}.
 */
@Component
@Slf4j
public class NotificationMailSender {

    private static final String SIGNATURE = """


            Trân trọng,
            Hệ thống Quản lý Đồ án tốt nghiệp (GPMS) - Trường Đại học Thủy Lợi
            (Email gửi tự động, vui lòng không trả lời email này.)""";

    private static final String TEACHER_FOOTER = "Thầy/Cô vui lòng đăng nhập hệ thống GPMS để xem chi tiết.";
    private static final String STUDENT_FOOTER = "Bạn vui lòng đăng nhập hệ thống GPMS để xem chi tiết.";

    private final SendGridMailService sendGridMailService;
    private final boolean enabled;
    // Một luồng là đủ: gửi tuần tự, tránh gọi SendGrid dồn dập cùng lúc
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "notification-mail");
        thread.setDaemon(true);
        return thread;
    });

    public NotificationMailSender(SendGridMailService sendGridMailService,
                                  @Value("${gpms.mail.enabled:true}") boolean enabled) {
        this.sendGridMailService = sendGridMailService;
        this.enabled = enabled;
    }

    // =========================================================================
    // NỘI DUNG RIÊNG TỪNG NGƯỜI
    // =========================================================================

    /**
     * Gửi email cho 1 giảng viên: tự thêm lời chào "Kính gửi Thầy/Cô <họ tên>" và chữ ký.
     */
    public void sendToTeacher(Account recipient, String title, String body) {
        if (recipient == null) {
            return;
        }
        send(recipient, title, String.format("Kính gửi Thầy/Cô %s,%n%n%s%n%n%s",
                fullName(recipient), body, TEACHER_FOOTER));
    }

    /**
     * Gửi email cho 1 sinh viên: tự thêm lời chào "Chào bạn <họ tên>" và chữ ký.
     */
    public void sendToStudent(Account recipient, String title, String body) {
        if (recipient == null) {
            return;
        }
        send(recipient, title, String.format("Chào bạn %s,%n%n%s%n%n%s",
                fullName(recipient), body, STUDENT_FOOTER));
    }

    /**
     * Gửi email với nội dung đã đầy đủ (đã có lời chào); chỉ thêm chữ ký.
     */
    public void send(Account recipient, String title, String content) {
        if (!enabled || recipient == null || content == null || content.isBlank()) {
            return;
        }
        // Lấy giá trị ngay khi còn trong transaction, luồng nền không đụng tới entity
        String email = emailOf(recipient);
        if (email == null) {
            return;
        }
        String fullContent = content + SIGNATURE;
        runAfterCommit(() -> submit(() -> sendSendGrid(title, fullContent, List.of(email))));
    }

    // =========================================================================
    // CÙNG NỘI DUNG CHO NHIỀU NGƯỜI
    // =========================================================================

    /**
     * Gửi cùng một email cho nhiều giảng viên (lời chào chung "Kính gửi Quý Thầy/Cô").
     * Trùng người nhận được gộp; chỉ còn 1 người thì gửi mail riêng có họ tên.
     */
    public void sendBulkToTeachers(Collection<Account> recipients, String title, String body) {
        sendBulk(recipients, title, body, true);
    }

    /**
     * Gửi cùng một email cho nhiều sinh viên (lời chào chung "Chào các bạn").
     */
    public void sendBulkToStudents(Collection<Account> recipients, String title, String body) {
        sendBulk(recipients, title, body, false);
    }

    private void sendBulk(Collection<Account> recipients, String title, String body, boolean teacher) {
        if (!enabled || recipients == null || body == null || body.isBlank()) {
            return;
        }
        // Gộp người nhận trùng theo accountId, bỏ người không có email
        Map<Long, Account> unique = new LinkedHashMap<>();
        for (Account account : recipients) {
            if (account != null && emailOf(account) != null) {
                unique.putIfAbsent(account.getId(), account);
            }
        }
        if (unique.isEmpty()) {
            return;
        }
        if (unique.size() == 1) {
            Account only = unique.values().iterator().next();
            if (teacher) {
                sendToTeacher(only, title, body);
            } else {
                sendToStudent(only, title, body);
            }
            return;
        }

        String content = teacher
                ? String.format("Kính gửi Quý Thầy/Cô,%n%n%s%n%n%s", body, TEACHER_FOOTER) + SIGNATURE
                : String.format("Chào các bạn,%n%n%s%n%n%s", body, STUDENT_FOOTER) + SIGNATURE;
        // Lấy email ngay khi còn trong transaction
        List<String> emails = new ArrayList<>();
        unique.values().forEach(acc -> emails.add(emailOf(acc)));

        runAfterCommit(() -> submit(() -> sendSendGrid(title, content, emails)));
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    // Gửi qua SendGrid; lỗi chỉ ghi WARN theo số lượng, không log email người nhận
    private void sendSendGrid(String title, String content, List<String> emails) {
        try {
            SendGridMailService.BulkMailResult result = sendGridMailService.sendBulk(title, content, emails);
            if (result.hasFailure()) {
                log.warn("Gửi email thông báo qua SendGrid thất bại cho {}/{} người nhận",
                        result.failedRecipients().size(), result.total());
            }
        } catch (RuntimeException ex) {
            log.warn("Gửi email thông báo qua SendGrid thất bại ({} người nhận): {}",
                    emails.size(), ex.getMessage());
        }
    }

    private void submit(Runnable task) {
        try {
            executor.execute(task);
        } catch (RejectedExecutionException ex) {
            log.warn("Bỏ qua email thông báo do ứng dụng đang tắt");
        }
    }

    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                task.run();
            }
        });
    }

    private static String emailOf(Account account) {
        String email = account.getEmail();
        return email == null || email.isBlank() ? null : email.trim();
    }

    private static String fullName(Account account) {
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
