package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionAutoRequest;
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
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionUpdateRequest;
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
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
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
    private final NotificationMailSender notificationMailSender;

    // Tiêu đề email gửi kèm thông báo lịch bảo vệ
    private static final String MAIL_TITLE = "[GPMS] Thông báo lịch bảo vệ ĐATN";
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
        // Mốc phản biện (GVPB nộp nhận xét): hết mốc này mới được phân ca
        SemesterDeadline reviewDeadline = deadlineCheckService
                .getGvpbNopNhanXetDeadline(council.getSemester().getId())
                .orElse(null);
        ScheduleBlockedReason blockedReason = null;
        if (!councilPermissionService.hasPermission(myMembership, CouncilPermissionService.CREATE_DEFENSE_SLOT)) {
            blockedReason = ScheduleBlockedReason.NO_PERMISSION;
        } else if (council.getStatus() != CouncilStatus.PUBLISHED) {
            blockedReason = ScheduleBlockedReason.COUNCIL_NOT_PUBLISHED;
        } else if (deadline == null) {
            blockedReason = ScheduleBlockedReason.DEADLINE_NOT_CONFIGURED;
        } else if (reviewDeadline == null) {
            blockedReason = ScheduleBlockedReason.REVIEW_DEADLINE_NOT_CONFIGURED;
        } else if (!reviewDeadline.isEndedAt(LocalDateTime.now())) {
            blockedReason = ScheduleBlockedReason.REVIEW_NOT_ENDED;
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
                        .finalizedAt(s.getFinalizedAt())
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
                .reviewEndAt(reviewDeadline != null ? reviewDeadline.getEndDate() : null)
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
        // Chỉ phân ca khi đã hết thời gian phản biện (mốc GVPB nộp nhận xét)
        requireReviewEnded(council);

        // 2. Sinh viên đã đạt phản biện
        if (!isSchedulable(assignment)) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);
        }

        // 3. Sinh viên bắt buộc thuộc 1 ca của đúng Hội đồng; giờ bảo vệ lấy theo giờ của ca (không nhận từ client)
        DefenseSession session = assignment.getDefenseSession();
        if (req.getSessionPublicId() != null) {
            session = sessionRepository.findByPublicId(req.getSessionPublicId())
                    .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND));
            if (!session.getCouncil().getId().equals(council.getId())) {
                throw new AppException(ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);
            }
        }
        if (session == null) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_REQUIRED);
        }
        // Ca đã chốt: không thêm / đổi sinh viên trong ca nữa
        if (session.isFinalized()) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
        }
        LocalDateTime start = session.getSessionDate().atTime(session.getStartTime());
        LocalDateTime end = session.getSessionDate().atTime(session.getEndTime());
        if (!start.isBefore(end)) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_TIME_INVALID);
        }

        // 4a. Ca nằm trong khung lịch tổng thể của Hội đồng
        requireWithinCouncilTime(council, start, end);

        // 4b. Không trùng slotOrder, không chồng giờ sinh viên ở ca khác trong Hội đồng (sinh viên cùng ca chung giờ)
        List<DefenseAssignment> others = assignmentRepository.findAllByCouncilId(council.getId()).stream()
                .filter(a -> !a.getId().equals(assignment.getId()))
                .filter(a -> a.getDefenseStatus() == DefenseStatus.SCHEDULED || a.getDefenseStatus() == DefenseStatus.COMPLETED)
                .toList();
        for (DefenseAssignment other : others) {
            if (req.getSlotOrder().equals(other.getSlotOrder())) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_ORDER_DUPLICATE, String.format(
                        "Ca số %d đã được xếp cho sinh viên khác trong Hội đồng", req.getSlotOrder()));
            }
            if (!isSameSession(session, other.getDefenseSession()) && overlaps(start, end, other)) {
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

        boolean isReschedule = assignment.getDefenseStatus() == DefenseStatus.SCHEDULED;

        // Thực thi: lưu ca, scheduledAt = now(), defenseStatus = SCHEDULED
        applySlot(assignment, session, req.getSlotOrder(), start, end, room, me);

        // Thông báo sinh viên + thành viên Hội đồng
        String studentName = fullName(topic.getStudent().getAccount());
        String slotText = String.format("ca số %d, %s - %s, tại %s",
                req.getSlotOrder(), format(start), end.toLocalTime(), room);
        notifyStudent(topic.getStudent().getAccount(), String.format(
                isReschedule
                        ? "Lịch bảo vệ đồ án của bạn đã được thay đổi: %s (Hội đồng %s)."
                        : "Bạn đã được xếp lịch bảo vệ đồ án: %s (Hội đồng %s).",
                slotText, council.getCode()));
        String memberMessage = String.format(
                isReschedule
                        ? "Hội đồng %s: đã đổi lịch bảo vệ của sinh viên %s (%s) sang %s."
                        : "Hội đồng %s: sinh viên %s (%s) được xếp lịch bảo vệ %s.",
                council.getCode(), studentName, topic.getStudent().getStudentCode(), slotText);
        notifyMembers(memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId()), memberMessage);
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
        if (assignment.getDefenseSession() != null && assignment.getDefenseSession().isFinalized()) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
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
        // Chỉ phân ca khi đã hết thời gian phản biện (mốc GVPB nộp nhận xét)
        requireReviewEnded(council);
        List<DefenseSession> existing = sessionRepository
                .findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId());
        String name = requireValidNewSession(council, req, existing);

        sessionRepository.save(newSession(council, req, name, me));
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest req) {
        // Khóa như xếp từng sinh viên: mọi Hội đồng của học kỳ (chống trùng phòng / thành viên) rồi sinh viên
        defenseLockService.lockSemesterForCouncilUpdate(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();
        councilPermissionService.requirePermission(council, me, CouncilPermissionService.CREATE_DEFENSE_SLOT);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }
        // Chỉ phân ca khi đã hết thời gian phản biện (mốc GVPB nộp nhận xét)
        requireReviewEnded(council);

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilId(council.getId());
        Map<UUID, DefenseAssignment> byPublicId = assignments.stream()
                .collect(Collectors.toMap(DefenseAssignment::getPublicId, Function.identity()));
        // Giờ cũ của sinh viên có trong request sẽ bị ghi đè nên không tính là chồng giờ
        Set<UUID> requested = req.getSessions().stream()
                .flatMap(item -> item.getDefenseAssignmentPublicIds().stream())
                .collect(Collectors.toSet());
        List<DefenseAssignment> occupied = assignments.stream()
                .filter(x -> x.getDefenseStatus() == DefenseStatus.SCHEDULED
                        || x.getDefenseStatus() == DefenseStatus.COMPLETED)
                .filter(x -> !requested.contains(x.getPublicId()))
                .toList();

        // Kiểm tra HẾT mọi ca và sinh viên trước khi lưu: 1 lỗi thì không tạo ca nào
        List<DefenseSession> checkedSessions = new ArrayList<>(sessionRepository
                .findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId()));
        List<PlannedSession> plan = new ArrayList<>();
        Set<UUID> seenStudents = new HashSet<>();
        for (DefenseSessionAutoRequest.Item item : req.getSessions()) {
            DefenseSessionRequest sessionRequest = item.getSession();
            String name = requireValidNewSession(council, sessionRequest, checkedSessions);
            DefenseSession session = newSession(council, sessionRequest, name, me);
            checkedSessions.add(session);

            LocalDateTime start = sessionRequest.getSessionDate().atTime(sessionRequest.getStartTime());
            LocalDateTime end = sessionRequest.getSessionDate().atTime(sessionRequest.getEndTime());
            List<DefenseAssignment> students = new ArrayList<>();
            for (UUID publicId : item.getDefenseAssignmentPublicIds()) {
                DefenseAssignment student = byPublicId.get(publicId);
                if (student == null) {
                    throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
                }
                // Chỉ xếp sinh viên đủ điều kiện, chưa gắn ca (đã có giờ thì Hội đồng chưa chấm) và không lặp lại
                if (!seenStudents.add(publicId) || !isSchedulable(student) || !canAutoAssign(student)) {
                    throw new AppException(ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE, String.format(
                            "Sinh viên %s không đủ điều kiện, đã được xếp ca hoặc đã có phiếu chấm Hội đồng",
                            studentLabel(student)));
                }
                students.add(student);
            }
            if (!students.isEmpty()) {
                for (DefenseAssignment other : occupied) {
                    if (overlaps(start, end, other)) {
                        throw new AppException(ErrorCode.DEFENSE_SLOT_OVERLAP, String.format(
                                "Ca \"%s\" bị chồng giờ với sinh viên %s đã được xếp (%s - %s)", name,
                                studentLabel(other), format(other.getDefenseStartTime()),
                                format(other.getDefenseEndTime())));
                    }
                }
            }
            plan.add(new PlannedSession(session, start, end, students));
        }

        String councilRoom = trimToNull(council.getLocation());
        Function<DefenseAssignment, String> roomOf = student -> {
            String ownRoom = trimToNull(student.getRoom());
            return ownRoom != null ? ownRoom : councilRoom;
        };
        if (plan.stream().flatMap(p -> p.students().stream()).anyMatch(student -> roomOf.apply(student) == null)) {
            throw new AppException(ErrorCode.DEFENSE_ROOM_REQUIRED);
        }
        // Không trùng phòng / thành viên Hội đồng với ca của Hội đồng khác
        for (PlannedSession p : plan) {
            p.students().stream().map(roomOf).distinct().forEach(room ->
                    scheduleGuardService.requireNoCrossCouncilConflict(council, p.start(), p.end(), room));
        }

        Set<Integer> usedOrders = assignments.stream()
                .map(DefenseAssignment::getSlotOrder)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        int order = 1;
        int scheduled = 0;
        for (PlannedSession p : plan) {
            DefenseSession session = sessionRepository.save(p.session());
            for (DefenseAssignment student : p.students()) {
                boolean isReschedule = student.getDefenseStartTime() != null;
                // Sinh viên đã có số thứ tự thì giữ; chưa có thì lấy số nhỏ nhất chưa ai dùng
                Integer slotOrder = student.getSlotOrder();
                if (slotOrder == null) {
                    while (usedOrders.contains(order)) {
                        order++;
                    }
                    usedOrders.add(order);
                    slotOrder = order;
                }
                String room = roomOf.apply(student);
                applySlot(student, session, slotOrder, p.start(), p.end(), room, me);
                notifyStudent(student.getThesisTopic().getStudent().getAccount(), String.format(
                        isReschedule
                                ? "Lịch bảo vệ đồ án của bạn đã được thay đổi: ca số %d, %s - %s, tại %s (Hội đồng %s)."
                                : "Bạn đã được xếp lịch bảo vệ đồ án: ca số %d, %s - %s, tại %s (Hội đồng %s).",
                        slotOrder, format(p.start()), p.end().toLocalTime(), room, council.getCode()));
                scheduled++;
            }
        }

        // Mỗi thành viên Hội đồng nhận 1 thông báo tổng thay vì 1 thông báo cho từng sinh viên
        String summary = String.format("Hội đồng %s: đã tạo %d ca bảo vệ và xếp lịch cho %d sinh viên.",
                council.getCode(), plan.size(), scheduled);
        notifyMembers(memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId()), summary);
        return scheduled;
    }

    private record PlannedSession(DefenseSession session, LocalDateTime start, LocalDateTime end,
                                  List<DefenseAssignment> students) {
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request) {
        // Đổi giờ ca là đổi giờ của cả nhóm sinh viên nên khóa như xếp ca (chống trùng phòng / thành viên)
        defenseLockService.lockSemesterForCouncilUpdate(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        councilPermissionService.requirePermission(council, currentTeacher(), CouncilPermissionService.CREATE_DEFENSE_SLOT);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }
        // Chỉ phân ca khi đã hết thời gian phản biện (mốc GVPB nộp nhận xét)
        requireReviewEnded(council);
        DefenseSession session = sessionRepository.findByPublicId(sessionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND));
        if (!session.getCouncil().getId().equals(council.getId())) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);
        }
        if (session.isFinalized()) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
        }
        // Người khác đã sửa ca sau khi hộp được mở: lưu tiếp sẽ ghi đè thay đổi của họ (đọc sau khi khóa)
        if (!isUnchanged(session, request.getOriginal())) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_CHANGED);
        }
        DefenseSessionRequest req = request.getSession();

        boolean isTimeChanged = !session.getSessionDate().equals(req.getSessionDate())
                || !session.getStartTime().equals(req.getStartTime())
                || !session.getEndTime().equals(req.getEndTime());
        String name = req.getName().trim();
        boolean isRenamedToOtherName = !name.equalsIgnoreCase(session.getName());
        if (isRenamedToOtherName && sessionRepository.existsByCouncilIdAndNameIgnoreCase(council.getId(), name)) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);
        }
        // Chỉ đổi tên thì không ảnh hưởng giờ bảo vệ của sinh viên
        if (!isTimeChanged) {
            session.setName(name);
            sessionRepository.save(session);
            return;
        }

        if (!req.getStartTime().isBefore(req.getEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_TIME_INVALID);
        }
        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilId(council.getId());
        List<DefenseAssignment> inSession = assignments.stream()
                .filter(a -> isSameSession(session, a.getDefenseSession()))
                .toList();
        for (DefenseAssignment a : inSession) {
            if (a.getDefenseStatus() == DefenseStatus.COMPLETED
                    || assignmentRepository.existsCouncilSheetByTopicId(a.getThesisTopic().getId())) {
                throw new AppException(ErrorCode.DEFENSE_SESSION_CANNOT_EDIT);
            }
        }

        LocalDateTime start = req.getSessionDate().atTime(req.getStartTime());
        LocalDateTime end = req.getSessionDate().atTime(req.getEndTime());
        requireWithinCouncilTime(council, start, end);
        List<DefenseSession> otherSessions = sessionRepository
                .findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId()).stream()
                .filter(other -> !isSameSession(session, other))
                .toList();
        requireNoSessionOverlap(req, name, otherSessions);

        // Không chồng giờ sinh viên đã xếp ở ngoài ca này (kể cả sinh viên chưa gắn ca)
        for (DefenseAssignment other : assignments) {
            boolean isOccupied = other.getDefenseStatus() == DefenseStatus.SCHEDULED
                    || other.getDefenseStatus() == DefenseStatus.COMPLETED;
            if (isOccupied && !isSameSession(session, other.getDefenseSession()) && overlaps(start, end, other)) {
                throw new AppException(ErrorCode.DEFENSE_SLOT_OVERLAP, String.format(
                        "Ca \"%s\" bị chồng giờ với sinh viên %s đã được xếp (%s - %s)", name,
                        studentLabel(other), format(other.getDefenseStartTime()), format(other.getDefenseEndTime())));
            }
        }

        List<DefenseAssignment> scheduled = inSession.stream()
                .filter(a -> a.getDefenseStatus() == DefenseStatus.SCHEDULED)
                .toList();
        // Không trùng phòng / thành viên Hội đồng với ca của Hội đồng khác (mỗi phòng đang dùng trong ca)
        scheduled.stream()
                .map(DefenseAssignment::getRoom)
                .distinct()
                .forEach(room -> scheduleGuardService.requireNoCrossCouncilConflict(council, start, end, room));

        session.setName(name);
        session.setSessionDate(req.getSessionDate());
        session.setStartTime(req.getStartTime());
        session.setEndTime(req.getEndTime());
        sessionRepository.save(session);

        if (scheduled.isEmpty()) {
            return;
        }
        for (DefenseAssignment a : scheduled) {
            a.setDefenseStartTime(start);
            a.setDefenseEndTime(end);
            assignmentRepository.save(a);
            notifyStudent(a.getThesisTopic().getStudent().getAccount(), String.format(
                    "Lịch bảo vệ đồ án của bạn đã được thay đổi: ca số %d, %s - %s, tại %s (Hội đồng %s).",
                    a.getSlotOrder(), format(start), end.toLocalTime(), a.getRoom(), council.getCode()));
        }
        // Mỗi thành viên Hội đồng nhận 1 thông báo tổng thay vì 1 thông báo cho từng sinh viên
        String summary = String.format("Hội đồng %s: ca \"%s\" đổi sang %s - %s, áp dụng cho %d sinh viên.",
                council.getCode(), name, format(start), end.toLocalTime(), scheduled.size());
        notifyMembers(memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId()), summary);
    }

    private boolean isUnchanged(DefenseSession session, DefenseSessionRequest original) {
        return session.getName().equals(original.getName())
                && session.getSessionDate().equals(original.getSessionDate())
                && session.getStartTime().equals(original.getStartTime())
                && session.getEndTime().equals(original.getEndTime());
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
        if (session.isFinalized()) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
        }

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

        notifyStudent(assignment.getThesisTopic().getStudent().getAccount(), String.format(
                "Lịch bảo vệ đồ án của bạn tại Hội đồng %s đã bị hủy, vui lòng chờ Hội đồng xếp lại ca bảo vệ.",
                assignment.getCouncil().getCode()));
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    // Khung giờ của ca chỉ cần nằm trong khung lịch bảo vệ của Hội đồng (không kiểm tra mốc tổ chức bảo vệ)
    private void requireWithinCouncilTime(DefenseCouncil council, LocalDateTime start, LocalDateTime end) {
        if (!isWithin(start, end, council.getDefenseStartTime(), council.getDefenseEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_OUT_OF_COUNCIL_TIME, String.format(
                    "Ca bảo vệ phải nằm trong khung lịch của Hội đồng: %s - %s",
                    format(council.getDefenseStartTime()), format(council.getDefenseEndTime())));
        }
    }

    // Kiểm tra 1 ca sắp tạo so với các ca đã có (kể cả ca cùng đợt tạo); trả về tên đã chuẩn hóa
    private String requireValidNewSession(DefenseCouncil council, DefenseSessionRequest req,
                                          List<DefenseSession> others) {
        if (!req.getStartTime().isBefore(req.getEndTime())) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_TIME_INVALID);
        }
        String name = req.getName().trim();
        if (sessionRepository.existsByCouncilIdAndNameIgnoreCase(council.getId(), name)
                || others.stream().anyMatch(o -> o.getName().equalsIgnoreCase(name))) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);
        }
        requireWithinCouncilTime(council, req.getSessionDate().atTime(req.getStartTime()),
                req.getSessionDate().atTime(req.getEndTime()));
        requireNoSessionOverlap(req, name, others);
        return name;
    }

    // Ca này kết thúc đúng lúc ca kia bắt đầu thì được
    private void requireNoSessionOverlap(DefenseSessionRequest req, String name, List<DefenseSession> others) {
        for (DefenseSession other : others) {
            if (other.getSessionDate().equals(req.getSessionDate())
                    && req.getStartTime().isBefore(other.getEndTime())
                    && other.getStartTime().isBefore(req.getEndTime())) {
                throw new AppException(ErrorCode.DEFENSE_SESSION_OVERLAP, String.format(
                        "Ca \"%s\" bị chồng giờ với ca \"%s\" (%s - %s)",
                        name, other.getName(), other.getStartTime(), other.getEndTime()));
            }
        }
    }

    private DefenseSession newSession(DefenseCouncil council, DefenseSessionRequest req, String name, Teacher creator) {
        return DefenseSession.builder()
                .council(council)
                .name(name)
                .sessionDate(req.getSessionDate())
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .createdBy(creator)
                .build();
    }

    private void applySlot(DefenseAssignment assignment, DefenseSession session, Integer slotOrder,
                           LocalDateTime start, LocalDateTime end, String room, Teacher scheduledBy) {
        assignment.setDefenseSession(session);
        assignment.setSlotOrder(slotOrder);
        assignment.setDefenseStartTime(start);
        assignment.setDefenseEndTime(end);
        assignment.setRoom(room);
        assignment.setScheduledBy(scheduledBy);
        assignment.setScheduledAt(LocalDateTime.now());
        assignment.setDefenseStatus(DefenseStatus.SCHEDULED);
        assignmentRepository.save(assignment);
    }

    private boolean isSameSession(DefenseSession session, DefenseSession other) {
        return other != null && session.getId() != null && session.getId().equals(other.getId());
    }

    private boolean overlaps(LocalDateTime start, LocalDateTime end, DefenseAssignment other) {
        return other.getDefenseStartTime() != null && other.getDefenseEndTime() != null
                && start.isBefore(other.getDefenseEndTime()) && other.getDefenseStartTime().isBefore(end);
    }

    private String studentLabel(DefenseAssignment assignment) {
        Student student = assignment.getThesisTopic().getStudent();
        return fullName(student.getAccount()) + " (" + student.getStudentCode() + ")";
    }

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

    // Chưa gắn ca; sinh viên đã có giờ chỉ được ghi đè khi Hội đồng chưa chấm
    private boolean canAutoAssign(DefenseAssignment assignment) {
        return assignment.getDefenseSession() == null
                && (assignment.getDefenseStartTime() == null
                || !assignmentRepository.existsCouncilSheetByTopicId(assignment.getThesisTopic().getId()));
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
                .canAutoAssign(schedulable && canAutoAssign(a))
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

    // Thông báo trong hệ thống + email cùng nội dung (email gửi sau commit, lỗi không ảnh hưởng nghiệp vụ)
    private void notifyStudent(Account recipient, String message) {
        if (recipient != null) {
            notificationService.pushNotification(message, recipient);
            notificationMailSender.sendToStudent(recipient, MAIL_TITLE, message);
        }
    }

    // Cùng một nội dung cho mọi thành viên Hội đồng: thông báo từng người + 1 email gửi hàng loạt (SendGrid)
    private void notifyMembers(List<DefenseCouncilMember> members, String message) {
        List<Account> accounts = new ArrayList<>();
        for (DefenseCouncilMember member : members) {
            Account account = member.getTeacher() != null ? member.getTeacher().getAccount() : null;
            if (account != null) {
                notificationService.pushNotification(message, account);
                accounts.add(account);
            }
        }
        notificationMailSender.sendBulkToTeachers(accounts, MAIL_TITLE, message);
    }

    /**
     * Phân ca (tạo / sửa ca, xếp sinh viên vào ca) chỉ mở khi đã hết thời gian phản biện:
     * mốc GVPB nộp nhận xét đã kết thúc (đúng giờ kết thúc vẫn còn trong thời gian phản biện).
     */
    private void requireReviewEnded(DefenseCouncil council) {
        SemesterDeadline review = deadlineCheckService
                .getGvpbNopNhanXetDeadline(council.getSemester().getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SCHEDULE_REVIEW_DEADLINE_NOT_CONFIGURED));
        if (!review.isEndedAt(LocalDateTime.now())) {
            throw new AppException(ErrorCode.DEFENSE_SCHEDULE_REVIEW_NOT_ENDED, String.format(
                    "Chưa hết thời gian phản biện (đến %s), chưa thể phân ca bảo vệ",
                    review.getEndDate() != null ? review.getEndDate().format(DATE_TIME_FORMATTER) : ""));
        }
    }
}
