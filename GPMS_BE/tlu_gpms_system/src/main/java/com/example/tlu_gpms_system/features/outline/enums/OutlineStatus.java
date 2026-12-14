package com.example.tlu_gpms_system.features.outline.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của đề cương tốt nghiệp.
 */
@Getter
@RequiredArgsConstructor
public enum OutlineStatus {

    /**
     * Sinh viên đã nộp đề cương, chờ giáo viên nhận xét. Trước khi nộp, đề cương chưa có trạng thái (null).
     */
    PENDING("Đã nộp, chờ nhận xét"),

    /**
     * Đề cương chưa đạt: giáo viên nhận xét yêu cầu sinh viên chỉnh sửa, được nộp lại nếu còn hạn.
     */
    REQUEST_CHANGES("Yêu cầu chỉnh sửa"),

    /**
     * Đã duyệt (Approved): Đề cương đã đạt yêu cầu và được thông qua.
     */
    APPROVED("Đã duyệt"),

    /**
     * Hết hạn nộp mà sinh viên không nộp lại bản sửa sau khi bị yêu cầu chỉnh sửa, hệ thống tự động chuyển.
     */
    REJECTED("Không đạt");

    private final String description;
}
