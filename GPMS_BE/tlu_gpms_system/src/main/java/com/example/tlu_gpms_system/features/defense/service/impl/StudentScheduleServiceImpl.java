package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.dto.response.StudentScheduleItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.StudentScheduleItemResponse.Participant;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.StudentScheduleType;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.StudentScheduleService;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Lịch chung của sinh viên: gộp lịch phản biện (mỗi GVPB 1 dòng) và ca bảo vệ trước Hội đồng vào 1 danh sách.
 * - Chỉ lấy Hội đồng đã công bố / đã hoàn tất (bản nháp, đã hủy chưa phải lịch chính thức).
 * - Chỉ trả lịch của chính sinh viên đang đăng nhập (không nhận mã sinh viên từ request).
 * - Sắp xếp: lịch đã xếp theo ngày giờ tăng dần, lịch chưa xếp ở cuối; cùng thời điểm thì phản biện trước bảo vệ.
 */
@Service
@RequiredArgsConstructor
public class StudentScheduleServiceImpl implements StudentScheduleService {

    private static final Set<CouncilStatus> VISIBLE_COUNCIL_STATUSES =
            EnumSet.of(CouncilStatus.PUBLISHED, CouncilStatus.COMPLETED);

    private static final Map<CouncilMemberRole, Integer> ROLE_RANK = Map.of(
            CouncilMemberRole.CHAIRPERSON, 0, CouncilMemberRole.SECRETARY, 1, CouncilMemberRole.COUNCIL_MEMBER, 2);

    private final DefenseAssignmentRepository assignmentRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final AuthenticationService authenticationService;
    private final SemesterService semesterService;

    @Override
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public List<StudentScheduleItemResponse> getMySchedule(String semesterId) {
        Account me = authenticationService.getAccountInfo();
        Long semesterFilter = (semesterId != null && !semesterId.isBlank())
                ? semesterService.resolveSemesterEntity(semesterId).getId()
                : null;

        List<DefenseAssignment> assignments = assignmentRepository.findAllByStudentAccountIdWithCouncil(me.getId()).stream()
                .filter(a -> VISIBLE_COUNCIL_STATUSES.contains(a.getCouncil().getStatus()))
                .filter(a -> semesterFilter == null || a.getCouncil().getSemester().getId().equals(semesterFilter))
                .toList();
        if (assignments.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> assignmentIds = assignments.stream().map(DefenseAssignment::getId).toList();
        Map<Long, List<ExaminerAssignment>> examinersByAssignment = examinerAssignmentRepository
                .findAllByDefenseAssignmentIdInWithTeacher(assignmentIds).stream()
                .collect(Collectors.groupingBy(ea -> ea.getDefenseAssignment().getId()));
        List<Long> councilIds = assignments.stream().map(a -> a.getCouncil().getId()).distinct().toList();
        Map<Long, List<DefenseCouncilMember>> membersByCouncil = memberRepository
                .findAllByCouncilIdInWithTeacherDetails(councilIds).stream()
                .collect(Collectors.groupingBy(m -> m.getCouncil().getId()));

        List<StudentScheduleItemResponse> items = new ArrayList<>();
        for (DefenseAssignment a : assignments) {
            DefenseCouncil council = a.getCouncil();
            for (ExaminerAssignment ea : examinersByAssignment.getOrDefault(a.getId(), Collections.emptyList())) {
                items.add(toReviewItem(council, ea));
            }
            items.add(toDefenseItem(council, a, membersByCouncil.getOrDefault(council.getId(), Collections.emptyList())));
        }

        items.sort(Comparator
                .comparing((StudentScheduleItemResponse i) -> !i.isScheduled())
                .thenComparing(StudentScheduleItemResponse::getDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(StudentScheduleItemResponse::getStartTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(i -> i.getType().ordinal())
                .thenComparing(i -> i.getExaminerOrder() != null ? i.getExaminerOrder() : 0));
        return items;
    }

    private StudentScheduleItemResponse toReviewItem(DefenseCouncil council, ExaminerAssignment ea) {
        boolean scheduled = ea.getReviewDate() != null && ea.getReviewStartTime() != null && ea.getReviewEndTime() != null;
        return StudentScheduleItemResponse.builder()
                .type(StudentScheduleType.REVIEW)
                .title(StudentScheduleType.REVIEW.getDescription() + " " + ea.getExaminerOrder())
                .examinerOrder(ea.getExaminerOrder())
                .councilCode(council.getCode())
                .councilName(council.getName())
                .semesterName(council.getSemester().getName())
                .scheduled(scheduled)
                .date(scheduled ? ea.getReviewDate() : null)
                .startTime(scheduled ? ea.getReviewStartTime() : null)
                .endTime(scheduled ? ea.getReviewEndTime() : null)
                .location(scheduled ? ea.getReviewLocation() : null)
                .note(scheduled ? ea.getReviewNote() : null)
                .participants(List.of(Participant.builder()
                        .role("Giảng viên phản biện " + ea.getExaminerOrder())
                        .fullName(displayName(ea.getCouncilMember().getTeacher()))
                        .build()))
                .build();
    }

    private StudentScheduleItemResponse toDefenseItem(DefenseCouncil council, DefenseAssignment a,
                                                      List<DefenseCouncilMember> members) {
        boolean scheduled = a.getDefenseStartTime() != null && a.getDefenseEndTime() != null;
        LocalDate date = scheduled ? a.getDefenseStartTime().toLocalDate() : null;
        LocalTime start = scheduled ? a.getDefenseStartTime().toLocalTime() : null;
        LocalTime end = scheduled ? a.getDefenseEndTime().toLocalTime() : null;
        String location = null;
        if (scheduled) {
            location = (a.getRoom() != null && !a.getRoom().isBlank()) ? a.getRoom() : council.getLocation();
        }

        List<Participant> participants = members.stream()
                .sorted(Comparator.comparing((DefenseCouncilMember m) -> ROLE_RANK.getOrDefault(m.getRole(), 9))
                        .thenComparing(DefenseCouncilMember::getId))
                .map(m -> Participant.builder()
                        .role(roleLabel(m.getRole()))
                        .fullName(displayName(m.getTeacher()))
                        .build())
                .toList();

        return StudentScheduleItemResponse.builder()
                .type(StudentScheduleType.DEFENSE)
                .title(StudentScheduleType.DEFENSE.getDescription())
                .councilCode(council.getCode())
                .councilName(council.getName())
                .semesterName(council.getSemester().getName())
                .scheduled(scheduled)
                .date(date)
                .startTime(start)
                .endTime(end)
                .location(location)
                .note(scheduled && a.getDefenseSession() != null ? a.getDefenseSession().getName() : null)
                .participants(participants)
                .build();
    }

    private String roleLabel(CouncilMemberRole role) {
        return switch (role) {
            case CHAIRPERSON -> "Chủ tịch hội đồng";
            case SECRETARY -> "Thư ký hội đồng";
            case COUNCIL_MEMBER -> "Ủy viên";
        };
    }

    // Họ tên kèm học hàm / học vị viết tắt, ví dụ "TS. Lê Hoàng Nam"
    private String displayName(Teacher teacher) {
        Account account = teacher.getAccount();
        String first = account != null && account.getFirstName() != null ? account.getFirstName() : "";
        String last = account != null && account.getLastName() != null ? account.getLastName() : "";
        String name = (first + " " + last).trim();
        String title = teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation() : null;
        return (title != null && !title.isBlank()) ? title.trim() + " " + name : name;
    }
}
