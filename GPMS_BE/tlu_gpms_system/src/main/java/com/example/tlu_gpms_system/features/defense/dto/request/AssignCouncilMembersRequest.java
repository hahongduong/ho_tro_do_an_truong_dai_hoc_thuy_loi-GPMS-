package com.example.tlu_gpms_system.features.defense.dto.request;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssignCouncilMembersRequest(
    @NotEmpty(message = "COUNCIL_MEMBERS_EMPTY")
    @Size(max = 5, message = "COUNCIL_MEMBERS_SIZE_EXCEEDED")
    List<@NotNull(message = "COUNCIL_MEMBER_NULL") @Valid MemberSlotDto> members
) {
    public record MemberSlotDto(
        @NotNull(message = "COUNCIL_MEMBER_TEACHER_NULL")
        Long teacherId,

        @NotNull(message = "COUNCIL_MEMBER_ROLE_NULL")
        CouncilMemberRole role
    ) {}
}
