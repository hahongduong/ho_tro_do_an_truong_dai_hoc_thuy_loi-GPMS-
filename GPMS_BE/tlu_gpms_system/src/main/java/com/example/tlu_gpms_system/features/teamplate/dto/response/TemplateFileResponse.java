package com.example.tlu_gpms_system.features.teamplate.dto.response;

import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một dòng trong danh sách tài liệu của Trưởng bộ môn:
 * TÊN TÀI LIỆU | LINK TRUY CẬP | LOẠI | KÍCH THƯỚC | NGÀY CẬP NHẬT
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TemplateFileResponse {

    UUID publicId;

    // TÊN TÀI LIỆU
    String fileName;

    // LINK TRUY CẬP (Cloudinary secure_url)
    String fileUrl;

    // LOẠI: mã enum để FE lọc/sửa, kèm mô tả tiếng Việt để hiển thị
    FileType fileType;
    String fileTypeName;

    // KÍCH THƯỚC: số bytes gốc, kèm chuỗi đã định dạng (VD "1.25 MB")
    Long fileSize;
    String fileSizeText;

    // NGÀY CẬP NHẬT
    @JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")
    LocalDateTime updatedAt;

    // Họ tên người tải lên
    String uploadedByName;
}
