package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreEntryResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScoreEntryStatus;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dựng DefenseScoreBoardResponse từ DefenseScoreSnapshot theo quy tắc xem điểm (Bước 14 – Pha 1c):
 * - fullView (Chủ tịch, Thư ký, TBM, ADMIN): thấy điểm mọi phiếu đã SUBMITTED.
 * - Không fullView (Ủy viên / topic chung): chỉ thấy điểm của chính mình + trạng thái người khác;
 *   đủ 5/5 phiếu Hội đồng SUBMITTED thì thấy toàn bộ.
 * - Phiếu DRAFT chỉ hiện trạng thái, không hiện điểm.
 */
public final class DefenseScoreBoardAssembler {

    private DefenseScoreBoardAssembler() {
    }

    /**
     * @param viewerTeacherId giảng viên đang xem (null: bản tin chung, không có "phiếu của tôi")
     */
    public static DefenseScoreBoardResponse toResponse(DefenseScoreSnapshot snapshot, Long viewerTeacherId,
                                                       boolean fullView, long version) {
        // Ủy viên thấy toàn bộ khi đủ 5/5 phiếu hoặc bảo vệ đã hoàn tất (thành viên vắng không bao giờ nộp)
        boolean showAll = fullView || snapshot.allCouncilSubmitted()
                || snapshot.assignment().getDefenseStatus() == DefenseStatus.COMPLETED;
        DefenseScoreCalculator.Outcome outcome = snapshot.outcome();

        // GVHD chính và GV đồng hướng dẫn (nếu có), mỗi người 1 phiếu ADVISOR
        List<Teacher> advisorTeachers = snapshot.advisorTeachers();
        DefenseScoreEntryResponse advisor = advisorTeachers.isEmpty() ? null
                : advisorEntry(snapshot, advisorTeachers.get(0), viewerTeacherId, showAll);
        DefenseScoreEntryResponse coAdvisor = advisorTeachers.size() < 2 ? null
                : advisorEntry(snapshot, advisorTeachers.get(1), viewerTeacherId, showAll);

        List<DefenseScoreEntryResponse> examiners = snapshot.examiners().stream()
                .map(ea -> examinerEntry(snapshot, ea, viewerTeacherId, showAll))
                .toList();

        List<DefenseScoreEntryResponse> council = snapshot.members().stream()
                .map(m -> memberEntry(snapshot, m, viewerTeacherId, showAll))
                .toList();

        return DefenseScoreBoardResponse.builder()
                .defenseAssignmentPublicId(snapshot.assignment().getPublicId())
                .version(version)
                .updatedAt(LocalDateTime.now())
                .defenseStatus(snapshot.assignment().getDefenseStatus())
                .advisor(advisor)
                .coAdvisor(coAdvisor)
                .examiners(examiners)
                .council(council)
                .submittedCouncilCount(snapshot.submittedCouncilCount())
                .councilScore(showAll ? outcome.councilScore() : null)
                .finalScore(showAll ? outcome.finalScore() : null)
                .result(showAll ? outcome.result() : null)
                .hasDeviation(showAll && outcome.hasDeviation())
                .scoreHidden(!showAll)
                .build();
    }

    private static DefenseScoreEntryResponse advisorEntry(DefenseScoreSnapshot snapshot, Teacher teacher,
                                                          Long viewerTeacherId, boolean showAll) {
        return entry(snapshot, teacher, snapshot.advisorSheetByTeacherId().get(teacher.getId()), viewerTeacherId, showAll)
                .build();
    }

    private static DefenseScoreEntryResponse examinerEntry(DefenseScoreSnapshot snapshot, ExaminerAssignment ea,
                                                           Long viewerTeacherId, boolean showAll) {
        Teacher teacher = ea.getCouncilMember().getTeacher();
        return entry(snapshot, teacher, snapshot.examinerSheetByTeacherId().get(teacher.getId()), viewerTeacherId, showAll)
                .order(ea.getExaminerOrder())
                .build();
    }

    private static DefenseScoreEntryResponse memberEntry(DefenseScoreSnapshot snapshot, DefenseCouncilMember m,
                                                         Long viewerTeacherId, boolean showAll) {
        Teacher teacher = m.getTeacher();
        return entry(snapshot, teacher, snapshot.councilSheetByTeacherId().get(teacher.getId()), viewerTeacherId, showAll)
                .role(m.getRole())
                .build();
    }

    private static DefenseScoreEntryResponse.DefenseScoreEntryResponseBuilder entry(
            DefenseScoreSnapshot snapshot, Teacher teacher, EvaluationSheet sheet, Long viewerTeacherId, boolean showAll) {
        boolean mine = viewerTeacherId != null && viewerTeacherId.equals(teacher.getId());
        boolean visible = showAll || mine;
        boolean submitted = sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;

        DefenseScoreEntryResponse.DefenseScoreEntryResponseBuilder b = DefenseScoreEntryResponse.builder()
                .graderPublicId(teacher.getPublicId())
                .teacherName(fullName(teacher.getAccount()))
                .status(sheet == null ? ScoreEntryStatus.NOT_STARTED
                        : submitted ? ScoreEntryStatus.SUBMITTED : ScoreEntryStatus.DRAFT)
                .mine(viewerTeacherId != null ? mine : null);
        if (submitted && visible) {
            b.score(ScoreConstants.round1(sheet.getTotalScore()));
        }
        // Cảnh báo lệch chỉ hiện khi người xem được thấy toàn bộ (tránh lộ điểm người khác qua độ lệch)
        if (submitted && showAll) {
            DefenseScoreCalculator.ScoreCheck check = snapshot.checkBySheetId().get(sheet.getId());
            if (check != null && check.deviated() != null) {
                b.deviated(check.deviated())
                        .deviation(check.deviation().setScale(2, RoundingMode.HALF_UP));
                if (check.deviated()) {
                    DefenseScoreGroup group = snapshot.groupBySheetId().get(sheet.getId());
                    b.deviationStep(group);
                }
            }
        }
        return b;
    }

    private static String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }
}
