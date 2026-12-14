package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AvailableAdvisorResponse {

    UUID teacherPublicId;
    String teacherCode;
    String teacherName;
    String academicTitle;
    String organization;
    String majorName;
    Integer maxStudents;
    Long occupiedStudents;
    Long remainingSlots;

    // Số đơn đăng ký đang chờ giảng viên duyệt
    Long pendingCount;
}