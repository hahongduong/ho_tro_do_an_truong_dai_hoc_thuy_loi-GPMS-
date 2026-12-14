package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DefenseMinutesStatus {
    DRAFT("Bản nháp"),
    FINALIZED("Đã chốt chính thức");

    private final String description;
}
