package com.example.tlu_gpms_system.features.defense.service.helper;

/**
 * File phiếu chấm tóm tắt Rubric đã sinh (value object nội bộ, Controller dùng để trả file tải về).
 *
 * @param fileName tên file hiển thị khi tải (có dấu tiếng Việt, đuôi .docx)
 * @param content  nội dung file .docx
 */
public record RubricSheetFile(String fileName, byte[] content) {

    public static final String DOCX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
}
