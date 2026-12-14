package com.example.tlu_gpms_system.features.grade_capstone.enums;

/**
 * Trạng thái hiển thị của phiếu trên màn chấm điểm.
 * NOT_STARTED chỉ để hiển thị (đề tài chưa có phiếu), không lưu DB.
 */
public enum SheetDisplayStatus {
    NOT_STARTED,
    DRAFT,
    SUBMITTED
}
