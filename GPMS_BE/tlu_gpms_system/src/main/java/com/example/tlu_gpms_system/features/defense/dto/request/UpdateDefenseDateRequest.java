package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Sửa ngày bảo vệ chung cho tất cả hội đồng của ngành trong học kỳ.
 */
public record UpdateDefenseDateRequest(
    @NotNull(message = "SEMESTER_REQUIRED")
    Object semesterId,

    @NotNull(message = "MAJOR_ID_NULL")
    Object majorId,

    @NotNull(message = "COUNCIL_DEFENSE_START_NULL")
    LocalDateTime defenseStartTime,

    @NotNull(message = "COUNCIL_DEFENSE_END_NULL")
    LocalDateTime defenseEndTime
) {
    public String getSemesterIdStr() {
        return semesterId != null ? semesterId.toString() : null;
    }

    public String getMajorIdStr() {
        return majorId != null ? majorId.toString() : null;
    }
}
