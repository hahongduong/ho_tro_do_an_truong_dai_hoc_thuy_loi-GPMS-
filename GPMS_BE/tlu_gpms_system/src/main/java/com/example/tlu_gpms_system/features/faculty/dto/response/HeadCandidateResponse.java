package com.example.tlu_gpms_system.features.faculty.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class HeadCandidateResponse {
    Long id; // account id
    Long teacherId;
    UUID teacherPublicId;
    String fullName;
    String email;
    String academicRank; // TS., PGS., etc.
    String majorName;
}
