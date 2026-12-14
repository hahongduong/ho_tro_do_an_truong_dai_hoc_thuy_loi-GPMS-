package com.example.tlu_gpms_system.features.outline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * DTO trả về thông tin sinh viên/đề tài và trạng thái phân công GVHD, GVNX.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentAssignmentResponseDTO {

    Long studentId;

    UUID studentPublicId;

    String studentCode;

    String studentName;

    String className;

    String majorName;

    Long topicId;

    UUID topicPublicId;

    String topicTitle;

    // Trạng thái đề tài (IN_PROGRESS, COMPLETED, ...)
    String topicStatus;

    // Giai đoạn hiện tại của đề tài (STAGE_1_..., STAGE_2_TOPIC_CONFIRMED, ...)
    String currentStage;

    Long supervisorId;

    UUID supervisorPublicId;

    String supervisorName;

    Long coSupervisorId;

    UUID coSupervisorPublicId;

    String coSupervisorName;

    Long commentingLecturerId;

    UUID commentingLecturerPublicId;

    String commentingLecturerName;

    Boolean isSupervisorConflict;
}

