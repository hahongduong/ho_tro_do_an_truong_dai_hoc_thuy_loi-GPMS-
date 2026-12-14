package com.example.tlu_gpms_system.features.registration.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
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
    // Lombok sinh getter isLocked() → Jackson mặc định đặt tên JSON là "locked", FE đọc "isLocked"
    // nên luôn thấy chưa khóa. Ghi rõ tên JSON để khớp FE.
    @JsonProperty("isLocked")
    boolean isLocked;
    LocalDateTime lockedAt;
    String lockedByName;
    AssignmentCountsResponse counts;
    List<StudentAssignmentItemResponse> students;
    List<LecturerAssignmentItemResponse> lecturers;
}

