package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.impl;

import org.springframework.transaction.annotation.Propagation;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetCommandService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.ThesisScoreService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThesisScoreServiceImpl implements ThesisScoreService {

    private final ThesisScoreRepository thesisScoreRepository;
    private final EvaluationSheetCommandService evaluationSheetCommandService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore) {
        ThesisScore thesisScore = lockOrCreate(topic);
        thesisScore.setAdvisorScore(advisorScore);
        thesisScoreRepository.save(thesisScore);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockScore(ThesisTopic topic) {
        lockOrCreate(topic);
    }

    /**
     * Lấy dòng điểm của đề tài và khóa lại; chưa có thì tạo trước rồi mới khóa.
     * - Kiểm tra bằng đọc thường (không khóa), vì FOR UPDATE trên dòng chưa có chỉ tạo gap lock,
     *   gap lock còn chặn luôn lệnh INSERT của chính transaction tạo dòng bên dưới.
     * - Tạo dòng trong transaction riêng (REQUIRES_NEW) và commit ngay; nếu request khác đã tạo trước thì
     *   bỏ qua lỗi trùng, transaction hiện tại vẫn dùng tiếp được.
     * - Khi khóa: FOR UPDATE luôn đọc bản mới nhất đã commit (không đọc snapshot), nên thấy được điểm phần khác vừa ghi.
     */
    private ThesisScore lockOrCreate(ThesisTopic topic) {
        if (!thesisScoreRepository.existsByThesisTopicId(topic.getId())) {
            try {
                evaluationSheetCommandService.createThesisScore(topic);
            } catch (DataIntegrityViolationException e) {
                log.debug("Dòng điểm tổng hợp của đề tài {} đã được request khác tạo trước", topic.getId());
            }
        }
        return thesisScoreRepository.findByThesisTopicIdForUpdate(topic.getId())
                .orElseThrow(() -> new AppException(ErrorCode.SYSTEM_ERROR));
    }
}
