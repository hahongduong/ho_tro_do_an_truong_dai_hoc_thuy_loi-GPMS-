package com.example.tlu_gpms_system.features.grade_capstone.entity;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Phiếu chấm điểm của một giảng viên cho một đề tài sinh viên.
 *
 * - Mỗi giảng viên chỉ có 1 phiếu cho 1 đề tài trong cùng 1 loại phiếu.
 * - Số phiếu mỗi loại (ADVISOR 1, EXAMINER 2, COUNCIL 5) do service kiểm tra.
 * - type luôn bằng template.type; vẫn giữ cột type vì nằm trong ràng buộc duy nhất.
 * - totalScore = Σ(score * weight / 100), server tính khi nộp, không làm tròn.
 * - Phiếu SUBMITTED được sửa / nộp lại trong khung chấm của từng loại (feature gọi tới kiểm tra, Inter 3):
 *   EXAMINER: trong mốc GVPB_NOP_BAN_MEM_NHAN_XET;
 *   COUNCIL: trong mốc TO_CHUC_HOI_DONG_BAO_VE, khi bảo vệ chưa COMPLETED;
 *   ADVISOR: trong mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI (chỉ GVHD chính).
 * - validForFinal / deviation: kết quả xét điểm không hợp lệ ở Bước 14, cập nhật qua EvaluationSheetService.
 */
@Table(
    name = "evaluation_sheet",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_eval_sheet_topic_evaluator_type", columnNames = {"thesis_topic_id", "evaluator_id", "type"})
    },
    indexes = {
        @Index(name = "idx_eval_sheet_topic_type", columnList = "thesis_topic_id, type"),
        @Index(name = "idx_eval_sheet_evaluator", columnList = "evaluator_id"),
        @Index(name = "idx_eval_sheet_template", columnList = "template_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Đề tài / sinh viên được đánh giá
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "thesis_topic_id", nullable = false)
    ThesisTopic thesisTopic;

    // Cán bộ chấm điểm (GVHD, GV phản biện, thành viên Hội đồng)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluator_id", nullable = false)
    Teacher evaluator;

    // Biểu mẫu Rubric được áp dụng, lấy từ khóa ngoại rubric cùng loại của học kỳ khi tạo phiếu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    EvaluationTemplate template;

    // Loại phiếu: ADVISOR, EXAMINER, COUNCIL (luôn bằng template.type)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", nullable = false, length = 30)
    EvaluationType type;

    // Nhận xét tổng quát của cán bộ chấm điểm
    @Column(name = "general_comment", columnDefinition = "TEXT")
    String generalComment;

    // Tổng điểm phiếu (thang 10), không làm tròn; null khi đang nháp
    @Column(name = "total_score", precision = 8, scale = 5)
    BigDecimal totalScore;

    // Trạng thái phiếu: DRAFT hoặc SUBMITTED
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    EvaluationSheetStatus status = EvaluationSheetStatus.DRAFT;

    // Thời điểm nộp phiếu chính thức
    @Column(name = "submitted_at")
    LocalDateTime submittedAt;

    // Kết quả xét điểm không hợp lệ (Bước 14 – Pha 1b): true = được tính, false = bị loại, null = chưa xét
    @Column(name = "valid_for_final")
    Boolean validForFinal;

    // Độ lệch so với điểm trung bình dùng để so sánh tại thời điểm xét (không làm tròn khi so sánh)
    @Column(name = "deviation", precision = 8, scale = 5)
    BigDecimal deviation;

    // File phiếu chấm tóm tắt Rubric (.docx) sinh tự động khi nộp phiếu, lưu trên Cloudinary
    @Column(name = "sheet_file_url", length = 500)
    String sheetFileUrl;

    @Column(name = "sheet_file_name", length = 255)
    String sheetFileName;

    @Column(name = "sheet_file_public_id", length = 255)
    String sheetFilePublicId;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = EvaluationSheetStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
