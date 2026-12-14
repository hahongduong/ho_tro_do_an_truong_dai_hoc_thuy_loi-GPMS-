package com.example.tlu_gpms_system.features.outline.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của đề tài tốt nghiệp chính thức sau khi đơn đăng ký GVHD được duyệt.
 */
@Getter
@RequiredArgsConstructor
public enum TopicStatus {

    /**
     * Đã giao chính thức: Đề tài đã được phê duyệt và giao cho sinh viên.
     */
    OFFICIAL("Đã giao chính thức"),

    /**
     * Đang thực hiện: Sinh viên đang thực hiện đồ án dưới sự hướng dẫn của GVHD.
     */
    IN_PROGRESS("Đang thực hiện"),

    /**
     * Đã hoàn thành: Đã hoàn thành bảo vệ đồ án tốt nghiệp.
     */
    COMPLETED("Đã hoàn thành"),

    /**
     * Bị đình chỉ: Sinh viên bị dừng thực hiện đồ án trong kỳ do không nộp bài đúng hạn hoặc không đạt yêu cầu ở một giai đoạn.
     */
    DISQUALIFIED("Bị đình chỉ / Không đủ điều kiện đi tiếp"),

    /**
     * Đã hủy: Đề tài bị hủy bỏ do vi phạm quy chế hoặc sinh viên thôi học.
     */
    CANCELLED("Đã hủy");

    private final String description;
}
