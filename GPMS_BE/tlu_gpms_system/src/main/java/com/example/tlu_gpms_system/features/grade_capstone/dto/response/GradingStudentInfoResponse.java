package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thông tin sinh viên trên phiếu chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GradingStudentInfoResponse {
    String studentCode;
    String fullName;
    String className;
    String majorName;
}
