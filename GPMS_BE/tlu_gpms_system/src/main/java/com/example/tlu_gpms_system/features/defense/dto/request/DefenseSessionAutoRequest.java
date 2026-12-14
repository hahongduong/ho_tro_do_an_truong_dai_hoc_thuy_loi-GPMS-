package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * Chủ tịch / Thư ký tạo nhiều ca bảo vệ và xếp sinh viên vào từng ca trong 1 lần (tất cả hoặc không).
 * Danh sách sinh viên của mỗi ca đúng như bản xem trước người dùng đã xác nhận; BE kiểm tra lại từng sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSessionAutoRequest {

    @NotEmpty(message = "DEFENSE_SESSION_LIST_EMPTY")
    List<@Valid @NotNull(message = "DEFENSE_SESSION_LIST_EMPTY") Item> sessions;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class Item {
        @NotNull(message = "DEFENSE_SESSION_LIST_EMPTY")
        @Valid
        DefenseSessionRequest session;

        // Sinh viên xếp vào ca này (được để trống khi số ca nhiều hơn số sinh viên)
        @NotNull(message = "DEFENSE_SESSION_LIST_EMPTY")
        List<@NotNull(message = "DEFENSE_SESSION_LIST_EMPTY") UUID> defenseAssignmentPublicIds;
    }
}
