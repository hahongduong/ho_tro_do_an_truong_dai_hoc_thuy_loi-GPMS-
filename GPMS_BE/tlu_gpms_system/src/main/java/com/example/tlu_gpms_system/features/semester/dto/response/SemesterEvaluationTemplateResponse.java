package com.example.tlu_gpms_system.features.semester.dto.response;

import com.example.tlu_gpms_system.features.score_config.dto.response.TemplateSemesterResponse;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

// Một dòng rubric của học kỳ theo loại phiếu (B1). Học kỳ chưa có rubric loại này thì các field rubric = null
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterEvaluationTemplateResponse {

    EvaluationType evaluationType;
    String evaluationTypeName;

    UUID templatePublicId;
    String templateName;

    // Khoảng học kỳ áp dụng của rubric; toSemester null = chưa xác định kỳ kết thúc
    TemplateSemesterResponse fromSemester;
    TemplateSemesterResponse toSemester;

    TemplateDisplayStatus displayStatus;
    String displayStatusName;
}
