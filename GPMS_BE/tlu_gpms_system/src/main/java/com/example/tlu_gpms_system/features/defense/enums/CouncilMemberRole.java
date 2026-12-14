package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CouncilMemberRole {
    CHAIRPERSON("Chủ tịch"),
    SECRETARY("Thư ký"),
    COUNCIL_MEMBER("Ủy viên");

    private final String description;
}
