package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * BƯỚC 13: sửa ca bảo vệ. original là thông tin ca lúc người dùng mở hộp sửa, để không ghi đè thay đổi của người khác.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSessionUpdateRequest {

    @NotNull(message = "DEFENSE_SESSION_UPDATE_INVALID")
    @Valid
    DefenseSessionRequest session;

    @NotNull(message = "DEFENSE_SESSION_UPDATE_INVALID")
    @Valid
    DefenseSessionRequest original;
}
