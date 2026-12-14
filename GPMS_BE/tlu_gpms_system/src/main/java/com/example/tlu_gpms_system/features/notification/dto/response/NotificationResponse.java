package com.example.tlu_gpms_system.features.notification.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationResponse {
    private Long id;
    // FE đọc trường "isRead"; không có annotation thì Jackson đặt tên theo getter isRead() thành "read"
    @JsonProperty("isRead")
    private boolean read;
    private String message;
    private LocalDateTime createdAt;
}
