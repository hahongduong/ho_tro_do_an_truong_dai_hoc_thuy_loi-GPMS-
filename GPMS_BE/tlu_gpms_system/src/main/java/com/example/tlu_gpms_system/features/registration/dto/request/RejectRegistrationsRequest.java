package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotEmpty;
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
public class RejectRegistrationsRequest {
    @NotEmpty(message = "REGISTRATION_LIST_EMPTY")
    List<UUID> registrationPublicIds;
}

