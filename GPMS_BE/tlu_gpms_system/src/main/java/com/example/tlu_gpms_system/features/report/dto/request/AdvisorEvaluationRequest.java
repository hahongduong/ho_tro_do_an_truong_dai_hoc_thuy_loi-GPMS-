package com.example.tlu_gpms_system.features.report.dto.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import jakarta.validation.Valid;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

/**
 * GVHD chính lưu nháp / nộp phiếu chấm hướng dẫn (ADVISOR).
 * - submit = false: lưu nháp (được bỏ trống tiêu chí).
 * - submit = true: nộp (phải chấm đủ tiêu chí). Còn trong mốc thì được nộp lại để sửa điểm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorEvaluationRequest {

    @Valid
    @Builder.Default
    List<@NotNull(message = "EVALUATION_CRITERIA_ITEM_NULL") CriteriaScoreRequest> criteriaScores = new ArrayList<>();

    @Size(max = 10000, message = "EVALUATION_TEXT_TOO_LONG")
    String generalComment;

    boolean submit;
}
