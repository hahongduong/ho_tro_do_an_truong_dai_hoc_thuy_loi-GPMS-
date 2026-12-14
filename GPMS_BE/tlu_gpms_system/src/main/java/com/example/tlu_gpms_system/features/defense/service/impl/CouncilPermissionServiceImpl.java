package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Chỉ được gọi nội bộ từ Service khác, nên không đặt @PreAuthorize:
// method public của Service gọi tới đã kiểm tra quyền mức "là giảng viên".
@Service
@RequiredArgsConstructor
public class CouncilPermissionServiceImpl implements CouncilPermissionService {

    private final DefenseCouncilMemberRepository memberRepository;
    private final AccountRoleService accountRoleService;

    @Override
    @Transactional(readOnly = true)
    public DefenseCouncilMember requirePermission(DefenseCouncil council, Teacher teacher, String permission) {
        // 1. Vai trò của giảng viên trong đúng Hội đồng, đúng học kỳ
        DefenseCouncilMember membership = memberRepository
                .findMembership(council.getId(), council.getSemester().getId(), teacher.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_COUNCIL_MEMBER));

        // 2. Vai trò đó có permission trong bảng role_permission không
        if (!hasPermission(membership, permission)) {
            throw new AppException(ErrorCode.COUNCIL_PERMISSION_DENIED);
        }
        return membership;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasPermission(DefenseCouncilMember membership, String permission) {
        if (membership == null || membership.getRole() == null) {
            return false;
        }
        // Vai trò trong Hội đồng trùng tên với role trong bảng role (CHAIRPERSON / SECRETARY / COUNCIL_MEMBER)
        return accountRoleService.roleHasPermission(membership.getRole().name(), permission);
    }
}
