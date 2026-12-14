package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DefenseStatus {
    ASSIGNED_TO_COUNCIL("Đã gán vào hội đồng"),
    FAILED_REVIEW("Không đạt phản biện"),
    READY_FOR_DEFENSE("Đủ điều kiện bảo vệ"),
    SCHEDULED("Đã xếp ca bảo vệ"),
    COMPLETED("Đã hoàn tất bảo vệ");

    private final String description;
}
