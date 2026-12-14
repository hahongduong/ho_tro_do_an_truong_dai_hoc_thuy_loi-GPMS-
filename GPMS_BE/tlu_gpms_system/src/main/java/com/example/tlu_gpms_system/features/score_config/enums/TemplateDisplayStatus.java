package com.example.tlu_gpms_system.features.score_config.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái hiển thị của rubric. Không lưu DB: tính ra từ "Từ kỳ" / "Đến kỳ" so với ngày hôm nay
 * (xem TemplateStatusRules), nên không cần job đổi trạng thái khi đến ngày.
 */
@Getter
@RequiredArgsConstructor
public enum TemplateDisplayStatus {

    // from_semester = null
    DRAFT("Nháp"),

    // "Từ kỳ" chưa bắt đầu: from.start_date > hôm nay
    SCHEDULED("Sắp áp dụng"),

    // from.start_date <= hôm nay và (to_semester = null hoặc to.end_date >= hôm nay)
    ACTIVE("Đang áp dụng"),

    // "Đến kỳ" đã kết thúc: to.end_date < hôm nay
    EXPIRED("Hết áp dụng");

    private final String description;
}
