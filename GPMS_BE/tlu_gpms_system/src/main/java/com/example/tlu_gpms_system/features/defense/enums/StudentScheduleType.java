package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Loại lịch trong lịch chung của sinh viên.
 */
@Getter
@RequiredArgsConstructor
public enum StudentScheduleType {
    REVIEW("Phản biện"),
    DEFENSE("Bảo vệ đồ án");

    private final String description;
}
