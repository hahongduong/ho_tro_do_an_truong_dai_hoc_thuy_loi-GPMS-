package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherAdvisorRegistrationListResponse {

    List<AdvisorRegistrationResponse> registrations;
    long pendingCount;
    long approvedCount;
    long rejectedCount;
    long totalCount;
}
