package com.example.tlu_gpms_system.features.semester.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterConfigResponse {

    Integer term1StartMonth;
    Integer term1StartDay;
    Integer term1EndMonth;
    Integer term1EndDay;

    Integer term2StartMonth;
    Integer term2StartDay;
    Integer term2EndMonth;
    Integer term2EndDay;

    String term1Description;
    String term2Description;
}
