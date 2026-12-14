package com.example.tlu_gpms_system.features.defense.dto.response;

import java.util.UUID;

public record EligibleStudentTopicResponse(
    UUID assignmentPublicId,
    UUID thesisTopicPublicId,
    String studentCode,
    String studentName,
    String className,
    String topicName,
    String advisorName,
    String advisorCode,
    boolean isAssigned,
    String councilCode,
    String councilName
) {}
