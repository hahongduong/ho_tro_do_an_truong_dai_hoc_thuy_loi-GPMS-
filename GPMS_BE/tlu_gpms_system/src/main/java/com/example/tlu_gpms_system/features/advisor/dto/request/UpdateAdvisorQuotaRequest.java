package com.example.tlu_gpms_system.features.advisor.dto.request;

import jakarta.validation.constraints.Min;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UpdateAdvisorQuotaRequest {

    @Min(value = 0, message = "AMOUNT_INVALID")
    Integer maxStudents;
}

