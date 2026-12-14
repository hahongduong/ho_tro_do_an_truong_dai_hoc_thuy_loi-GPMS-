package com.example.tlu_gpms_system.features.grade_capstone.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái phiếu chấm điểm.
 */
@Getter
@RequiredArgsConstructor
public enum EvaluationSheetStatus {

    /**
     * Lưu tạm: giảng viên đang nhập điểm dở dang, được sửa tự do, chưa tính vào điểm tổng kết.
     */
    DRAFT("Lưu tạm"),

    /**
     * Đã nộp chính thức: phiếu bị khóa vĩnh viễn, không ai được mở lại.
     */
    SUBMITTED("Đã nộp");

    private final String description;
}
