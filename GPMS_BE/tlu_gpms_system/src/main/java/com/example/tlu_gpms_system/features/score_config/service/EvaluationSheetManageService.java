package com.example.tlu_gpms_system.features.score_config.service;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Phiếu chấm điểm (evaluation_sheet / evaluation_detail) và điểm tổng hợp (thesis_score).
 *
 * Dùng nội bộ cho feature khác (defense...), KHÔNG gắn quyền: feature gọi tới đã kiểm tra
 * quyền (đúng GVPB / thành viên Hội đồng) và khung thời gian trước khi gọi.
 */
public interface EvaluationSheetManageService {

    Optional<EvaluationSheet> findSheet(Long topicId, Long evaluatorId, EvaluationType type);

    // Phiếu theo loại của nhiều đề tài (màn danh sách)
    List<EvaluationSheet> findSheetsByTopicIds(Collection<Long> topicIds, EvaluationType type);

    // Phiếu đã nộp (SUBMITTED) theo loại của 1 đề tài
    List<EvaluationSheet> findSubmittedSheets(Long topicId, EvaluationType type);

    boolean hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type);

    /**
     * Cấu trúc Rubric + điểm đã chấm của phiếu (sheet = null: giảng viên chưa lưu phiếu).
     */
    EvaluationSheetDetailResponse getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet);

    /**
     * Tạo mới / cập nhật phiếu của giảng viên cho đề tài.
     * - submit = false: lưu nháp (DRAFT), được bỏ trống tiêu chí, totalScore = null.
     * - submit = true: bắt buộc chấm đủ mọi tiêu chí, tính totalScore = Σ(score * weight / 100), chuyển SUBMITTED.
     * Phiếu đã có thì giữ nguyên Rubric đã dùng lúc tạo (không đổi sang template mới).
     */
    EvaluationSheet saveSheet(ThesisTopic topic,
                              Teacher evaluator,
                              EvaluationTemplate template,
                              List<CriteriaScoreRequest> scores,
                              String generalComment,
                              boolean submit);

    /**
     * Gắn file phiếu chấm tóm tắt Rubric (.docx) vào phiếu, thay file cũ nếu có.
     * Trả về public_id Cloudinary của file cũ (null nếu chưa có) để feature gọi tới tự xóa sau khi commit.
     */
    String replaceSheetFile(Long sheetId, String fileUrl, String fileName, String filePublicId);

    // Xóa phiếu nháp (nếu có) của giảng viên. Phiếu đã nộp thì giữ nguyên.
    void deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type);

    Optional<ThesisScore> findThesisScore(Long topicId);

    List<ThesisScore> findThesisScores(Collection<Long> topicIds);

    /**
     * Ghi điểm Phản biện vào thesis_score (tạo bản ghi nếu chưa có).
     * examinerScore = null: chưa đủ 2 phiếu; examinerPassed = null: chưa có kết quả.
     */
    ThesisScore updateExaminerResult(ThesisTopic topic, BigDecimal examinerScore, Boolean examinerPassed);

    /**
     * Ghi điểm Hướng dẫn vào thesis_score (tạo bản ghi nếu chưa có). advisorScore = null: phiếu GVHD chưa nộp.
     */
    ThesisScore updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore);

    /**
     * Ghi kết quả bảo vệ (Bước 14 – Pha 1b) vào thesis_score: councilScore, finalScore (đã làm tròn).
     * Không đụng examinerScore / examinerPassed của Bước 12.
     */
    ThesisScore updateDefenseResult(ThesisTopic topic, BigDecimal councilScore, BigDecimal finalScore);

    /**
     * Đánh dấu kết quả xét điểm không hợp lệ của 1 phiếu (validForFinal, deviation).
     * Truyền null cả 2 để xóa kết quả xét (chưa đủ dữ liệu).
     */
    void updateSheetValidity(Long sheetId, Boolean validForFinal, BigDecimal deviation);

    // Xóa kết quả xét điểm không hợp lệ trên mọi phiếu của đề tài (dữ liệu chưa đủ để xét)
    void clearSheetValidity(Long topicId);
}
