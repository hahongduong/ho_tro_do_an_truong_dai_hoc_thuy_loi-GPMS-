package com.example.tlu_gpms_system.features.report.entity;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity bảng "thesis_final_report_history" Lưu trữ lịch sử nộp báo cáo final mỗi sinh viên
 * Nghiệp vụ: Một sinh viên có thể nộp báo cáo final nhiều lần
 */

@Table(name = "thesis_final_report_history")
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisFinalReportHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "final_report_id", nullable = false)
    ThesisFinalReport finalReport;

    // Báo cáo final cũ theo các lần nộp
    @Column(name = "final_history_file", nullable = false)
    String finalHistoryFile;

    // Tỷ lệ đạo văn
    @Column(name = "plagiarism_rate")
    Double plagiarismRate;

    // Link file check trùng
    @Column(name = "plagiarism_history_file")
    String plagiarismHistoryFile;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    FinalReportStatus status;

    // Ý kiến nhận xét của GVHD
    @Column(name = "supervisor_feedback", columnDefinition = "TEXT")
    String supervisorFeedback;

    @Column(name = "submitted_at")
    LocalDateTime submittedAt; // Sinh viên nộp báo cáo

    @Column(name = "reviewed_at")
    LocalDateTime reviewedAt; // giáo viên review
}