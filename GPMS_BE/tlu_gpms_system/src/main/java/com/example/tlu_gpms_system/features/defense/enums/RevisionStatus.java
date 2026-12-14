package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái nộp lại báo cáo cuối cùng sau bảo vệ (Bước 14 – Pha 3b).
 * REQUIRED -> SUBMITTED -> APPROVED | RETURNED (nộp lại -> SUBMITTED); REQUIRED / RETURNED quá hạn -> OVERDUE (mốc được gia hạn thì mở lại).
 */
@Getter
@RequiredArgsConstructor
public enum RevisionStatus {
    REQUIRED("Chờ nộp"),
    SUBMITTED("Đã nộp – chờ duyệt"),
    APPROVED("Đã duyệt"),
    RETURNED("Bị trả lại"),
    OVERDUE("Quá hạn");

    private final String description;
}
