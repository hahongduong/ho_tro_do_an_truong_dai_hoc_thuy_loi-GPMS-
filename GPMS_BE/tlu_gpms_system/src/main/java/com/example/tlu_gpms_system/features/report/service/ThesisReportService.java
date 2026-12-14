package com.example.tlu_gpms_system.features.report.service;

import com.example.tlu_gpms_system.features.report.dto.response.PlagiarismPrecheckResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ThesisReportService {

    /**
     * Pha 1: GVHD chính nộp hoặc cập nhật Phiếu theo dõi tiến độ cho sinh viên
     */
    void submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote);

    /**
     * Pha 2: Sinh viên nộp hoặc nộp lại Báo cáo Final
     */
    void submitFinalReport(MultipartFile file);

    /**
     * Pha 3: GVHD chính kiểm tra đạo văn và thẩm định Báo cáo Final
     */
    void reviewFinalReport(
            UUID finalReportPublicId,
            Double plagiarismRate,
            MultipartFile plagiarismFile,
            FinalReportStatus decision,
            String feedback
    );

    /**
     * Pha 3 (bước phụ): GVHD chính vừa chọn file báo cáo kiểm tra trùng lặp -> đọc file và đối chiếu
     * Mã sinh viên trước khi bấm Lưu. Chỉ đọc, KHÔNG lưu gì.
     */
    PlagiarismPrecheckResponse precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile);

    /**
     * Sinh viên xem thông tin Báo cáo Final, lịch sử các lần nộp và Phiếu theo dõi tiến độ của mình
     */
    ThesisFinalReportResponse getMyFinalReport(UUID semesterPublicId);

    /**
     * Sinh viên xem Phiếu theo dõi tiến độ do GVHD nộp
     */
    ThesisProgressReportResponse getMyProgressReport(UUID semesterPublicId);

    /**
     * GVHD (chính hoặc đồng hướng dẫn) xem danh sách Báo cáo Final của sinh viên mình hướng dẫn
     */
    List<ThesisFinalReportResponse> getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status);

    /**
     * Xem chi tiết một Báo cáo Final kèm lịch sử nộp và Phiếu theo dõi tiến độ
     */
    ThesisFinalReportResponse getFinalReportDetail(UUID finalReportPublicId);

    /**
     * Pha 4: Job tự động quét xử lý vi phạm khi hết hạn nộp Báo cáo Final (NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
     */
    void processExpiredReportSubmissionDeadlines();

    /**
     * Link file Báo cáo Final mới nhất theo từng đề tài (topicId -> url), dùng cho feature khác
     * (Hội đồng xem "Báo cáo sinh viên" khi chấm). Gọi nội bộ, không đặt @PreAuthorize.
     */
    Map<Long, String> findFinalReportFiles(Collection<Long> topicIds);

    /**
     * Tỷ lệ trùng lặp (%) GVHD ghi nhận trên Báo cáo Final theo từng đề tài (topicId -> tỷ lệ); đề tài chưa có tỷ lệ thì
     * không có trong map. Gọi nội bộ, không đặt @PreAuthorize.
     */
    Map<Long, Double> findPlagiarismRates(Collection<Long> topicIds);
}

