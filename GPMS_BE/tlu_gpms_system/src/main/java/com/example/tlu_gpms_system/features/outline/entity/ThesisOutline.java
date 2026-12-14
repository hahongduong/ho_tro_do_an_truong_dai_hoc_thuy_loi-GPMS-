package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity bảng "thesis_outline" lưu trữ thông tin đề cương đồ án tốt nghiệp của
 * sinh viên.
 * Quản lý vòng đời đề cương: Giảng viên nhận xét (do TBM phân công, BR-05: khác
 * GVHD),
 * đợt hạn nộp (Deadline), file đề cương phiên bản mới nhất, ý kiến nhận xét và
 * trạng thái phê duyệt.
 */
@Table(name = "thesis_outline", indexes = {
        @Index(name = "idx_outline_topic", columnList = "thesis_topic_id"),
        @Index(name = "idx_outline_commenting_lecture", columnList = "commenting_lecture_id"),
        @Index(name = "idx_outline_deadline", columnList = "deadline_id"),
        @Index(name = "idx_outline_status", columnList = "status")
})
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisOutline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Phiên bản hiện tại của đề cương (bắt đầu từ 1)
    @Builder.Default
    @Column(name = "current_version", nullable = false)
    Integer currentVersion = 1;

    // Đề tài tốt nghiệp chính thức gắn liền với đề cương
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    // Giảng viên nhận xét đề cương (do Trưởng bộ môn phân công, khác GVHD theo BR-05)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commenting_lecture_id")
    Teacher reviewer;

    // Đợt hạn chót nộp đề cương trong học kỳ (trỏ tới bảng semester_deadlines)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deadline_id")
    SemesterDeadline deadline;

    // File tài liệu đề cương
    @Column(name = "outline_file")
    String outlineFile;

    // Tiêu đề đề cương (nếu có, hoặc mặc định kế thừa tên đề tài)
    @Column(name = "title", length = 500)
    String title;


    // Trạng thái phê duyệt đề cương: null khi sinh viên chưa nộp, sau đó là PENDING, REQUEST_CHANGES, APPROVED, REJECTED
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    OutlineStatus status;

    // Ý kiến nhận xét / phản hồi của giáo viên nhận xét
    @Column(name = "review_feedback", columnDefinition = "TEXT")
    String reviewFeedback;

    // Ý kiến nhận xét / phản hồi của giáo viên hướng dẫn
    @Column(name = "advisor_feedback", columnDefinition = "TEXT")
    String advisorFeedback;

    // Thời điểm sinh viên nộp bản hiện tại
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    // Thời điểm hoàn thành đánh giá / nhận xét
    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt;

    // Danh sách lịch sử các lần nộp đề cương
    @Builder.Default
    @OneToMany(mappedBy = "thesisOutline", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    List<ThesisOutlineHistory> histories = new ArrayList<>();

    public Teacher getCommentingLecturer() {
        return this.reviewer;
    }

    public void setCommentingLecturer(Teacher commentingLecturer) {
        this.reviewer = commentingLecturer;
    }

    public Teacher getCommentingLecture() {
        return this.reviewer;
    }

    public void setCommentingLecture(Teacher commentingLecture) {
        this.reviewer = commentingLecture;
    }
}
