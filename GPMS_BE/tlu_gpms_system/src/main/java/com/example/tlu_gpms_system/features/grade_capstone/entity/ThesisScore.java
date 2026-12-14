package com.example.tlu_gpms_system.features.grade_capstone.entity;

import org.hibernate.annotations.DynamicUpdate;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Điểm tổng hợp của đề tài (1-1 với thesis_topic), cập nhật mỗi khi có phiếu chấm được nộp.
 *
 * - advisorScore  = round1(tổng phiếu GVHD)
 * - examinerScore = round1(trung bình 2 phiếu phản biện), chỉ có khi đủ 2 phiếu
 * - councilScore  = round1(trung bình các phiếu hội đồng đã nộp), chỉ có khi đủ 5 phiếu
 * - finalScore    = điểm Tổng kết theo QĐ1305 (TB mọi điểm cá nhân hợp lệ), do phần bảo vệ tính và ghi;
 *                   null = "chưa có điểm"
 * Làm tròn kiểu HALF_UP.
 */
@Table(name = "thesis_score")
@Entity
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài được tổng hợp điểm
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    // Điểm Hướng dẫn (đã làm tròn 1 chữ số)
    @Column(name = "advisor_score", precision = 3, scale = 1)
    BigDecimal advisorScore;

    // Điểm Phản biện (đã làm tròn 1 chữ số)
    @Column(name = "examiner_score", precision = 3, scale = 1)
    BigDecimal examinerScore;

    // true nếu Điểm Phản biện >= ScoreConstants.PASS_SCORE (5.5); null khi chưa đủ 2 phiếu
    @Column(name = "examiner_passed")
    Boolean examinerPassed;

    // Điểm Hội đồng (đã làm tròn 1 chữ số)
    @Column(name = "council_score", precision = 3, scale = 1)
    BigDecimal councilScore;

    // Điểm Tổng kết ĐATN (đã làm tròn 1 chữ số); null = chưa có điểm
    @Column(name = "final_score", precision = 3, scale = 1)
    BigDecimal finalScore;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
