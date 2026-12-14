package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Nhóm tiêu chí trong request lưu rubric: có publicId = sửa nhóm cũ, publicId null = thêm nhóm mới
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationCriteriaGroupRequest {

    UUID publicId;

    @NotBlank(message = "EVALUATION_GROUP_NAME_EMPTY")
    @Size(max = 255, message = "EVALUATION_GROUP_NAME_TOO_LONG")
    String name;

    @Valid
    @Builder.Default
    List<EvaluationCriteriaRequest> criteria = new ArrayList<>();
}
