package com.example.tlu_gpms_system.common.utils.mail.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Gửi mail qua SendGrid Web API v3 (HTTPS). Đây là kênh gửi mail duy nhất của hệ thống (không dùng SMTP).
 * <p>
 * Cùng một tiêu đề và nội dung cho nhiều người nhận. Mỗi người nhận là một "personalization"
 * riêng nên người nhận KHÔNG nhìn thấy email của nhau. SendGrid cho tối đa 1000 personalization
 * trong một request, nên danh sách dài được tự chia lô.
 * <p>
 * Cấu hình (đặt giá trị qua biến môi trường, không ghi cứng vào mã nguồn):
 * <ul>
 *   <li>{@code sendgrid.api-key} = {@code ${SENDGRID_API_KEY}}</li>
 *   <li>{@code sendgrid.from} = {@code ${SENDGRID_FROM}} (email đã xác minh trên SendGrid)</li>
 *   <li>{@code sendgrid.from-name} (tùy chọn, mặc định "TLU GPMS") - tên người gửi hiển thị trong hộp thư</li>
 * </ul>
 * Gửi cho 1 người: truyền danh sách 1 email. Mail kèm thông báo dùng {@code NotificationMailSender}.
 */
@Component
@Slf4j
public class SendGridMailService {

    private static final String SEND_URL = "https://api.sendgrid.com/v3/mail/send";
    // Giới hạn của SendGrid: tối đa 1000 personalization trong một request
    private static final int MAX_RECIPIENTS_PER_REQUEST = 1000;
    // Timeout để luồng gọi không bị treo khi SendGrid chậm hoặc mất kết nối
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(15);
    // Chỉ ghi tối đa chừng này ký tự body lỗi của SendGrid vào log
    private static final int MAX_ERROR_BODY_LOG_LENGTH = 500;
    // Kiểm tra định dạng email cơ bản: một email sai định dạng làm SendGrid trả 400 cho cả lô
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final String apiKey;
    private final String from;
    private final String fromName;
    private final RestClient restClient;

    public SendGridMailService(
            @Value("${sendgrid.api-key:}") String apiKey,
            @Value("${sendgrid.from:}") String from,
            @Value("${sendgrid.from-name:TLU GPMS}") String fromName) {
        this.apiKey = apiKey;
        this.from = from;
        this.fromName = fromName;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /**
     * Kết quả gửi hàng loạt.
     *
     * @param total              số người nhận hợp lệ (đã bỏ trống, trùng và sai định dạng)
     * @param accepted           số người nhận đã được SendGrid nhận vào hàng đợi
     * @param failedRecipients   danh sách người nhận thuộc lô bị lỗi (để gọi lại)
     * @param invalidRecipients  danh sách email sai định dạng, đã bị bỏ qua không gửi
     */
    public record BulkMailResult(int total, int accepted, List<String> failedRecipients,
                                 List<String> invalidRecipients) {
        public boolean hasFailure() {
            return !failedRecipients.isEmpty();
        }

        public boolean hasInvalid() {
            return !invalidRecipients.isEmpty();
        }
    }

    /**
     * Gửi cùng một mail (text thuần) đến nhiều người nhận.
     * Lô nào lỗi thì ghi nhận vào {@code failedRecipients} và vẫn gửi tiếp các lô còn lại.
     * Email sai định dạng bị bỏ qua và trả về trong {@code invalidRecipients}.
     *
     * @throws AppException MAIL_SERVICE_FAIL nếu chưa cấu hình SendGrid hoặc không có người nhận hợp lệ
     */
    public BulkMailResult sendBulk(String title, String content, List<String> recipients) {
        if (!StringUtils.hasText(apiKey) || !StringUtils.hasText(from)) {
            log.error("SendGrid chưa được cấu hình (api-key hoặc from)");
            throw new AppException(ErrorCode.MAIL_SERVICE_FAIL);
        }
        if (!StringUtils.hasText(title) || !StringUtils.hasText(content)) {
            throw new AppException(ErrorCode.MAIL_SERVICE_FAIL);
        }

        List<String> invalidRecipients = new ArrayList<>();
        List<String> validRecipients = normalizeRecipients(recipients, invalidRecipients);
        if (!invalidRecipients.isEmpty()) {
            // Chỉ log số lượng, không log email người nhận
            log.warn("Bỏ qua {} email sai định dạng khi gửi qua SendGrid", invalidRecipients.size());
        }
        if (validRecipients.isEmpty()) {
            throw new AppException(ErrorCode.MAIL_SERVICE_FAIL);
        }

        int accepted = 0;
        List<String> failed = new ArrayList<>();

        for (int start = 0; start < validRecipients.size(); start += MAX_RECIPIENTS_PER_REQUEST) {
            int end = Math.min(start + MAX_RECIPIENTS_PER_REQUEST, validRecipients.size());
            List<String> batch = validRecipients.subList(start, end);
            try {
                postBatch(title, content, batch);
                accepted += batch.size();
            } catch (RestClientResponseException e) {
                // Ghi mã trạng thái kèm lý do SendGrid trả về (vd: from chưa xác minh), không log email người nhận
                log.error("SendGrid từ chối lô gồm {} người nhận, status={}, body={}",
                        batch.size(), e.getStatusCode().value(), truncate(e.getResponseBodyAsString()));
                failed.addAll(batch);
            } catch (Exception e) {
                log.error("Gửi lô {} người nhận qua SendGrid thất bại: {}", batch.size(), e.getClass().getSimpleName());
                failed.addAll(batch);
            }
        }

        log.info("Gửi mail qua SendGrid: tổng={}, thành công={}, lỗi={}, sai định dạng={}",
                validRecipients.size(), accepted, failed.size(), invalidRecipients.size());
        return new BulkMailResult(validRecipients.size(), accepted, failed, invalidRecipients);
    }

    // Gọi SendGrid một lần cho một lô; SendGrid trả 202 khi đã nhận vào hàng đợi
    private void postBatch(String title, String content, List<String> batch) {
        List<Map<String, Object>> personalizations = new ArrayList<>(batch.size());
        for (String email : batch) {
            personalizations.add(Map.of("to", List.of(Map.of("email", email))));
        }

        Map<String, Object> sender = StringUtils.hasText(fromName)
                ? Map.of("email", from, "name", fromName)
                : Map.of("email", from);

        Map<String, Object> body = Map.of(
                "personalizations", personalizations,
                "from", sender,
                "subject", title,
                "content", List.of(Map.of("type", "text/plain", "value", content))
        );

        restClient.post()
                .uri(SEND_URL)
                .headers(h -> h.setBearerAuth(apiKey))
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    // Bỏ phần tử trống, trùng (không phân biệt hoa thường), giữ nguyên thứ tự;
    // email sai định dạng được đưa vào invalidOut thay vì gửi đi
    private List<String> normalizeRecipients(List<String> recipients, List<String> invalidOut) {
        if (recipients == null) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        Set<String> invalid = new LinkedHashSet<>();
        for (String email : recipients) {
            if (!StringUtils.hasText(email)) {
                continue;
            }
            String normalized = email.trim().toLowerCase();
            if (EMAIL_PATTERN.matcher(normalized).matches()) {
                seen.add(normalized);
            } else {
                invalid.add(normalized);
            }
        }
        invalidOut.addAll(invalid);
        return new ArrayList<>(seen);
    }

    // Cắt ngắn body lỗi để log không quá dài
    private String truncate(String text) {
        if (text == null || text.length() <= MAX_ERROR_BODY_LOG_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_ERROR_BODY_LOG_LENGTH) + "...";
    }
}
