package com.example.tlu_gpms_system.features.deadline.dto.request;

import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO đại diện cho thông tin cập nhật thời gian của một mốc cụ thể trong danh sách batch-update.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineItemUpdateRequest {

    // publicId của bản ghi SemesterDeadline cần cập nhật (nếu đã được lưu trước đó)
    UUID deadlineId;

    // publicId của khuôn mẫu template chuẩn (bắt buộc khi lưu mốc lần đầu)
    UUID templateId;

    // Thời gian bắt đầu mới
    @NotNull(message = "START_DATE_REQUIRED")
    LocalDateTime startDate;

    // Thời gian kết thúc (deadline) mới. Được để trống khi mốc chưa từng có giờ kết thúc (mốc mở từ giờ bắt đầu);
    // service chặn xóa giờ đã lưu vì nhiều quy tắc khóa dựa vào giờ kết thúc (ví dụ khóa chấm điểm hướng dẫn)
    LocalDateTime endDate;

    // Trạng thái mốc (tùy chọn)
    DeadlineStatus status;
}

