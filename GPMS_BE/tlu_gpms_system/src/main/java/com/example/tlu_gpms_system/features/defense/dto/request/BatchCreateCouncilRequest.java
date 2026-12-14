package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record BatchCreateCouncilRequest(
    @NotNull(message = "SEMESTER_REQUIRED")
    Object semesterId,

    @NotNull(message = "MAJOR_ID_NULL")
    Object majorId,

    @NotNull(message = "COUNCIL_QUANTITY_NULL")
    @Min(value = 1, message = "COUNCIL_QUANTITY_MIN")
    Integer quantity,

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
