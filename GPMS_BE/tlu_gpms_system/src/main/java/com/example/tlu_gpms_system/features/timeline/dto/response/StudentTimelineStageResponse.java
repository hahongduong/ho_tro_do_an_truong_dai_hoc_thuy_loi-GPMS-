package com.example.tlu_gpms_system.features.timeline.dto.response;

import com.example.tlu_gpms_system.features.timeline.constant.StudentTimelineStage;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

/**
 * Một giai đoạn trên thanh tiến trình của sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentTimelineStageResponse {

    // Mã giai đoạn: ADVISOR_REGISTRATION, OUTLINE, THESIS, REVIEW, DEFENSE
    StudentTimelineStage code;

    // Tên hiển thị
    String title;

    // Bắt đầu sớm nhất của các mốc trong giai đoạn (null nếu chưa thiết lập)
    LocalDateTime startDate;

    // Kết thúc muộn nhất của các mốc trong giai đoạn (null nếu chưa thiết lập)
    LocalDateTime endDate;
}
