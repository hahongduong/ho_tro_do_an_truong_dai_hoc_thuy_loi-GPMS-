package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.grade_capstone.enums.SheetDisplayStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một dòng đề tài trên màn danh sách chấm điểm hướng dẫn (C1).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorGradeTopicResponse {
    UUID topicPublicId;
    String topicName;
    String studentCode;
    String studentName;
    String className;
    String topicStatus;
    String currentStage;

    // null khi chưa có phiếu
    UUID sheetPublicId;
    SheetDisplayStatus sheetStatus;

    Integer gradedCount;
    // Số tiêu chí của rubric trên phiếu (đã có phiếu) hoặc rubric hướng dẫn của học kỳ; null nếu học kỳ chưa có rubric
    Integer totalCriteria;

    // Chỉ có khi phiếu đã nộp
    BigDecimal advisorScore;

    // Thời điểm khóa chấm = endDate mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ (chung cả khoa); null nếu học kỳ chưa có mốc
    LocalDateTime lockAt;

    Boolean canGrade;
    GradingReadonlyReason readonlyReason;
}
