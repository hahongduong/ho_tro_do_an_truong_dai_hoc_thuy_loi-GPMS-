package com.example.tlu_gpms_system.features.report.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;



/**
 * Entity bảng "thesis_progress_report" lưu trữ phiếu theo dõi tiến độ của giáo viên với mỗi sinh viên
 * mình quản lý
 * Nghiệp vụ: GVHD nộp hiếu theo dõi tiến độ - 1 SV / 1 File
 * Note: hệ thống chỉ tiếp nhận gvhd nộp file report đánh giá,
 * không cho phép thao tác điền thông tin đánh giá trên hệ thống
 */
@Table(name = "thesis_progress_report")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisProgressReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Mỗi đề tài chỉ có DUY NHẤT 1 phiếu theo dõi tiến độ (1 SV / 1 file)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false, unique = true)
    ThesisTopic thesisTopic;

    // Thông tin gvhd đánh giá
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id", nullable = false)
    Teacher supervisor;

    // File phiếu theo dõi tiến độ do GVHD tải lên
    @Column(name = "progress_file", nullable = false)
    String progressFile;

    // Nhận xét tổng kết tiến độ của GVHD
    @Column(name = "supervisor_note", columnDefinition = "TEXT")
    String supervisorNote;

    // Thời điểm GVHD nộp phiếu
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;
}
