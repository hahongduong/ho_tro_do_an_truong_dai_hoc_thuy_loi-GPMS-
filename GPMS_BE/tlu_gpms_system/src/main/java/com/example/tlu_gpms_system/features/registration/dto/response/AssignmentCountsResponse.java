package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssignmentCountsResponse {
    int received;
    int unassigned;
    int approved;
}

