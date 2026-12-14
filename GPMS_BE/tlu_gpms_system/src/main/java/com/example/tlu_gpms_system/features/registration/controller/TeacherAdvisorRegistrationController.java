package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TeacherAdvisorRegistrationController {

    private final TeacherAdvisorRegistrationService registrationService;

    // Lấy danh sách đơn đăng ký theo học kỳ và trạng thái
    @GetMapping("/api/teacher/advisor-registrations")
    public APIResponse<TeacherAdvisorRegistrationListResponse> getAllRegistrations(
            @RequestParam UUID semesterPublicId,
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(required = false) String keyword
    ) {
        return APIResponse.<TeacherAdvisorRegistrationListResponse>builder()
                .code(1000)
                .data(registrationService.getAllRegistrations(semesterPublicId, status, keyword))
                .build();
    }

    // Xem chi tiết đơn đăng ký
    @GetMapping("/api/teacher/advisor-registrations/{publicId}")
    public APIResponse<AdvisorRegistrationResponse> getRegistrationDetail(
            @PathVariable UUID publicId
    ) {
        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .data(registrationService.getRegistrationDetail(publicId))
                .build();
    }

    // Duyệt đơn đăng ký
    @PatchMapping("/api/teacher/advisor-registrations/{publicId}/approve")
    public APIResponse<AdvisorRegistrationResponse> approveRegistration(
            @PathVariable UUID publicId
    ) {
        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .message("Duyệt đơn đăng ký giảng viên hướng dẫn thành công")
                .data(registrationService.approveRegistration(publicId))
                .build();
    }

    // Từ chối đơn đăng ký
    @PatchMapping("/api/teacher/advisor-registrations/{publicId}/reject")
    public APIResponse<AdvisorRegistrationResponse> rejectRegistration(
            @PathVariable UUID publicId
    ) {
        return APIResponse.<AdvisorRegistrationResponse>builder()
                .code(1000)
                .message("Từ chối đơn đăng ký giảng viên hướng dẫn thành công")
                .data(registrationService.rejectRegistration(publicId))
                .build();
    }

    // Lấy deadline đăng ký GVHD theo học kỳ
    @GetMapping("/api/teacher/advisor-registrations/deadline")
    public APIResponse<AdvisorRegistrationDeadlineResponse> getRegistrationDeadline(
            @RequestParam UUID semesterPublicId
    ) {
        return APIResponse.<AdvisorRegistrationDeadlineResponse>builder()
                .code(1000)
                .data(registrationService.getRegistrationDeadline(semesterPublicId))
                .build();
    }
}