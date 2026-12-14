package com.example.tlu_gpms_system.features.outline.entity;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "thesis_outline_history" lưu trữ lịch sử các lần nộp đề cương
 * Nghiệp vụ: Sinh viên có thể nộp đề cương nhiều lần nếu còn hạn,
 * lưu lại file của từng lần nộp và ý kiến nhận xét của GV ở từng lần nộp.
 */
@Table(name = "thesis_outline_history", indexes = {
        @Index(name = "idx_outline_history_outline", columnList = "thesis_outline_id")
})
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisOutlineHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Liên kết tới bản ghi đề cương chính
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_outline_id", nullable = false)
    ThesisOutline thesisOutline;

    // File tài liệu nộp tại phiên bản này
    @Column(name = "outline_history_file", nullable = false)
    String outlineHistoryFile;

    //
    // Ghi chú của sinh viên khi nộp lần này
    @Column(name = "submission_note", columnDefinition = "TEXT")
    String submissionNote;

    // Thời điểm sinh viên nộp lần này
    @Column(name = "submitted_at", nullable = false)
    LocalDateTime submittedAt;

    // Trạng thái của lần nộp này: PENDING, REQUEST_CHANGES, APPROVED
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    OutlineStatus status ;

    // Thông tin người tạo
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    Teacher reviewer;

    // Ý kiến nhận xét của GV ở lần nộp này
    @Column(name = "review_feedback", columnDefinition = "TEXT")
    String reviewFeedback;

    // Ý kiến nhận xét/góp ý của GVHD ở lần nộp này
    @Column(name = "advisor_feedback", columnDefinition = "TEXT")
    String advisorFeedback;

    // Thời điểm GV nhận xét lần nộp này
    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;
}
