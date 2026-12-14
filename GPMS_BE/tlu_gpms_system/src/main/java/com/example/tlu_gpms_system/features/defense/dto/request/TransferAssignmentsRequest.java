package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Chuyển nhiều sinh viên đã gán sang Hội đồng khác trong 1 lần (tất cả hoặc không).
 */
public record TransferAssignmentsRequest(
    @NotEmpty(message = "COUNCIL_ASSIGNMENT_LIST_EMPTY")
    List<@NotNull(message = "DEFENSE_ASSIGNMENT_ID_NULL") UUID> assignmentPublicIds
) {}
