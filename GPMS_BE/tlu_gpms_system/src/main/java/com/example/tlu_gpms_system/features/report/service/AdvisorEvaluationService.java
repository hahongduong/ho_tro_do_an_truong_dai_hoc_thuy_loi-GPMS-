package com.example.tlu_gpms_system.features.report.service;

import com.example.tlu_gpms_system.features.report.dto.request.AdvisorEvaluationRequest;
import com.example.tlu_gpms_system.features.report.dto.response.AdvisorEvaluationResponse;

import java.util.List;
import java.util.UUID;

/**
 * GVHD chính chấm phiếu hướng dẫn (ADVISOR) – đầu vào điểm GVHD cho Bước 14 – Pha 1b.
 * Chấm / sửa trong mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI (cùng hạn nộp báo cáo ĐATN & Phiếu theo dõi tiến độ).
 */
public interface AdvisorEvaluationService {

    // Danh sách đề tài mà giảng viên đang đăng nhập là GVHD chính (semesterPublicId null = học kỳ đang diễn ra)
    List<AdvisorEvaluationResponse> getMyAdvisorEvaluations(UUID semesterPublicId);

    // Form chấm phiếu hướng dẫn của 1 đề tài
    AdvisorEvaluationResponse getAdvisorEvaluation(UUID topicPublicId);

    // Lưu nháp / nộp phiếu hướng dẫn, ghi điểm Hướng dẫn và xét lại điểm bảo vệ (nếu đã có Hội đồng)
    void saveAdvisorEvaluation(UUID topicPublicId, AdvisorEvaluationRequest request);
}
