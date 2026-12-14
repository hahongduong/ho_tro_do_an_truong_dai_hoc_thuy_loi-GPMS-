package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator.ScoreCheck;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.AdvisorGradingRules;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

// Chỉ được gọi nội bộ từ Service khác của feature defense, nên không đặt @PreAuthorize.
@Service
@RequiredArgsConstructor
public class DefenseScoreSnapshotServiceImpl implements DefenseScoreSnapshotService {

    private final DefenseCouncilMemberRepository memberRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final EvaluationSheetManageService evaluationSheetService;

    @Override
    @Transactional(readOnly = true)
    public DefenseScoreSnapshot load(DefenseAssignment assignment) {
        ThesisTopic topic = assignment.getThesisTopic();
        List<Long> topicIds = List.of(topic.getId());

        // Thành viên Hội đồng: Chủ tịch -> Thư ký -> Ủy viên
        List<DefenseCouncilMember> members = new ArrayList<>(
                memberRepository.findAllByCouncilIdWithTeacherDetails(assignment.getCouncil().getId()));
        members.sort(Comparator.comparing((DefenseCouncilMember m) -> m.getRole().ordinal())
                .thenComparing(DefenseCouncilMember::getId));
        List<ExaminerAssignment> examiners =
                examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId());

        Map<Long, EvaluationSheet> councilSheets = byEvaluator(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.COUNCIL));
        Map<Long, EvaluationSheet> examinerSheets = byEvaluator(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER));
        // GVHD chính rồi GV đồng hướng dẫn (nếu có); mỗi người 1 phiếu ADVISOR riêng
        List<Teacher> advisorTeachers = AdvisorGradingRules.advisorsOf(topic);
        Map<Long, EvaluationSheet> advisorSheets = byEvaluator(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.ADVISOR));
        Map<Long, EvaluationSheet> advisorSheetByTeacherId = new HashMap<>();
        List<EvaluationSheet> advisorInput = new ArrayList<>();
        for (Teacher t : advisorTeachers) {
            EvaluationSheet sheet = advisorSheets.get(t.getId());
            if (sheet != null) {
                advisorSheetByTeacherId.put(t.getId(), sheet);
            }
            advisorInput.add(isSubmitted(sheet) ? sheet : null);
        }

        // Chỉ giữ phiếu của thành viên / GVPB hiện tại (người bị thay không còn được tính)
        Map<Long, EvaluationSheet> memberSheets = new HashMap<>();
        List<EvaluationSheet> submittedCouncil = new ArrayList<>();
        for (DefenseCouncilMember m : members) {
            EvaluationSheet sheet = councilSheets.get(m.getTeacher().getId());
            if (sheet != null) {
                memberSheets.put(m.getTeacher().getId(), sheet);
                if (isSubmitted(sheet)) {
                    submittedCouncil.add(sheet);
                }
            }
        }
        Map<Long, EvaluationSheet> slotSheets = new HashMap<>();
        List<EvaluationSheet> examinerInput = new ArrayList<>();
        for (ExaminerAssignment ea : examiners) {
            Long teacherId = ea.getCouncilMember().getTeacher().getId();
            EvaluationSheet sheet = examinerSheets.get(teacherId);
            if (sheet != null) {
                slotSheets.put(teacherId, sheet);
            }
            examinerInput.add(isSubmitted(sheet) ? sheet : null);
        }
        DefenseScoreCalculator.Outcome outcome = DefenseScoreCalculator.calculate(
                advisorInput.stream().map(s -> s != null ? s.getTotalScore() : null).toList(),
                examinerInput.stream().map(s -> s != null ? s.getTotalScore() : null).toList(),
                submittedCouncil.stream().map(EvaluationSheet::getTotalScore).toList());

        // Ghép kết quả xét về từng phiếu (thứ tự kết quả giữ đúng thứ tự đầu vào)
        Map<Long, ScoreCheck> checkBySheetId = new HashMap<>();
        Map<Long, DefenseScoreGroup> groupBySheetId = new HashMap<>();
        if (outcome.complete()) {
            for (int i = 0; i < submittedCouncil.size(); i++) {
                put(checkBySheetId, groupBySheetId, submittedCouncil.get(i), outcome.council().get(i), DefenseScoreGroup.COUNCIL);
            }
            for (int i = 0; i < examinerInput.size(); i++) {
                put(checkBySheetId, groupBySheetId, examinerInput.get(i), outcome.examiners().get(i), DefenseScoreGroup.EXAMINER);
            }
            for (int i = 0; i < advisorInput.size(); i++) {
                put(checkBySheetId, groupBySheetId, advisorInput.get(i), outcome.advisors().get(i), DefenseScoreGroup.ADVISOR);
            }
        }

        return new DefenseScoreSnapshot(assignment, advisorTeachers, advisorSheetByTeacherId, examiners, slotSheets,
                members, memberSheets, submittedCouncil.size(), outcome, checkBySheetId, groupBySheetId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DefenseScoreSnapshot recalculate(DefenseAssignment assignment) {
        DefenseScoreSnapshot snapshot = load(assignment);
        ThesisTopic topic = assignment.getThesisTopic();
        DefenseScoreCalculator.Outcome outcome = snapshot.outcome();

        if (outcome.complete()) {
            for (Map.Entry<Long, ScoreCheck> e : snapshot.checkBySheetId().entrySet()) {
                // validForFinal = không lệch; lệch >= 1.5 chỉ cảnh báo, điểm vẫn được tính
                evaluationSheetService.updateSheetValidity(e.getKey(),
                        !Boolean.TRUE.equals(e.getValue().deviated()), e.getValue().deviation());
            }
        } else {
            evaluationSheetService.clearSheetValidity(topic.getId());
        }
        evaluationSheetService.updateDefenseResult(topic, outcome.councilScore(), outcome.finalScore());
        return snapshot;
    }

    private void put(Map<Long, ScoreCheck> checks, Map<Long, DefenseScoreGroup> groups,
                     EvaluationSheet sheet, ScoreCheck check, DefenseScoreGroup group) {
        if (sheet != null && check != null) {
            checks.put(sheet.getId(), check);
            groups.put(sheet.getId(), group);
        }
    }

    private boolean isSubmitted(EvaluationSheet sheet) {
        return sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED && sheet.getTotalScore() != null;
    }

    private Map<Long, EvaluationSheet> byEvaluator(List<EvaluationSheet> sheets) {
        Map<Long, EvaluationSheet> map = new HashMap<>();
        for (EvaluationSheet s : sheets) {
            map.put(s.getEvaluator().getId(), s);
        }
        return map;
    }
}
