package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Nhận xét phản biện của 1 sinh viên (Chủ tịch / Thư ký Hội đồng xem): thông tin sinh viên + nhận xét của từng GVPB.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerReviewViewResponse {

    UUID defenseAssignmentPublicId;
    String studentCode;
    String studentName;
    String topicName;
    List<ExaminerReviewItem> reviews;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class ExaminerReviewItem {
        Integer examinerOrder;
        String teacherCode;
        String fullName;
        String academicTitle;
        ExaminerDecision decision;
        LocalDateTime decidedAt;
        String question1;
        String question2;
        String reviewFileUrl;
        String reviewFileName;
        EvaluationSheetStatus sheetStatus;
        // Chỉ có khi GVPB đã NỘP phiếu (không lộ bản nháp)
        EvaluationSheetDetailResponse sheet;
    }
}
