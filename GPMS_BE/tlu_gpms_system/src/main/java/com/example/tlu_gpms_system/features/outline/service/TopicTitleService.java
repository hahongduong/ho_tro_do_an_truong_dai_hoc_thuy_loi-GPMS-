package com.example.tlu_gpms_system.features.outline.service;

import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;

import java.util.List;
import java.util.UUID;

public interface TopicTitleService {

    // Sinh viên chốt tên đề tài chính thức lần đầu (Giai đoạn 2)
    void confirmInitialTitle(TopicTitleSubmitRequest request);

    // Sinh viên xin đổi tên đề tài (sau khi đã chốt tên chính thức ở Giai đoạn 2)
    void requestChangeTitle(TopicTitleSubmitRequest request);

    // Giảng viên hướng dẫn chính duyệt hoặc từ chối yêu cầu
    void reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request);

    // Sinh viên xem thông tin đề tài và lịch sử chốt / đổi tên của mình
    StudentTopicOverviewResponse getMyTopicAndHistory(UUID semesterPublicId);

    // Giảng viên (chính hoặc đồng hướng dẫn) xem danh sách yêu cầu của sinh viên
    // mình hướng dẫn
    List<TopicTitleHistoryResponse> getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status);

    // Giảng viên (chính hoặc đồng hướng dẫn) xem lịch sử tên của một đề tài cụ thể
    List<TopicTitleHistoryResponse> getTopicHistoryForSupervisor(UUID topicPublicId);

    // Scheduled task tự động quét các đề tài hết hạn chốt tên
    void processExpiredTopicConfirmationDeadlines();
}
