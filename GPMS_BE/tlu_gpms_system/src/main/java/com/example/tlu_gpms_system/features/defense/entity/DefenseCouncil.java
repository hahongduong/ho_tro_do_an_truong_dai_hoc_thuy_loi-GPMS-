package com.example.tlu_gpms_system.features.defense.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(
    name = "defense_council",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_council_semester_code", columnNames = {"semester_id", "code"})
    },
    indexes = {
        @Index(name = "idx_council_semester", columnList = "semester_id"),
        @Index(name = "idx_council_major", columnList = "major_id"),
        @Index(name = "idx_council_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseCouncil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id", nullable = false)
    Major major;

    @Column(name = "code", nullable = false, length = 50)
    String code;

    @Column(name = "name", nullable = false, length = 255)
    String name;

    @Column(name = "location", length = 255)
    String location;

    @Column(name = "defense_start_time", nullable = false)
    LocalDateTime defenseStartTime;

    @Column(name = "defense_end_time", nullable = false)
    LocalDateTime defenseEndTime;

    @Column(name = "review_start_time")
    LocalDateTime reviewStartTime;

    @Column(name = "review_end_time")
    LocalDateTime reviewEndTime;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    CouncilStatus status = CouncilStatus.DRAFT;

    @Column(name = "description", columnDefinition = "TEXT")
    String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    Account createdBy;

    @Column(name = "published_at")
    LocalDateTime publishedAt;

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
            this.status = CouncilStatus.DRAFT;
        }
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
