package com.example.tlu_gpms_system.features.defense.dto.response;

import java.util.List;

public record CouncilOverviewResponse(
    List<DefenseCouncilResponse> councils,
    long incompleteCouncilCount,
    long waitingStudentCount
) {}
