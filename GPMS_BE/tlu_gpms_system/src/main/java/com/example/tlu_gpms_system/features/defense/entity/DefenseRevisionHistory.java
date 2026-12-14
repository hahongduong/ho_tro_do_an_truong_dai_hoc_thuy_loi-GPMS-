package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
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
 * Lịch sử mỗi lần sinh viên nộp bản sửa báo cáo sau bảo vệ (giống cách ThesisFinalReportHistory đang làm).
 * status: SUBMITTED lúc nộp, cập nhật thành APPROVED / RETURNED khi người duyệt xử lý lần nộp đó.
 */
@Table(
    name = "defense_revision_history",
    indexes = {
        @Index(name = "idx_revision_history_revision", columnList = "revision_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseRevisionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revision_id", nullable = false)
    DefenseRevision revision;

    @Column(name = "revised_report_file", length = 500, nullable = false)
    String revisedReportFile;

    @Column(name = "revised_report_file_name", length = 255)
    String revisedReportFileName;

    @Column(name = "explanation_file", length = 500)
    String explanationFile;

    @Column(name = "explanation_file_name", length = 255)
    String explanationFileName;

    @Column(name = "student_note", columnDefinition = "TEXT")
    String studentNote;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    RevisionStatus status;

    @Column(name = "submitted_at", nullable = false)
    LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    Teacher reviewedBy;

    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    @Column(name = "review_note", columnDefinition = "TEXT")
    String reviewNote;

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
