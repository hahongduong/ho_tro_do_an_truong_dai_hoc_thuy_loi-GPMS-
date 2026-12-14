package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * 1 suất phản biện (GVPB 1 hoặc GVPB 2) của sinh viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerSlotResponse {

    UUID examinerAssignmentPublicId;
    Integer examinerOrder;

    UUID councilMemberPublicId;
    String teacherCode;
    String fullName;
    String academicTitle;
    CouncilMemberRole councilRole;

    ExaminerDecision decision;
    LocalDateTime decidedAt;

    // Trạng thái phiếu EXAMINER (null = chưa lưu phiếu)
    EvaluationSheetStatus sheetStatus;
    // Điểm phiếu đã nộp, làm tròn 1 chữ số (null nếu chưa nộp)
    BigDecimal sheetScore;

    LocalDate reviewDate;
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewStartTime;
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewEndTime;
    String reviewLocation;
    String reviewNote;
    LocalDateTime scheduledAt;

    String reviewFileUrl;
    String reviewFileName;

    // true = người xem chưa được thấy quyết định / điểm / file của GVPB này (các trường đó để null)
    boolean restricted;
}
