package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * BƯỚC 13: Chủ tịch / Thư ký tạo ca bảo vệ (tên tùy chỉnh) cho Hội đồng.
 * sessionDate dạng yyyy-MM-dd; startTime / endTime dạng HH:mm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSessionRequest {

    @NotBlank(message = "DEFENSE_SESSION_NAME_EMPTY")
    @Size(max = 100, message = "DEFENSE_SESSION_NAME_TOO_LONG")
    String name;

    @NotNull(message = "DEFENSE_SESSION_DATE_NULL")
    LocalDate sessionDate;

    @NotNull(message = "DEFENSE_SESSION_START_NULL")
    LocalTime startTime;

    @NotNull(message = "DEFENSE_SESSION_END_NULL")
    LocalTime endTime;
}
