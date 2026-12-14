package com.example.tlu_gpms_system.common.utils.pdf_scanner;

/**
 * Kết quả đối chiếu Mã sinh viên trong mục "Tên tài liệu" của báo cáo PDF với sinh viên của đề tài.
 * Trường hợp Mã sinh viên KHÔNG khớp không nằm ở đây vì hệ thống báo lỗi
 * PLAGIARISM_REPORT_STUDENT_ID_MISMATCH ngay.
 */
public enum StudentIdCheckStatus {
    // Tên tài liệu có đúng 1 Mã sinh viên và khớp sinh viên của đề tài
    MATCHED,
    // Tên tài liệu không có Mã sinh viên, hoặc có từ 2 Mã trở lên -> chỉ cảnh báo, không chặn GVHD
    UNVERIFIED
}
