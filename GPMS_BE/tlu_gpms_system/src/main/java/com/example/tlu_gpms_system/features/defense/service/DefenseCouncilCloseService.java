package com.example.tlu_gpms_system.features.defense.service;

/**
 * Đóng Hội đồng không còn sinh viên nào chờ xử lý. Chỉ được gọi từ job hệ thống, không gắn @PreAuthorize.
 */
public interface DefenseCouncilCloseService {

    /**
     * Hội đồng PUBLISHED đã hết khung chấm phản biện mà mọi sinh viên đã COMPLETED / FAILED_REVIEW thì chuyển
     * COMPLETED. Không đổi trạng thái đề tài của sinh viên trượt phản biện.
     *
     * @return số Hội đồng vừa đóng
     */
    int closeCouncilsAfterReviewWindow();
}
