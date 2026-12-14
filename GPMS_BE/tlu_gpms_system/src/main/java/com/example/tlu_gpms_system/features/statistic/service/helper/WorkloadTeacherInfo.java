package com.example.tlu_gpms_system.features.statistic.service.helper;

import java.util.UUID;

/**
 * Thông tin giáo viên đọc từ WorkloadStatisticRepository.findTeacherInfos (value object nội bộ, không qua Jackson)
 */
public record WorkloadTeacherInfo(Long id, UUID publicId, String email, String fullName,
                                  Long majorId, String majorCode, String majorName, String organization) {

    public static WorkloadTeacherInfo fromRow(Object[] row) {
        String firstName = row[3] != null ? row[3].toString().trim() : "";
        String lastName = row[4] != null ? row[4].toString().trim() : "";
        return new WorkloadTeacherInfo(
                (Long) row[0],
                (UUID) row[1],
                (String) row[2],
                (firstName + " " + lastName).trim(),
                (Long) row[5],
                (String) row[6],
                (String) row[7],
                (String) row[8]);
    }

    // Bộ môn hiển thị: mã ngành, không có mã thì tên ngành, giáo viên ngoài trường thì đơn vị công tác
    public String departmentLabel() {
        if (majorCode != null && !majorCode.isBlank()) {
            return majorCode;
        }
        if (majorName != null && !majorName.isBlank()) {
            return majorName;
        }
        return organization != null ? organization : "";
    }
}
