package com.example.tlu_gpms_system.features.teamplate.dto.request;

import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thông tin đi kèm khi Trưởng bộ môn tải lên tài liệu mới (gửi dạng multipart/form-data cùng part "file").
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TemplateFileCreationRequest {

    // Tên tài liệu hiển thị; bỏ trống thì lấy tên file gốc khi tải lên
    @Size(max = 255, message = "TEMPLATE_FILE_NAME_TOO_LONG")
    String fileName;

    // Loại tài liệu: OUTLINE, PROGRESS_REPORT, FINAL_REPORT, DEFENSE_PRESENTATION, REVIEW_FORM, TEMPLATE...
    @NotNull(message = "TEMPLATE_FILE_TYPE_EMPTY")
    FileType fileType;
}
