package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import com.example.tlu_gpms_system.features.defense.enums.ScoreBoardAccess;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseMinutesRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseRevisionRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreBoardAssembler;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpSubscription;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BƯỚC 14 – Pha 1c (Inter 3): Bảng điểm bảo vệ realtime.
 *
 * - Topic chung /topic/defense-score/{id}: bản đã ẩn điểm theo quy tắc Ủy viên (đủ 5/5 phiếu HĐ thì hiện toàn bộ).
 * - Kênh riêng /user/queue/defense-score/{id}: bản đầy đủ, chỉ người có quyền xem đầy đủ được SUBSCRIBE.
 * - version giữ trong bộ nhớ, tăng dần mỗi lần đẩy (simple broker chỉ đúng khi BE chạy 1 instance).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseScoreBoardServiceImpl implements DefenseScoreBoardService {

    private static final String VIEWER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER', 'ADMIN')";

    public static final String TOPIC_PREFIX = "/topic/defense-score/";
    public static final String USER_QUEUE_PREFIX = "/queue/defense-score/";

    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseCouncilRepository councilRepository;
    private final DefenseMinutesRepository minutesRepository;
    private final DefenseRevisionRepository revisionRepository;
    private final AccountQueryService accountQueryService;
    private final AuthenticationService authenticationService;
    private final CouncilPermissionService councilPermissionService;
    private final DefenseScoreSnapshotService scoreSnapshotService;
    private final MajorScopeResolver majorScopeResolver;
    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry simpUserRegistry;

    // version bảng điểm theo từng sinh viên (defenseAssignment.publicId)
    private final Map<UUID, AtomicLong> versions = new ConcurrentHashMap<>();

    @Override
    @PreAuthorize(VIEWER_ROLES)
    @Transactional(readOnly = true)
    public DefenseScoreBoardResponse getScoreBoard(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        Teacher me = currentTeacherOrNull();
        ScoreBoardAccess access = resolveAccess(assignment, me);

        DefenseScoreSnapshot snapshot = scoreSnapshotService.load(assignment);
        return DefenseScoreBoardAssembler.toResponse(snapshot, me != null ? me.getId() : null,
                limitPendingExaminer(access, snapshot, me) == ScoreBoardAccess.FULL,
                currentVersion(defenseAssignmentPublicId));
    }

    @Override
    @PreAuthorize(VIEWER_ROLES)
    @Transactional(readOnly = true)
    public List<CouncilScoreSummaryItemResponse> getCouncilScoreBoards(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacherOrNull();
        ScoreBoardAccess councilAccess = resolveAccess(council, me);
        Long viewerId = me != null ? me.getId() : null;

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilIdWithTopicDetails(council.getId()).stream()
                .filter(a -> a.getThesisTopic().getCurrentStage().compareTo(ThesisStage.STAGE_5_REVIEW_PASSED) >= 0)
                .sorted(Comparator.comparing(DefenseAssignment::getSlotOrder, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        if (assignments.isEmpty()) {
            return List.of();
        }
        List<Long> assignmentIds = assignments.stream().map(DefenseAssignment::getId).toList();
        Map<Long, DefenseMinutes> minutesByAssignment = minutesRepository.findAllByDefenseAssignmentIdIn(assignmentIds).stream()
                .collect(Collectors.toMap(m -> m.getDefenseAssignment().getId(), Function.identity()));
        Map<Long, DefenseRevision> revisionByAssignment = revisionRepository.findAllByDefenseAssignmentIdIn(assignmentIds).stream()
                .collect(Collectors.toMap(r -> r.getDefenseAssignment().getId(), Function.identity()));

        return assignments.stream().map(a -> {
            ThesisTopic topic = a.getThesisTopic();
            DefenseMinutes minutes = minutesByAssignment.get(a.getId());
            DefenseRevision revision = revisionByAssignment.get(a.getId());
            DefenseScoreSnapshot snapshot = scoreSnapshotService.load(a);
            boolean full = limitPendingExaminer(councilAccess, snapshot, me) == ScoreBoardAccess.FULL;
            return CouncilScoreSummaryItemResponse.builder()
                    .defenseAssignmentPublicId(a.getPublicId())
                    .studentCode(topic.getStudent().getStudentCode())
                    .studentName(fullName(topic.getStudent().getAccount()))
                    .className(topic.getStudent().getClassName())
                    .topicName(topic.getName())
                    .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                    .minutesStatus(minutes != null ? minutes.getStatus() : null)
                    .revisionRequired(minutes != null ? minutes.getRevisionRequired() : null)
                    .revisionPublicId(revision != null ? revision.getPublicId() : null)
                    .revisionStatus(revision != null ? revision.getStatus() : null)
                    .board(DefenseScoreBoardAssembler.toResponse(snapshot, viewerId, full, currentVersion(a.getPublicId())))
                    .build();
        }).toList();
    }

    @Override
    @PreAuthorize(VIEWER_ROLES)
    @Transactional(readOnly = true)
    public ScoreBoardAccess resolveAccess(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        Teacher me = currentTeacherOrNull();
        ScoreBoardAccess access = resolveAccess(assignment, me);
        return access == ScoreBoardAccess.FULL && me != null
                ? limitPendingExaminer(access, scoreSnapshotService.load(assignment), me)
                : access;
    }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public void broadcastByTopicId(Long topicId) {
        DefenseAssignment assignment = assignmentRepository.findByThesisTopicId(topicId).orElse(null);
        if (assignment == null) {
            return;
        }
        UUID publicId = assignment.getPublicId();
        DefenseScoreSnapshot snapshot = scoreSnapshotService.load(assignment);
        long version = versions.computeIfAbsent(publicId, k -> new AtomicLong()).incrementAndGet();

        // Bản tin chung: ẩn điểm theo quy tắc Ủy viên
        messagingTemplate.convertAndSend(TOPIC_PREFIX + publicId,
                DefenseScoreBoardAssembler.toResponse(snapshot, null, false, version));

        // Bản đầy đủ: chỉ gửi cho người đang SUBSCRIBE kênh riêng (đã kiểm tra quyền FULL lúc SUBSCRIBE)
        String queue = USER_QUEUE_PREFIX + publicId;
        Set<String> fullViewers = simpUserRegistry
                .findSubscriptions((SimpSubscription s) -> s.getDestination() != null && s.getDestination().contains(queue))
                .stream()
                .map(s -> s.getSession().getUser().getName())
                .collect(Collectors.toSet());
        if (!fullViewers.isEmpty()) {
            DefenseScoreBoardResponse full = DefenseScoreBoardAssembler.toResponse(snapshot, null, true, version);
            for (String user : fullViewers) {
                messagingTemplate.convertAndSendToUser(user, queue, full);
            }
        }
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    /**
     * ADMIN, TBM đúng ngành, Chủ tịch / Thư ký (VIEW_COUNCIL_FINAL_SCORES) -> FULL; thành viên khác của đúng Hội đồng -> LIMITED.
     */
    private ScoreBoardAccess resolveAccess(DefenseAssignment assignment, Teacher me) {
        return resolveAccess(assignment.getCouncil(), me);
    }

    private ScoreBoardAccess resolveAccess(DefenseCouncil council, Teacher me) {
        if (hasRole("ADMIN")) {
            return ScoreBoardAccess.FULL;
        }
        if (hasRole("HEAD_OF_MAJOR") && majorScopeResolver.current().allows(council.getMajor())) {
            return ScoreBoardAccess.FULL;
        }
        DefenseCouncilMember membership = me == null ? null
                : memberRepository.findMembership(council.getId(), council.getSemester().getId(), me.getId()).orElse(null);
        if (membership == null) {
            throw new AppException(ErrorCode.FORBIDDEN, "Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này");
        }
        return councilPermissionService.hasPermission(membership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES)
                ? ScoreBoardAccess.FULL
                : ScoreBoardAccess.LIMITED;
    }

    // Kể cả Chủ tịch / Thư ký / TBM: đang là GVPB chưa nộp phiếu thì không được xem điểm hướng dẫn và điểm người khác
    private ScoreBoardAccess limitPendingExaminer(ScoreBoardAccess access, DefenseScoreSnapshot snapshot, Teacher me) {
        return me != null && snapshot.isExaminerPendingSubmit(me.getId()) ? ScoreBoardAccess.LIMITED : access;
    }

    private long currentVersion(UUID publicId) {
        AtomicLong v = versions.get(publicId);
        return v != null ? v.get() : 0L;
    }

    private DefenseAssignment findAssignment(UUID publicId) {
        return assignmentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
    }

    private Teacher currentTeacherOrNull() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId()).orElse(null);
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    private boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }
}
