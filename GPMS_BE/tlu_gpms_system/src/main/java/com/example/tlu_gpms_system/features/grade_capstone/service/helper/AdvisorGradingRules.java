package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quy tắc được chấm / được sửa phiếu hướng dẫn.
 * - GVHD chính và GV đồng hướng dẫn (nếu có) mỗi người chấm 1 phiếu riêng; Điểm Hướng dẫn = TB các phiếu đó.
 * - Được chấm từ khi báo cáo được GVHD duyệt, kể cả khi đề tài đã đạt phản biện.
 * - Phiếu đã nộp vẫn sửa và nộp lại được cho đến khi khóa.
 * - Khóa sau endDate của mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ (chung cả khoa); học kỳ chưa có mốc thì chưa khóa.
 * Lý do chỉ xem xét theo thứ tự ưu tiên: trạng thái đề tài -> khóa theo mốc hội đồng -> rubric của học kỳ.
 */
public final class AdvisorGradingRules {

    private AdvisorGradingRules() {
    }

    /**
     * GVHD của đề tài: GVHD chính rồi GV đồng hướng dẫn (nếu có, không trùng GVHD chính).
     */
    public static List<Teacher> advisorsOf(ThesisTopic topic) {
        List<Teacher> result = new ArrayList<>();
        if (topic.getLecturer() != null) {
            result.add(topic.getLecturer());
        }
        Teacher co = topic.getCoLecturer();
        if (co != null && result.stream().noneMatch(t -> t.getId().equals(co.getId()))) {
            result.add(co);
        }
        return result;
    }

    /**
     * Giảng viên là GVHD chính hoặc GV đồng hướng dẫn của đề tài (được chấm phiếu hướng dẫn của riêng mình).
     */
    public static boolean isAdvisor(ThesisTopic topic, Teacher teacher) {
        return teacher != null && advisorsOf(topic).stream().anyMatch(t -> t.getId().equals(teacher.getId()));
    }

    /**
     * Điểm Hướng dẫn = round1(TB tổng điểm phiếu ADVISOR đã nộp của MỌI GVHD hiện tại), HALF_UP.
     * Còn GVHD chưa nộp phiếu -> null (chưa có điểm). Phiếu của người không còn là GVHD bị bỏ qua.
     */
    public static BigDecimal advisorScore(ThesisTopic topic, Collection<EvaluationSheet> advisorSheets) {
        List<Teacher> advisors = advisorsOf(topic);
        if (advisors.isEmpty()) {
            return null;
        }
        Map<Long, EvaluationSheet> byEvaluator = advisorSheets.stream()
                .filter(s -> s.getEvaluator() != null)
                .collect(Collectors.toMap(s -> s.getEvaluator().getId(), Function.identity(), (a, b) -> a));
        BigDecimal sum = BigDecimal.ZERO;
        for (Teacher t : advisors) {
            EvaluationSheet sheet = byEvaluator.get(t.getId());
            if (sheet == null || sheet.getStatus() != EvaluationSheetStatus.SUBMITTED || sheet.getTotalScore() == null) {
                return null;
            }
            sum = sum.add(sheet.getTotalScore());
        }
        return sum.divide(BigDecimal.valueOf(advisors.size()), 1, RoundingMode.HALF_UP);
    }

    /**
     * Đề tài đủ điều kiện chấm hướng dẫn: đang thực hiện và ở STAGE_4_REPORT_APPROVED hoặc STAGE_5_REVIEW_PASSED.
     */
    public static boolean isTopicEligible(ThesisTopic topic) {
        return topicReason(topic) == null;
    }

    /**
     * Lý do theo trạng thái đề tài; null nếu đề tài đủ điều kiện.
     */
    public static GradingReadonlyReason topicReason(ThesisTopic topic) {
        TopicStatus status = topic.getStatus();
        if (status == TopicStatus.DISQUALIFIED) {
            return GradingReadonlyReason.TOPIC_DISQUALIFIED;
        }
        if (status == TopicStatus.CANCELLED) {
            return GradingReadonlyReason.TOPIC_CANCELLED;
        }
        ThesisStage stage = topic.getCurrentStage();
        boolean stageAllowed = stage == ThesisStage.STAGE_4_REPORT_APPROVED || stage == ThesisStage.STAGE_5_REVIEW_PASSED;
        if (status != TopicStatus.IN_PROGRESS || !stageAllowed) {
            return GradingReadonlyReason.TOPIC_NOT_READY;
        }
        return null;
    }

    /**
     * Lý do khóa theo mốc TO_CHUC_HOI_DONG_BAO_VE; null nếu chưa khóa.
     * Chưa có mốc hoặc mốc chưa có endDate thì chưa khóa. Đúng endDate vẫn được sửa.
     */
    public static GradingReadonlyReason lockReason(SemesterDeadline councilDeadline, LocalDateTime now) {
        if (isLockConfigured(councilDeadline) && now.isAfter(councilDeadline.getEndDate())) {
            return GradingReadonlyReason.GRADING_LOCKED;
        }
        return null;
    }

    /**
     * Lý do tổng hợp theo thứ tự ưu tiên; null = được chấm / được sửa.
     *
     * @param councilDeadline   mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ, null nếu chưa có
     * @param templateAvailable đã có rubric để chấm (rubric của phiếu, hoặc rubric hướng dẫn của học kỳ khi chưa có phiếu)
     */
    public static GradingReadonlyReason resolve(ThesisTopic topic, SemesterDeadline councilDeadline,
                                                boolean templateAvailable, LocalDateTime now) {
        GradingReadonlyReason reason = topicReason(topic);
        if (reason != null) {
            return reason;
        }
        reason = lockReason(councilDeadline, now);
        if (reason != null) {
            return reason;
        }
        return templateAvailable ? null : GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED;
    }

    /**
     * Mốc đã có endDate (đủ để xác định thời điểm khóa).
     */
    public static boolean isLockConfigured(SemesterDeadline councilDeadline) {
        return councilDeadline != null && councilDeadline.getEndDate() != null;
    }
}
