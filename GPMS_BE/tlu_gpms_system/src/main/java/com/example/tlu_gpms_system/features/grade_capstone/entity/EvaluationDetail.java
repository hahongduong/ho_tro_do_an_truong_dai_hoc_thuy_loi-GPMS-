package com.example.tlu_gpms_system.features.grade_capstone.entity;

import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Điểm giảng viên chấm cho từng tiêu chí trên phiếu.
 *
 * - score chấm trên thang 0 - 10, tối đa 1 chữ số thập phân (8.5 hợp lệ, 8.55 bị chặn ở service / DTO).
 * - Không có publicId: API xác định dòng điểm bằng publicId của phiếu và của tiêu chí.
 */
@Table(
    name = "evaluation_detail",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_eval_detail_sheet_criteria", columnNames = {"sheet_id", "criteria_id"})
    },
    indexes = {
        @Index(name = "idx_eval_detail_sheet", columnList = "sheet_id"),
        @Index(name = "idx_eval_detail_criteria", columnList = "criteria_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // Thuộc phiếu chấm nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sheet_id", nullable = false)
    EvaluationSheet evaluationSheet;

    // Tiêu chí được chấm
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "criteria_id", nullable = false)
    EvaluationCriteria criteria;

    // Điểm đánh giá trên thang 10 (0 <= score <= 10, 1 chữ số thập phân)
    @Column(name = "score", nullable = false, precision = 3, scale = 1)
    BigDecimal score;
}
