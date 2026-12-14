package com.example.tlu_gpms_system.features.statistic.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * Thống kê giờ đồ án của chính giáo viên đang đăng nhập trong một học kỳ
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MyWorkloadResponse {
    UUID semesterPublicId;
    String semesterName;
    WorkloadCoefficientResponse coefficients;
    // Tổng giờ của giáo viên (mọi ngành sinh viên)
    TeacherWorkloadResponse teacher;
    // Tách theo ngành của sinh viên
    List<MajorWorkloadResponse> byMajor;
}
