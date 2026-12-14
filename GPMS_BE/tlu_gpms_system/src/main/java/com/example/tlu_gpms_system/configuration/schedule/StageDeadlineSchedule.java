package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.outline.service.ThesisOutlineService;
import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StageDeadlineSchedule {

    private final TopicTitleService topicTitleService;
    private final ThesisOutlineService thesisOutlineService;
    private final TeacherAdvisorRegistrationService teacherAdvisorRegistrationService;
    private final ThesisReportService thesisReportService;

    /**
     * Tự động quét và từ chối các đơn đăng ký GVHD đang PENDING khi hết hạn DANG_KY_GVHD
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleAdvisorRegistrationDeadlineScan() {
        try {
            teacherAdvisorRegistrationService.processExpiredAdvisorRegistrationDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn đăng ký GVHD: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động quét và xử lý các đề tài khi hết mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG
     * (mốc dùng chung cho chốt tên / đổi tên đề tài và nộp đề cương).
     * Chạy tuần tự trong cùng một task để đảm bảo thứ tự:
     *   1. Quét chốt tên trước: loại các đề tài chưa có tên chính thức.
     *   2. Quét đề cương sau: xử lý các đề tài còn lại.
     * Mỗi bước có try/catch riêng, bước 1 lỗi thì bước 2 vẫn chạy.
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleTopicTitleAndOutlineDeadlineScan() {
        try {
            topicTitleService.processExpiredTopicConfirmationDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn chốt tên đề tài: {}", e.getMessage(), e);
        }

        try {
            thesisOutlineService.processExpiredOutlineSubmissionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp đề cương: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động quét và xử lý các đề tài khi hết hạn nộp báo cáo Final (NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleReportSubmissionDeadlineScan() {
        try {
            thesisReportService.processExpiredReportSubmissionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp báo cáo Final: {}", e.getMessage(), e);
        }
    }
}

