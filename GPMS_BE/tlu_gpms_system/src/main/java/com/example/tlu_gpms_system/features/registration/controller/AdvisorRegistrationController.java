
package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.dto.request.AssignStudentRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class AdvisorRegistrationController {

    private final AdvisorRegistrationService advisorRegistrationService;
    private final AdvisorAssignmentService advisorAssignmentService;

    // 1. Lấy lịch sử đăng ký GVHD theo học kỳ
    @GetMapping("/api/student/advisor-registrations")
    public APIResponse<List<AdvisorRegistrationResponse>> getHistory(
            @RequestParam UUID semesterPublicId) {

        return APIResponse.<List<AdvisorRegistrationResponse>>builder()
                .code(1000)
                .data(advisorRegistrationService.getRegistrationHistory(semesterPublicId))
                .build();
    }

    // 2. Lấy đơn đăng ký mới nhất trong học kỳ hiện tại
    @GetMapping("/api/student/advisor-registrations/current")
    public APIResponse<AdvisorRegistrationResponse> getCurrent() {

        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .data(advisorRegistrationService.getCurrentRegistration())
                .build();
    }

    // 3. Lấy danh sách giảng viên có thể đăng ký
    @GetMapping("/api/student/advisor-registrations/advisors")
    public APIResponse<List<AvailableAdvisorResponse>> getAvailableAdvisors(
            @RequestParam UUID semesterPublicId) {

        return APIResponse.<List<AvailableAdvisorResponse>>builder()
                .code(1000)
                .data(advisorRegistrationService.getAvailableAdvisors(semesterPublicId))
                .build();
    }

    // 4. Tạo đơn đăng ký GVHD
    @PostMapping("/api/student/advisor-registrations")
    public APIResponse<AdvisorRegistrationResponse> submit(
            @Valid @RequestBody SubmitAdvisorRegistrationRequest request) {

        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .message("Đăng ký giảng viên hướng dẫn thành công")
                .data(advisorRegistrationService.submit(request))
                .build();
    }

    // 5. Cập nhật đơn đăng ký GVHD
    @PutMapping("/api/student/advisor-registrations")
    public APIResponse<AdvisorRegistrationResponse> update(
            @Valid @RequestBody UpdateAdvisorRegistrationRequest request) {

        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .message("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công")
                .data(advisorRegistrationService.update(request))
                .build();
    }

    // 6. Lấy tổng quan đăng ký GVHD
    @GetMapping("/api/student/advisor-registrations/overview")
    public APIResponse<RegistrationOverviewResponse> getRegistrationOverview(
            @RequestParam UUID semesterPublicId
    ) {
        return APIResponse.<RegistrationOverviewResponse>builder()
                .code(1000)
                .data(advisorRegistrationService.getRegistrationOverview(semesterPublicId))
                .build();
    }

    /**
     * TBM phân công GVHD cho sinh viên (POST /api/registrations/assign-student).
     * Sửa logic lưu lịch sử đăng ký / phân công (không ghi đè đơn cũ):
     * - Khi TBM từ chối đơn đã được GV duyệt hoặc chuyển sang GV khác: đơn cũ chuyển sang HOD_REJECTED.
     * - INSERT một bản ghi mới với trạng thái ASSIGNED_BY_HOD ("Được phân công (TBM phân công)").
     */
    @PostMapping("/api/registrations/assign-student")
    public APIResponse<Void> assignStudentToAdvisor(@RequestBody @Valid AssignStudentRegistrationRequest request) {
        advisorAssignmentService.assignStudent(request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Phân công giảng viên hướng dẫn cho sinh viên thành công")
                .build();
    }
}
