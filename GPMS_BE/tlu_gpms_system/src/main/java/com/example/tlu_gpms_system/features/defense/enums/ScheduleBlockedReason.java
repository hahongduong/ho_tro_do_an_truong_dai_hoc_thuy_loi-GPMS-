package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Lý do giảng viên đang xem không xếp được ca bảo vệ trong Hội đồng (màn Lịch bảo vệ).
 * Xét theo thứ tự: quyền -> trạng thái Hội đồng -> mốc tổ chức bảo vệ -> đã hết thời gian phản biện.
 */
@Getter
@RequiredArgsConstructor
public enum ScheduleBlockedReason {
    NO_PERMISSION("Vai trò của bạn trong Hội đồng không có quyền xếp ca bảo vệ"),
    COUNCIL_NOT_PUBLISHED("Hội đồng chưa được công bố"),
    DEADLINE_NOT_CONFIGURED("Học kỳ chưa thiết lập mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN"),
    REVIEW_DEADLINE_NOT_CONFIGURED("Học kỳ chưa thiết lập mốc Giảng viên phản biện nộp nhận xét"),
    // Phân ca chỉ mở khi đã hết thời gian phản biện
    REVIEW_NOT_ENDED("Chưa hết thời gian phản biện, chưa thể phân ca bảo vệ");

    private final String description;
}
