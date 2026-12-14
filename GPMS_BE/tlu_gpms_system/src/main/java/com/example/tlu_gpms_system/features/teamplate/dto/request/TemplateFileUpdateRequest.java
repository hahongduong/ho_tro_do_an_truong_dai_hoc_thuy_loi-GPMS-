package com.example.tlu_gpms_system.features.teamplate.dto.request;

import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thông tin cập nhật tài liệu (multipart/form-data). Mọi trường đều tùy chọn:
 * trường nào để trống thì giữ nguyên giá trị cũ; part "file" (nếu gửi) sẽ thay thế file hiện tại.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TemplateFileUpdateRequest {

    // Tên tài liệu hiển thị mới
    @Size(max = 255, message = "TEMPLATE_FILE_NAME_TOO_LONG")
    String fileName;

    // Loại tài liệu mới
    FileType fileType;
}
