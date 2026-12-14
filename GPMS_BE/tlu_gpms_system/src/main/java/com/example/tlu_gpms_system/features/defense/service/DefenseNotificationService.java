package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.event.DefenseRevisionEvent;

/**
 * Gửi thông báo (trong hệ thống + email) của Bước 14 sau khi transaction nghiệp vụ đã commit.
 * Chỉ được gọi từ listener AFTER_COMMIT (DefenseEventListener), không đặt @PreAuthorize.
 * Mỗi method chạy trong transaction riêng (REQUIRES_NEW); lỗi gửi mail chỉ ghi log WARN, không làm hỏng thao tác gốc.
 */
public interface DefenseNotificationService {

    // Kết quả "Hoàn tất bảo vệ" cho sinh viên + GVHD (nhánh phải sửa báo cáo do notifyRevisionEvent(REQUIRED) đảm nhận)
    void notifyDefenseCompleted(Long defenseAssignmentId);

    // Thông báo luồng nộp lại báo cáo sau bảo vệ theo bảng trong inter_3.md Pha 3b
    void notifyRevisionEvent(Long revisionId, DefenseRevisionEvent.Type type);
}
