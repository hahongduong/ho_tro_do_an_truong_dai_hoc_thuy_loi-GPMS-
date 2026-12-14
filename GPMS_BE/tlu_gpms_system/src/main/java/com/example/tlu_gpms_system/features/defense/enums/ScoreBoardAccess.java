package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Mức xem bảng điểm bảo vệ realtime (Bước 14 – Pha 1c). Sinh viên và người ngoài Hội đồng không được xem.
 */
@Getter
@RequiredArgsConstructor
public enum ScoreBoardAccess {
    // Chủ tịch, Thư ký (VIEW_COUNCIL_FINAL_SCORES), TBM đúng ngành, ADMIN: thấy điểm mọi phiếu đã nộp
    FULL("Xem đầy đủ"),
    // Ủy viên: thấy điểm của mình + trạng thái người khác; thấy toàn bộ khi đủ 5/5 phiếu Hội đồng đã nộp
    LIMITED("Xem giới hạn");

    private final String description;
}
