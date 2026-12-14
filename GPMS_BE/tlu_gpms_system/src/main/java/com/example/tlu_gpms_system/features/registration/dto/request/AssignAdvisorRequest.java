package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssignAdvisorRequest {
    @NotEmpty(message = "STUDENT_LIST_EMPTY")
    List<UUID> studentPublicIds;

    @NotNull(message = "ADVISOR_NOT_FOUND")
    UUID teacherPublicId;
}

