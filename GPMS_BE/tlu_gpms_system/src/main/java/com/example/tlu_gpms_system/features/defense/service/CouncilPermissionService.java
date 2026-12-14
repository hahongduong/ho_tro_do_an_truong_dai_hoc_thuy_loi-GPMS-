package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;

/**
 * Phân quyền theo vai trò trong Hội đồng (KHÔNG dựa vào user_role / JWT):
 * 1. Tra bảng defense_council_member: giảng viên giữ vai trò gì (CHAIRPERSON / SECRETARY / COUNCIL_MEMBER)
 *    ở Hội đồng nào, thuộc học kỳ nào.
 * 2. Tra bảng role_permission: vai trò đó có permission cần thiết không.
 * Chỉ gọi nội bộ từ Service khác của feature defense (method public đã có @PreAuthorize).
 */
public interface CouncilPermissionService {

    // Permission trong bảng permission dùng cho thành viên Hội đồng
    String VIEW_ASSIGNED_DEFENSE_PLAN = "VIEW_ASSIGNED_DEFENSE_PLAN";
    String CREATE_DEFENSE_SLOT = "CREATE_DEFENSE_SLOT";

    // Bước 14: chấm phiếu COUNCIL (Chủ tịch, Thư ký, Ủy viên)
    String GRADE_COUNCIL = "GRADE_COUNCIL";
    // Bước 14: xem điểm mọi thành viên ngay khi nộp (Chủ tịch, Thư ký); Ủy viên chỉ thấy khi đủ 5/5
    String VIEW_COUNCIL_FINAL_SCORES = "VIEW_COUNCIL_FINAL_SCORES";
    // Bước 14: biên bản bảo vệ (Thư ký ghi / chốt; cả 5 thành viên xem)
    String VIEW_MINUTES = "VIEW_MINUTES";
    String CREATE_MINUTES = "CREATE_MINUTES";
    String UPDATE_MINUTES = "UPDATE_MINUTES";
    // Bước 14: bấm "Hoàn tất bảo vệ" (Chủ tịch, Thư ký)
    String COMPLETE_DEFENSE = "COMPLETE_DEFENSE";
    // Bước 14 – Pha 3b: xem danh sách & duyệt bản sửa báo cáo sau bảo vệ (Chủ tịch, Thư ký)
    String REVIEW_DEFENSE_REVISION = "REVIEW_DEFENSE_REVISION";

    /**
     * Giảng viên phải là thành viên của Hội đồng (đúng học kỳ của Hội đồng) và vai trò của họ có permission.
     * Không là thành viên -> NOT_COUNCIL_MEMBER; vai trò không có permission -> COUNCIL_PERMISSION_DENIED.
     *
     * @return bản ghi thành viên (kèm vai trò) của giảng viên trong Hội đồng
     */
    DefenseCouncilMember requirePermission(DefenseCouncil council, Teacher teacher, String permission);

    // Vai trò của thành viên có permission này không (không ném lỗi, dùng để bật / tắt cờ trên giao diện)
    boolean hasPermission(DefenseCouncilMember membership, String permission);
}
