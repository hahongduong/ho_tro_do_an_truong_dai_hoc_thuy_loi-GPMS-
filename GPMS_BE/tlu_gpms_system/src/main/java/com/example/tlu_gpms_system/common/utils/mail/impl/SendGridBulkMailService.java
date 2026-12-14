package com.example.tlu_gpms_system.common.utils.mail.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gửi mail hàng loạt qua SendGrid Web API v3 (HTTPS), không dùng SMTP.
 * <p>
 * Cùng một tiêu đề và nội dung cho nhiều người nhận. Mỗi người nhận là một "personalization"
 * riêng nên người nhận KHÔNG nhìn thấy email của nhau. SendGrid cho tối đa 1000 personalization
 * trong một request, nên danh sách dài được tự chia lô.
 * <p>
 * Cấu hình (đặt giá trị qua biến môi trường, không ghi cứng vào mã nguồn):
 * <ul>
 *   <li>{@code sendgrid.api-key} = {@code ${SENDGRID_API_KEY}}</li>
 *   <li>{@code sendgrid.from} = {@code ${SENDGRID_FROM}} (email đã xác minh trên SendGrid)</li>
 * </ul>
 * Class này không implement {@code MailFuncation} để tránh trùng bean với {@code MailService}.
 */
@Component
@Slf4j
public class SendGridBulkMailService {

    private static final String SEND_URL = "https://api.sendgrid.com/v3/mail/send";
    // Giới hạn của SendGrid: tối đa 1000 personalization trong một request
    private static final int MAX_RECIPIENTS_PER_REQUEST = 1000;

    private final String apiKey;
    private final String from;
    private final RestClient restClient;

    public SendGridBulkMailService(
            @Value("${sendgrid.api-key:}") String apiKey,
            @Value("${sendgrid.from:}") String from) {
        this.apiKey = apiKey;
        this.from = from;
        this.restClient = RestClient.create();
    }

    /**
     * Kết quả gửi hàng loạt.
     *
     * @param total             số người nhận hợp lệ (đã bỏ trống và trùng)
     * @param accepted          số người nhận đã được SendGrid nhận vào hàng đợi
     * @param failedRecipients  danh sách người nhận thuộc lô bị lỗi (để gọi lại)
     */
    public record BulkMailResult(int total, int accepted, List<String> failedRecipients) {
        public boolean hasFailure() {
            return !failedRecipients.isEmpty();
        }
    }

    /**
     * Gửi cùng một mail (text thuần) đến nhiều người nhận.
     * Lô nào lỗi thì ghi nhận vào {@code failedRecipients} và vẫn gửi tiếp các lô còn lại.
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

        List<String> validRecipients = normalizeRecipients(recipients);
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
                // Chỉ log mã trạng thái, không log email người nhận
                log.error("SendGrid từ chối lô gồm {} người nhận, status={}", batch.size(), e.getStatusCode().value());
                failed.addAll(batch);
            } catch (Exception e) {
                log.error("Gửi lô {} người nhận qua SendGrid thất bại: {}", batch.size(), e.getClass().getSimpleName());
                failed.addAll(batch);
            }
        }

        log.info("Gửi mail hàng loạt qua SendGrid: tổng={}, thành công={}, lỗi={}",
                validRecipients.size(), accepted, failed.size());
        return new BulkMailResult(validRecipients.size(), accepted, failed);
    }

    // Gọi SendGrid một lần cho một lô; SendGrid trả 202 khi đã nhận vào hàng đợi
    private void postBatch(String title, String content, List<String> batch) {
        List<Map<String, Object>> personalizations = new ArrayList<>(batch.size());
        for (String email : batch) {
            personalizations.add(Map.of("to", List.of(Map.of("email", email))));
        }

        Map<String, Object> body = Map.of(
                "personalizations", personalizations,
                "from", Map.of("email", from),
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

    // Bỏ phần tử trống, trùng (không phân biệt hoa thường), giữ nguyên thứ tự
    private List<String> normalizeRecipients(List<String> recipients) {
        if (recipients == null) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        for (String email : recipients) {
            if (StringUtils.hasText(email)) {
                seen.add(email.trim().toLowerCase());
            }
        }
        return new ArrayList<>(seen);
    }
}
