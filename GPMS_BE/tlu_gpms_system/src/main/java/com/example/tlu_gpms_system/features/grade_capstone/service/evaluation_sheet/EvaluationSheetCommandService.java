package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;

/**
 * Thao tác ghi nội bộ của chấm điểm, mỗi method chạy trong transaction riêng (REQUIRES_NEW).
 * Không phải API: chỉ được gọi từ các service chấm điểm, không gắn @PreAuthorize.
 */
public interface EvaluationSheetCommandService {

    /**
     * Tạo phiếu chấm DRAFT trong transaction riêng và commit ngay.
     * Nếu phiếu đã được request khác tạo trước thì ném DataIntegrityViolationException (vi phạm ràng buộc duy nhất),
     * transaction gọi tới vẫn dùng tiếp được.
     *
     * @return id của phiếu vừa tạo
     */
    Long createSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, EvaluationType type);

    /**
     * Tạo dòng điểm tổng hợp (rỗng) của đề tài trong transaction riêng và commit ngay.
     * Nếu request khác đã tạo trước thì ném DataIntegrityViolationException (thesis_topic_id là duy nhất),
     * transaction gọi tới vẫn dùng tiếp được. Chỉ ThesisScoreService gọi method này.
     */
    void createThesisScore(ThesisTopic topic);

    /**
     * Gửi thông báo trong transaction riêng, lỗi khi gửi không ảnh hưởng transaction gọi tới.
     */
    void sendNotification(String message, Account recipient);
}
