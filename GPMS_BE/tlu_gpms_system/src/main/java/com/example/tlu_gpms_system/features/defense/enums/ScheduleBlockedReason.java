package com.example.tlu_gpms_system.features.defense.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Lý do giảng viên đang xem không xếp được ca bảo vệ trong Hội đồng (màn Lịch bảo vệ).
 * Xét theo thứ tự: quyền -> trạng thái Hội đồng -> mốc tổ chức bảo vệ.
 */
@Getter
@RequiredArgsConstructor
public enum ScheduleBlockedReason {
    NO_PERMISSION("Vai trò của bạn trong Hội đồng không có quyền xếp ca bảo vệ"),
    COUNCIL_NOT_PUBLISHED("Hội đồng chưa được công bố"),
    DEADLINE_NOT_CONFIGURED("Học kỳ chưa thiết lập mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN");

    private final String description;
}
