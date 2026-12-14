package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái một đầu điểm trên bảng điểm bảo vệ (theo phiếu chấm tương ứng).
 */
@Getter
@RequiredArgsConstructor
public enum ScoreEntryStatus {
    NOT_STARTED("Chưa chấm"),
    DRAFT("Lưu nháp"),
    SUBMITTED("Đã nộp");

    private final String description;
}
