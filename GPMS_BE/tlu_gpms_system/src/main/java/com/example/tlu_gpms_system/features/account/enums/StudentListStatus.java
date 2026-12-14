package com.example.tlu_gpms_system.features.account.enums;

import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// Cột "Trạng thái" trên bảng danh sách sinh viên (GET /student, xuất Excel) và giá trị bộ lọc status.
// Chỉ để hiển thị, không lưu DB: tính từ thesis_topic (current_stage, status, name) + đơn đăng ký GVHD
// trong StudentRepository.STUDENT_LIST_STATUS. Tên hằng trùng tên ThesisStage / TopicStatus để FE không phải đổi.
// Khác dữ liệu gốc ở 2 chỗ:
// - STAGE_1_REGISTERING_ADVISOR nhưng đã có đơn đăng ký GVHD còn hiệu lực -> STAGE_1_ADVISOR_REQUESTED
// - STAGE_2_TOPIC_CONFIRMED nhưng chưa có tên đề tài (TBM chốt danh sách GVHD đẩy thẳng lên Giai đoạn 2) -> STAGE_1_ADVISOR_ASSIGNED
@Getter
@RequiredArgsConstructor
public enum StudentListStatus {
    STAGE_1_REGISTERING_ADVISOR(ThesisStage.STAGE_1_REGISTERING_ADVISOR.getDescription()),
    STAGE_1_ADVISOR_REQUESTED("Đã gửi đơn đăng ký GVHD"),
    STAGE_1_ADVISOR_ASSIGNED(ThesisStage.STAGE_1_ADVISOR_ASSIGNED.getDescription()),
    STAGE_2_TOPIC_CONFIRMED(ThesisStage.STAGE_2_TOPIC_CONFIRMED.getDescription()),
    STAGE_3_OUTLINE_APPROVED(ThesisStage.STAGE_3_OUTLINE_APPROVED.getDescription()),
    STAGE_4_REPORT_APPROVED(ThesisStage.STAGE_4_REPORT_APPROVED.getDescription()),
    STAGE_5_REVIEW_PASSED(ThesisStage.STAGE_5_REVIEW_PASSED.getDescription()),
    STAGE_6_DEFENSE_COMPLETED(ThesisStage.STAGE_6_DEFENSE_COMPLETED.getDescription()),
    DISQUALIFIED(TopicStatus.DISQUALIFIED.getDescription()),
    CANCELLED(TopicStatus.CANCELLED.getDescription());

    private final String label;

    // Mã do query trả về hoặc FE gửi lên (đã chuẩn hóa hoa); không khớp -> null
    public static StudentListStatus fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (StudentListStatus status : values()) {
            if (status.name().equals(code)) {
                return status;
            }
        }
        return null;
    }
}
