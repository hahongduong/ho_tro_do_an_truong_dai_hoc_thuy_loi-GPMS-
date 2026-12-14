package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ToggleLockAssignmentRequest {
    // Thiếu cờ khóa/mở khóa -> trả INVALID_REQUEST (1006, 400) thay vì VALIDATION_FAIL do không có key
    @NotNull(message = "INVALID_REQUEST")
    Boolean isLocked;
}

