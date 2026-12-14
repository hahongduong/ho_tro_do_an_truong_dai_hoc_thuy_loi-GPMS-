package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.score_config.event.EvaluationSheetChangedEvent;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EvaluationSheetManageServiceImpl implements EvaluationSheetManageService {

    private static final BigDecimal MAX_SCORE = BigDecimal.TEN;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final EvaluationSheetRepository sheetRepository;
    private final EvaluationDetailRepository detailRepository;
    private final EvaluationCriteriaRepository criteriaRepository;
    private final ThesisScoreRepository thesisScoreRepository;
    private final ThesisScoreService thesisScoreService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public Optional<EvaluationSheet> findSheet(Long topicId, Long evaluatorId, EvaluationType type) {
        return sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(topicId, evaluatorId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationSheet> findSheetsByTopicIds(Collection<Long> topicIds, EvaluationType type) {
        if (topicIds == null || topicIds.isEmpty()) {
            return Collections.emptyList();
        }
        return sheetRepository.findByThesisTopicIdInAndType(topicIds, type);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationSheet> findSubmittedSheets(Long topicId, EvaluationType type) {
        return sheetRepository.findAllByThesisTopicIdAndTypeAndStatus(topicId, type, EvaluationSheetStatus.SUBMITTED);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type) {
        return sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(topicId, evaluatorId, type)
                .map(s -> s.getStatus() == EvaluationSheetStatus.SUBMITTED)
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationSheetDetailResponse getSheetDetail(EvaluationTemplate template, EvaluationSheet sheet) {
        EvaluationTemplate usedTemplate = sheet != null ? sheet.getTemplate() : template;
        if (usedTemplate == null) {
            throw new AppException(ErrorCode.EXAMINER_TEMPLATE_NOT_CONFIGURED);
        }

        List<EvaluationCriteria> criteriaList = criteriaRepository.findByTemplateId(usedTemplate.getId());

        Map<Long, BigDecimal> scoreByCriteriaId = new HashMap<>();
        if (sheet != null) {
            for (EvaluationDetail detail : detailRepository.findBySheetId(sheet.getId())) {
                scoreByCriteriaId.put(detail.getCriteria().getId(), detail.getScore());
            }
        }

        // Gom tiêu chí theo nhóm, giữ thứ tự nhóm đã sắp trong query
        Map<Long, EvaluationCriteriaGroup> groupById = new LinkedHashMap<>();
        Map<Long, List<EvaluationSheetDetailResponse.CriteriaDto>> criteriaByGroupId = new LinkedHashMap<>();
        for (EvaluationCriteria c : criteriaList) {
            EvaluationCriteriaGroup g = c.getCriteriaGroup();
            groupById.putIfAbsent(g.getId(), g);
            criteriaByGroupId.computeIfAbsent(g.getId(), k -> new ArrayList<>())
                    .add(EvaluationSheetDetailResponse.CriteriaDto.builder()
                            .criteriaPublicId(c.getPublicId())
                            .name(c.getName())
                            .displayOrder(c.getDisplayOrder())
                            .weight(c.getWeight())
                            .score(scoreByCriteriaId.get(c.getId()))
                            .build());
        }

        List<EvaluationSheetDetailResponse.CriteriaGroupDto> groups = groupById.values().stream()
                .map(g -> EvaluationSheetDetailResponse.CriteriaGroupDto.builder()
                        .groupPublicId(g.getPublicId())
                        .name(g.getName())
                        .displayOrder(g.getDisplayOrder())
                        .criteria(criteriaByGroupId.getOrDefault(g.getId(), Collections.emptyList()))
                        .build())
                .toList();

        return EvaluationSheetDetailResponse.builder()
                .templatePublicId(usedTemplate.getPublicId())
                .templateName(usedTemplate.getName())
                .type(usedTemplate.getType())
                .sheetPublicId(sheet != null ? sheet.getPublicId() : null)
                .status(sheet != null ? sheet.getStatus() : null)
                .generalComment(sheet != null ? sheet.getGeneralComment() : null)
                .totalScore(sheet != null ? sheet.getTotalScore() : null)
                .roundedTotalScore(sheet != null ? round1(sheet.getTotalScore()) : null)
                .submittedAt(sheet != null ? sheet.getSubmittedAt() : null)
                .updatedAt(sheet != null ? sheet.getUpdatedAt() : null)
                .sheetFileUrl(sheet != null ? sheet.getSheetFileUrl() : null)
                .sheetFileName(sheet != null ? sheet.getSheetFileName() : null)
                .groups(groups)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvaluationSheet saveSheet(ThesisTopic topic,
                                     Teacher evaluator,
                                     EvaluationTemplate template,
                                     List<CriteriaScoreRequest> scores,
                                     String generalComment,
                                     boolean submit) {
        if (template == null) {
            throw new AppException(ErrorCode.EXAMINER_TEMPLATE_NOT_CONFIGURED);
        }
        EvaluationType type = template.getType();

        EvaluationSheet sheet = sheetRepository
                .findByThesisTopicIdAndEvaluatorIdAndType(topic.getId(), evaluator.getId(), type)
                .orElse(null);

        // Phiếu đã có thì giữ Rubric đã dùng lúc tạo
        // Phiếu đã nộp không quay về nháp: muốn sửa thì nộp lại (phiếu hội đồng, phản biện, hướng dẫn)
        if (!submit && sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED) {
            throw new AppException(ErrorCode.EVALUATION_SHEET_ALREADY_SUBMITTED);
        }
        EvaluationTemplate usedTemplate = sheet != null ? sheet.getTemplate() : template;
        List<EvaluationCriteria> criteriaList = criteriaRepository.findByTemplateId(usedTemplate.getId());
        Map<UUID, EvaluationCriteria> criteriaByPublicId = criteriaList.stream()
                .collect(Collectors.toMap(EvaluationCriteria::getPublicId, Function.identity()));

        // Validate điểm từng tiêu chí
        Map<Long, BigDecimal> newScores = new HashMap<>();
        Set<UUID> seen = new HashSet<>();
        for (CriteriaScoreRequest item : (scores != null ? scores : List.<CriteriaScoreRequest>of())) {
            EvaluationCriteria criteria = criteriaByPublicId.get(item.getCriteriaPublicId());
            if (criteria == null || !seen.add(item.getCriteriaPublicId())) {
                throw new AppException(ErrorCode.EVALUATION_CRITERIA_INVALID);
            }
            BigDecimal score = item.getScore();
            if (score == null) {
                continue;
            }
            if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(MAX_SCORE) > 0
                    || score.stripTrailingZeros().scale() > 1) {
                throw new AppException(ErrorCode.EVALUATION_SCORE_INVALID);
            }
            newScores.put(criteria.getId(), score.setScale(1, RoundingMode.UNNECESSARY));
        }

        if (submit && newScores.size() != criteriaList.size()) {
            throw new AppException(ErrorCode.EVALUATION_SHEET_INCOMPLETE);
        }

        if (sheet == null) {
            sheet = EvaluationSheet.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .thesisTopic(topic)
                    .evaluator(evaluator)
                    .template(usedTemplate)
                    .type(type)
                    .status(EvaluationSheetStatus.DRAFT)
                    .build();
        }
        sheet.setGeneralComment(generalComment != null ? generalComment.trim() : null);

        if (submit) {
            BigDecimal total = BigDecimal.ZERO;
            for (EvaluationCriteria c : criteriaList) {
                total = total.add(newScores.get(c.getId()).multiply(c.getWeight()));
            }
            sheet.setTotalScore(total.divide(ONE_HUNDRED, 5, RoundingMode.HALF_UP));
            sheet.setStatus(EvaluationSheetStatus.SUBMITTED);
            sheet.setSubmittedAt(LocalDateTime.now());
        } else {
            sheet.setTotalScore(null);
            sheet.setStatus(EvaluationSheetStatus.DRAFT);
            sheet.setSubmittedAt(null);
        }
        sheet = sheetRepository.save(sheet);

        // Đồng bộ evaluation_detail: cập nhật / thêm / xóa theo tiêu chí
        Map<Long, EvaluationDetail> existingDetails = detailRepository.findBySheetId(sheet.getId()).stream()
                .collect(Collectors.toMap(d -> d.getCriteria().getId(), Function.identity()));

        List<EvaluationDetail> toDelete = existingDetails.entrySet().stream()
                .filter(e -> !newScores.containsKey(e.getKey()))
                .map(Map.Entry::getValue)
                .toList();
        if (!toDelete.isEmpty()) {
            detailRepository.deleteAll(toDelete);
        }

        List<EvaluationDetail> toSave = new ArrayList<>();
        for (EvaluationCriteria c : criteriaList) {
            BigDecimal score = newScores.get(c.getId());
            if (score == null) {
                continue;
            }
            EvaluationDetail detail = existingDetails.get(c.getId());
            if (detail == null) {
                detail = EvaluationDetail.builder()
                        .evaluationSheet(sheet)
                        .criteria(c)
                        .build();
            }
            detail.setScore(score);
            toSave.add(detail);
        }
        detailRepository.saveAll(toSave);

        // Feature defense nghe sự kiện (AFTER_COMMIT) để đẩy bảng điểm bảo vệ realtime
        eventPublisher.publishEvent(new EvaluationSheetChangedEvent(topic.getId(), type));
        return sheet;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String replaceSheetFile(Long sheetId, String fileUrl, String fileName, String filePublicId) {
        EvaluationSheet sheet = sheetRepository.findById(sheetId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_SHEET_NOT_FOUND));
        String oldPublicId = sheet.getSheetFilePublicId();
        sheet.setSheetFileUrl(fileUrl);
        sheet.setSheetFileName(fileName);
        sheet.setSheetFilePublicId(filePublicId);
        sheetRepository.save(sheet);
        return oldPublicId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type) {
        sheetRepository.findByThesisTopicIdAndEvaluatorIdAndType(topicId, evaluatorId, type)
                .filter(s -> s.getStatus() == EvaluationSheetStatus.DRAFT)
                .ifPresent(sheet -> {
                    detailRepository.deleteAll(detailRepository.findBySheetId(sheet.getId()));
                    sheetRepository.delete(sheet);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ThesisScore> findThesisScore(Long topicId) {
        return thesisScoreRepository.findByThesisTopicId(topicId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ThesisScore> findThesisScores(Collection<Long> topicIds) {
        if (topicIds == null || topicIds.isEmpty()) {
            return Collections.emptyList();
        }
        return thesisScoreRepository.findAllByThesisTopicIdIn(topicIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ThesisScore updateExaminerResult(ThesisTopic topic, BigDecimal examinerScore, Boolean examinerPassed) {
        thesisScoreService.lockScore(topic);
        ThesisScore score = thesisScoreRepository.findByThesisTopicId(topic.getId())
                .orElseGet(() -> ThesisScore.builder()
                        .publicId(UuidCreator.getTimeOrderedEpoch())
                        .thesisTopic(topic)
                        .build());
        score.setExaminerScore(examinerScore);
        score.setExaminerPassed(examinerPassed);
        return thesisScoreRepository.save(score);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ThesisScore updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore) {
        thesisScoreService.lockScore(topic);
        ThesisScore score = findOrNewThesisScore(topic);
        score.setAdvisorScore(advisorScore);
        return thesisScoreRepository.save(score);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ThesisScore updateDefenseResult(ThesisTopic topic, BigDecimal councilScore, BigDecimal finalScore) {
        thesisScoreService.lockScore(topic);
        ThesisScore score = findOrNewThesisScore(topic);
        score.setCouncilScore(councilScore);
        score.setFinalScore(finalScore);
        return thesisScoreRepository.save(score);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSheetValidity(Long sheetId, Boolean validForFinal, BigDecimal deviation) {
        EvaluationSheet sheet = sheetRepository.findById(sheetId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        sheet.setValidForFinal(validForFinal);
        sheet.setDeviation(deviation != null ? deviation.setScale(5, RoundingMode.HALF_UP) : null);
        sheetRepository.save(sheet);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearSheetValidity(Long topicId) {
        List<EvaluationSheet> changed = sheetRepository.findAllByThesisTopicId(topicId).stream()
                .filter(s -> s.getValidForFinal() != null || s.getDeviation() != null)
                .toList();
        for (EvaluationSheet sheet : changed) {
            sheet.setValidForFinal(null);
            sheet.setDeviation(null);
        }
        if (!changed.isEmpty()) {
            sheetRepository.saveAll(changed);
        }
    }

    private ThesisScore findOrNewThesisScore(ThesisTopic topic) {
        return thesisScoreRepository.findByThesisTopicId(topic.getId())
                .orElseGet(() -> ThesisScore.builder()
                        .publicId(UuidCreator.getTimeOrderedEpoch())
                        .thesisTopic(topic)
                        .build());
    }

    private BigDecimal round1(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.HALF_UP);
    }
}
