package com.example.tlu_gpms_system.features.score_config.event;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;

/**
 * Phát ra mỗi khi một phiếu chấm được lưu nháp / nộp (EvaluationSheetManageService.saveSheet).
 * Feature defense nghe sự kiện này sau khi transaction commit để đẩy bảng điểm realtime.
 * Value object nội bộ, chỉ chứa id (không giữ entity để tránh lazy loading ngoài transaction).
 */
public record EvaluationSheetChangedEvent(Long topicId, EvaluationType type) {
}
