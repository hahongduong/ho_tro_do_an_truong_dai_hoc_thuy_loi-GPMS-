package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Form chấm phản biện của GVPB: Rubric + điểm đã chấm + quyết định + câu hỏi + file nhận xét.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerEvaluationResponse {

    UUID examinerAssignmentPublicId;
    Integer examinerOrder;

    String councilCode;
    String studentCode;
    String studentName;
    String topicName;
    DefenseStatus defenseStatus;

    ExaminerDecision decision;
    LocalDateTime decidedAt;
    String question1;
    String question2;
    String reviewFileUrl;
    String reviewFileName;

    BigDecimal examinerScore;
    Boolean examinerPassed;

    LocalDateTime gradingStartAt;
    LocalDateTime gradingCloseAt;
    boolean gradingOpen;
    boolean editable;
    // Đang trong buổi bảo vệ: chỉ được sửa điểm và nộp lại phiếu (không đổi quyết định, câu hỏi, file nhận xét)
    boolean defenseEditing;

    EvaluationSheetDetailResponse sheet;
}
