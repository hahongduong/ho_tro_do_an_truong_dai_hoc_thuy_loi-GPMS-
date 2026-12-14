package com.example.tlu_gpms_system.common.utils.cloudinary;

/**
 * Kết quả upload tài liệu lên Cloudinary (value object nội bộ, không trả thẳng ra API).
 *
 * @param url      secure_url để truy cập file
 * @param publicId public_id trên Cloudinary (đã gồm thư mục), dùng khi cần xóa file
 * @param bytes    kích thước file Cloudinary ghi nhận
 */
public record CloudinaryUploadResult(String url, String publicId, Long bytes) {
}
