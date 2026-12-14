package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

/**
 * Lưu toàn bộ nội dung rubric (A5): tên + cây nhóm / tiêu chí.
 * Thứ tự phần tử trong danh sách chính là thứ tự hiển thị (server tự đánh lại display_order 1, 2, 3...).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateUpdateRequest {

    @NotBlank(message = "EVALUATION_TEMPLATE_NAME_EMPTY")
    @Size(max = 255, message = "EVALUATION_TEMPLATE_NAME_TOO_LONG")
    String name;

    // version FE nhận được ở API chi tiết; khác version hiện tại thì trả 409
    @NotNull(message = "EVALUATION_TEMPLATE_VERSION_NULL")
    Long version;

    @Valid
    @Builder.Default
    List<EvaluationCriteriaGroupRequest> groups = new ArrayList<>();
}
