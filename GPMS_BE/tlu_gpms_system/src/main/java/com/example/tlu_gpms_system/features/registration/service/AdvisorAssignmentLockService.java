package com.example.tlu_gpms_system.features.registration.service;

import com.example.tlu_gpms_system.features.faculty.entity.Major;

/**
 * Tra cứu trạng thái chốt danh sách phân công GVHD theo từng ngành trong học kỳ.
 * Dùng cho các feature khác (advisor) và các service trong feature registration.
 */
public interface AdvisorAssignmentLockService {

    /**
     * Ngành đã chốt danh sách phân công GVHD trong học kỳ chưa. Ngành null coi như chưa chốt.
     */
    boolean isLocked(Long semesterId, Long majorId);

    /**
     * Ném ASSIGNMENT_ALREADY_LOCKED nếu ngành của sinh viên đã chốt danh sách phân công trong học kỳ.
     */
    void requireNotLocked(Long semesterId, Major major);

    /**
     * Có ngành nào thuộc phạm vi của người dùng hiện tại đã chốt danh sách phân công chưa.
     * Người có quyền mọi ngành (ADMIN) không gắn với ngành nào nên luôn trả false.
     */
    boolean isLockedForCurrentScope(Long semesterId);
}
