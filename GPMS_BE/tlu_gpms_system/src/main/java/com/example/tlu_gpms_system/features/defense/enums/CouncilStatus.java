package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CouncilStatus {
    DRAFT("Bản nháp"),
    PUBLISHED("Đã công bố"),
    COMPLETED("Đã hoàn tất"),
    CANCELLED("Đã hủy");

    private final String description;
}
