package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "topic_title_history" lưu trữ lịch sử đổi tên đề tài tốt nghiệp (ThesisTopic).
 * Ghi nhận các thông tin: tên cũ, tên mới (tiếng Việt & tiếng Anh), lý do thay đổi,
 * người đề xuất, người phê duyệt, quyết định và trạng thái phê duyệt.
 */
@Table(
        name = "topic_title_history",
        indexes = {
                @Index(name = "idx_topic_history_topic", columnList = "thesis_topic_id"),
                @Index(name = "idx_topic_history_status", columnList = "status")
        }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TopicTitleHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài tốt nghiệp được yêu cầu đổi tên
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false)
    ThesisTopic thesisTopic;

    // Tên đề tài cũ trước khi xin đổi, null khi chốt tên lần đầu mà đề tài chưa có tên
    @Column(name = "old_name", length = 500)
    String oldName;

    // Tên đề tài mới sinh viên đề xuất đổi sang
    @Column(name = "new_name", nullable = false, length = 500)
    String newName;

    // Thời điểm sinh viên gửi yêu cầu
    @Column(name = "requested_at", nullable = false)
    LocalDateTime requestedAt;

    // Trạng thái phê duyệt: PENDING (Chờ duyệt), APPROVED (Đồng ý), REJECTED (Từ chối)
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    TopicTitleChangeStatus status = TopicTitleChangeStatus.PENDING;

    // Giảng viên hướng dẫn người duyệt yêu cầu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    Teacher reviewer;

    // Thời điểm GVHD duyệt hoặc từ chối
    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    @PrePersist
    protected void onCreate() {
        if (this.requestedAt == null) {
            this.requestedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = TopicTitleChangeStatus.PENDING;
        }
    }
}
