package com.example.tlu_gpms_system.features.score_config.entity;

import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Nhóm tiêu chí của biểu mẫu Rubric (VD: "Chuyên cần, ý thức và thái độ").
 * Tổng trọng số của nhóm được tính ra từ các tiêu chí con, không lưu.
 */
@Table(
    name = "evaluation_criteria_group",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_eval_group_template_order", columnNames = {"template_id", "display_order"})
    },
    indexes = {
        @Index(name = "idx_eval_group_template", columnList = "template_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteriaGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Thuộc biểu mẫu nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    EvaluationTemplate template;

    // Thứ tự nhóm trong biểu mẫu (1, 2, 3, 4...)
    @Column(name = "display_order", nullable = false)
    Integer displayOrder;

    // Tên nhóm tiêu chí
    @Column(name = "name", nullable = false)
    String name;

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
