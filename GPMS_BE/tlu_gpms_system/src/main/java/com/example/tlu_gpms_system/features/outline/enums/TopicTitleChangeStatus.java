package com.example.tlu_gpms_system.features.outline.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái yêu cầu thay đổi tên đề tài tốt nghiệp.
 */
@Getter
@RequiredArgsConstructor
public enum TopicTitleChangeStatus {

    /**
     * Chờ phê duyệt: Yêu cầu đổi tên đang chờ GVHD / Trưởng bộ môn xem xét.
     */
    PENDING("Chờ phê duyệt"),

    /**
     * Đã phê duyệt: Yêu cầu đổi tên đã được chấp thuận và cập nhật vào đề tài chính thức.
     */
    APPROVED("Đã phê duyệt"),

    /**
     * Từ chối: Yêu cầu đổi tên không được chấp thuận.
     */
    REJECTED("Từ chối");

    private final String description;
}

