package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChangeSupervisorRequest {
    @NotNull(message = "ADVISOR_NOT_FOUND")
    UUID newTeacherPublicId;
}

