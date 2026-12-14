package com.example.tlu_gpms_system.features.account.service;

import com.example.tlu_gpms_system.common.enums.Role;

import com.example.tlu_gpms_system.features.faculty.entity.Major;

// Service ghi role của tài khoản cho feature khác (ví dụ faculty khi gán Trưởng ngành).
// Tách riêng khỏi UserService để tránh vòng phụ thuộc: UserServiceImpl đã gọi MajorService
public interface AccountRoleService {

    // Thêm role cho tài khoản; đã có thì bỏ qua
    void grantRole(Long accountId, Role role);

    // Gỡ role khỏi tài khoản; chưa có thì bỏ qua
    void revokeRole(Long accountId, Role role);

    // Cập nhật ngành cho hồ sơ giáo viên của tài khoản
    void updateTeacherMajor(Long accountId, Major major);

    // Kích hoạt tài khoản (status = true); đang hoạt động thì bỏ qua
    void activateAccount(Long accountId);

    // Role (theo tên, ví dụ vai trò trong Hội đồng CHAIRPERSON) có permission này trong bảng role_permission không.
    // Dùng cho quyền gắn động (không nằm trong user_role / JWT)
    boolean roleHasPermission(String roleName, String permissionName);
}
