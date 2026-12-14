package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EvaluationSheetCommandServiceImpl implements EvaluationSheetCommandService {

    private final EvaluationSheetRepository evaluationSheetRepository;
    private final ThesisScoreRepository thesisScoreRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long createSheet(ThesisTopic topic, Teacher evaluator, EvaluationTemplate template, EvaluationType type) {
        EvaluationSheet sheet = EvaluationSheet.builder()
                .thesisTopic(topic)
                .evaluator(evaluator)
                .template(template)
                .type(type)
                .status(EvaluationSheetStatus.DRAFT)
                .build();
        // flush ngay để lỗi trùng phiếu (unique topic + evaluator + type) nổ ra trong transaction này
        return evaluationSheetRepository.saveAndFlush(sheet).getId();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void createThesisScore(ThesisTopic topic) {
        // flush ngay để lỗi trùng (unique thesis_topic_id) nổ ra trong transaction này
        thesisScoreRepository.saveAndFlush(ThesisScore.builder().thesisTopic(topic).build());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void sendNotification(String message, Account recipient) {
        notificationService.pushNotification(message, recipient);
    }
}
