package com.example.tlu_gpms_system.features.outline.service;

import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface ThesisOutlineService {

    // Sinh viên nộp hoặc nộp lại đề cương (Pha 2)
    void submitOutline(MultipartFile file, String submissionNote, String title);

    // Giảng viên nhận xét thẩm định đề cương (Pha 3)
    void reviewOutline(UUID outlinePublicId, OutlineReviewRequest request);

    // Giảng viên hướng dẫn chính viết nhận xét góp ý đề cương (Pha 3b)
    void writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request);

    // Sinh viên xem thông tin đề cương và lịch sử các lần nộp của mình
    ThesisOutlineResponse getMyOutline(UUID semesterPublicId);

    // Giảng viên nhận xét xem danh sách đề cương được phân công trong học kỳ
    List<ThesisOutlineResponse> getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status);

    // Giảng viên hướng dẫn (chính và đồng hướng dẫn) xem danh sách đề cương của sinh viên mình hướng dẫn
    List<ThesisOutlineResponse> getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status);

    // Xem chi tiết đề cương kèm lịch sử các lần nộp
    ThesisOutlineResponse getOutlineDetail(UUID outlinePublicId);

    // Scheduled task tự động quét các đề tài quá hạn nộp đề cương (Pha 4)
    void processExpiredOutlineSubmissionDeadlines();
}

