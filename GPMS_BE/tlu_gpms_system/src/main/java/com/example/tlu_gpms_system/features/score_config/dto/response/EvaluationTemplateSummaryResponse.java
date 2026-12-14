package com.example.tlu_gpms_system.features.score_config.dto.response;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

// Một dòng trong danh sách rubric (A1)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateSummaryResponse {

    UUID publicId;
    String name;
    EvaluationType type;

    // "Từ kỳ" (null = Nháp) và "Đến kỳ" (null = chưa xác định)
    TemplateSemesterResponse fromSemester;
    TemplateSemesterResponse toSemester;

    TemplateDisplayStatus displayStatus;
    String displayStatusName;

    BigDecimal totalWeight;
    Integer criteriaCount;

    // Tổng trọng số = 100% và mỗi nhóm có ít nhất 1 tiêu chí
    Boolean isValid;

    Long semesterCount;
    Long sheetCount;

    Boolean canDelete;

    String updatedByName;

    @JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")
    LocalDateTime updatedAt;
}
