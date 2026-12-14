package com.example.tlu_gpms_system.features.defense.event;

/**
 * Phát ra khi Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ" thành công.
 * Listener gửi thông báo kết quả cho sinh viên + GVHD sau khi transaction commit.
 * Chỉ chứa id (không giữ entity), listener tự đọc lại dữ liệu.
 *
 * @param revisionRequired true: sinh viên phải nộp lại báo cáo -> thông báo do DefenseRevisionEvent(REQUIRED) đảm nhận
 */
public record DefenseCompletedEvent(Long defenseAssignmentId, boolean revisionRequired) {
}
