package com.example.tlu_gpms_system.features.timeline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * Lộ trình đồ án của học kỳ hiện tại, hiển thị trên thanh tiến trình của sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentTimelineResponse {

    // publicId học kỳ hiện tại (null nếu chưa có học kỳ hiện tại)
    UUID semesterId;

    // Tên học kỳ hiện tại
    String semesterName;

    // Vị trí giai đoạn hiện tại trong stages (bắt đầu từ 0)
    int currentStageIndex;

    // Luôn đủ 5 giai đoạn theo thứ tự hiển thị
    List<StudentTimelineStageResponse> stages;
}
