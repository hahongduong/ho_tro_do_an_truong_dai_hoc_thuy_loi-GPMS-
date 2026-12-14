package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ToggleLockAssignmentRequest {
    @NotNull
    Boolean isLocked;
}

