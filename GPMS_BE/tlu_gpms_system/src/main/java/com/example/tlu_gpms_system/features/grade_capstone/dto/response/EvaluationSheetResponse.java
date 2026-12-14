package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Chi tiết phiếu chấm (C3), cũng là kết quả của mở phiếu (C2) và nộp phiếu (C5).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheetResponse {
    UUID sheetPublicId;
    EvaluationSheetStatus status;

    GradingTopicInfoResponse topic;
    GradingStudentInfoResponse student;
    GradingEvaluatorInfoResponse evaluator;
    GradingTemplateInfoResponse template;
    List<EvaluationSheetGroupResponse> groups;

    String generalComment;
    Integer gradedCount;
    Integer totalCriteria;

    // Chỉ có khi phiếu đã nộp: tổng phiếu (không làm tròn) và điểm hướng dẫn (làm tròn 1 chữ số)
    BigDecimal totalScore;
    BigDecimal advisorScore;
    // Ngưỡng đạt: điểm hướng dẫn dưới mức này thì sinh viên trượt, không được phản biện (FE dùng để cảnh báo)
    BigDecimal passScore;
    LocalDateTime submittedAt;
    // Thời điểm lưu gần nhất (chưa sửa lần nào thì là lúc tạo phiếu)
    LocalDateTime updatedAt;

    // Mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ (chung cả khoa); null khi học kỳ chưa có mốc hoặc mốc chưa có endDate
    GradingDeadlineResponse deadline;
    Boolean canEdit;
    GradingReadonlyReason readonlyReason;
}
