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
public class AdvisorSimpleResponse {
    UUID teacherPublicId;
    String teacherCode;
    String fullName;
    String title;
    String email;
    String phone;
    String department;
    String organization;
    String category; // "INTERNAL", "DEPT_EXT", "UNIV_EXT"
    String categoryLabel; // "Trong bộ môn", "Ngoài bộ môn", "Ngoài trường"
}

