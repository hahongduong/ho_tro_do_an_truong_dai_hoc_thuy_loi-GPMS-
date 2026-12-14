package com.example.tlu_gpms_system.features.defense.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * 1 ca bảo vệ của Hội đồng (màn Lịch bảo vệ).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSessionResponse {

    UUID sessionPublicId;
    String name;
    LocalDate sessionDate;
    LocalTime startTime;
    LocalTime endTime;
    // Số sinh viên đang xếp trong ca
    int studentCount;
    // Thời điểm Chủ tịch / Thư ký chốt ca, null = chưa chốt
    LocalDateTime finalizedAt;
}
