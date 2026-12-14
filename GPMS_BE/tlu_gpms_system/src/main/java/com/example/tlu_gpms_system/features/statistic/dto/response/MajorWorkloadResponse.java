package com.example.tlu_gpms_system.features.statistic.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Giờ của một giáo viên tách theo ngành của sinh viên
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MajorWorkloadResponse {
    UUID majorPublicId;
    String majorCode;
    String majorName;
    WorkloadAmountResponse workload;
}
