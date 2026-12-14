package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record AssignStudentsRequest(
    @NotEmpty(message = "COUNCIL_TOPIC_LIST_EMPTY")
    List<@NotNull(message = "COUNCIL_TOPIC_NULL") UUID> thesisTopicPublicIds
) {}
