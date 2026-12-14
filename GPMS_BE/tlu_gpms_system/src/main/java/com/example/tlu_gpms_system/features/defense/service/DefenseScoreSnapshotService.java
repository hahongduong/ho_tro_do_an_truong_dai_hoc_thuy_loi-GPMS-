package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;

/**
 * Gom dữ liệu điểm bảo vệ của 1 sinh viên (1-2 GVHD + 2 GVPB + 5 HĐ) và chạy Pha 1b (cảnh báo lệch, tính điểm).
 * Chỉ gọi nội bộ từ Service khác của feature defense (method public gọi tới đã kiểm tra quyền), nên không đặt @PreAuthorize.
 */
public interface DefenseScoreSnapshotService {

    // Chỉ đọc + tính, không ghi gì
    DefenseScoreSnapshot load(DefenseAssignment assignment);

    /**
     * Tính lại Pha 1b trên bộ điểm mới nhất và lưu:
     * - đủ dữ liệu: validForFinal (false = lệch >= 1.5, chỉ cảnh báo) / deviation của từng phiếu; chưa đủ: xóa kết quả xét cũ;
     * - councilScore / finalScore vào thesis_score (null khi chưa tính được).
     */
    DefenseScoreSnapshot recalculate(DefenseAssignment assignment);
}
