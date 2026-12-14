package com.example.tlu_gpms_system.features.statistic.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Số lượng từng đầu việc và số giờ quy đổi (một giáo viên, hoặc tổng cộng, hoặc một ngành sinh viên)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class WorkloadAmountResponse {
    // HĐA: số đồ án hướng dẫn (GVHD chính + đồng hướng dẫn, mỗi đồ án tính đủ)
    int supervisedCount;
    // Số sinh viên bảo vệ ở hội đồng mà giáo viên làm Chủ tịch / Thư ký / Ủy viên
    int chairpersonCount;
    int secretaryCount;
    int councilMemberCount;
    // Số đồ án phản biện với vai trò GVPB 1 / GVPB 2
    int examiner1Count;
    int examiner2Count;

    BigDecimal supervisingHours;
    BigDecimal councilHours;
    BigDecimal examinerHours;
    BigDecimal totalHours;
}
