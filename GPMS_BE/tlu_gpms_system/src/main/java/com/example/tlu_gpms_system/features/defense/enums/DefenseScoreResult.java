package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Kết quả xét điểm bảo vệ (Bước 14 – Pha 1b).
 */
@Getter
@RequiredArgsConstructor
public enum DefenseScoreResult {
    PENDING("Chưa đủ dữ liệu / chưa tính được điểm"),
    PASSED("Đạt (điểm Hội đồng và điểm Tổng kết đều >= điểm đạt)"),
    FAILED("Không đạt (điểm Hội đồng hoặc điểm Tổng kết dưới điểm đạt)");

    private final String description;
}
