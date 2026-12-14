package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Quyết định của Giảng viên phản biện: có đồng ý cho sinh viên ra Hội đồng hay không.
 * Độc lập với việc chấm phiếu EXAMINER (có thể quyết định trước khi chấm).
 */
@Getter
@RequiredArgsConstructor
public enum ExaminerDecision {
    PENDING("Chưa quyết định"),
    APPROVED("Đồng ý cho bảo vệ"),
    REJECTED("Không đồng ý cho bảo vệ");

    private final String description;
}
