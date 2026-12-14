package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Ca bảo vệ của Hội đồng (BƯỚC 13): nhóm sinh viên bảo vệ theo ca do Chủ tịch / Thư ký tự đặt tên
 * (vd "Ca 1 - Phòng 302"), kèm ngày và khung giờ dùng làm mốc xếp giờ cho từng sinh viên.
 * Giờ bảo vệ thật của từng sinh viên vẫn lưu ở DefenseAssignment.
 */
@Table(
    name = "defense_session",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_defense_session_council_name", columnNames = {"council_id", "name"})
    },
    indexes = {
        @Index(name = "idx_defense_session_council", columnList = "council_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "council_id", nullable = false)
    DefenseCouncil council;

    @Column(name = "name", nullable = false, length = 100)
    String name;

    @Column(name = "session_date", nullable = false)
    LocalDate sessionDate;

    @Column(name = "start_time", nullable = false)
    LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    LocalTime endTime;

    // Chủ tịch / Thư ký "Chốt ca": từ lúc này phiếu chấm Hội đồng của sinh viên trong ca bị khóa (null = chưa chốt)
    @Column(name = "finalized_at")
    LocalDateTime finalizedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "finalized_by")
    Teacher finalizedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    Teacher createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    public boolean isFinalized() {
        return finalizedAt != null;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
