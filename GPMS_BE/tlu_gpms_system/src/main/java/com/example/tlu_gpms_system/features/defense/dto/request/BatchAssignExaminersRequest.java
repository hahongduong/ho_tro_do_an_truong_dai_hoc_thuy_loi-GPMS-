package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Chủ tịch / Thư ký lưu phân công 2 GVPB cho nhiều sinh viên của Hội đồng trong 1 lần.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BatchAssignExaminersRequest {

    @Valid
    @Builder.Default
    @NotEmpty(message = "EXAMINER_BATCH_EMPTY")
    @Size(max = 500, message = "EXAMINER_BATCH_TOO_LARGE")
    List<@NotNull(message = "EXAMINER_BATCH_ITEM_NULL") Item> items = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class Item {

        @NotNull(message = "DEFENSE_ASSIGNMENT_ID_NULL")
        UUID defenseAssignmentPublicId;

        @NotNull(message = "EXAMINER_MEMBER_1_NULL")
        UUID councilMemberPublicId1;

        @NotNull(message = "EXAMINER_MEMBER_2_NULL")
        UUID councilMemberPublicId2;
    }
}
