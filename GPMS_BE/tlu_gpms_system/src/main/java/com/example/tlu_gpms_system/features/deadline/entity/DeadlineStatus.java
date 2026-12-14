package com.example.tlu_gpms_system.features.deadline.entity;

/**
 * Trạng thái của mốc thời hạn trong học kỳ:
 * - NOT_STARTED: Chưa đến ngày bắt đầu (now < start_date)
 * - IN_PROGRESS: Đang mở cho phép thực hiện (start_date <= now <= end_date)
 * - COMPLETED: Đã kết thúc (now > end_date)
 * - EXTENDED: Được gia hạn thêm thời gian
 */
public enum DeadlineStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
    EXTENDED
}

