package com.example.tlu_gpms_system.features.deadline.entity;

import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity SemesterDeadline:
 * Lưu trữ giá trị thời gian cụ thể (start_date, end_date) của từng mốc thời hạn theo từng học kỳ.
 * Mỗi (học kỳ, mốc) chỉ có một bản ghi, áp dụng chung cho cả khoa (không thiết lập riêng theo ngành).
 */
@Table(
    name = "semester_deadlines",
    indexes = {
        @Index(name = "idx_semester_deadlines_semester_status", columnList = "semester_id, status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterDeadline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId giao tiếp an toàn qua REST API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Thuộc về học kỳ nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Kế thừa từ template chuẩn nào
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    DeadlineTemplate template;

    // Thời điểm bắt đầu mở mốc cho phép thao tác (để trống/null nếu chưa được thiết lập)
    @Column(name = "start_date")
    LocalDateTime startDate;

    // Hạn chót kết thúc mốc (để trống/null nếu chưa được thiết lập)
    @Column(name = "end_date")
    LocalDateTime endDate;

    // Trạng thái hiện tại của mốc thời hạn
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    DeadlineStatus status = DeadlineStatus.NOT_STARTED;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    /**
     * Đã tới giờ bắt đầu và chưa quá giờ kết thúc. Mốc chưa đặt giờ kết thúc thì mở từ giờ bắt đầu, chưa có hạn cuối.
     * Chưa đặt giờ bắt đầu = mốc chưa được thiết lập nên không mở.
     */
    public boolean isOpenAt(LocalDateTime now) {
        return startDate != null && !now.isBefore(startDate) && !isEndedAt(now);
    }

    /** Đã quá giờ kết thúc (đúng giờ kết thúc vẫn còn hạn). Chưa đặt giờ kết thúc thì chưa bao giờ quá hạn. */
    public boolean isEndedAt(LocalDateTime now) {
        return endDate != null && now.isAfter(endDate);
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
        if (this.status == null) {
            this.status = DeadlineStatus.NOT_STARTED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

