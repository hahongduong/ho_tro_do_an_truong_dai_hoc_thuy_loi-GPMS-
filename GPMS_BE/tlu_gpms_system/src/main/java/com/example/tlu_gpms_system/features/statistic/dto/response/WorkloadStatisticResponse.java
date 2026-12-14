package com.example.tlu_gpms_system.features.statistic.dto.response;

import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * Thống kê giờ đồ án của giáo viên trong một học kỳ (màn Trưởng bộ môn)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class WorkloadStatisticResponse {
    UUID semesterPublicId;
    String semesterName;
    // Tên phạm vi: tên khoa của Trưởng bộ môn, hoặc "Tất cả ngành" với Admin
    String scopeName;
    // Ngành sinh viên đang lọc; null = cả khoa
    UUID selectedMajorPublicId;
    // Các ngành trong phạm vi (dropdown lọc theo ngành sinh viên)
    List<MajorResponse> majors;
    WorkloadCoefficientResponse coefficients;
    List<TeacherWorkloadResponse> teachers;
    WorkloadAmountResponse total;
}
