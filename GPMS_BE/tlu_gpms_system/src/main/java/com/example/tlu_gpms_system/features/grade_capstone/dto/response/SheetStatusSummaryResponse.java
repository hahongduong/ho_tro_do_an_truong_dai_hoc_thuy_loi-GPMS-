package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Số đề tài theo trạng thái phiếu trên màn danh sách.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SheetStatusSummaryResponse {
    Integer notStarted;
    Integer draft;
    Integer submitted;
}
