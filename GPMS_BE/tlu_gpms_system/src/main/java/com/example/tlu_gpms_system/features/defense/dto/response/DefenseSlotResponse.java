package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 1 sinh viên trong màn Lịch bảo vệ của Hội đồng (kèm thông tin ca bảo vệ nếu đã xếp).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseSlotResponse {

    UUID defenseAssignmentPublicId;
    UUID thesisTopicPublicId;
    String studentCode;
    String studentName;
    String className;
    String topicName;
    String supervisorName;
    String coSupervisorName;

    DefenseStatus defenseStatus;
    ThesisStage currentStage;
    BigDecimal examinerScore;

    // Thông tin ca bảo vệ (null khi chưa xếp)
    Integer slotOrder;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    String room;
    // Ca bảo vệ chứa sinh viên (null khi chưa thuộc ca nào)
    UUID sessionPublicId;
    LocalDateTime scheduledAt;
    String scheduledByName;

    // Người đang đăng nhập được xếp / sửa ca cho sinh viên này
    boolean canSchedule;
    // Người đang đăng nhập được gỡ ca của sinh viên này
    boolean canUnschedule;
    // Được đưa vào ca khi "Tạo ca bảo vệ": chưa gắn ca; đã có giờ thì giờ cũ sẽ bị ghi đè
    boolean canAutoAssign;
}
