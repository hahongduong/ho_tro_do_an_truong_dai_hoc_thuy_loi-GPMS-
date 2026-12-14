package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * Màn danh sách đề tài GVHD cần chấm (C1).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorGradeTopicListResponse {
    UUID semesterId;
    SheetStatusSummaryResponse summary;
    List<AdvisorGradeTopicResponse> items;
}
