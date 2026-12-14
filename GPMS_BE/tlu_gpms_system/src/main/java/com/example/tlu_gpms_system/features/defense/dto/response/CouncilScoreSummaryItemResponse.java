package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Một dòng màn "Tổng hợp" của Hội đồng: thông tin sinh viên + bảng điểm bảo vệ (theo quy tắc xem điểm)
 * + trạng thái biên bản và chỉnh sửa báo cáo sau bảo vệ (cột "Chỉnh sửa sau bảo vệ").
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilScoreSummaryItemResponse {

    UUID defenseAssignmentPublicId;
    String studentCode;
    String studentName;
    String className;
    String topicName;
    String supervisorName;

    DefenseMinutesStatus minutesStatus;
    Boolean revisionRequired;
    UUID revisionPublicId;
    // null = không yêu cầu chỉnh sửa (hoặc chưa hoàn tất bảo vệ)
    RevisionStatus revisionStatus;

    DefenseScoreBoardResponse board;
}
