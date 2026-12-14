package com.example.tlu_gpms_system.features.defense.event;

import com.example.tlu_gpms_system.features.defense.service.DefenseNotificationService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import com.example.tlu_gpms_system.features.score_config.event.EvaluationSheetChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Nghe sự kiện của Bước 14 sau khi transaction nghiệp vụ commit thành công (rollback thì không gửi gì).
 * Lỗi ở đây chỉ ghi log, không ảnh hưởng thao tác đã commit.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefenseEventListener {

    private final DefenseScoreBoardService scoreBoardService;
    private final DefenseNotificationService notificationService;

    // Phiếu chấm (COUNCIL / EXAMINER / ADVISOR) thay đổi -> đẩy bảng điểm realtime
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEvaluationSheetChanged(EvaluationSheetChangedEvent event) {
        try {
            scoreBoardService.broadcastByTopicId(event.topicId());
        } catch (RuntimeException ex) {
            log.warn("Không đẩy được bảng điểm bảo vệ realtime (topicId={}): {}", event.topicId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDefenseCompleted(DefenseCompletedEvent event) {
        if (event.revisionRequired()) {
            // Đã có thông báo yêu cầu nộp lại báo cáo (DefenseRevisionEvent.REQUIRED)
            return;
        }
        try {
            notificationService.notifyDefenseCompleted(event.defenseAssignmentId());
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo kết quả bảo vệ (defenseAssignmentId={}): {}",
                    event.defenseAssignmentId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDefenseRevision(DefenseRevisionEvent event) {
        try {
            notificationService.notifyRevisionEvent(event.revisionId(), event.type());
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo nộp lại báo cáo sau bảo vệ (revisionId={}, type={}): {}",
                    event.revisionId(), event.type(), ex.getMessage());
        }
    }
}
