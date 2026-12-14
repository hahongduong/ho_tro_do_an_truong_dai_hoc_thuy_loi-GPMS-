package com.example.tlu_gpms_system.features.outline.service.helper;

import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Helper chuyển đổi thông tin mốc thời hạn nộp tên đề tài / nộp đề cương (GĐ 2)
 * sang định dạng thống nhất với tổng quan đăng ký GVHD ở GĐ 1 để trả về cho Frontend.
 */
public final class OutlineDeadlineHelper {

    private OutlineDeadlineHelper() {
    }

    /**
     * Trích xuất thông tin deadline và tính trạng thái mở/đóng/gia hạn tại thời điểm hiện tại.
     */
    public static DeadlineSnapshot resolve(Optional<SemesterDeadline> deadlineOpt) {
        if (deadlineOpt == null
                || deadlineOpt.isEmpty()
                || (deadlineOpt.get().getStartDate() == null && deadlineOpt.get().getEndDate() == null)) {
            return new DeadlineSnapshot(null, null, null, null, "NOT_CONFIGURED");
        }

        SemesterDeadline deadline = deadlineOpt.get();
        String deadlineName = deadline.getTemplate() != null ? deadline.getTemplate().getName() : null;
        LocalDateTime startDate = deadline.getStartDate();
        LocalDateTime endDate = deadline.getEndDate();
        boolean isActive = startDate != null && endDate != null;

        String deadlineStatus;
        if (!isActive) {
            deadlineStatus = "INACTIVE";
        } else if (deadline.getStatus() == DeadlineStatus.COMPLETED) {
            deadlineStatus = "CLOSED";
        } else {
            LocalDateTime now = LocalDateTime.now();
            if (deadline.getStatus() == DeadlineStatus.EXTENDED) {
                if (now.isAfter(endDate)) {
                    deadlineStatus = "CLOSED";
                } else if (now.isBefore(startDate)) {
                    deadlineStatus = "NOT_STARTED";
                } else {
                    deadlineStatus = "EXTENDED";
                }
            } else if (now.isBefore(startDate)) {
                deadlineStatus = "NOT_STARTED";
            } else if (now.isAfter(endDate)) {
                deadlineStatus = "CLOSED";
            } else {
                deadlineStatus = "OPEN";
            }
        }

        return new DeadlineSnapshot(deadlineName, startDate, endDate, isActive, deadlineStatus);
    }

    /**
     * Bản chụp thông tin deadline trả về kèm trong Response DTO của phân hệ đề cương.
     */
    public record DeadlineSnapshot(
            String deadlineName,
            LocalDateTime deadlineStartDate,
            LocalDateTime deadlineEndDate,
            Boolean deadlineActive,
            String deadlineStatus
    ) {
    }
}

