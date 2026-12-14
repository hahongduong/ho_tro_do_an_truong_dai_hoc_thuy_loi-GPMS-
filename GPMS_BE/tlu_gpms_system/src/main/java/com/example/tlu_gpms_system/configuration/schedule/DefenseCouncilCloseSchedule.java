package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilCloseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DefenseCouncilCloseSchedule {

    private final DefenseCouncilCloseService councilCloseService;

    /**
     * Đóng Hội đồng đã hết khung chấm phản biện mà không còn sinh viên chờ (đã bảo vệ xong / trượt phản biện).
     * Chạy mỗi giờ.
     */
    @Scheduled(cron = "0 15 * * * ?")
    public void scheduleCloseFinishedCouncils() {
        try {
            int closed = councilCloseService.closeCouncilsAfterReviewWindow();
            if (closed > 0) {
                log.info("Đã đóng {} Hội đồng không còn sinh viên chờ xử lý", closed);
            }
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task đóng Hội đồng: {}", e.getMessage(), e);
        }
    }
}
