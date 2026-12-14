package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Nhóm điểm khi xét cảnh báo lệch (chỉ cảnh báo, không loại điểm), theo inter_3.md Bước 14 – Pha 1b:
 * Bước 1 Hội đồng -> Bước 2 Phản biện -> Bước 3 Hướng dẫn.
 */
@Getter
@RequiredArgsConstructor
public enum DefenseScoreGroup {
    COUNCIL("Bước 1 – lệch so với trung bình 5 điểm Hội đồng"),
    EXAMINER("Bước 2 – lệch so với trung bình 5 điểm Hội đồng"),
    ADVISOR("Bước 3 – lệch so với trung bình điểm phản biện và Hội đồng");

    private final String description;
}
