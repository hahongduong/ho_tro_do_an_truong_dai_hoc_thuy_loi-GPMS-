package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Lần nhắc hạn nộp lại báo cáo sau bảo vệ đã gửi gần nhất (chống gửi trùng mỗi lần job chạy).
 */
@Getter
@RequiredArgsConstructor
public enum RevisionReminderType {
    D3("Còn 3 ngày"),
    D1("Còn 1 ngày");

    private final String description;
}
