package com.example.tlu_gpms_system.features.grade_capstone.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.StudentScoreResponse;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.grade_capstone.service.StudentScoreService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudentScoreServiceImpl implements StudentScoreService {

    private final ThesisScoreRepository thesisScoreRepository;
    private final ThesisTopicService thesisTopicService;
    private final SemesterService semesterService;
    private final AuthenticationService authenticationService;
    private final DefenseEvaluationService defenseEvaluationService;

    // ===== S1 - Sinh viên xem điểm đồ án =====

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public StudentScoreResponse getMyScore(UUID semesterPublicId) {
        Account account = authenticationService.getAccountInfo();
        Semester semester = semesterPublicId != null
                ? semesterService.getSemesterEntity(semesterPublicId)
                : semesterService.findCurrentSemesterEntity()
                        .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_REQUIRED));

        // Chỉ xem đề tài của chính mình (tìm theo account đang đăng nhập)
        ThesisTopic topic = thesisTopicService.getTopicByStudentAccountIdAndSemesterId(account.getId(), semester.getId())
                .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));
        ThesisScore score = thesisScoreRepository.findByThesisTopicId(topic.getId()).orElse(null);

        StudentScoreResponse response = StudentScoreResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .semesterName(semester.getName())
                .topicPublicId(topic.getPublicId())
                .topicName(topic.getName())
                .topicStatus(topic.getStatus())
                .disqualificationReason(topic.getDisqualificationReason())
                .build();
        if (score != null) {
            // Chỉ trả 3 điểm nhóm, không trả điểm tiêu chí / từng phiếu
            response.setAdvisorScore(score.getAdvisorScore());
            response.setExaminerScore(score.getExaminerScore());
            response.setExaminerPassed(score.getExaminerPassed());
            // Điểm Hội đồng / Tổng kết chỉ công bố sau khi Chủ tịch / Thư ký Hoàn tất bảo vệ
            if (defenseEvaluationService.isDefenseCompleted(topic.getId())) {
                response.setCouncilScore(score.getCouncilScore());
                response.setFinalScore(score.getFinalScore());
                // Cùng quy tắc DefenseScoreCalculator: Đạt khi điểm Hội đồng và điểm Tổng kết đều >= PASS_SCORE
                if (score.getFinalScore() != null) {
                    response.setDefenseResult(ScoreConstants.isPassed(score.getCouncilScore())
                            && ScoreConstants.isPassed(score.getFinalScore())
                            ? DefenseScoreResult.PASSED : DefenseScoreResult.FAILED);
                }
            }
        }
        return response;
    }
}
