package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorAssignmentWorkspaceResponse {
    UUID semesterPublicId;
    String semesterName;
    String academicYear;
    String term;
    boolean isLocked;
    LocalDateTime lockedAt;
    String lockedByName;
    AssignmentCountsResponse counts;
    List<StudentAssignmentItemResponse> students;
    List<LecturerAssignmentItemResponse> lecturers;
}

