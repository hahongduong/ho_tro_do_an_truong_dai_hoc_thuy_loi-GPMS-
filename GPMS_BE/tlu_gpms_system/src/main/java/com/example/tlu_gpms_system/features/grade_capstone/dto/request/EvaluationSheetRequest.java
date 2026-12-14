package com.example.tlu_gpms_system.features.grade_capstone.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

/**
 * Nội dung phiếu chấm gửi lên khi lưu nháp (C4) và nộp phiếu (C5).
 * details là TOÀN BỘ danh sách tiêu chí (thay thế toàn phần): tiêu chí có score = null hoặc không gửi lên coi là chưa chấm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationSheetRequest {

    // Nhận xét chung: được để trống khi lưu nháp, bắt buộc khi nộp (kiểm tra ở service)
    String generalComment;

    @NotNull(message = "EVALUATION_DETAILS_REQUIRED")
    @Valid
    List<EvaluationDetailRequest> details;
}
