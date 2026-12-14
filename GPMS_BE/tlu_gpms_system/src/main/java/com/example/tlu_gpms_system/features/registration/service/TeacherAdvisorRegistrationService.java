package com.example.tlu_gpms_system.features.registration.service;

import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import java.util.UUID;

public interface TeacherAdvisorRegistrationService {

    // Lấy danh sách đơn đăng ký GVHD
    TeacherAdvisorRegistrationListResponse getAllRegistrations(
            UUID semesterPublicId,
            RegistrationStatus status,
            String keyword
    );

    // Xem chi tiết đơn đăng ký
    AdvisorRegistrationResponse getRegistrationDetail(UUID publicId);

    // Duyệt đơn đăng ký
    AdvisorRegistrationResponse approveRegistration(UUID publicId);

    // Từ chối đơn đăng ký
    AdvisorRegistrationResponse rejectRegistration(UUID publicId);

    // Lấy hạn đăng ký GVHD
    AdvisorRegistrationDeadlineResponse getRegistrationDeadline(UUID semesterPublicId);

    // Scheduled task tự động từ chối các đơn PENDING khi hết hạn đăng ký GVHD
    void processExpiredAdvisorRegistrationDeadlines();
}
