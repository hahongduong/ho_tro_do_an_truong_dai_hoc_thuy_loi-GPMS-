package com.example.tlu_gpms_system.features.defense.event;

/**
 * Sự kiện của luồng nộp lại báo cáo sau bảo vệ (Bước 14 – Pha 3b). Listener gửi thông báo
 * (hệ thống + email theo bảng trong inter_3.md) sau khi transaction commit.
 * Chỉ chứa id (không giữ entity), listener tự đọc lại dữ liệu.
 */
public record DefenseRevisionEvent(Long revisionId, Type type) {

    public enum Type {
        // Hoàn tất bảo vệ, sinh viên phải nộp lại (hoặc gửi lại khi TBM mới cấu hình mốc)
        REQUIRED,
        DEADLINE_ANNOUNCED,
        REMINDER_D3,
        REMINDER_D1,
        SUBMITTED,
        RETURNED,
        APPROVED,
        OVERDUE
    }
}
