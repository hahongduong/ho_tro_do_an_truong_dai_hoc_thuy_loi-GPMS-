package com.example.tlu_gpms_system.features.report.dto.response;

import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Phiếu chấm hướng dẫn (ADVISOR) của GVHD chính cho 1 đề tài.
 * - Màn danh sách: sheet = null, chỉ có sheetStatus / advisorScore.
 * - Màn chi tiết (form chấm): có sheet (Rubric + điểm đã chấm).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorEvaluationResponse {

    UUID topicPublicId;
    String studentCode;
    String studentName;
    String className;
    String topicName;
    ThesisStage currentStage;
    TopicStatus topicStatus;

    // Phiếu theo dõi tiến độ GVHD đã nộp (null = chưa nộp)
    String progressFileUrl;
    LocalDateTime progressSubmittedAt;
    String progressNote;

    EvaluationSheetStatus sheetStatus;
    // Điểm Hướng dẫn đã ghi nhận (round1 tổng phiếu đã nộp)
    BigDecimal advisorScore;

    // Mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI
    LocalDateTime gradingStartAt;
    LocalDateTime gradingEndAt;
    boolean gradingOpen;
    // Đề tài còn ở trạng thái được chấm (đang thực hiện, từ GĐ3 đến trước khi hoàn tất bảo vệ)
    boolean editable;

    EvaluationSheetDetailResponse sheet;
}
