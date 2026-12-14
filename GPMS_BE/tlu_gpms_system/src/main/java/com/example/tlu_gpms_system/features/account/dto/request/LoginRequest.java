package com.example.tlu_gpms_system.features.account.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class LoginRequest {
    @NotEmpty(message = "CODE_EMPTY")
    String code;

    // Redirect URI mà FE đã gửi cho Google ở bước lấy code (mỗi app FE một cổng riêng).
    // Không bắt buộc: FE cũ không gửi thì dùng URL đầu tiên trong oauth2.allowed-redirect-urls
    String redirectUri;
}
