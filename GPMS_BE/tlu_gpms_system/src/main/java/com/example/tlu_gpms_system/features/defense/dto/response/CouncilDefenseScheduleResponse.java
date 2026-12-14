package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScheduleBlockedReason;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 13: Màn Lịch bảo vệ của 1 Hội đồng (mọi thành viên Hội đồng được xem; chỉ Chủ tịch / Thư ký được xếp ca).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilDefenseScheduleResponse {

    UUID councilPublicId;
    String code;
    String name;
    String majorName;
    String location;
    CouncilStatus status;

    // Khung lịch tổng thể của Hội đồng
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;

    // Mốc TO_CHUC_HOI_DONG_BAO_VE (null nếu học kỳ chưa cấu hình)
    LocalDateTime deadlineStartAt;
    LocalDateTime deadlineEndAt;

    // Hết mốc GVPB_NOP_NHAN_XET (thời gian phản biện) mới được phân ca; null nếu chưa cấu hình
    LocalDateTime reviewEndAt;

    // Vai trò của giảng viên đang đăng nhập trong Hội đồng
    CouncilMemberRole myRole;
    // Vai trò có permission CREATE_DEFENSE_SLOT, Hội đồng đã công bố và đã cấu hình mốc tổ chức bảo vệ
    boolean canSchedule;
    // Lý do không xếp được ca (null khi canSchedule = true)
    ScheduleBlockedReason scheduleBlockedReason;

    // Ca bảo vệ do Chủ tịch / Thư ký tạo, theo ngày và giờ bắt đầu
    List<DefenseSessionResponse> sessions;

    // Sinh viên chưa xếp ca ở đầu, đã xếp ca ở cuối (theo slotOrder)
    List<DefenseSlotResponse> students;
}
