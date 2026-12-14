package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.AssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchAssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerDecisionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilExaminerBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerReviewViewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyExaminerAssignmentResponse;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 12 (Inter 3): Phân công Giảng viên phản biện, lịch phản biện, quyết định & chấm điểm phản biện.
 */
public interface ExaminerReviewService {

    // ----- Thành viên Hội đồng (Chủ tịch / Thư ký / Ủy viên) -----

    List<MyCouncilResponse> getMyCouncils(String semesterId);

    CouncilExaminerBoardResponse getCouncilExaminerBoard(UUID councilPublicId);

    // Chủ tịch / Thư ký xem nhận xét phản biện của từng sinh viên trong Hội đồng
    ExaminerReviewViewResponse getExaminerReviews(UUID defenseAssignmentPublicId);

    // Pha 1: Chủ tịch / Thư ký phân công 2 GVPB
    void assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request);

    // Pha 1: Chủ tịch / Thư ký lưu phân công GVPB cho nhiều sinh viên 1 lần; trả về số sinh viên có thay đổi
    int batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request);

    // ----- Giảng viên phản biện -----

    List<MyExaminerAssignmentResponse> getMyExaminerAssignments(String semesterId);

    // Pha 2: GVPB tạo / sửa lịch phản biện cho suất của mình (2 GVPB có lịch độc lập)
    void scheduleExaminerReview(UUID examinerAssignmentPublicId, ScheduleExaminerReviewRequest request);

    // Pha 3: Form chấm phản biện
    ExaminerEvaluationResponse getMyEvaluation(UUID examinerAssignmentPublicId);

    // Pha 3: GVPB xuất phiếu chấm tóm tắt Rubric (.docx) của mình
    RubricSheetFile exportMyEvaluation(UUID examinerAssignmentPublicId);

    // Pha 3: Lưu nháp / nộp phiếu EXAMINER (kèm quyết định nếu có)
    void saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request);

    // Pha 3: Quyết định Đồng ý / Không đồng ý cho sinh viên ra Hội đồng
    void decide(UUID examinerAssignmentPublicId, ExaminerDecisionRequest request);

    // Pha 3: Upload file bản mềm nhận xét phản biện (tùy chọn)
    void uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file);

    /**
     * Job hệ thống (không gắn quyền, chỉ gọi từ scheduler): thu hồi role EXAMINER của các tài khoản
     * không còn suất phản biện nào trong học kỳ chưa kết thúc.
     *
     * @return số tài khoản bị thu hồi role
     */
    int revokeExpiredExaminerRoles();
}
