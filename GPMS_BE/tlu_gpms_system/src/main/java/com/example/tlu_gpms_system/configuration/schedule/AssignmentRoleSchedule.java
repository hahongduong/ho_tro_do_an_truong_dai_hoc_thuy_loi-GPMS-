package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.defense.service.ExaminerReviewService;
import com.example.tlu_gpms_system.features.outline.service.CommentingAssignmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tự động thu hồi các role cấp theo phân công khi học kỳ kết thúc:
 * - COMMENTING_LECTURER (Giảng viên nhận xét đề cương)
 * - EXAMINER (Giảng viên phản biện)
 *
 * Giảng viên bị thu hồi khi mọi phân công tương ứng đều thuộc học kỳ đã kết thúc (endDate < hôm nay).
 * Giảng viên vẫn còn phân công ở học kỳ chưa kết thúc thì giữ role.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AssignmentRoleSchedule {

    private final CommentingAssignmentService commentingAssignmentService;
    private final ExaminerReviewService examinerReviewService;

    /**
     * Chạy 1 lần khi khởi động (phòng trường hợp server tắt lúc nửa đêm nên bỏ lỡ lần chạy hằng ngày).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        revokeAll();
    }

    /**
     * Chạy hằng ngày lúc 00:10, sau job đồng bộ trạng thái học kỳ (SemesterSchedule, 00:00).
     */
    @Scheduled(cron = "0 10 0 * * ?")
    public void scheduleDailyRevoke() {
        revokeAll();
    }

    // Mỗi role chạy riêng try/catch: lỗi của role này không chặn việc thu hồi role kia
    private void revokeAll() {
        try {
            int revoked = commentingAssignmentService.revokeExpiredCommentingLecturerRoles();
            if (revoked > 0) {
                log.info("Đã thu hồi role COMMENTING_LECTURER của {} tài khoản do học kỳ đã kết thúc", revoked);
            }
        } catch (Exception e) {
            log.error("Lỗi khi thu hồi role COMMENTING_LECTURER hết học kỳ: {}", e.getMessage(), e);
        }

        try {
            int revoked = examinerReviewService.revokeExpiredExaminerRoles();
            if (revoked > 0) {
                log.info("Đã thu hồi role EXAMINER của {} tài khoản do học kỳ đã kết thúc", revoked);
            }
        } catch (Exception e) {
            log.error("Lỗi khi thu hồi role EXAMINER hết học kỳ: {}", e.getMessage(), e);
        }
    }
}
