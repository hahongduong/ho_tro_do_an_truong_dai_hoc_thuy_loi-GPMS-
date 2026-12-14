package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * 1 sinh viên trong Hội đồng kèm 2 suất phản biện (màn Chủ tịch / Thư ký phân công GVPB).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilStudentExaminerResponse {

    UUID defenseAssignmentPublicId;
    UUID thesisTopicPublicId;

    String studentCode;
    String studentName;
    String className;
    String topicName;

    String supervisorName;
    String coSupervisorName;

    // Thành viên Hội đồng là GVHD / đồng GVHD của sinh viên -> FE disable khi chọn GVPB
    List<UUID> ineligibleMemberPublicIds;

    DefenseStatus defenseStatus;
    ThesisStage currentStage;

    // Điểm phản biện = round1(TB 2 phiếu đã nộp); null = chưa đủ 2 phiếu
    BigDecimal examinerScore;
    // true = đạt, false = không đạt, null = chưa có kết quả
    Boolean examinerPassed;

    // Người đăng nhập có được phân công / đổi GVPB cho sinh viên này lúc này không
    boolean canAssignExaminers;

    List<ExaminerSlotResponse> examiners;
}
