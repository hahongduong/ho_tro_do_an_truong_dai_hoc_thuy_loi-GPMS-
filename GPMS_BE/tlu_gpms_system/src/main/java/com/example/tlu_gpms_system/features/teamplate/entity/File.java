package com.example.tlu_gpms_system.features.teamplate.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "file" dùng chung toàn hệ thống để lưu trữ thông tin và URL của các tài liệu
 * (Đề cương, báo cáo tuần, báo cáo toàn văn, slide bảo vệ, phiếu đánh giá, tài liệu mẫu...).
 */
@Table(
    name = "file",
    indexes = {
        @Index(name = "idx_file_uploaded_by", columnList = "uploaded_by"),
        @Index(name = "idx_file_type", columnList = "file_type")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class File {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Tên file gốc khi tải lên (ví dụ: "De_cuong_tot_nghiep_K62.pdf")
    @Column(name = "file_name", nullable = false)
    String fileName;

    // Đường dẫn / URL truy cập file (Cloudinary secure_url, AWS S3 hoặc server storage path)
    @Column(name = "file_url", nullable = false, length = 1000)
    String fileUrl;

    // Định danh file trên Cloudinary (nếu sử dụng Cloudinary để quản lý xóa / cập nhật)
    @Column(name = "public_value")
    String publicValue;

    // Kích thước tệp (bytes)
    @Column(name = "file_size")
    Long fileSize;

    // Phân loại tệp tài liệu dùng chung: OUTLINE, PROGRESS_REPORT, FINAL_REPORT, DEFENSE_PRESENTATION...
    @Enumerated(EnumType.STRING)
    @Column(name = "file_type")
    FileType fileType;

    // Tài khoản người tải lên tệp
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by")
    Account uploadedBy;

    @Column(name = "created_at", updatable = false)
    LocalDateTime createdAt;

    // Ngày cập nhật gần nhất (đổi tên, đổi loại hoặc thay file mới)
    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // Helper methods phục vụ truy cập nhanh trường url
    public String getUrl() {
        return this.fileUrl;
    }

    public void setUrl(String url) {
        this.fileUrl = url;
    }
}

