package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Khoảng học kỳ áp dụng rubric: dùng cho Áp dụng (A8) và Sửa kỳ áp dụng (A9).
 * Thứ tự kỳ so theo start_date; R1–R3, R5 do Service kiểm tra.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateSemesterRangeRequest {

    // "Từ kỳ": bắt buộc, phải là học kỳ chưa kết thúc (R1)
    @NotNull(message = "EVALUATION_FROM_SEMESTER_NULL")
    UUID fromSemesterId;

    // "Đến kỳ": không bắt buộc, để trống = chưa xác định kỳ kết thúc
    UUID toSemesterId;
}
