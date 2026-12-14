package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record DefenseCouncilResponse(
    UUID publicId,
    String code,
    String name,
    String majorCode,
    String majorName,
    String location,
    LocalDateTime defenseStartTime,
    LocalDateTime defenseEndTime,
    CouncilStatus status,
    int studentCount,
    int memberCount,
    List<MemberDetailDto> members
) {
    public record MemberDetailDto(
        UUID memberPublicId,
        Long teacherId,
        String teacherCode,
        String fullName,
        String academicTitle,
        String departmentName,
        CouncilMemberRole role
    ) {}
}
