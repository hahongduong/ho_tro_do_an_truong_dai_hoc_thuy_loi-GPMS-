package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionAutoRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionUpdateRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;

import java.util.UUID;

/**
 * BƯỚC 13 (Inter 3): Xếp ca bảo vệ cho sinh viên trong Hội đồng.
 */
public interface DefenseScheduleService {

    // Màn Lịch bảo vệ của Hội đồng (thành viên Hội đồng được xem)
    CouncilDefenseScheduleResponse getCouncilDefenseSchedule(UUID councilPublicId);

    // Chủ tịch / Thư ký xếp hoặc sửa ca bảo vệ cho sinh viên
    void scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request);

    // Chủ tịch / Thư ký gỡ ca bảo vệ (trả sinh viên về Đủ điều kiện bảo vệ)
    void unscheduleDefenseSlot(UUID defenseAssignmentPublicId);

    // Chủ tịch / Thư ký tạo ca bảo vệ (tên tùy chỉnh) cho Hội đồng
    void createDefenseSession(UUID councilPublicId, DefenseSessionRequest request);

    // Chủ tịch / Thư ký tạo nhiều ca và xếp sinh viên vào từng ca trong 1 lần (tất cả hoặc không);
    // trả về số sinh viên đã xếp
    int createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request);

    // Chủ tịch / Thư ký sửa tên, ngày giờ ca; giờ bảo vệ của sinh viên trong ca đổi theo
    void updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request);

    // Chủ tịch / Thư ký xóa ca bảo vệ; sinh viên trong ca được gỡ về Chưa xếp ca
    void deleteDefenseSession(UUID sessionPublicId);
}
