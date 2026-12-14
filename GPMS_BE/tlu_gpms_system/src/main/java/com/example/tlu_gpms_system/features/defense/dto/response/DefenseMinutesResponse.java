package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Biên bản bảo vệ của 1 sinh viên. minutesPublicId = null: Thư ký chưa lưu biên bản.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseMinutesResponse {

    UUID defenseAssignmentPublicId;
    String councilCode;
    String studentCode;
    String studentName;
    String topicName;
    DefenseStatus defenseStatus;

    // Thông tin in biên bản theo mẫu ĐH Thủy Lợi
    String councilName;
    String councilLocation;
    String className;
    String supervisorName;
    String supervisorEmail;
    Integer slotOrder;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    String room;

    UUID minutesPublicId;
    String secretaryName;
    String presentationSummary;
    String qaContent;
    String councilConclusion;
    Boolean revisionRequired;
    String revisionRequirement;
    DefenseMinutesStatus status;
    LocalDateTime finalizedAt;
    LocalDateTime updatedAt;

    // Người đang xem được lưu nháp / chốt biên bản không
    boolean editable;

    // Người đang xem được mở lại biên bản đã chốt không (trước khi Hoàn tất bảo vệ)
    boolean reopenable;

    // Câu hỏi của các GVPB đã nộp phiếu (sắp theo thứ tự PB), dùng điền sẵn phần câu hỏi của biên bản
    List<ExaminerQuestion> examinerQuestions;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class ExaminerQuestion {
        Integer examinerOrder;
        String examinerName;
        String question1;
        String question2;
    }
}
