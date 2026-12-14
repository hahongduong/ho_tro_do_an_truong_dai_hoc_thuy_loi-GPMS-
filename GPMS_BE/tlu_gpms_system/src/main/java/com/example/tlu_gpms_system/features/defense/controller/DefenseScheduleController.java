package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionAutoRequest;
import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionUpdateRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * BƯỚC 13 (Inter 3): Lịch bảo vệ - Chủ tịch / Thư ký xếp ca bảo vệ cho sinh viên trong Hội đồng.
 */
@RestController
@RequiredArgsConstructor
public class DefenseScheduleController {

    private final DefenseScheduleService defenseScheduleService;

    /**
     * Màn Lịch bảo vệ của Hội đồng: khung lịch Hội đồng, mốc tổ chức bảo vệ, danh sách sinh viên + ca đã xếp.
     */
    @GetMapping("/defense-council/{councilPublicId}/defense-schedule")
    public APIResponse<CouncilDefenseScheduleResponse> getCouncilDefenseSchedule(
            @PathVariable UUID councilPublicId) {
        return APIResponse.<CouncilDefenseScheduleResponse>builder()
                .code(1000)
                .data(defenseScheduleService.getCouncilDefenseSchedule(councilPublicId))
                .build();
    }

    /**
     * Xếp (hoặc sửa) ca bảo vệ cho sinh viên.
     */
    @PutMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-slot")
    public APIResponse<Void> scheduleDefenseSlot(
            @PathVariable UUID defenseAssignmentPublicId,
            @Valid @RequestBody ScheduleDefenseSlotRequest request) {
        defenseScheduleService.scheduleDefenseSlot(defenseAssignmentPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xếp ca bảo vệ thành công")
                .build();
    }

    /**
     * Gỡ ca bảo vệ (sinh viên trở về trạng thái Đủ điều kiện bảo vệ).
     */
    @DeleteMapping("/defense-assignment/{defenseAssignmentPublicId}/defense-slot")
    public APIResponse<Void> unscheduleDefenseSlot(@PathVariable UUID defenseAssignmentPublicId) {
        defenseScheduleService.unscheduleDefenseSlot(defenseAssignmentPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Gỡ ca bảo vệ thành công")
                .build();
    }

    /**
     * Tạo ca bảo vệ (tên tùy chỉnh, ngày, khung giờ) cho Hội đồng.
     */
    @PostMapping("/defense-council/{councilPublicId}/defense-session")
    public APIResponse<Void> createDefenseSession(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody DefenseSessionRequest request) {
        defenseScheduleService.createDefenseSession(councilPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Tạo ca bảo vệ thành công")
                .build();
    }

    /**
     * Tạo nhiều ca bảo vệ và xếp sinh viên vào từng ca trong 1 lần.
     */
    @PostMapping("/defense-council/{councilPublicId}/defense-session/auto")
    public APIResponse<Void> createDefenseSessionsWithStudents(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody DefenseSessionAutoRequest request) {
        int count = defenseScheduleService.createDefenseSessionsWithStudents(councilPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message(String.format("Đã tạo %d ca bảo vệ và xếp %d sinh viên", request.getSessions().size(), count))
                .build();
    }

    /**
     * Sửa tên, ngày giờ ca bảo vệ; giờ bảo vệ của sinh viên trong ca đổi theo.
     */
    @PutMapping("/defense-council/{councilPublicId}/defense-session/{sessionPublicId}")
    public APIResponse<Void> updateDefenseSession(
            @PathVariable UUID councilPublicId,
            @PathVariable UUID sessionPublicId,
            @Valid @RequestBody DefenseSessionUpdateRequest request) {
        defenseScheduleService.updateDefenseSession(councilPublicId, sessionPublicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật ca bảo vệ thành công")
                .build();
    }

    /**
     * Xóa ca bảo vệ; sinh viên trong ca trở về Chưa xếp ca.
     */
    @DeleteMapping("/defense-session/{sessionPublicId}")
    public APIResponse<Void> deleteDefenseSession(@PathVariable UUID sessionPublicId) {
        defenseScheduleService.deleteDefenseSession(sessionPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa ca bảo vệ thành công")
                .build();
    }
}
