package com.example.tlu_gpms_system.features.score_config.dto.response;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Phiếu chấm điểm kèm cấu trúc Rubric (nhóm tiêu chí -> tiêu chí -> điểm đã chấm).
 * sheetPublicId / status = null khi giảng viên chưa lưu phiếu lần nào.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheetDetailResponse {

    UUID templatePublicId;
    String templateName;
    EvaluationType type;

    UUID sheetPublicId;
    EvaluationSheetStatus status;
    String generalComment;

    // Tổng điểm phiếu chưa làm tròn (null khi đang nháp)
    BigDecimal totalScore;

    // Tổng điểm phiếu làm tròn 1 chữ số (HALF_UP)
    BigDecimal roundedTotalScore;

    LocalDateTime submittedAt;
    LocalDateTime updatedAt;

    // File phiếu chấm tóm tắt Rubric (.docx) đã lưu khi nộp phiếu; null khi chưa nộp
    String sheetFileUrl;
    String sheetFileName;

    List<CriteriaGroupDto> groups;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class CriteriaGroupDto {
        UUID groupPublicId;
        String name;
        Integer displayOrder;
        List<CriteriaDto> criteria;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class CriteriaDto {
        UUID criteriaPublicId;
        String name;
        Integer displayOrder;
        // Trọng số (%)
        BigDecimal weight;
        // Điểm đã chấm (thang 10), null = chưa chấm
        BigDecimal score;
    }
}
