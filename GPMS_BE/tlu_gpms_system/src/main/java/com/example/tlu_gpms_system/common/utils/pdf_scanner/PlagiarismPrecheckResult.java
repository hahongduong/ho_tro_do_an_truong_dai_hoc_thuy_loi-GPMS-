package com.example.tlu_gpms_system.common.utils.pdf_scanner;

/**
 * Kết quả kiểm tra sơ bộ file báo cáo trùng lặp (chỉ đọc file, không lưu gì).
 * Value object nội bộ, không trả thẳng ra API.
 */
public record PlagiarismPrecheckResult(
        PlagiarismReportDto report,
        StudentIdCheckStatus studentIdStatus
) {}
