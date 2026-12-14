package com.example.tlu_gpms_system.features.registration.service;

import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import java.util.List;
import java.util.UUID;

public interface AdvisorRegistrationService {
    AdvisorRegistrationResponse getCurrentRegistration();
    List<AdvisorRegistrationResponse> getRegistrationHistory(UUID semesterPublicId);
    List<AvailableAdvisorResponse> getAvailableAdvisors(UUID semesterPublicId);
    AdvisorRegistrationResponse submit(SubmitAdvisorRegistrationRequest request);
    AdvisorRegistrationResponse update(UpdateAdvisorRegistrationRequest request);
    RegistrationOverviewResponse getRegistrationOverview(UUID semesterPublicId);
    long countActiveRegistrationsByLecturer(Long semesterId, Long lecturerId);
    long countUsedQuotaByLecturer(Long semesterId, Long lecturerId);
    // Số đơn PENDING (sinh viên đã gửi, giảng viên chưa xử lý) của giảng viên trong kỳ
    long countPendingRegistrationsByLecturer(Long semesterId, Long lecturerId);

    boolean hasRegistrationsWithLecturer(Long lecturerId);

    /**
     * Tự động từ chối tất cả các đơn đăng ký PENDING gửi tới giảng viên khi giảng viên đã đủ/hết chỉ tiêu
     * (áp dụng cả khi giảng viên duyệt đơn và khi TBM giảm max_students trong semester_advisor).
     * Gửi thông báo hệ thống đến từng sinh viên có đơn bị từ chối.
     */
    void autoRejectPendingForLecturerWhenQuotaFull(Long semesterId, Long lecturerId);
}

