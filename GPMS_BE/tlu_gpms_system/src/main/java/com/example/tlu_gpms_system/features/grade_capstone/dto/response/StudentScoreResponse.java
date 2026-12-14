package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Điểm đồ án sinh viên được xem: chỉ 3 điểm nhóm (Hướng dẫn / Phản biện / Hội đồng) và điểm Tổng kết.
 * Không có điểm tiêu chí hay điểm từng phiếu. Điểm null = chưa có (chưa đủ phiếu).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentScoreResponse {

    UUID semesterPublicId;
    String semesterName;

    UUID topicPublicId;
    String topicName;

    // Điểm Hướng dẫn
    BigDecimal advisorScore;

    // Điểm Phản biện (trung bình 2 phiếu); examinerPassed: true nếu điểm Phản biện >= 5.0
    BigDecimal examinerScore;
    Boolean examinerPassed;

    // Điểm Hội đồng (trung bình các phiếu hội đồng)
    BigDecimal councilScore;

    // Điểm Tổng kết theo QĐ1305 (do phần bảo vệ tính); null khi chưa có kết quả bảo vệ
    BigDecimal finalScore;
}
