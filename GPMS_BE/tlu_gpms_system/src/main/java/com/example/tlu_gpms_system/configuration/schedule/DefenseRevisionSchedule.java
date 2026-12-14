package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DefenseRevisionSchedule {

    private final DefenseRevisionService defenseRevisionService;

    /**
     * Bước 14 – Pha 3b: quét yêu cầu nộp lại báo cáo sau bảo vệ (REQUIRED / RETURNED / SUBMITTED / OVERDUE)
     * theo mốc HOAN_THIEN_HO_SO_SAU_BAO_VE:
     *   - TBM mới cấu hình mốc -> gửi lại thông báo có hạn nộp cụ thể;
     *   - còn <= 3 ngày / <= 1 ngày -> nhắc hạn D3 / D1 (mỗi mốc 1 lần, nhờ lastReminderType);
     *   - hết mốc mà chưa được duyệt -> OVERDUE (giữ điểm, đề tài DISQUALIFIED);
     *   - OVERDUE mà mốc được gia hạn -> mở lại và gửi thông báo hạn mới.
     * Chạy mỗi phút để sinh viên thấy kết quả Không đạt ngay sau khi hết hạn.
     */
    @Scheduled(cron = "0 * * * * ?")
    // Chạy thêm 1 lần ngay khi ứng dụng khởi động xong: bản quá hạn trong lúc server tắt được xử lý luôn
    @EventListener(ApplicationReadyEvent.class)
    public void scheduleDefenseRevisionDeadlineScan() {
        try {
            defenseRevisionService.processRevisionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp lại báo cáo sau bảo vệ: {}", e.getMessage(), e);
        }
    }
}
