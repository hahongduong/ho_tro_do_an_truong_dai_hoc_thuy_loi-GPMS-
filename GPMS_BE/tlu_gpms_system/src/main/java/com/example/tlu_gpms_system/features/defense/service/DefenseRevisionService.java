package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.DefenseRevisionReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilRevisionItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseRevisionResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 14 – Pha 3b (Inter 3): Sinh viên nộp lại báo cáo cuối cùng sau bảo vệ, Thư ký / Chủ tịch duyệt.
 */
public interface DefenseRevisionService {

    // Sinh viên xem yêu cầu chỉnh sửa của mình (semesterId null = yêu cầu mới nhất). Không có thì trả null.
    DefenseRevisionResponse getMyRevision(String semesterId);

    // Sinh viên nộp bản sửa (file báo cáo đã sửa bắt buộc, file giải trình tùy chọn)
    void submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote);

    // Màn Hội đồng / TBM: kết quả bảo vệ + cột "Chỉnh sửa sau bảo vệ" của mọi sinh viên trong Hội đồng
    List<CouncilRevisionItemResponse> getCouncilRevisions(UUID councilPublicId);

    // Thư ký / Chủ tịch (TBM, ADMIN chỉ xem) xem chi tiết 1 yêu cầu kèm lịch sử nộp
    DefenseRevisionResponse getRevisionDetail(UUID revisionPublicId);

    // Thư ký / Chủ tịch duyệt (APPROVED) hoặc trả lại (RETURNED) bản sửa
    void reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request);

    /**
     * Tạo yêu cầu chỉnh sửa khi "Hoàn tất bảo vệ" (Đạt + biên bản revisionRequired = true).
     * Gọi nội bộ trong transaction của completeDefense, không đặt @PreAuthorize.
     */
    DefenseRevision createRevision(DefenseAssignment assignment, DefenseMinutes minutes);

    /**
     * Job định kỳ (không có người đăng nhập, không đặt @PreAuthorize):
     * gửi lại hạn nộp khi TBM mới cấu hình mốc, nhắc hạn D3 / D1, chuyển OVERDUE khi hết mốc.
     */
    void processRevisionDeadlines();
}
