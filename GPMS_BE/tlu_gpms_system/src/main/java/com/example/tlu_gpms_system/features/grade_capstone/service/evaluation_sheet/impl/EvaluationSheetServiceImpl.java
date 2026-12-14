package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetService;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EvaluationSheetServiceImpl implements EvaluationSheetService {

    private final EvaluationSheetRepository evaluationSheetRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean existsByTemplate(Long templateId) {
        if (templateId == null) {
            return false;
        }
        return evaluationSheetRepository.existsByTemplateId(templateId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsBySemesterAndType(Long semesterId, EvaluationType type) {
        if (semesterId == null || type == null) {
            return false;
        }
        return evaluationSheetRepository.existsBySemesterIdAndType(semesterId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> countByTemplateIds(Collection<Long> templateIds) {
        if (templateIds == null || templateIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : evaluationSheetRepository.countByTemplateIds(templateIds)) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }
}
