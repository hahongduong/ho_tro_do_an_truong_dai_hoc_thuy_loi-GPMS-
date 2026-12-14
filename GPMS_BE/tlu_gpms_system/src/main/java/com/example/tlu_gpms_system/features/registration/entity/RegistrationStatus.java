package com.example.tlu_gpms_system.features.registration.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Trạng thái của đơn đăng ký Giảng viên Hướng dẫn (GVHD).
 * Phục vụ cho:
 * 1. Màn hình Sinh viên xem lịch sử và trạng thái đơn đăng ký.
 * 2. Màn hình Giảng viên lọc và duyệt/từ chối đơn đăng ký.
 */
@Getter
@RequiredArgsConstructor
public enum RegistrationStatus {

    /**
     * Chờ duyệt: Sinh viên đã gửi đơn, đang chờ GVHD phản hồi.
     * Ở trạng thái này sinh viên được phép sửa đề tài sơ bộ và đổi GVHD.
     */
    PENDING("Chờ duyệt"),

    /**
     * GV đã chấp thuận: Giảng viên đồng ý tiếp nhận sơ bộ, chờ Trưởng bộ môn thẩm định và chốt.
     */
    TEACHER_APPROVED("GV đã chấp thuận"),

    /**
     * Đã từ chối: Giảng viên từ chối tiếp nhận (sinh viên được nộp đơn mới nếu còn hạn).
     */
    REJECTED("Đã từ chối"),

    /**
     * TBM đã duyệt: Trưởng bộ môn phê chuẩn chính thức giảng viên mà sinh viên đã đăng ký.
     */
    HOD_APPROVED("TBM đã duyệt"),

    /**
     * TBM từ chối: Trưởng bộ môn từ chối đơn GV đã duyệt sơ bộ (TEACHER_APPROVED) để cân bằng tải.
     * Không chiếm chỉ tiêu, chỉ còn giá trị lịch sử; TBM phân công GV mới bằng đơn ASSIGNED_BY_HOD.
     */
    HOD_REJECTED("TBM từ chối"),

    /**
     * TBM phân công: Trưởng bộ môn trực tiếp chỉ định hoặc phân công lại sang giảng viên khác để cân bằng tải.
     */
    ASSIGNED_BY_HOD("TBM phân công");

    private final String description;
}
