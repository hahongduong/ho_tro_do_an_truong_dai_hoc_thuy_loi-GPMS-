package com.example.tlu_gpms_system.features.report.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


/**
 * Entity bảng "thesis_final_report" Lưu trữ bản nộp báo cáo final cuối cùng mỗi sinh viên
 * Nghiệp vụ: Một sinh viên có thể nộp báo cáo final nhiều lần
 */
@Table(name = "thesis_final_report")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisFinalReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id", nullable = false)
    Teacher supervisor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deadline_id")
    SemesterDeadline deadline;

    // File báo cáo final
    @Column(name = "final_report_file", nullable = false)
    String finalReportFile;

    // Tỷ lệ đạo văn / trùng lặp (%) do GVHD check & ghi nhận
    @Column(name = "plagiarism_rate")
    Double plagiarismRate;

    // File minh chứng kết quả quét đạo văn
    @Column(name = "plagiarism_file")
    String plagiarismFile;

    // File nhận xét / phiếu chấm của GVHD
    @Column(name = "feedback_file_url", length = 500)
    String feedbackFileUrl;

    // Ý kiến nhận xét của GVHD
    @Column(name = "supervisor_feedback", columnDefinition = "TEXT")
    String supervisorFeedback;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    FinalReportStatus status;

    @Column(name = "submitted_at")
    LocalDateTime submittedAt; // Sinh viên nộp báo cáo

    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt; // giáo viên review

    // Lịch sử các lần nộp
    @Builder.Default
    @OneToMany(mappedBy = "finalReport", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    List<ThesisFinalReportHistory> histories = new ArrayList<>();
}
