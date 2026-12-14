package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.enums.RevisionReminderType;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Yêu cầu sinh viên chỉnh sửa và nộp lại báo cáo cuối cùng sau bảo vệ (Bước 14 – Pha 3b).
 * - Tạo khi "Hoàn tất bảo vệ" với kết quả Đạt và biên bản có revisionRequired = true (1-1 với defense_assignment).
 * - Không dùng lại thesis_final_report (báo cáo GĐ4 do GVHD duyệt) để tránh lẫn luồng.
 * - Mỗi lần nộp lưu 1 dòng defense_revision_history.
 */
@Table(
    name = "defense_revision",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_revision_defense_assignment", columnNames = {"defense_assignment_id"})
    },
    indexes = {
        @Index(name = "idx_revision_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defense_assignment_id", nullable = false, unique = true)
    DefenseAssignment defenseAssignment;

    // Nội dung Hội đồng yêu cầu sửa (copy từ biên bản lúc tạo)
    @Column(name = "requirement", columnDefinition = "TEXT", nullable = false)
    String requirement;

    // Báo cáo đã chỉnh sửa (bắt buộc khi nộp) – bản mới nhất
    @Column(name = "revised_report_file", length = 500)
    String revisedReportFile;

    @Column(name = "revised_report_file_name", length = 255)
    String revisedReportFileName;

    @Column(name = "revised_report_file_public_id", length = 255)
    String revisedReportFilePublicId;

    // Bản giải trình các điểm đã sửa (tùy chọn) – bản mới nhất
    @Column(name = "explanation_file", length = 500)
    String explanationFile;

    @Column(name = "explanation_file_name", length = 255)
    String explanationFileName;

    @Column(name = "explanation_file_public_id", length = 255)
    String explanationFilePublicId;

    @Column(name = "student_note", columnDefinition = "TEXT")
    String studentNote;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    RevisionStatus status = RevisionStatus.REQUIRED;

    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    Teacher reviewedBy;

    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    @Column(name = "review_note", columnDefinition = "TEXT")
    String reviewNote;

    // Lần nhắc hạn gần nhất đã gửi (D3 / D1), null = chưa nhắc
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "last_reminder_type", length = 10)
    RevisionReminderType lastReminderType;

    // Đã gửi thông báo có hạn nộp cụ thể chưa (false: lúc tạo, kỳ chưa cấu hình mốc HOAN_THIEN_HO_SO_SAU_BAO_VE)
    @Builder.Default
    @Column(name = "deadline_notified", nullable = false)
    Boolean deadlineNotified = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = RevisionStatus.REQUIRED;
        }
        if (this.deadlineNotified == null) {
            this.deadlineNotified = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
