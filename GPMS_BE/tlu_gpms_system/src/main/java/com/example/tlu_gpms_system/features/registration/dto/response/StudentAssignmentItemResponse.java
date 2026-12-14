package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentAssignmentItemResponse {
    UUID studentPublicId;
    UUID topicPublicId;
    UUID registrationPublicId; // null nếu chưa có đơn đăng ký
    String registrationStatus; // "TEACHER_APPROVED" | "HOD_APPROVED" | "ASSIGNED_BY_HOD" | "PENDING" |
                               // "REJECTED" | null
    String studentCode;
    String fullName;
    String className;
    String batch;
    String majorName;
    String topicName; // Tên đề tài hoặc tên dự kiến
    String topicDescription;
    String status; // "RECEIVED" | "UNASSIGNED" | "APPROVED"
    AdvisorSimpleResponse supervisor; // GVHD 1 (Chính)
    AdvisorSimpleResponse coSupervisor; // GVHD 2 (Đồng hướng dẫn / Phụ)
    LocalDateTime assignedAt;
}
