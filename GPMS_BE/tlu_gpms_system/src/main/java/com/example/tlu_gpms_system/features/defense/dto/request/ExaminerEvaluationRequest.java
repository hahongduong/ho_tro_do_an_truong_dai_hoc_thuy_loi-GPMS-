package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import jakarta.validation.Valid;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

/**
 * GVPB lưu nháp / nộp phiếu chấm phản biện (EXAMINER).
 * - submit = false: "Lưu nháp" (được bỏ trống tiêu chí).
 * - submit = true: "Lưu" chính thức (phải chấm đủ tiêu chí). Trong khung chấm vẫn được nộp lại để sửa điểm.
 * - decision: tùy chọn, gửi kèm để cập nhật quyết định Đồng ý / Không đồng ý trong cùng 1 lần lưu
 *   (null = giữ nguyên quyết định hiện tại).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExaminerEvaluationRequest {

    @Valid
    @Builder.Default
    List<@NotNull(message = "EVALUATION_CRITERIA_ITEM_NULL") CriteriaScoreRequest> criteriaScores = new ArrayList<>();

    @Size(max = 10000, message = "EVALUATION_TEXT_TOO_LONG")
    String generalComment;

    @Size(max = 10000, message = "EVALUATION_TEXT_TOO_LONG")
    String question1;

    @Size(max = 10000, message = "EVALUATION_TEXT_TOO_LONG")
    String question2;

    ExaminerDecision decision;

    boolean submit;
}
