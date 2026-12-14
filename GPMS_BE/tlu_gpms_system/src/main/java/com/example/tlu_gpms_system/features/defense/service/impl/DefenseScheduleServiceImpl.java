package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import org.springframework.transaction.annotation.Isolation;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseSessionResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseSlotResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ScheduleBlockedReason;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BƯỚC 13 (Inter 3): Xếp ca bảo vệ cho sinh viên trong Hội đồng.
 *
 * Quy ước nghiệp vụ:
 * - Phân quyền: @PreAuthorize chỉ chặn ở mức "là giảng viên". Quyền thật kiểm tra qua CouncilPermissionService:
 *   vai trò của giảng viên trong đúng Hội đồng + học kỳ (defense_council_member) -> permission của vai trò đó (role_permission).
 *   Xem lịch: VIEW_ASSIGNED_DEFENSE_PLAN; xếp / sửa / gỡ ca: CREATE_DEFENSE_SLOT. KHÔNG cấp role Hội đồng vào user_role.
 * - Chỉ xếp ca cho sinh viên STAGE_5_REVIEW_PASSED và defenseStatus READY_FOR_DEFENSE / SCHEDULED (SCHEDULED = sửa ca).
 * - Ca phải nằm trong mốc TO_CHUC_HOI_DONG_BAO_VE và trong khung lịch tổng thể của Hội đồng,
 *   không chồng lấn thời gian / trùng slotOrder với sinh viên khác đã xếp ca trong cùng Hội đồng.
 * - Ca liền kề (kết thúc ca trước = bắt đầu ca sau) KHÔNG tính là chồng lấn.
 * - Gỡ ca chỉ được khi Hội đồng chưa phát sinh phiếu chấm COUNCIL cho sinh viên đó.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseScheduleServiceImpl implements DefenseScheduleService {

    // Chỉ chặn ở mức "là giảng viên"; vai trò Hội đồng + permission kiểm tra trong service
    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER')";

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    // Trạng thái được xếp / sửa ca bảo vệ
    private static final Set<DefenseStatus> SCHEDULABLE_STATUSES =
            EnumSet.of(DefenseStatus.READY_FOR_DEFENSE, DefenseStatus.SCHEDULED);

    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final AccountQueryService accountQueryService;
    private final AuthenticationService authenticationService;
    private final EvaluationSheetManageService evaluationSheetService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final CouncilPermissionService councilPermissionService;
    private final DefenseSessionRepository sessionRepository;
    private final DefenseLockService defenseLockService;
    private final DefenseScheduleGuardService scheduleGuardService;

    // =========================================================================
    // XEM LỊCH BẢO VỆ
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public CouncilDefenseScheduleResponse getCouncilDefenseSchedule(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();

        // Thành viên Hội đồng (đúng học kỳ) và vai trò có quyền xem kế hoạch bảo vệ
        DefenseCouncilMember myMembership = councilPermissionService.requirePermission(
                council, me, CouncilPermissionService.VIEW_ASSIGNED_DEFENSE_PLAN);

        SemesterDeadline deadline = deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                .orElse(null);
        ScheduleBlockedReason blockedReason = null;
        if (!councilPermissionService.hasPermission(myMembership, CouncilPermissionService.CREATE_DEFENSE_SLOT)) {
            blockedReason = ScheduleBlockedReason.NO_PERMISSION;
        } else if (council.getStatus() != CouncilStatus.PUBLISHED) {
            blockedReason = ScheduleBlockedReason.COUNCIL_NOT_PUBLISHED;
        } else if (deadline == null) {
            blockedReason = ScheduleBlockedReason.DEADLINE_NOT_CONFIGURED;
        }
        boolean canScheduleCouncil = blockedReason == null;
        // Ủy viên chấm độc lập: không hiện điểm phản biện
        boolean showExaminerScore = myMembership.getRole() != CouncilMemberRole.COUNCIL_MEMBER;

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilIdWithTopicDetails(council.getId());
        List<Long> topicIds = assignments.stream().map(a -> a.getThesisTopic().getId()).toList();
        Map<Long, ThesisScore> scoreByTopic = topicIds.isEmpty()
                ? Collections.emptyMap()
                : evaluationSheetService.findThesisScores(topicIds).stream()
                        .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));

        List<DefenseSlotResponse> students = assignments.stream()
                .map(a -> toSlotResponse(a, showExaminerScore ? scoreByTopic.get(a.getThesisTopic().getId()) : null,
                        canScheduleCouncil))
                // Chưa xếp ca lên đầu (theo mã sinh viên) để dễ chọn; đã xếp ca xuống cuối, theo slotOrder
                .sorted(Comparator.comparing((DefenseSlotResponse s) -> s.getSlotOrder() != null)
                        .thenComparing(DefenseSlotResponse::getSlotOrder, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(DefenseSlotResponse::getStudentCode, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Map<UUID, Long> countBySession = students.stream()
                .filter(s -> s.getSessionPublicId() != null)
                .collect(Collectors.groupingBy(DefenseSlotResponse::getSessionPublicId, Collectors.counting()));
        List<DefenseSessionResponse> sessions = sessionRepository
                .findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId()).stream()
                .map(s -> DefenseSessionResponse.builder()
                        .sessionPublicId(s.getPublicId())
                        .name(s.getName())
                        .sessionDate(s.getSessionDate())
                        .startTime(s.getStartTime())
                        .endTime(s.getEndTime())
                        .studentCount(countBySession.getOrDefault(s.getPublicId(), 0L).intValue())
                        .build())
                .toList();

        return CouncilDefenseScheduleResponse.builder()
                .councilPublicId(council.getPublicId())
                .code(council.getCode())
                .name(council.getName())
                .majorName(council.getMajor().getName())
                .location(council.getLocation())
                .status(council.getStatus())
                .defenseStartTime(council.getDefenseStartTime())
                .defenseEndTime(council.getDefenseEndTime())
                .deadlineStartAt(deadline != null ? deadline.getStartDate() : null)
                .deadlineEndAt(deadline != null ? deadline.getEndDate() : null)
                .myRole(myMembership.getRole())
                .canSchedule(canScheduleCouncil)
                .scheduleBlockedReason(blockedReason)
                .sessions(sessions)
                .students(students)
                .build();
    }

    // =========================================================================
    // XẾP / SỬA CA BẢO VỆ
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest req) {
        defenseLockService.lockSemesterForSlot(defenseAssignmentPublicId);
        DefenseAssignment assignment = assignmentRepository.findByPublicId(defenseAssignmentPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        // 1. Thành viên của đúng Hội đồng chứa sinh viên (Hội đồng do Trưởng ngành phân công, đúng học kỳ)
        //    và vai trò (Chủ tịch / Thư ký) có permission CREATE_DEFENSE_SLOT trong role_permission
        councilPermissionService.requirePermission(council, me, CouncilPermissionService.CREATE_DEFENSE_SLOT);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }

        // 2. Sinh viên đã đạt phản biện
        if (!isSchedulable(assignment)) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);
        }

        LocalDateTime start = req.getDefenseStartTime();
        LocalDateTime end = req.getDefenseEndTime();
        if (!start.isBefore(end)) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_TIME_INVALID);
        }

        // 3. Ca nằm trong mốc TO_CHUC_HOI_DONG_BAO_VE: startDate <= start < end <= endDate
        SemesterDeadline deadline = deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                        "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng"));
        if (!isWithin(start, end, deadline.getStartDate(), deadline.getEndDate())) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_DEADLINE, String.format(
                    "Ca bảo vệ phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: %s - %s",
                    format(deadline.getStartDate()), format(deadline.getEndDate())));
        }

        // 4a. Ca nằm trong khung lịch tổng thể của Hội đồng
        if (!isWithin(start, end, council.getDefenseStartTime(), council.getDefenseEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_COUNCIL_TIME, String.format(
                    "Ca bảo vệ phải nằm trong khung lịch của Hội đồng: %s - %s",
                    format(council.getDefenseStartTime()), format(council.getDefenseEndTime())));
        }

        // 4b. Không trùng slotOrder, không chồng lấn ca khác trong Hội đồng (bỏ qua chính sinh viên này)
        List<DefenseAssignment> others = assignmentRepository.findAllByCouncilId(council.getId()).stream()
                .filter(a -> !a.getId().equals(assignment.getId()))
                .filter(a -> a.getDefenseStatus() == DefenseStatus.SCHEDULED || a.getDefenseStatus() == DefenseStatus.COMPLETED)
                .toList();
        for (DefenseAssignment other : others) {
            if (req.getSlotOrder().equals(other.getSlotOrder())) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_ORDER_DUPLICATE, String.format(
                        "Ca số %d đã được xếp cho sinh viên khác trong Hội đồng", req.getSlotOrder()));
            }
            if (other.getDefenseStartTime() != null && other.getDefenseEndTime() != null
                    && start.isBefore(other.getDefenseEndTime()) && other.getDefenseStartTime().isBefore(end)) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_OVERLAP, String.format(
                        "Ca bảo vệ bị chồng lấn với ca số %s (%s - %s)",
                        other.getSlotOrder(), format(other.getDefenseStartTime()), format(other.getDefenseEndTime())));
            }
        }

        String room = trimToNull(req.getRoom());
        if (room == null) {
            room = trimToNull(council.getLocation());
        }
        if (room == null) {
            throw new AppException(ErrorCode.DEFENSE_ROOM_REQUIRED);
        }

        // 4c. Không trùng phòng / thành viên Hội đồng với ca của Hội đồng khác
        scheduleGuardService.requireNoCrossCouncilConflict(council, start, end, room);

        // Ca bảo vệ (tùy chọn) phải thuộc đúng Hội đồng của sinh viên
        DefenseSession session = assignment.getDefenseSession();
        if (req.getSessionPublicId() != null) {
            session = sessionRepository.findByPublicId(req.getSessionPublicId())
                    .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND));
            if (!session.getCouncil().getId().equals(council.getId())) {
                throw new AppException(ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);
            }
        }
        // Giờ của sinh viên phải nằm trong ca được chọn (hoặc ca đang giữ)
        if (session != null) {
            LocalDateTime sessionStart = session.getSessionDate().atTime(session.getStartTime());
            LocalDateTime sessionEnd = session.getSessionDate().atTime(session.getEndTime());
            if (!isWithin(start, end, sessionStart, sessionEnd)) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_SESSION, String.format(
                        "Giờ bảo vệ phải nằm trong ca \"%s\": %s - %s. Hãy chọn ca khác hoặc gỡ lịch trước khi xếp lại",
                        session.getName(), format(sessionStart), format(sessionEnd)));
            }
            assignment.setDefenseSession(session);
        }

        boolean isReschedule = assignment.getDefenseStatus() == DefenseStatus.SCHEDULED;

        // Thực thi: lưu ca, scheduledAt = now(), defenseStatus = SCHEDULED
        assignment.setSlotOrder(req.getSlotOrder());
        assignment.setDefenseStartTime(start);
        assignment.setDefenseEndTime(end);
        assignment.setRoom(room);
        assignment.setScheduledBy(me);
        assignment.setScheduledAt(LocalDateTime.now());
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        assignmentRepository.save(assignment);

        // Thông báo sinh viên + thành viên Hội đồng
        String studentName = fullName(topic.getStudent().getAccount());
        String slotText = String.format("ca số %d, %s - %s, tại %s",
                req.getSlotOrder(), format(start), end.toLocalTime(), room);
        notify(topic.getStudent().getAccount(), String.format(
                isReschedule
                        ? "Lịch bảo vệ đồ án của bạn đã được thay đổi: %s (Hội đồng %s)."
                        : "Bạn đã được xếp lịch bảo vệ đồ án: %s (Hội đồng %s).",
                slotText, council.getCode()));
        String memberMessage = String.format(
                isReschedule
                        ? "Hội đồng %s: đã đổi lịch bảo vệ của sinh viên %s (%s) sang %s."
                        : "Hội đồng %s: sinh viên %s (%s) được xếp lịch bảo vệ %s.",
                council.getCode(), studentName, topic.getStudent().getStudentCode(), slotText);
        for (DefenseCouncilMember member : memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId())) {
            notify(member.getTeacher().getAccount(), memberMessage);
        }
    }

    // =========================================================================
    // GỠ CA BẢO VỆ
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void unscheduleDefenseSlot(UUID defenseAssignmentPublicId) {
        defenseLockService.lockCouncilAndAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = assignmentRepository.findByPublicId(defenseAssignmentPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        councilPermissionService.requirePermission(council, me, CouncilPermissionService.CREATE_DEFENSE_SLOT);
        if (assignment.getDefenseStatus() != DefenseStatus.SCHEDULED) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED);
        }
        // Hội đồng đã bắt đầu chấm sinh viên này thì không gỡ ca được
        if (assignmentRepository.existsCouncilSheetByTopicId(topic.getId())) {
            throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE,
                    "Hội đồng đã phát sinh phiếu chấm bảo vệ cho sinh viên này, không thể gỡ ca bảo vệ");
        }

        clearSlot(assignment);
    }

    // =========================================================================
    // CA BẢO VỆ (TÊN TÙY CHỈNH)
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void createDefenseSession(UUID councilPublicId, DefenseSessionRequest req) {
        defenseLockService.lockCouncil(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();
        councilPermissionService.requirePermission(council, me, CouncilPermissionService.CREATE_DEFENSE_SLOT);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }
        if (!req.getStartTime().isBefore(req.getEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_TIME_INVALID);
        }

        String name = req.getName().trim();
        if (sessionRepository.existsByCouncilIdAndNameIgnoreCase(council.getId(), name)) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);
        }

        // Ca nằm trong mốc TO_CHUC_HOI_DONG_BAO_VE và khung lịch của Hội đồng (như ca của từng sinh viên)
        LocalDateTime start = req.getSessionDate().atTime(req.getStartTime());
        LocalDateTime end = req.getSessionDate().atTime(req.getEndTime());
        SemesterDeadline deadline = deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                        "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng"));
        if (!isWithin(start, end, deadline.getStartDate(), deadline.getEndDate())) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_DEADLINE, String.format(
                    "Ca bảo vệ phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: %s - %s",
                    format(deadline.getStartDate()), format(deadline.getEndDate())));
        }
        if (!isWithin(start, end, council.getDefenseStartTime(), council.getDefenseEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_COUNCIL_TIME, String.format(
                    "Ca bảo vệ phải nằm trong khung lịch của Hội đồng: %s - %s",
                    format(council.getDefenseStartTime()), format(council.getDefenseEndTime())));
        }

        sessionRepository.save(DefenseSession.builder()
                .council(council)
                .name(name)
                .sessionDate(req.getSessionDate())
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .createdBy(me)
                .build());
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void deleteDefenseSession(UUID sessionPublicId) {
        defenseLockService.lockCouncilWithAssignmentsBySession(sessionPublicId);
        DefenseSession session = sessionRepository.findByPublicId(sessionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND));
        DefenseCouncil council = session.getCouncil();
        councilPermissionService.requirePermission(council, currentTeacher(), CouncilPermissionService.CREATE_DEFENSE_SLOT);

        List<DefenseAssignment> inSession = assignmentRepository.findAllByCouncilId(council.getId()).stream()
                .filter(a -> a.getDefenseSession() != null && a.getDefenseSession().getId().equals(session.getId()))
                .toList();
        // Sinh viên đã bảo vệ xong / đã có phiếu chấm Hội đồng thì không gỡ ca được -> không xóa ca
        for (DefenseAssignment a : inSession) {
            if (a.getDefenseStatus() == DefenseStatus.COMPLETED
                    || assignmentRepository.existsCouncilSheetByTopicId(a.getThesisTopic().getId())) {
                throw new AppException(ErrorCode.DEFENSE_SESSION_CANNOT_DELETE);
            }
        }

        // Gỡ sinh viên trong ca về Chưa xếp ca rồi xóa ca
        for (DefenseAssignment a : inSession) {
            if (a.getDefenseStatus() == DefenseStatus.SCHEDULED) {
                clearSlot(a);
            } else {
                a.setDefenseSession(null);
                assignmentRepository.save(a);
            }
        }
        assignmentRepository.flush();
        sessionRepository.delete(session);
    }

    // Gỡ ca của sinh viên (về READY_FOR_DEFENSE) và báo cho sinh viên
    private void clearSlot(DefenseAssignment assignment) {
        assignment.setSlotOrder(null);
        assignment.setDefenseStartTime(null);
        assignment.setDefenseEndTime(null);
        assignment.setRoom(null);
        assignment.setDefenseSession(null);
        assignment.setScheduledBy(null);
        assignment.setScheduledAt(null);
        assignment.setDefenseStatus(DefenseStatus.READY_FOR_DEFENSE);
        assignmentRepository.save(assignment);

        notify(assignment.getThesisTopic().getStudent().getAccount(), String.format(
                "Lịch bảo vệ đồ án của bạn tại Hội đồng %s đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ.",
                assignment.getCouncil().getCode()));
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    private Teacher currentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private boolean isTopicActive(ThesisTopic topic) {
        return topic.getStatus() != TopicStatus.DISQUALIFIED
                && topic.getStatus() != TopicStatus.CANCELLED
                && topic.getStatus() != TopicStatus.COMPLETED;
    }

    private boolean isSchedulable(DefenseAssignment assignment) {
        ThesisTopic topic = assignment.getThesisTopic();
        return topic.getCurrentStage() == ThesisStage.STAGE_5_REVIEW_PASSED
                && SCHEDULABLE_STATUSES.contains(assignment.getDefenseStatus())
                && isTopicActive(topic);
    }

    // from <= start < end <= to
    private boolean isWithin(LocalDateTime start, LocalDateTime end, LocalDateTime from, LocalDateTime to) {
        return from != null && to != null && !start.isBefore(from) && !end.isAfter(to);
    }

    private DefenseSlotResponse toSlotResponse(DefenseAssignment a, ThesisScore score, boolean canScheduleCouncil) {
        ThesisTopic topic = a.getThesisTopic();
        boolean schedulable = canScheduleCouncil && isSchedulable(a);
        return DefenseSlotResponse.builder()
                .defenseAssignmentPublicId(a.getPublicId())
                .thesisTopicPublicId(topic.getPublicId())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .className(topic.getStudent().getClassName())
                .topicName(topic.getName())
                .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                .coSupervisorName(topic.getCoLecturer() != null ? fullName(topic.getCoLecturer().getAccount()) : null)
                .defenseStatus(a.getDefenseStatus())
                .currentStage(topic.getCurrentStage())
                .examinerScore(score != null ? score.getExaminerScore() : null)
                .slotOrder(a.getSlotOrder())
                .defenseStartTime(a.getDefenseStartTime())
                .defenseEndTime(a.getDefenseEndTime())
                .room(a.getRoom())
                .sessionPublicId(a.getDefenseSession() != null ? a.getDefenseSession().getPublicId() : null)
                .scheduledAt(a.getScheduledAt())
                .scheduledByName(a.getScheduledBy() != null ? fullName(a.getScheduledBy().getAccount()) : null)
                .canSchedule(schedulable)
                .canUnschedule(schedulable && a.getDefenseStatus() == DefenseStatus.SCHEDULED)
                .build();
    }

    private String format(LocalDateTime time) {
        return time != null ? time.format(DATE_TIME_FORMATTER) : "";
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    private String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private void notify(Account recipient, String message) {
        if (recipient != null) {
            notificationService.pushNotification(message, recipient);
        }
    }
}
