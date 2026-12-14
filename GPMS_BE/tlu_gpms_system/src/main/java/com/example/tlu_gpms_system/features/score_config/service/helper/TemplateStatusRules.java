package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.time.LocalDate;

/**
 * Quy tắc trạng thái hiển thị và quyền thao tác của rubric.
 *
 * Trạng thái KHÔNG lưu DB, suy ra từ khoảng học kỳ áp dụng so với ngày hiện tại:
 * - DRAFT     : from_semester = null
 * - SCHEDULED : "Từ kỳ" chưa bắt đầu (from.start_date > hôm nay)
 * - ACTIVE    : from.start_date <= hôm nay và ("Đến kỳ" null hoặc to.end_date >= hôm nay)
 * - EXPIRED   : "Đến kỳ" đã kết thúc (to.end_date < hôm nay)
 *
 * hasSheets = rubric đã có phiếu chấm sử dụng (ở bất kỳ kỳ nào).
 */
public final class TemplateStatusRules {

    private TemplateStatusRules() {
    }

    // Tính trạng thái từ "Từ kỳ" / "Đến kỳ" của rubric
    public static TemplateDisplayStatus resolveStatus(Semester fromSemester, Semester toSemester, LocalDate today) {
        return resolveStatus(
                fromSemester == null ? null : fromSemester.getStartDate(),
                toSemester == null ? null : toSemester.getEndDate(),
                today);
    }

    /**
     * Tính trạng thái từ ngày bắt đầu của "Từ kỳ" và ngày kết thúc của "Đến kỳ".
     * fromStart null = Nháp; toEnd null = chưa xác định kỳ kết thúc.
     */
    public static TemplateDisplayStatus resolveStatus(LocalDate fromStart, LocalDate toEnd, LocalDate today) {
        if (fromStart == null) {
            return TemplateDisplayStatus.DRAFT;
        }
        if (fromStart.isAfter(today)) {
            return TemplateDisplayStatus.SCHEDULED;
        }
        if (toEnd != null && toEnd.isBefore(today)) {
            return TemplateDisplayStatus.EXPIRED;
        }
        return TemplateDisplayStatus.ACTIVE;
    }

    // Rubric đã áp dụng và chưa hết áp dụng (Sắp áp dụng hoặc Đang áp dụng)
    public static boolean isApplied(TemplateDisplayStatus status) {
        return status == TemplateDisplayStatus.SCHEDULED || status == TemplateDisplayStatus.ACTIVE;
    }

    // Sửa nội dung: Nháp, hoặc đã áp dụng (chưa hết áp dụng) nhưng chưa có phiếu chấm nào dùng
    public static boolean canEdit(TemplateDisplayStatus status, boolean hasSheets) {
        return status == TemplateDisplayStatus.DRAFT || (isApplied(status) && !hasSheets);
    }

    // Áp dụng: chỉ rubric Nháp và đã hợp lệ (tổng trọng số = 100%, nhóm nào cũng có tiêu chí)
    public static boolean canApply(TemplateDisplayStatus status, boolean readyToApply) {
        return status == TemplateDisplayStatus.DRAFT && readyToApply;
    }

    // Sửa "Từ kỳ": rubric đã áp dụng (chưa hết áp dụng) và chưa có phiếu chấm
    public static boolean canChangeFromSemester(TemplateDisplayStatus status, boolean hasSheets) {
        return isApplied(status) && !hasSheets;
    }

    // Sửa "Đến kỳ": rubric đã áp dụng (chưa hết áp dụng); kỳ đã có phiếu không được rời khoảng (R5, kiểm tra khi lưu)
    public static boolean canChangeToSemester(TemplateDisplayStatus status) {
        return isApplied(status);
    }

    // Hủy áp dụng (quay về Nháp): rubric đã áp dụng (chưa hết áp dụng) và chưa có phiếu chấm
    public static boolean canCancelApply(TemplateDisplayStatus status, boolean hasSheets) {
        return isApplied(status) && !hasSheets;
    }

    // Xóa: chỉ rubric Nháp
    public static boolean canDelete(TemplateDisplayStatus status) {
        return status == TemplateDisplayStatus.DRAFT;
    }
}
