package com.example.tlu_gpms_system.features.teamplate.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Phân loại tệp tài liệu dùng chung trong toàn bộ hệ thống.
 */
@Getter
@RequiredArgsConstructor
public enum FileType {

    /**
     * Đề cương đồ án tốt nghiệp.
     */
    OUTLINE("Đề cương"),

    /**
     * Báo cáo tiến độ định kỳ / tuần.
     */
    PROGRESS_REPORT("Báo cáo tiến độ"),

    /**
     * Báo cáo toàn văn đồ án tốt nghiệp.
     */
    FINAL_REPORT("Báo cáo toàn văn"),

    /**
     * Slide / Tài liệu trình chiếu bảo vệ.
     */
    DEFENSE_PRESENTATION("Slide bảo vệ"),

    /**
     * Phiếu nhận xét / Phiếu đánh giá / Biên bản hội đồng.
     */
    REVIEW_FORM("Phiếu nhận xét / Đánh giá"),

    /**
     * Tài liệu mẫu, biểu mẫu hướng dẫn chung của Khoa / Bộ môn.
     */
    TEMPLATE("Tài liệu mẫu"),

    /**
     * Minh chứng / Tài liệu đính kèm khác.
     */
    ATTACHMENT("Minh chứng / Tài liệu đính kèm"),

    /**
     * Tệp tài liệu khác.
     */
    OTHER("Tệp khác");

    private final String description;
}

