package com.example.tlu_gpms_system.features.defense.dto.request;

import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * GVPB quyết định đồng ý (APPROVED) / không đồng ý (REJECTED) cho sinh viên ra Hội đồng.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerDecisionRequest {

    @NotNull(message = "EXAMINER_DECISION_NULL")
    ExaminerDecision decision;
}
