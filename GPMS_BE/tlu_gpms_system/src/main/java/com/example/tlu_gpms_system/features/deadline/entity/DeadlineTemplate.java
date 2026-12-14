package com.example.tlu_gpms_system.features.deadline.entity;

import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity DeadlineTemplate:
 * Định nghĩa danh mục khuôn mẫu các mốc thời hạn (Deadline) chuẩn của đồ án tốt nghiệp.
 * Mọi mốc đều áp dụng chung cho cả khoa (không thiết lập riêng theo ngành).
 */
@Table(name = "deadline_templates")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Tên mốc thời hạn (VD: "Đăng ký GVHD", "Nộp đề cương", "Chấm phản biện",...)
    @Column(name = "name", nullable = false)
    String name;

    // Mã định danh duy nhất (VD: "DK_GVHD", "NOP_DE_CUONG", "CHAM_PHAN_BIEN",...)
    @Column(name = "code", nullable = false, unique = true)
    String code;

    // Phân loại giai đoạn (GIAO_NHAN, THUC_HIEN, DANH_GIA)
    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false)
    DeadlineStage stage;

    // Thứ tự hiển thị trong giai đoạn
    @Column(name = "order_index", nullable = false)
    Integer orderIndex;

    // Hướng dẫn hoặc mô tả chi tiết của mốc
    @Column(name = "description", columnDefinition = "TEXT")
    String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

