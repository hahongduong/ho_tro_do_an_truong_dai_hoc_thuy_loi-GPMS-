package com.example.tlu_gpms_system.features.score_config.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Loại phiếu chấm điểm (đầu điểm) của đồ án tốt nghiệp.
 * Dùng chung cho biểu mẫu Rubric (EvaluationTemplate) và phiếu chấm (EvaluationSheet).
 */
@Getter
@RequiredArgsConstructor
public enum EvaluationType {

    /**
     * Phiếu hướng dẫn: do GVHD chính (thesis_topic.lecturer) chấm, mỗi đề tài 1 phiếu.
     */
    ADVISOR("Phiếu hướng dẫn"),

    /**
     * Phiếu phản biện: do Giảng viên phản biện chấm, mỗi đề tài 2 phiếu.
     * Không dùng tên REVIEWER để tránh nhầm với Giáo viên nhận xét đề cương (COMMENTING_LECTURER).
     */
    EXAMINER("Phiếu phản biện"),

    /**
     * Phiếu hội đồng: do thành viên Hội đồng (Chủ tịch, Thư ký, Ủy viên) chấm, mỗi đề tài tối đa 5 phiếu.
     */
    COUNCIL("Phiếu hội đồng");

    private final String description;
}
