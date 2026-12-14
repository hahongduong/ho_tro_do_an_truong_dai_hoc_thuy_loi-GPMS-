package com.example.tlu_gpms_system.features.statistic.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Một dòng thống kê giờ của một giáo viên
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherWorkloadResponse {
    UUID teacherPublicId;
    String email;
    String fullName;
    // Bộ môn (ngành) của giáo viên; giáo viên ngoài trường để trống code, name là đơn vị công tác
    String departmentCode;
    String departmentName;
    WorkloadAmountResponse workload;
}
