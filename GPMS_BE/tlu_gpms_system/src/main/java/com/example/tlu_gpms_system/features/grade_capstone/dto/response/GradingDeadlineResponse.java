package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

/**
 * Mốc khóa chấm hướng dẫn (mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ, chung cả khoa).
 * locked = thời điểm hiện tại đã sau endDate; đúng endDate vẫn chưa khóa.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GradingDeadlineResponse {
    LocalDateTime startDate;
    LocalDateTime endDate;
    Boolean locked;
}
