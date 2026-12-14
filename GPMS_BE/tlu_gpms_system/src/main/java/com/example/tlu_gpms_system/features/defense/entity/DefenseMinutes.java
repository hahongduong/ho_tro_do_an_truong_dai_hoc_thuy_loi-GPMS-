package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(
    name = "defense_minutes",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_minutes_defense_assignment", columnNames = {"defense_assignment_id"})
    },
    indexes = {
        @Index(name = "idx_minutes_assignment", columnList = "defense_assignment_id"),
        @Index(name = "idx_minutes_secretary", columnList = "secretary_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseMinutes {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defense_assignment_id", nullable = false, unique = true)
    DefenseAssignment defenseAssignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "secretary_id", nullable = false)
    Teacher secretary;

    @Column(name = "presentation_summary", columnDefinition = "TEXT")
    String presentationSummary;

    @Column(name = "qa_content", columnDefinition = "TEXT")
    String qaContent;

    @Column(name = "council_conclusion", columnDefinition = "TEXT")
    String councilConclusion;

    @Column(name = "minutes_file", length = 500)
    String minutesFile;

    // Sinh viên có phải chỉnh sửa và nộp lại báo cáo cuối cùng sau bảo vệ không (bắt buộc chọn khi chốt biên bản)
    @Column(name = "revision_required")
    Boolean revisionRequired;

    // Nội dung Hội đồng yêu cầu chỉnh sửa (bắt buộc khi revisionRequired = true)
    @Column(name = "revision_requirement", columnDefinition = "TEXT")
    String revisionRequirement;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    DefenseMinutesStatus status = DefenseMinutesStatus.DRAFT;

    @Column(name = "finalized_at")
    LocalDateTime finalizedAt;

    @Column(name = "created_at")
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = DefenseMinutesStatus.DRAFT;
        }
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
