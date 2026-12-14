package com.example.tlu_gpms_system.features.deadline.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * DTO yêu cầu khởi tạo danh sách mốc thời hạn chuẩn cho một học kỳ mới dựa trên các template sẵn có.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InitSemesterDeadlinesRequest {

    // publicId của học kỳ mới cần khởi tạo mốc
    @NotNull(message = "SEMESTER_PUBLIC_ID_REQUIRED")
    UUID semesterId;

    // Tùy chọn: sao chép mốc thời gian từ học kỳ cũ nếu muốn tái sử dụng khoảng thời gian
    UUID copyFromSemesterId;
}

