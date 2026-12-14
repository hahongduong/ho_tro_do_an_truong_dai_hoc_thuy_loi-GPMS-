package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;

import java.util.List;
import java.util.Map;

/**
 * Toàn bộ dữ liệu điểm bảo vệ của 1 sinh viên tại một thời điểm + kết quả xét Pha 1b (cảnh báo lệch, điểm Hội đồng, điểm Tổng kết).
 * Value object nội bộ (không qua Jackson), tạo bởi DefenseScoreSnapshotService, dùng cho:
 * chấm phiếu Hội đồng, "Hoàn tất bảo vệ" và bảng điểm realtime.
 *
 * @param advisorTeachers      GVHD của đề tài: GVHD chính, rồi GV đồng hướng dẫn (nếu có)
 * @param advisorSheetByTeacherId phiếu ADVISOR (mọi trạng thái) của các GVHD, khóa theo teacherId
 * @param members              5 thành viên Hội đồng, sắp theo Chủ tịch -> Thư ký -> Ủy viên
 * @param examiners            2 suất phản biện, sắp theo thứ tự GVPB 1, 2
 * @param councilSheetByTeacherId  phiếu COUNCIL (mọi trạng thái) của thành viên hiện tại, khóa theo teacherId
 * @param examinerSheetByTeacherId phiếu EXAMINER (mọi trạng thái) của 2 GVPB, khóa theo teacherId
 * @param checkBySheetId       kết quả xét từng phiếu đã đưa vào tính (chỉ phiếu SUBMITTED)
 * @param groupBySheetId       nhóm (Bước 1/2/3) của từng phiếu đã đưa vào tính
 */
public record DefenseScoreSnapshot(DefenseAssignment assignment,
                                   List<Teacher> advisorTeachers,
                                   Map<Long, EvaluationSheet> advisorSheetByTeacherId,
                                   List<ExaminerAssignment> examiners,
                                   Map<Long, EvaluationSheet> examinerSheetByTeacherId,
                                   List<DefenseCouncilMember> members,
                                   Map<Long, EvaluationSheet> councilSheetByTeacherId,
                                   int submittedCouncilCount,
                                   DefenseScoreCalculator.Outcome outcome,
                                   Map<Long, DefenseScoreCalculator.ScoreCheck> checkBySheetId,
                                   Map<Long, DefenseScoreGroup> groupBySheetId) {

    // Giảng viên là GVPB của sinh viên này và chưa nộp phiếu phản biện: chưa được xem điểm của người khác
    public boolean isExaminerPendingSubmit(Long teacherId) {
        boolean isExaminer = examiners.stream()
                .anyMatch(ea -> ea.getCouncilMember().getTeacher().getId().equals(teacherId));
        EvaluationSheet sheet = examinerSheetByTeacherId.get(teacherId);
        return isExaminer && (sheet == null || sheet.getStatus() != EvaluationSheetStatus.SUBMITTED);
    }

    // Đủ 5/5 thành viên Hội đồng đã nộp phiếu
    public boolean allCouncilSubmitted() {
        return members.size() == DefenseScoreCalculator.COUNCIL_COUNT
                && submittedCouncilCount == DefenseScoreCalculator.COUNCIL_COUNT;
    }

    // Đủ tối thiểu số phiếu Hội đồng để tính điểm / Hoàn tất bảo vệ (thành viên chưa nộp coi như vắng)
    public boolean enoughCouncilSubmitted() {
        return submittedCouncilCount >= DefenseScoreCalculator.MIN_COUNCIL_COUNT;
    }
}
