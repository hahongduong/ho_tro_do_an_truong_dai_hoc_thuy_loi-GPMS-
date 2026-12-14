package com.example.tlu_gpms_system.features.outline.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * DTO yêu cầu phân công nhanh / chia đều tự động Giảng viên nhận xét trong học kỳ.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AutoAssignCommentingLecturerRequest {

    // Mã định danh học kỳ (chuỗi ID hoặc UUID)
    @NotBlank(message = "SEMESTER_ID_REQUIRED")
    String semesterId;

    // Bộ môn / chuyên ngành lọc (nếu có)
    String departmentId;

    // Cờ xem trước kết quả chia đều (true: không lưu CSDL, false: lưu vào CSDL)
    @Builder.Default
    Boolean preview = false;
}

