package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilCloseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseCouncilCloseServiceImpl implements DefenseCouncilCloseService {

    // Không còn việc gì cho Hội đồng: đã bảo vệ xong, hoặc trượt phản biện và hết hạn để GVPB đổi kết quả
    private static final Set<DefenseStatus> FINISHED_STATUSES =
            EnumSet.of(DefenseStatus.COMPLETED, DefenseStatus.FAILED_REVIEW);

    private final DefenseCouncilRepository councilRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final DeadlineCheckService deadlineCheckService;
    private final PlatformTransactionManager transactionManager;

    // Không đặt @Transactional ở đây: mỗi Hội đồng chạy trong 1 transaction riêng (khóa ngắn, lỗi không lan)
    @Override
    public int closeCouncilsAfterReviewWindow() {
        TransactionTemplate perCouncil = new TransactionTemplate(transactionManager);
        perCouncil.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        perCouncil.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        int closed = 0;
        for (Long councilId : councilRepository.findIdsByStatus(CouncilStatus.PUBLISHED)) {
            try {
                if (Boolean.TRUE.equals(perCouncil.execute(status -> closeIfFinished(councilId)))) {
                    closed++;
                }
            } catch (RuntimeException ex) {
                log.error("Không đóng được Hội đồng (councilId={}): {}", councilId, ex.getMessage(), ex);
            }
        }
        return closed;
    }

    private boolean closeIfFinished(Long councilId) {
        DefenseCouncil council = councilRepository.findByIdForUpdate(councilId).orElse(null);
        if (council == null || council.getStatus() != CouncilStatus.PUBLISHED) {
            return false;
        }
        SemesterDeadline gvpb = deadlineCheckService
                .getGvpbNopNhanXetDeadline(council.getSemester().getId())
                .orElse(null);
        if (gvpb == null || gvpb.getEndDate() == null) {
            return false;
        }
        // Cùng mốc đóng khung chấm phản biện: chưa qua mốc này GVPB còn đảo được kết quả FAILED_REVIEW
        if (!LocalDateTime.now().isAfter(gvpb.getEndDate())) {
            return false;
        }
        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilId(councilId);
        // Hội đồng chưa có sinh viên thì để nguyên cho Trưởng ngành xử lý
        if (assignments.isEmpty()
                || !assignments.stream().allMatch(a -> FINISHED_STATUSES.contains(a.getDefenseStatus()))) {
            return false;
        }
        council.setStatus(CouncilStatus.COMPLETED);
        councilRepository.save(council);
        return true;
    }
}
