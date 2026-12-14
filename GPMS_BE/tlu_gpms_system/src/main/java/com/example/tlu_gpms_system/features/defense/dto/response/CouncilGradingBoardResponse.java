package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Màn "Chấm điểm" của Hội đồng (Bước 14 – Pha 1): danh sách sinh viên + trạng thái phiếu của tôi,
 * khung chấm (mốc TO_CHUC_HOI_DONG_BAO_VE) và quyền biên bản của người đang xem.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilGradingBoardResponse {

    UUID councilPublicId;
    String councilCode;
    String councilName;
    String majorName;
    String location;
    CouncilStatus status;
    CouncilMemberRole myRole;
    String myName;

    LocalDateTime gradingStartAt;
    LocalDateTime gradingEndAt;
    boolean gradingOpen;

    // Quyền biên bản theo vai trò trong Hội đồng
    boolean canViewMinutes;
    boolean canEditMinutes;
    // Quyền "Hoàn tất bảo vệ" và xem bảng điểm đầy đủ
    boolean canCompleteDefense;
    boolean canViewAllScores;

    // Quyền "Chốt ca" (cùng quyền Hoàn tất bảo vệ: Chủ tịch / Thư ký)
    boolean canFinalizeSession;

    // Các ca bảo vệ của Hội đồng (ngày, giờ, trạng thái chốt) để màn Chấm điểm chia theo ca
    List<DefenseSessionResponse> sessions;

    List<CouncilGradingItemResponse> students;
}
