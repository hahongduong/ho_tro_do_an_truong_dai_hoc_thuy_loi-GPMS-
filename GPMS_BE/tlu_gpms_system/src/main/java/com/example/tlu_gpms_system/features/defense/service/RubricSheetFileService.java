package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;

/**
 * Phiếu chấm tóm tắt Rubric (.docx) của GVPB (EXAMINER) và thành viên Hội đồng (COUNCIL).
 *
 * Dùng nội bộ cho ExaminerReviewService / DefenseEvaluationService, KHÔNG gắn quyền:
 * service gọi tới đã kiểm tra đúng GVPB / thành viên Hội đồng trước khi gọi.
 */
public interface RubricSheetFileService {

    /**
     * Sinh file phiếu chấm từ dữ liệu hiện tại (sheet = null: phiếu trắng theo Rubric của template).
     * question1 / question2 chỉ dùng cho phiếu GVPB.
     */
    RubricSheetFile render(EvaluationTemplate template, EvaluationSheet sheet, Teacher evaluator,
                           ThesisTopic topic, String question1, String question2);

    /**
     * Sinh file phiếu chấm của phiếu vừa nộp, upload Cloudinary và gắn vào phiếu (thay file cũ).
     * Lỗi sinh / upload file chỉ ghi log, không chặn việc lưu điểm.
     */
    void storeSubmittedSheetFile(EvaluationSheet sheet, Teacher evaluator, ThesisTopic topic,
                                 String question1, String question2);
}
