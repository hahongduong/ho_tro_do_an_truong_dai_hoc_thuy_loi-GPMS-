package com.example.tlu_gpms_system.features.semester.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterConfigRequest {

    @NotNull(message = "SEMESTER_CONFIG_INVALID")
    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 12, message = "SEMESTER_CONFIG_INVALID")
    Integer term1StartMonth;

    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 31, message = "SEMESTER_CONFIG_INVALID")
    Integer term1StartDay;

    @NotNull(message = "SEMESTER_CONFIG_INVALID")
    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 12, message = "SEMESTER_CONFIG_INVALID")
    Integer term1EndMonth;

    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 31, message = "SEMESTER_CONFIG_INVALID")
    Integer term1EndDay;

    @NotNull(message = "SEMESTER_CONFIG_INVALID")
    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 12, message = "SEMESTER_CONFIG_INVALID")
    Integer term2StartMonth;

    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 31, message = "SEMESTER_CONFIG_INVALID")
    Integer term2StartDay;

    @NotNull(message = "SEMESTER_CONFIG_INVALID")
    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 12, message = "SEMESTER_CONFIG_INVALID")
    Integer term2EndMonth;

    @Min(value = 1, message = "SEMESTER_CONFIG_INVALID")
    @Max(value = 31, message = "SEMESTER_CONFIG_INVALID")
    Integer term2EndDay;
}
