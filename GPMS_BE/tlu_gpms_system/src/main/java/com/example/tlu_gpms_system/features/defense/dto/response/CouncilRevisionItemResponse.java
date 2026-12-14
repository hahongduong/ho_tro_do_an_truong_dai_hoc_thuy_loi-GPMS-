package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một dòng màn kết quả bảo vệ của Hội đồng / TBM, gồm cột "Chỉnh sửa sau bảo vệ".
 * revisionStatus = null: Không yêu cầu chỉnh sửa (hoặc chưa hoàn tất bảo vệ).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilRevisionItemResponse {

    UUID defenseAssignmentPublicId;
    String studentCode;
    String studentName;
    String topicName;
    DefenseStatus defenseStatus;
    BigDecimal councilScore;
    BigDecimal finalScore;

    DefenseMinutesStatus minutesStatus;
    Boolean revisionRequired;

    UUID revisionPublicId;
    RevisionStatus revisionStatus;
    LocalDateTime submittedAt;
    boolean canReview;
}
