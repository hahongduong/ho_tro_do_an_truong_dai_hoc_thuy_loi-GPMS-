package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(
    name = "defense_assignment",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_defense_assignment_topic", columnNames = {"thesis_topic_id"}),
        // Chặn trùng số thứ tự ca trong cùng Hội đồng (nhiều dòng slot_order NULL vẫn hợp lệ)
        @UniqueConstraint(name = "uk_defense_assignment_council_slot", columnNames = {"council_id", "slot_order"})
    },
    indexes = {
        @Index(name = "idx_assignment_council", columnList = "council_id"),
        @Index(name = "idx_assignment_topic", columnList = "thesis_topic_id"),
        @Index(name = "idx_assignment_status", columnList = "defense_status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "council_id", nullable = false)
    DefenseCouncil council;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "defense_status", nullable = false, length = 50)
    @Builder.Default
    DefenseStatus defenseStatus = DefenseStatus.ASSIGNED_TO_COUNCIL;

    @Column(name = "slot_order")
    Integer slotOrder;

    @Column(name = "defense_start_time")
    LocalDateTime defenseStartTime;

    @Column(name = "defense_end_time")
    LocalDateTime defenseEndTime;

    @Column(name = "room")
    String room;

    // Ca bảo vệ (nhóm theo tên tùy chỉnh) chứa sinh viên; null khi chưa xếp ca hoặc ca xếp trước khi có tính năng này
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defense_session_id")
    DefenseSession defenseSession;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by", nullable = false)
    Account assignedBy;

    @Column(name = "assigned_at", nullable = false)
    LocalDateTime assignedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scheduled_by")
    com.example.tlu_gpms_system.features.account.entity.Teacher scheduledBy;

    @Column(name = "scheduled_at")
    LocalDateTime scheduledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "completed_by")
    com.example.tlu_gpms_system.features.account.entity.Teacher completedBy;

    @Column(name = "completed_at")
    LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.defenseStatus == null) {
            this.defenseStatus = DefenseStatus.ASSIGNED_TO_COUNCIL;
        }
        if (this.assignedAt == null) {
            this.assignedAt = LocalDateTime.now();
        }
    }
}
