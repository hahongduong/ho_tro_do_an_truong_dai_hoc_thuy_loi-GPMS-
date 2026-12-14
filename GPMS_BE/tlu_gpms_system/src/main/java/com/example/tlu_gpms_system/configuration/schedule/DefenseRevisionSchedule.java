package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DefenseRevisionSchedule {

    private final DefenseRevisionService defenseRevisionService;

    /**
     * Bước 14 – Pha 3b: quét yêu cầu nộp lại báo cáo sau bảo vệ (REQUIRED / RETURNED / OVERDUE) theo mốc HOAN_THIEN_HO_SO_SAU_BAO_VE:
     *   - TBM mới cấu hình mốc -> gửi lại thông báo có hạn nộp cụ thể;
     *   - còn <= 3 ngày / <= 1 ngày -> nhắc hạn D3 / D1 (mỗi mốc 1 lần, nhờ lastReminderType);
     *   - hết mốc -> OVERDUE (giữ điểm, đề tài giữ IN_PROGRESS);
     *   - OVERDUE mà mốc được gia hạn -> mở lại và gửi thông báo hạn mới.
     * Chạy định kỳ mỗi 30 phút.
     */
    @Scheduled(cron = "0 */30 * * * ?")
    public void scheduleDefenseRevisionDeadlineScan() {
        try {
            defenseRevisionService.processRevisionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp lại báo cáo sau bảo vệ: {}", e.getMessage(), e);
        }
    }
}
