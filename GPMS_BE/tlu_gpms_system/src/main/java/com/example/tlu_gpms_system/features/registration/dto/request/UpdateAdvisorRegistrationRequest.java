package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UpdateAdvisorRegistrationRequest {

    @NotNull(message = "SEMESTER_PUBLIC_ID_REQUIRED")
    UUID semesterPublicId;

    @NotNull(message = "TEACHER_PUBLIC_ID_REQUIRED")
    UUID teacherPublicId;

    @Size(
            max = 500,
            message = "ADVISOR_TOPIC_NAME_TOO_LONG"
    )
    String topicName;
}