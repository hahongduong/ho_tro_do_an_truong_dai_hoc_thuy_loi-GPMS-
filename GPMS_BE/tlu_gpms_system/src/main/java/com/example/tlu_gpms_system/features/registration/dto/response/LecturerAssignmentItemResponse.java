package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class LecturerAssignmentItemResponse {
    UUID teacherPublicId;
    String teacherCode;
    String fullName;
    String title;
    String email;
    String department;
    String organization;
    Long majorId;
    UUID majorPublicId;
    String majorCode;
    String majorName;
    String category; // "INTERNAL", "DEPT_EXT", "UNIV_EXT"
    String categoryLabel; // "Trong bộ môn", "Ngoài bộ môn", "Ngoài trường"
    int quota; // maxStudents
    int assignedCount; // Số SV đang nhận
    boolean isFull; // assignedCount >= quota
}

