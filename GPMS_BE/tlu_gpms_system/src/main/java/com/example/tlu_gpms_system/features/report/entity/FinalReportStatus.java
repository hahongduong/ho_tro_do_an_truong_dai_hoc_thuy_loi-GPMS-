package com.example.tlu_gpms_system.features.report.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FinalReportStatus {

    /**
     * Enum "FinalReportStatus" lưu trạng thái của báo cáo tốt nghiệp cuối kỳ (Final Report).
     */

    /**
     * Sinh viên đã nộp báo cáo cuối kỳ, chờ GVHD nhận xét
     */
    PENDING("Đã nộp, chờ nhận xét"),

    /**
     * Báo cáo chưa đạt: GVHD yêu cầu sinh viên chỉnh sửa, được nộp lại nếu còn hạn
     */
    REQUEST_CHANGES("Yêu cầu chỉnh sửa"),

    /**
     * GVHD đã đánh giá / duyệt đạt yêu cầu
     */
    APPROVED("Đã duyệt đạt"),

    /**
     * Hết hạn nộp mà sinh viên không nộp lại bản sửa sau khi bị yêu cầu chỉnh sửa, hệ thống tự động chuyển
     */
    REJECTED("Không đạt");

    private final String description;
}
