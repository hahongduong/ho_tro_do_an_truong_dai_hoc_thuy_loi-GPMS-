package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Form chấm phiếu Hội đồng (COUNCIL) của thành viên đang đăng nhập cho 1 sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilEvaluationResponse {

    UUID defenseAssignmentPublicId;
    UUID councilPublicId;
    String councilCode;
    CouncilMemberRole myRole;

    String studentCode;
    String studentName;
    String topicName;
    DefenseStatus defenseStatus;
    Integer slotOrder;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    String room;

    // Mốc TO_CHUC_HOI_DONG_BAO_VE
    LocalDateTime gradingStartAt;
    LocalDateTime gradingEndAt;
    boolean gradingOpen;
    // Trạng thái sinh viên còn cho chấm / sửa phiếu (chưa hoàn tất bảo vệ)
    boolean editable;

    EvaluationSheetDetailResponse sheet;
}
