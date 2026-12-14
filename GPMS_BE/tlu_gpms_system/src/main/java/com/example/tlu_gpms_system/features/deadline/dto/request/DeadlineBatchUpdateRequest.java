package com.example.tlu_gpms_system.features.deadline.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * DTO nhận payload cập nhật hàng loạt (batch update) các mốc thời hạn của một học kỳ.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineBatchUpdateRequest {

    // publicId của học kỳ đang chỉnh sửa
    @NotNull(message = "SEMESTER_PUBLIC_ID_REQUIRED")
    UUID semesterId;

    // Danh sách các mốc thời hạn cần cập nhật
    @NotEmpty(message = "DEADLINE_LIST_EMPTY")
    @Valid
    List<DeadlineItemUpdateRequest> deadlines;
}

