package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record UpdateCouncilRequest(
    @Size(max = 255, message = "COUNCIL_LOCATION_TOO_LONG")
    String location,
    LocalDateTime defenseStartTime,
    LocalDateTime defenseEndTime
) {}
