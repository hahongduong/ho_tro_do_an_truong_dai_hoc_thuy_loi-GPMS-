package com.example.tlu_gpms_system.features.score_config.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

/**
 * Số liệu cho hộp thoại xác nhận Áp dụng / Sửa kỳ áp dụng / Hủy áp dụng rubric (A7).
 * Khoảng kỳ vi phạm R1–R3, R5 thì API xem trước trả lỗi giống khi lưu.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateApplyPreviewResponse {

    // Khoảng kỳ đang xem trước; Hủy áp dụng thì cả 2 đều null
    TemplateSemesterResponse fromSemester;

    // null = chưa xác định kỳ kết thúc
    TemplateSemesterResponse toSemester;

    // Học kỳ sẽ chuyển sang dùng rubric này (đang trống hoặc mới vào khoảng), sắp theo start_date tăng dần
    @Builder.Default
    List<TemplateSemesterResponse> assignedSemesters = new ArrayList<>();

    // Học kỳ đang dùng rubric này nhưng rời khỏi khoảng -> không còn rubric, sắp theo start_date tăng dần
    @Builder.Default
    List<TemplateSemesterResponse> releasedSemesters = new ArrayList<>();
}
