package com.example.tlu_gpms_system.features.grade_capstone.enums;

/**
 * Lý do không chấm / không sửa được phiếu. Thứ tự khai báo là thứ tự ưu tiên khi có nhiều lý do cùng lúc.
 * Phiếu đã nộp vẫn sửa và nộp lại được cho đến khi khóa, nên trạng thái phiếu không phải lý do chỉ xem.
 */
public enum GradingReadonlyReason {
    TOPIC_DISQUALIFIED,      // Đề tài đã bị đình chỉ
    TOPIC_CANCELLED,         // Đề tài đã bị hủy
    TOPIC_NOT_READY,         // Sinh viên chưa nộp báo cáo final (hoặc đề tài đã bảo vệ xong)
    GRADING_LOCKED,          // Đã qua mốc tổ chức hội đồng bảo vệ của học kỳ
    TEMPLATE_NOT_ASSIGNED    // Học kỳ chưa có rubric hướng dẫn
}
