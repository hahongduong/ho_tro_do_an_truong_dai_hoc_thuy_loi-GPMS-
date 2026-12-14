package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterSchedule {

    private final SemesterService semesterService;

    /**
     * Tự động kiểm tra và khởi tạo học kỳ khi ứng dụng khởi động thành công
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        log.info("Hệ thống khởi động: Bắt đầu kiểm tra và tự động khởi tạo học kỳ...");
        try {
            semesterService.autoSyncSemesters();
        } catch (Exception e) {
            log.error("Lỗi khi tự động khởi tạo học kỳ lúc khởi động: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động chạy hàng ngày lúc 00:00:00 (nửa đêm)
     * Khi đến thời gian của kỳ mới:
     * - Tự động thêm học kỳ mới vào database nếu chưa có và bắt đầu (chuyển sang ONGOING)
     * - Tự động kết thúc kỳ cũ (chuyển sang COMPLETED)
     * - Tự động chuẩn bị trước kỳ tiếp theo (UPCOMING) để người dùng có thể điều chỉnh thời gian
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void scheduleDailySemesterSync() {
        log.info("Scheduled task: Bắt đầu đồng bộ và cập nhật trạng thái học kỳ theo thời gian...");
        try {
            semesterService.autoSyncSemesters();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task đồng bộ học kỳ: {}", e.getMessage(), e);
        }
    }
}
