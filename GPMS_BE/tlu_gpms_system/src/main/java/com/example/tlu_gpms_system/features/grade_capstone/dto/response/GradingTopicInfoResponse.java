package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Thông tin đề tài trên phiếu chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GradingTopicInfoResponse {
    UUID publicId;
    String name;
    String status;
    String currentStage;
}
