package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * BƯỚC 13: Chủ tịch / Thư ký xếp (hoặc sửa) ca bảo vệ cho 1 sinh viên trong Hội đồng.
 * Ngày giờ dạng ISO: yyyy-MM-ddTHH:mm:ss
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScheduleDefenseSlotRequest {

    @NotNull(message = "DEFENSE_SLOT_ORDER_NULL")
    @Min(value = 1, message = "DEFENSE_SLOT_ORDER_MIN")
    Integer slotOrder;

    // Không dùng: giờ bảo vệ của sinh viên lấy theo giờ của ca
    LocalDateTime defenseStartTime;

    // Không dùng: giờ bảo vệ của sinh viên lấy theo giờ của ca
    LocalDateTime defenseEndTime;

    // Bỏ trống -> lấy địa điểm mặc định của Hội đồng
    @Size(max = 255, message = "DEFENSE_ROOM_TOO_LONG")
    String room;

    // Ca bảo vệ chứa sinh viên; bỏ trống -> giữ ca hiện tại. Sinh viên bắt buộc phải thuộc 1 ca
    UUID sessionPublicId;
}
