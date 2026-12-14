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
public class AdvisorRegistrationResponse {

    UUID registrationPublicId;
    UUID studentPublicId;
    UUID semesterPublicId;
    UUID teacherPublicId;

    String studentCode;
    String studentName;
    String majorName; // Tên ngành của sinh viên

    String teacherCode;
    String teacherName;
    String topicName;

    String status;
    String statusDescription;

    LocalDateTime submittedAt;
    LocalDateTime processedAt;
}