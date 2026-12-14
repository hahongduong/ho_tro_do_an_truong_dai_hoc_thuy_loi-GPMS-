package com.example.tlu_gpms_system.features.advisor.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssignAdvisorsRequest {

    @NotNull(message = "TEACHER_LIST_EMPTY")
    @NotEmpty(message = "TEACHER_LIST_EMPTY")
    List<Long> teacherIds;

    String semesterId;

    Integer maxStudentsPerTeacher;
}
