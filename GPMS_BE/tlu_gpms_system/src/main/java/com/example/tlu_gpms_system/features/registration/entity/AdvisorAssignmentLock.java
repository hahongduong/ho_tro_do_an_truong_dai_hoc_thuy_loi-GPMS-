package com.example.tlu_gpms_system.features.registration.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Trạng thái khóa (chốt) danh sách phân công GVHD theo từng ngành trong học kỳ.
 * Có bản ghi = ngành đã chốt; mở khóa thì xóa bản ghi. Mỗi ngành tối đa 1 bản ghi trong 1 học kỳ.
 */
@Table(
        name = "advisor_assignment_lock",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_assignment_lock_semester_major", columnNames = {"semester_id", "major_id"})
        }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorAssignmentLock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Ngành của sinh viên được chốt danh sách phân công
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id", nullable = false)
    Major major;

    @Column(name = "locked_at", nullable = false)
    LocalDateTime lockedAt;

    // Người bấm chốt danh sách
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "locked_by")
    Account lockedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.lockedAt == null) {
            this.lockedAt = this.createdAt;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
