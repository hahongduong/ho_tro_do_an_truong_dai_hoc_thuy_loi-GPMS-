package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thông tin cán bộ chấm trên phiếu chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GradingEvaluatorInfoResponse {
    String teacherCode;
    String fullName;
    String academicTitle;
    String organization;
}
