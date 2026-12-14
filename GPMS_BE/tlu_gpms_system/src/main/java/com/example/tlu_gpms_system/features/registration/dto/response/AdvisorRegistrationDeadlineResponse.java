package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorRegistrationDeadlineResponse {

    UUID semesterPublicId;

    String name;

    LocalDateTime startDate;

    LocalDateTime endDate;

    Boolean isActive;

    String status;
}