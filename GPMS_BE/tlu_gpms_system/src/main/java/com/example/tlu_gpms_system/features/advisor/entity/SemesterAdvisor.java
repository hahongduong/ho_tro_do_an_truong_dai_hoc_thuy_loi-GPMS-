package com.example.tlu_gpms_system.features.advisor.entity;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity lưu thông tin phân công Giáo viên Hướng dẫn (GVHD) theo từng học kỳ.
 */
@Table(
    name = "semester_advisor",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_semester_teacher", columnNames = {"semester_id", "teacher_id"})
    },
    indexes = {
        @Index(name = "idx_semester_advisor_semester", columnList = "semester_id"),
        @Index(name = "idx_semester_advisor_teacher", columnList = "teacher_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterAdvisor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Học kỳ áp dụng
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Giảng viên được phân công
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", nullable = false)
    Teacher teacher;

    // Số sinh viên tối đa mỗi GV được hướng dẫn trong kỳ (nếu chưa thiết lập thì bỏ trống null)
    @Column(name = "max_students")
    Integer maxStudents;

    // Trạng thái phân công
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    ActiveStatus status = ActiveStatus.ACTIVE;

    // Người thực hiện cấu hình phân công
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    Account assignedBy;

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
        if (this.status == null) {
            this.status = ActiveStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
