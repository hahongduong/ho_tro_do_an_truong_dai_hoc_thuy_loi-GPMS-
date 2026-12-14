package com.example.tlu_gpms_system.features.defense.dto.response;

import java.util.List;
import java.util.UUID;

public record TeacherCandidateResponse(
    Long teacherId,
    UUID teacherPublicId,
    String teacherCode,
    String fullName,
    String email,
    String phone,
    String academicTitle,
    String organization,
    String majorName,
    String scope,
    Boolean accountStatus,
    boolean isAssigned,
    List<String> assignedCouncilCodes
) {}
