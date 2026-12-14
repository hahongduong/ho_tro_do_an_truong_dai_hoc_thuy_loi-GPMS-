package com.example.tlu_gpms_system.features.advisor.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherImportRowResult {
    int rowNumber;
    String email;
    String reason;
}
