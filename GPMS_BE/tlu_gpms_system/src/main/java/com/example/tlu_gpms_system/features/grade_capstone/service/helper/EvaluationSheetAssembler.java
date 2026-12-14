package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.*;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Dựng response cho màn chấm điểm từ entity (không dùng MapStruct vì phải ghép rubric + điểm + cờ thao tác).
 */
public final class EvaluationSheetAssembler {

    private EvaluationSheetAssembler() {
    }

    /**
     * Chi tiết phiếu chấm.
     *
     * @param criteria       tiêu chí của rubric, đã sắp theo thứ tự nhóm rồi thứ tự tiêu chí
     * @param details        điểm đã chấm của phiếu
     * @param deadline       mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ (có thể null)
     * @param readonlyReason lý do chỉ xem, null = được sửa
     */
    public static EvaluationSheetResponse toSheetResponse(EvaluationSheet sheet,
                                                          List<EvaluationCriteria> criteria,
                                                          Collection<EvaluationDetail> details,
                                                          SemesterDeadline deadline,
                                                          GradingReadonlyReason readonlyReason,
                                                          LocalDateTime now) {
        Map<Long, BigDecimal> scoreByCriteriaId = new HashMap<>();
        for (EvaluationDetail detail : details) {
            scoreByCriteriaId.put(detail.getCriteria().getId(), detail.getScore());
        }

        boolean submitted = sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;
        ThesisTopic topic = sheet.getThesisTopic();
        EvaluationTemplate template = sheet.getTemplate();

        return EvaluationSheetResponse.builder()
                .sheetPublicId(sheet.getPublicId())
                .status(sheet.getStatus())
                .topic(toTopicInfo(topic))
                .student(toStudentInfo(topic.getStudent()))
                .evaluator(toEvaluatorInfo(sheet.getEvaluator()))
                .template(GradingTemplateInfoResponse.builder()
                        .publicId(template.getPublicId())
                        .name(template.getName())
                        .build())
                .groups(toGroups(criteria, scoreByCriteriaId))
                .generalComment(sheet.getGeneralComment())
                .gradedCount((int) criteria.stream()
                        .filter(c -> scoreByCriteriaId.get(c.getId()) != null)
                        .count())
                .totalCriteria(criteria.size())
                .totalScore(submitted ? sheet.getTotalScore() : null)
                .advisorScore(submitted ? EvaluationScoreCalculator.round1(sheet.getTotalScore()) : null)
                .passScore(ScoreConstants.PASS_SCORE)
                .submittedAt(sheet.getSubmittedAt())
                .updatedAt(sheet.getUpdatedAt() != null ? sheet.getUpdatedAt() : sheet.getCreatedAt())
                .deadline(toDeadlineResponse(deadline, now))
                .canEdit(readonlyReason == null)
                .readonlyReason(readonlyReason)
                .build();
    }

    /**
     * Mốc tổ chức hội đồng bảo vệ của học kỳ (mốc khóa chấm); null nếu học kỳ chưa có mốc hoặc mốc chưa có endDate.
     */
    public static GradingDeadlineResponse toDeadlineResponse(SemesterDeadline councilDeadline, LocalDateTime now) {
        if (!AdvisorGradingRules.isLockConfigured(councilDeadline)) {
            return null;
        }
        return GradingDeadlineResponse.builder()
                .startDate(councilDeadline.getStartDate())
                .endDate(councilDeadline.getEndDate())
                .locked(AdvisorGradingRules.lockReason(councilDeadline, now) != null)
                .build();
    }

    public static GradingTopicInfoResponse toTopicInfo(ThesisTopic topic) {
        return GradingTopicInfoResponse.builder()
                .publicId(topic.getPublicId())
                .name(topic.getName())
                .status(topic.getStatus() != null ? topic.getStatus().name() : null)
                .currentStage(topic.getCurrentStage() != null ? topic.getCurrentStage().name() : null)
                .build();
    }

    public static GradingStudentInfoResponse toStudentInfo(Student student) {
        if (student == null) {
            return null;
        }
        return GradingStudentInfoResponse.builder()
                .studentCode(student.getStudentCode())
                .fullName(fullName(student.getAccount()))
                .className(student.getClassName())
                .majorName(student.getMajor() != null ? student.getMajor().getName() : null)
                .build();
    }

    public static GradingEvaluatorInfoResponse toEvaluatorInfo(Teacher teacher) {
        if (teacher == null) {
            return null;
        }
        return GradingEvaluatorInfoResponse.builder()
                .teacherCode(teacher.getTeacherCode())
                .fullName(fullName(teacher.getAccount()))
                .academicTitle(teacher.getAcademicTitleString())
                .organization(teacher.getOrganization())
                .build();
    }

    /**
     * Họ tên = Họ (firstName) + Tên (lastName).
     */
    public static String fullName(Account account) {
        if (account == null) {
            return null;
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    // Gom tiêu chí theo nhóm, giữ nguyên thứ tự đã sắp của danh sách tiêu chí
    private static List<EvaluationSheetGroupResponse> toGroups(List<EvaluationCriteria> criteria,
                                                               Map<Long, BigDecimal> scoreByCriteriaId) {
        Map<Long, EvaluationSheetGroupResponse> groups = new LinkedHashMap<>();
        Map<Long, BigDecimal> groupWeights = new HashMap<>();

        for (EvaluationCriteria c : criteria) {
            EvaluationCriteriaGroup group = c.getCriteriaGroup();
            EvaluationSheetGroupResponse groupResponse = groups.computeIfAbsent(group.getId(), id ->
                    EvaluationSheetGroupResponse.builder()
                            .publicId(group.getPublicId())
                            .name(group.getName())
                            .displayOrder(group.getDisplayOrder())
                            .criteria(new ArrayList<>())
                            .build());

            groupResponse.getCriteria().add(EvaluationSheetCriteriaResponse.builder()
                    .publicId(c.getPublicId())
                    .name(c.getName())
                    .displayOrder(c.getDisplayOrder())
                    .weight(EvaluationScoreCalculator.clean(c.getWeight()))
                    .maxScore(EvaluationScoreCalculator.maxScore(c.getWeight()))
                    .score(scoreByCriteriaId.get(c.getId()))
                    .build());

            if (c.getWeight() != null) {
                groupWeights.merge(group.getId(), c.getWeight(), BigDecimal::add);
            }
        }

        groups.forEach((groupId, response) ->
                response.setWeight(EvaluationScoreCalculator.clean(groupWeights.getOrDefault(groupId, BigDecimal.ZERO))));
        return new ArrayList<>(groups.values());
    }
}
