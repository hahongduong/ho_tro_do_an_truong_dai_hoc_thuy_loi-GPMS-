package com.example.tlu_gpms_system.features.outline.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Các mốc tiến trình tuần tự của đồ án tốt nghiệp (Stage-Gate Pipeline).
 * Sinh viên bắt buộc phải hoàn thành giai đoạn trước mới được mở quyền làm giai đoạn kế tiếp.
 */
@Getter
@RequiredArgsConstructor
public enum ThesisStage {

    /**
     * Mốc khởi tạo: Sinh viên có tên trong danh sách đợt đồ án của kỳ (import từ Excel), đang thực hiện đăng ký GVHD.
     */
    STAGE_1_REGISTERING_ADVISOR("Chưa đăng ký GVHD", 0),

    /**
     * Giai đoạn 1 hoàn tất: Đã hoàn tất phân công GVHD chính thức (TBM đã chốt danh sách).
     */
    STAGE_1_ADVISOR_ASSIGNED("Đã phân công GVHD", 1),

    /**
     * Giai đoạn 2 hoàn tất: Đã chốt tên đề tài chính thức.
     */
    STAGE_2_TOPIC_CONFIRMED("Đã chốt tên đề tài", 2),

    /**
     * Giai đoạn 3 hoàn tất: Đề cương đã được GV nhận xét duyệt ĐẠT.
     */
    STAGE_3_OUTLINE_APPROVED("Đã duyệt đề cương", 3),

    /**
     * Giai đoạn 4 hoàn tất: Báo cáo final đã được GVHD duyệt cho phép ra phản biện.
     */
    STAGE_4_REPORT_APPROVED("Đã duyệt báo cáo", 4),

    /**
     * Giai đoạn 5 hoàn tất: Đạt yêu cầu phản biện (được phép ra bảo vệ trước Hội đồng).
     */
    STAGE_5_REVIEW_PASSED("Đạt phản biện", 5),

    /**
     * Giai đoạn 6 hoàn tất: Đã hoàn thành bảo vệ trước Hội đồng.
     */
    STAGE_6_DEFENSE_COMPLETED("Đã bảo vệ hội đồng", 6);

    private final String description;
    private final int order;
}
