package com.example.tlu_gpms_system.features.defense.entity;

import org.hibernate.annotations.DynamicUpdate;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Table(
    name = "examiner_assignment",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_examiner_defense_member", columnNames = {"defense_assignment_id", "council_member_id"}),
        @UniqueConstraint(name = "uk_examiner_defense_order", columnNames = {"defense_assignment_id", "examiner_order"})
    },
    indexes = {
        @Index(name = "idx_examiner_assignment", columnList = "defense_assignment_id"),
        @Index(name = "idx_examiner_member", columnList = "council_member_id")
    }
)
@Entity
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defense_assignment_id", nullable = false)
    DefenseAssignment defenseAssignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "council_member_id", nullable = false)
    DefenseCouncilMember councilMember;

    @Column(name = "examiner_order", nullable = false)
    Integer examinerOrder; // 1 hoặc 2

    @Column(name = "review_date")
    LocalDate reviewDate;

    @Column(name = "review_start_time")
    LocalTime reviewStartTime;

    @Column(name = "review_end_time")
    LocalTime reviewEndTime;

    @Column(name = "review_location", length = 255)
    String reviewLocation;

    @Column(name = "review_note", columnDefinition = "TEXT")
    String reviewNote;

    @Column(name = "scheduled_at")
    LocalDateTime scheduledAt;

    // Quyết định đồng ý / không đồng ý cho sinh viên ra Hội đồng (độc lập với phiếu chấm EXAMINER).
    // Cột cho phép null để ddl-auto thêm được vào bảng đã có dữ liệu; null được hiểu là PENDING.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "review_decision", length = 30)
    @Builder.Default
    ExaminerDecision reviewDecision = ExaminerDecision.PENDING;

    @Column(name = "decided_at")
    LocalDateTime decidedAt;

    // 2 câu hỏi phản biện GVPB đặt cho sinh viên
    @Column(name = "question_1", columnDefinition = "TEXT")
    String question1;

    @Column(name = "question_2", columnDefinition = "TEXT")
    String question2;

    // File bản mềm nhận xét phản biện (tùy chọn, lưu trên Cloudinary)
    @Column(name = "review_file_url", length = 500)
    String reviewFileUrl;

    @Column(name = "review_file_name", length = 255)
    String reviewFileName;

    @Column(name = "review_file_public_id", length = 255)
    String reviewFilePublicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by", nullable = false)
    Teacher assignedBy;

    @Column(name = "assigned_at", nullable = false)
    LocalDateTime assignedAt;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.assignedAt == null) {
            this.assignedAt = LocalDateTime.now();
        }
        if (this.reviewDecision == null) {
            this.reviewDecision = ExaminerDecision.PENDING;
        }
    }

    // Quyết định hiện tại (bản ghi cũ có cột null được hiểu là PENDING)
    public ExaminerDecision currentDecision() {
        return reviewDecision != null ? reviewDecision : ExaminerDecision.PENDING;
    }
}
