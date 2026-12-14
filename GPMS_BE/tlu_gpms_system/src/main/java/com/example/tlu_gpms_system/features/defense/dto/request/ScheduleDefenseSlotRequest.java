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

    @NotNull(message = "DEFENSE_SLOT_START_NULL")
    LocalDateTime defenseStartTime;

    @NotNull(message = "DEFENSE_SLOT_END_NULL")
    LocalDateTime defenseEndTime;

    // Bỏ trống -> lấy địa điểm mặc định của Hội đồng
    @Size(max = 255, message = "DEFENSE_ROOM_TOO_LONG")
    String room;

    // Ca bảo vệ chứa sinh viên (tùy chọn); bỏ trống -> giữ nguyên ca hiện tại
    UUID sessionPublicId;
}
