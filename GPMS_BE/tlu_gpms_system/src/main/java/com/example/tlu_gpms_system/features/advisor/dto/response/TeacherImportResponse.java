package com.example.tlu_gpms_system.features.advisor.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherImportResponse {
    int totalRows;
    int successCount;
    int skippedCount;
    int failedCount;

    @Builder.Default
    List<TeacherImportRowResult> errors = new ArrayList<>();
}
