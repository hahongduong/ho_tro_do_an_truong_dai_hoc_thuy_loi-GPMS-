package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseGraderSheetResponse;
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
import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseScoreTrialRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreTrialResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseMinutesStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.event.DefenseCompletedEvent;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseMinutesRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseSessionResponse;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import com.example.tlu_gpms_system.features.defense.service.RubricSheetFileService;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreSnapshot;
import com.example.tlu_gpms_system.features.grade_capstone.service.helper.AdvisorGradingRules;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BƯỚC 14 (Inter 3): Chấm điểm Hội đồng, cảnh báo điểm lệch, biên bản, hoàn tất bảo vệ.
 *
 * Quy ước nghiệp vụ đã chốt:
 * - @PreAuthorize chỉ chặn ở mức "là giảng viên"; quyền thật kiểm tra qua CouncilPermissionService
 *   (vai trò trong đúng Hội đồng + học kỳ -> permission trong role_permission):
 *   chấm phiếu GRADE_COUNCIL; xem biên bản VIEW_MINUTES; lập / sửa biên bản CREATE_MINUTES / UPDATE_MINUTES;
 *   hoàn tất bảo vệ COMPLETE_DEFENSE.
 * - Hội đồng cố định 5 thành viên, cả 5 chấm phiếu COUNCIL theo rubric Hội đồng của học kỳ. Chấm mở theo CA: từ giờ bắt
 *   đầu ca (DefenseSession) chứa sinh viên tới khi Chủ tịch / Thư ký Hoàn tất bảo vệ (COMPLETED), không phụ thuộc
 *   mốc TO_CHUC_HOI_DONG_BAO_VE; được sửa / nộp lại phiếu trong khoảng đó, mỗi lần lưu đều chạy lại Pha 1b.
 * - Pha 1b (cảnh báo lệch + tính điểm) nằm ở DefenseScoreCalculator; PASS_SCORE = 5.5 (ScoreConstants).
 * - Điểm lệch >= 1.5 chỉ cảnh báo, vẫn được tính; Chủ tịch / Thư ký dùng bảng thử điểm (trialScore),
 *   người chấm (HĐ, GVHD, GVPB) tự sửa phiếu của mình tới khi Hoàn tất bảo vệ.
 * - Không đạt khi bảo vệ (councilScore < 5.5 hoặc finalScore < 5.5): đề tài DISQUALIFIED, giữ STAGE_5_REVIEW_PASSED.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefenseEvaluationServiceImpl implements DefenseEvaluationService {

    // Chỉ chặn ở mức "là giảng viên"; vai trò Hội đồng + permission kiểm tra trong service
    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER')";

    static final String DISQUALIFY_REASON_DEFENSE = "Điểm trung bình Hội đồng dưới trung bình";

    // Trạng thái sinh viên còn được Hội đồng chấm / ghi biên bản / hoàn tất bảo vệ
    private static final Set<DefenseStatus> EVALUABLE_STATUSES =
            EnumSet.of(DefenseStatus.SCHEDULED, DefenseStatus.READY_FOR_DEFENSE);

    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseCouncilRepository councilRepository;
    private final DefenseMinutesRepository minutesRepository;
    private final AccountQueryService accountQueryService;
    private final AuthenticationService authenticationService;
    private final EvaluationSheetManageService evaluationSheetService;
    private final DeadlineCheckService deadlineCheckService;
    private final ThesisTopicService thesisTopicService;
    private final CouncilPermissionService councilPermissionService;
    private final DefenseScoreSnapshotService scoreSnapshotService;
    private final DefenseRevisionService defenseRevisionService;
    private final ThesisReportService thesisReportService;
    private final ApplicationEventPublisher eventPublisher;
    private final RubricSheetFileService rubricSheetFileService;
    private final DefenseLockService defenseLockService;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final DefenseSessionRepository sessionRepository;

    // =========================================================================
    // PHA 1: CHẤM PHIẾU HỘI ĐỒNG
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public CouncilGradingBoardResponse getCouncilGradingBoard(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();
        DefenseCouncilMember membership = councilPermissionService.requirePermission(
                council, me, CouncilPermissionService.GRADE_COUNCIL);

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilIdWithTopicDetails(council.getId());
        List<Long> assignmentIds = assignments.stream().map(DefenseAssignment::getId).toList();
        List<Long> topicIds = assignments.stream().map(a -> a.getThesisTopic().getId()).toList();

        Map<Long, EvaluationSheet> mySheetByTopic = evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.COUNCIL).stream()
                .filter(s -> s.getEvaluator().getId().equals(me.getId()))
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));
        Map<Long, DefenseMinutes> minutesByAssignment = assignmentIds.isEmpty()
                ? Map.of()
                : minutesRepository.findAllByDefenseAssignmentIdIn(assignmentIds).stream()
                        .collect(Collectors.toMap(m -> m.getDefenseAssignment().getId(), Function.identity()));
        Map<Long, String> reportByTopic = thesisReportService.findFinalReportFiles(topicIds);
        boolean councilPublished = council.getStatus() == CouncilStatus.PUBLISHED;

        List<CouncilGradingItemResponse> students = assignments.stream()
                // Chỉ sinh viên đã đạt phản biện mới ra Hội đồng chấm
                .filter(a -> a.getThesisTopic().getCurrentStage().compareTo(ThesisStage.STAGE_5_REVIEW_PASSED) >= 0)
                .sorted(Comparator.comparing(DefenseAssignment::getSlotOrder, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(a -> {
                    ThesisTopic topic = a.getThesisTopic();
                    EvaluationSheet sheet = mySheetByTopic.get(topic.getId());
                    DefenseMinutes minutes = minutesByAssignment.get(a.getId());
                    boolean submitted = sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;
                    return CouncilGradingItemResponse.builder()
                            .defenseAssignmentPublicId(a.getPublicId())
                            .studentCode(topic.getStudent().getStudentCode())
                            .studentName(fullName(topic.getStudent().getAccount()))
                            .className(topic.getStudent().getClassName())
                            .topicName(topic.getName())
                            .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                            .defenseStatus(a.getDefenseStatus())
                            .slotOrder(a.getSlotOrder())
                            .sessionPublicId(a.getDefenseSession() != null ? a.getDefenseSession().getPublicId() : null)
                            .defenseStartTime(a.getDefenseStartTime())
                            .defenseEndTime(a.getDefenseEndTime())
                            .room(a.getRoom())
                            .mySheetStatus(sheet != null ? sheet.getStatus() : null)
                            .myScore(submitted ? ScoreConstants.round1(sheet.getTotalScore()) : null)
                            .reportFileUrl(reportByTopic.get(topic.getId()))
                            .minutesStatus(minutes != null ? minutes.getStatus() : null)
                            .editable(councilPublished && isEvaluable(a) && !isSessionFinalized(a))
                            .build();
                })
                .toList();

        // Ca bảo vệ của Hội đồng, số sinh viên đếm trên danh sách được chấm
        Map<UUID, Long> countBySession = students.stream()
                .filter(s -> s.getSessionPublicId() != null)
                .collect(Collectors.groupingBy(CouncilGradingItemResponse::getSessionPublicId, Collectors.counting()));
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

        SemesterDeadline deadline = deadlineCheckService
                .getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                .orElse(null);

        return CouncilGradingBoardResponse.builder()
                .councilPublicId(council.getPublicId())
                .councilCode(council.getCode())
                .councilName(council.getName())
                .majorName(council.getMajor().getName())
                .location(council.getLocation())
                .status(council.getStatus())
                .myRole(membership.getRole())
                .myName(fullName(me.getAccount()))
                .gradingStartAt(deadline != null ? deadline.getStartDate() : null)
                .gradingEndAt(deadline != null ? deadline.getEndDate() : null)
                .gradingOpen(deadlineCheckService.isToChucHoiDongBaoVeOpen(council.getSemester().getId()))
                .canViewMinutes(councilPermissionService.hasPermission(membership, CouncilPermissionService.VIEW_MINUTES))
                .canEditMinutes(councilPermissionService.hasPermission(membership, CouncilPermissionService.UPDATE_MINUTES))
                .canCompleteDefense(councilPermissionService.hasPermission(membership, CouncilPermissionService.COMPLETE_DEFENSE))
                .canViewAllScores(councilPermissionService.hasPermission(membership, CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES))
                .canFinalizeSession(councilPermissionService.hasPermission(membership, CouncilPermissionService.COMPLETE_DEFENSE))
                .sessions(sessions)
                .students(students)
                .build();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public CouncilEvaluationResponse getCouncilEvaluation(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        DefenseCouncilMember membership = councilPermissionService.requirePermission(
                council, me, CouncilPermissionService.GRADE_COUNCIL);
        EvaluationTemplate template = requireCouncilTemplate(council);

        EvaluationSheet sheet = evaluationSheetService
                .findSheet(topic.getId(), me.getId(), EvaluationType.COUNCIL)
                .orElse(null);

        return CouncilEvaluationResponse.builder()
                .defenseAssignmentPublicId(assignment.getPublicId())
                .councilPublicId(council.getPublicId())
                .councilCode(council.getCode())
                .myRole(membership.getRole())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .topicName(topic.getName())
                .defenseStatus(assignment.getDefenseStatus())
                .slotOrder(assignment.getSlotOrder())
                .defenseStartTime(assignment.getDefenseStartTime())
                .defenseEndTime(assignment.getDefenseEndTime())
                .room(assignment.getRoom())
                // Khung chấm: từ giờ bắt đầu ca sinh viên thuộc về, không có giờ đóng (đóng khi Hoàn tất bảo vệ)
                .gradingStartAt(councilGradingStart(assignment))
                .gradingEndAt(null)
                .gradingOpen(isCouncilGradingOpen(assignment))
                .editable(council.getStatus() == CouncilStatus.PUBLISHED && isEvaluable(assignment)
                        && !isSessionFinalized(assignment))
                .sheet(evaluationSheetService.getSheetDetail(template, sheet))
                .build();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest req) {
        defenseLockService.lockAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        Teacher me = currentTeacher();

        // Thành viên đúng Hội đồng chứa sinh viên, vai trò có quyền chấm
        councilPermissionService.requirePermission(council, me, CouncilPermissionService.GRADE_COUNCIL);
        requireCouncilPublished(council);
        requireEvaluable(assignment);
        // Mở từ giờ bắt đầu ca bảo vệ của sinh viên tới khi Chủ tịch / Thư ký Hoàn tất (requireEvaluable chặn COMPLETED)
        requireCouncilGradingOpen(assignment);
        // Ca đã chốt: phiếu Hội đồng bị khóa
        if (isSessionFinalized(assignment)) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
        }
        EvaluationTemplate template = requireCouncilTemplate(council);

        EvaluationSheet sheet = evaluationSheetService.saveSheet(
                assignment.getThesisTopic(),
                me,
                template,
                req.getCriteriaScores(),
                req.getGeneralComment(),
                req.isSubmit());

        // Nộp phiếu: lưu kèm file phiếu chấm tóm tắt Rubric (.docx)
        rubricSheetFileService.storeSubmittedSheetFile(sheet, me, assignment.getThesisTopic(), null, null);

        // Pha 1b: xét lại cảnh báo lệch và điểm trên bộ điểm mới nhất
        scoreSnapshotService.recalculate(assignment);
    }

    /**
     * Chủ tịch / Thư ký (COMPLETE_DEFENSE) chốt ca bảo vệ: từ giờ bắt đầu ca trở đi; sau khi chốt, phiếu chấm
     * Hội đồng của mọi sinh viên trong ca bị khóa và ca không sửa / xóa / xếp thêm sinh viên được nữa.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void finalizeDefenseSession(UUID sessionPublicId) {
        defenseLockService.lockCouncilWithAssignmentsBySession(sessionPublicId);
        DefenseSession session = sessionRepository.findByPublicId(sessionPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND));
        DefenseCouncil council = session.getCouncil();
        Teacher me = currentTeacher();

        councilPermissionService.requirePermission(council, me, CouncilPermissionService.COMPLETE_DEFENSE);
        requireCouncilPublished(council);
        if (session.isFinalized()) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_FINALIZED);
        }
        if (LocalDateTime.now().isBefore(session.getSessionDate().atTime(session.getStartTime()))) {
            throw new AppException(ErrorCode.DEFENSE_SESSION_NOT_STARTED);
        }

        session.setFinalizedAt(LocalDateTime.now());
        session.setFinalizedBy(me);
        sessionRepository.save(session);
    }

    /**
     * Thành viên Hội đồng xuất phiếu chấm tóm tắt Rubric (.docx) của mình từ dữ liệu hiện tại (kể cả bản nháp / phiếu trắng).
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public RubricSheetFile exportCouncilEvaluation(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        councilPermissionService.requirePermission(council, me, CouncilPermissionService.GRADE_COUNCIL);
        EvaluationTemplate template = requireCouncilTemplate(council);
        EvaluationSheet sheet = evaluationSheetService
                .findSheet(topic.getId(), me.getId(), EvaluationType.COUNCIL)
                .orElse(null);
        return rubricSheetFileService.render(template, sheet, me, topic, null, null);
    }

    /**
     * Bảng thử điểm: Chủ tịch / Thư ký (VIEW_COUNCIL_FINAL_SCORES) nhập bộ điểm giả định để xem
     * điểm Hội đồng, điểm Tổng kết, Đạt / Không đạt và cảnh báo lệch. Chỉ tính, không lưu gì.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public DefenseScoreTrialResponse trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        councilPermissionService.requirePermission(council, currentTeacher(),
                CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES);

        int advisorCount = AdvisorGradingRules.advisorsOf(assignment.getThesisTopic()).size();
        List<BigDecimal> advisors = request.getAdvisorScores();
        List<BigDecimal> examiners = request.getExaminerScores();
        List<BigDecimal> members = request.getCouncilScores();
        if (advisorCount == 0 || advisors.size() != advisorCount
                || examiners.size() != DefenseScoreCalculator.EXAMINER_COUNT
                || members.size() < DefenseScoreCalculator.MIN_COUNCIL_COUNT
                || members.size() > DefenseScoreCalculator.COUNCIL_COUNT
                || !allInScoreRange(advisors) || !allInScoreRange(examiners) || !allInScoreRange(members)) {
            throw new AppException(ErrorCode.DEFENSE_TRIAL_SCORE_INVALID);
        }

        DefenseScoreCalculator.Outcome outcome = DefenseScoreCalculator.calculate(advisors, examiners, members);
        return DefenseScoreTrialResponse.builder()
                .advisors(toTrialEntries(outcome.advisors()))
                .examiners(toTrialEntries(outcome.examiners()))
                .council(toTrialEntries(outcome.council()))
                .advisorScore(ScoreConstants.round1(DefenseScoreCalculator.average(advisors)))
                .examinerScore(ScoreConstants.round1(DefenseScoreCalculator.average(examiners)))
                .councilScore(outcome.councilScore())
                .finalScore(outcome.finalScore())
                .result(outcome.result())
                .hasDeviation(outcome.hasDeviation())
                .build();
    }

    /**
     * Phiếu đã nộp của 1 người chấm cho Chủ tịch / Thư ký xem thử khi điểm lệch. Chỉ đọc.
     * Người chấm phải có trong nhóm đó trên bảng điểm của chính sinh viên này nên không đọc được phiếu ngoài bảng điểm.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public DefenseGraderSheetResponse getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group,
                                                     UUID graderPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        Teacher me = currentTeacher();
        councilPermissionService.requirePermission(assignment.getCouncil(), me,
                CouncilPermissionService.VIEW_COUNCIL_FINAL_SCORES);

        DefenseScoreSnapshot snapshot = scoreSnapshotService.load(assignment);
        // Phiếu và bộ điểm tính thử có điểm hướng dẫn: GVPB phải nộp phiếu của mình trước
        if (snapshot.isExaminerPendingSubmit(me.getId())) {
            throw new AppException(ErrorCode.FORBIDDEN,
                    "Bạn là giảng viên phản biện của sinh viên này, hãy nộp phiếu phản biện trước khi xem phiếu chấm của người khác");
        }
        List<Teacher> graders = switch (group) {
            case ADVISOR -> snapshot.advisorTeachers();
            case EXAMINER -> snapshot.examiners().stream().map(ea -> ea.getCouncilMember().getTeacher()).toList();
            case COUNCIL -> snapshot.members().stream().map(DefenseCouncilMember::getTeacher).toList();
        };
        // Người chấm đã bị thay thì báo không tìm thấy, không trả phiếu của người đang ở vị trí đó
        Teacher grader = graders.stream()
                .filter(t -> t.getPublicId().equals(graderPublicId))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND));
        EvaluationSheet sheet = sheetsOf(snapshot, group).get(grader.getId());
        if (!isSubmittedSheet(sheet)) {
            throw new AppException(ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND);
        }

        return DefenseGraderSheetResponse.builder()
                .teacherName(fullName(grader.getAccount()))
                .studentName(fullName(assignment.getThesisTopic().getStudent().getAccount()))
                .totalScore(sheet.getTotalScore())
                .groups(evaluationSheetService.getSheetDetail(sheet.getTemplate(), sheet).getGroups())
                .trialInput(trialInput(snapshot, group, grader))
                .build();
    }

    private Map<Long, EvaluationSheet> sheetsOf(DefenseScoreSnapshot snapshot, DefenseScoreGroup group) {
        return switch (group) {
            case ADVISOR -> snapshot.advisorSheetByTeacherId();
            case EXAMINER -> snapshot.examinerSheetByTeacherId();
            case COUNCIL -> snapshot.councilSheetByTeacherId();
        };
    }

    private boolean isSubmittedSheet(EvaluationSheet sheet) {
        return sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED && sheet.getTotalScore() != null;
    }

    // Cùng đầu vào như khi tính điểm thật: đủ mọi GVHD, đủ 2 GVPB, thành viên Hội đồng chưa nộp coi như vắng
    private DefenseGraderSheetResponse.TrialInput trialInput(DefenseScoreSnapshot snapshot, DefenseScoreGroup group,
                                                             Teacher grader) {
        List<Teacher> examinerTeachers = snapshot.examiners().stream()
                .map(ea -> ea.getCouncilMember().getTeacher())
                .toList();
        List<Teacher> presentMembers = snapshot.members().stream()
                .map(DefenseCouncilMember::getTeacher)
                .filter(t -> isSubmittedSheet(snapshot.councilSheetByTeacherId().get(t.getId())))
                .toList();
        List<BigDecimal> advisors = totals(snapshot.advisorTeachers(), snapshot.advisorSheetByTeacherId());
        List<BigDecimal> examiners = totals(examinerTeachers, snapshot.examinerSheetByTeacherId());
        List<BigDecimal> members = totals(presentMembers, snapshot.councilSheetByTeacherId());
        if (advisors.isEmpty() || advisors.size() != snapshot.advisorTeachers().size()
                || examiners.size() != DefenseScoreCalculator.EXAMINER_COUNT
                || members.size() < DefenseScoreCalculator.MIN_COUNCIL_COUNT) {
            return null;
        }

        List<Teacher> ownGroup = switch (group) {
            case ADVISOR -> snapshot.advisorTeachers();
            case EXAMINER -> examinerTeachers;
            case COUNCIL -> presentMembers;
        };
        return DefenseGraderSheetResponse.TrialInput.builder()
                .advisorScores(advisors)
                .examinerScores(examiners)
                .councilScores(members)
                .targetIndex(ownGroup.stream().map(Teacher::getId).toList().indexOf(grader.getId()))
                .build();
    }

    // Tổng điểm các phiếu đã nộp, giữ thứ tự người chấm; người chưa nộp bị bỏ qua
    private List<BigDecimal> totals(List<Teacher> teachers, Map<Long, EvaluationSheet> sheets) {
        return teachers.stream()
                .map(t -> sheets.get(t.getId()))
                .filter(this::isSubmittedSheet)
                .map(EvaluationSheet::getTotalScore)
                .toList();
    }

    // Mỗi điểm khác null và trong khoảng 0 - 10
    private boolean allInScoreRange(List<BigDecimal> scores) {
        return scores.stream().allMatch(s -> s != null
                && s.compareTo(BigDecimal.ZERO) >= 0 && s.compareTo(BigDecimal.TEN) <= 0);
    }

    private List<DefenseScoreTrialResponse.Entry> toTrialEntries(List<DefenseScoreCalculator.ScoreCheck> checks) {
        return checks.stream()
                .map(c -> DefenseScoreTrialResponse.Entry.builder()
                        .score(c.score())
                        .deviated(c.deviated())
                        .deviation(c.deviation() != null ? c.deviation().setScale(2, RoundingMode.HALF_UP) : null)
                        .build())
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recalculateByTopicId(Long topicId) {
        assignmentRepository.findByThesisTopicId(topicId)
                .filter(a -> a.getDefenseStatus() != DefenseStatus.COMPLETED)
                .ifPresent(scoreSnapshotService::recalculate);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isDefenseCompleted(Long topicId) {
        return assignmentRepository.findByThesisTopicId(topicId)
                .map(a -> a.getDefenseStatus() == DefenseStatus.COMPLETED)
                .orElse(false);
    }

    // =========================================================================
    // PHA 2: BIÊN BẢN BẢO VỆ
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public DefenseMinutesResponse getDefenseMinutes(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        DefenseCouncilMember membership = councilPermissionService.requirePermission(
                council, me, CouncilPermissionService.VIEW_MINUTES);
        DefenseMinutes minutes = minutesRepository.findByDefenseAssignmentId(assignment.getId()).orElse(null);

        String writePermission = minutes == null ? CouncilPermissionService.CREATE_MINUTES : CouncilPermissionService.UPDATE_MINUTES;
        boolean editable = councilPermissionService.hasPermission(membership, writePermission)
                && council.getStatus() == CouncilStatus.PUBLISHED
                && isEvaluable(assignment)
                && (minutes == null || minutes.getStatus() != DefenseMinutesStatus.FINALIZED);

        DefenseMinutesResponse.DefenseMinutesResponseBuilder builder = DefenseMinutesResponse.builder()
                .defenseAssignmentPublicId(assignment.getPublicId())
                .councilCode(council.getCode())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .topicName(topic.getName())
                .defenseStatus(assignment.getDefenseStatus())
                .councilName(council.getName())
                .councilLocation(council.getLocation())
                .className(topic.getStudent().getClassName())
                .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                .supervisorEmail(topic.getLecturer() != null && topic.getLecturer().getAccount() != null
                        ? topic.getLecturer().getAccount().getEmail() : null)
                .slotOrder(assignment.getSlotOrder())
                .defenseStartTime(assignment.getDefenseStartTime())
                .defenseEndTime(assignment.getDefenseEndTime())
                .room(assignment.getRoom())
                .examinerQuestions(submittedExaminerQuestions(assignment, topic))
                .editable(editable)
                .reopenable(minutes != null && minutes.getStatus() == DefenseMinutesStatus.FINALIZED
                        && council.getStatus() == CouncilStatus.PUBLISHED
                        && isEvaluable(assignment)
                        && councilPermissionService.hasPermission(membership, CouncilPermissionService.UPDATE_MINUTES));
        if (minutes != null) {
            builder.minutesPublicId(minutes.getPublicId())
                    .secretaryName(minutes.getSecretary() != null ? fullName(minutes.getSecretary().getAccount()) : null)
                    .presentationSummary(minutes.getPresentationSummary())
                    .qaContent(minutes.getQaContent())
                    .councilConclusion(minutes.getCouncilConclusion())
                    .revisionRequired(minutes.getRevisionRequired())
                    .revisionRequirement(minutes.getRevisionRequirement())
                    .status(minutes.getStatus())
                    .finalizedAt(minutes.getFinalizedAt())
                    .updatedAt(minutes.getUpdatedAt() != null ? minutes.getUpdatedAt() : minutes.getCreatedAt());
        }
        return builder.build();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest req) {
        defenseLockService.lockAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        Teacher me = currentTeacher();

        DefenseMinutes minutes = minutesRepository.findByDefenseAssignmentId(assignment.getId()).orElse(null);
        councilPermissionService.requirePermission(council, me,
                minutes == null ? CouncilPermissionService.CREATE_MINUTES : CouncilPermissionService.UPDATE_MINUTES);
        requireCouncilPublished(council);
        requireEvaluable(assignment);
        if (minutes != null && minutes.getStatus() == DefenseMinutesStatus.FINALIZED) {
            throw new AppException(ErrorCode.DEFENSE_MINUTES_FINALIZED);
        }

        if (minutes == null) {
            minutes = DefenseMinutes.builder()
                    .defenseAssignment(assignment)
                    .status(DefenseMinutesStatus.DRAFT)
                    .build();
        }
        minutes.setSecretary(me);
        minutes.setPresentationSummary(trimToNull(req.getPresentationSummary()));
        minutes.setQaContent(trimToNull(req.getQaContent()));
        minutes.setCouncilConclusion(trimToNull(req.getCouncilConclusion()));
        minutes.setRevisionRequired(req.getRevisionRequired());
        // Không yêu cầu sửa thì bỏ nội dung yêu cầu cũ (nếu có)
        minutes.setRevisionRequirement(Boolean.FALSE.equals(req.getRevisionRequired())
                ? null
                : trimToNull(req.getRevisionRequirement()));
        minutesRepository.save(minutes);
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void finalizeDefenseMinutes(UUID defenseAssignmentPublicId) {
        defenseLockService.lockAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        Teacher me = currentTeacher();

        councilPermissionService.requirePermission(council, me, CouncilPermissionService.UPDATE_MINUTES);
        requireCouncilPublished(council);
        requireEvaluable(assignment);
        DefenseMinutes minutes = minutesRepository.findByDefenseAssignmentId(assignment.getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FOUND));
        if (minutes.getStatus() == DefenseMinutesStatus.FINALIZED) {
            throw new AppException(ErrorCode.DEFENSE_MINUTES_FINALIZED);
        }

        if (trimToNull(minutes.getPresentationSummary()) == null
                || trimToNull(minutes.getQaContent()) == null
                || trimToNull(minutes.getCouncilConclusion()) == null) {
            throw new AppException(ErrorCode.DEFENSE_MINUTES_INCOMPLETE);
        }
        // Bắt buộc chọn có / không yêu cầu sửa báo cáo; chọn "có" thì phải có nội dung yêu cầu
        if (minutes.getRevisionRequired() == null) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_FLAG_REQUIRED);
        }
        if (minutes.getRevisionRequired() && trimToNull(minutes.getRevisionRequirement()) == null) {
            throw new AppException(ErrorCode.DEFENSE_REVISION_REQUIREMENT_REQUIRED);
        }

        minutes.setSecretary(me);
        minutes.setStatus(DefenseMinutesStatus.FINALIZED);
        minutes.setFinalizedAt(LocalDateTime.now());
        minutesRepository.save(minutes);
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void reopenDefenseMinutes(UUID defenseAssignmentPublicId) {
        defenseLockService.lockAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();

        // Cùng quyền ghi biên bản (Thư ký); chỉ mở lại được khi chưa Hoàn tất bảo vệ
        councilPermissionService.requirePermission(council, currentTeacher(), CouncilPermissionService.UPDATE_MINUTES);
        requireCouncilPublished(council);
        requireEvaluable(assignment);
        DefenseMinutes minutes = minutesRepository.findByDefenseAssignmentId(assignment.getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FOUND));
        if (minutes.getStatus() != DefenseMinutesStatus.FINALIZED) {
            throw new AppException(ErrorCode.DEFENSE_MINUTES_NOT_REOPENABLE);
        }
        minutes.setStatus(DefenseMinutesStatus.DRAFT);
        minutes.setFinalizedAt(null);
        minutesRepository.save(minutes);
    }

    // =========================================================================
    // PHA 3: HOÀN TẤT BẢO VỆ
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void completeDefense(UUID defenseAssignmentPublicId) {
        doCompleteDefense(defenseAssignmentPublicId, false);
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent) {
        doCompleteDefense(defenseAssignmentPublicId, confirmAbsent);
    }

    // Chỉ gọi từ 2 method completeDefense ở trên (đã mở transaction)
    private void doCompleteDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent) {
        defenseLockService.lockCouncilAndAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = findAssignment(defenseAssignmentPublicId);
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        councilPermissionService.requirePermission(council, me, CouncilPermissionService.COMPLETE_DEFENSE);
        requireCouncilPublished(council);
        requireEvaluable(assignment);
        requireDefenseStarted(assignment, council);

        // 1. Xét lại Pha 1b trên bộ điểm mới nhất
        DefenseScoreSnapshot snapshot = scoreSnapshotService.recalculate(assignment);
        DefenseScoreCalculator.Outcome outcome = snapshot.outcome();

        // Tối thiểu 3 phiếu COUNCIL đã nộp; thành viên chưa nộp coi như vắng, không tính điểm
        if (!snapshot.enoughCouncilSubmitted()) {
            throw new AppException(ErrorCode.DEFENSE_COUNCIL_SCORE_INCOMPLETE, String.format(
                    "Mới có %d/%d thành viên Hội đồng nộp phiếu chấm bảo vệ, cần tối thiểu %d phiếu",
                    snapshot.submittedCouncilCount(), DefenseScoreCalculator.COUNCIL_COUNT,
                    DefenseScoreCalculator.MIN_COUNCIL_COUNT));
        }
        // Đủ phiếu GVHD + 2 GVPB và điểm Hướng dẫn / Phản biện đã ghi nhận
        ThesisScore score = evaluationSheetService.findThesisScore(topic.getId()).orElse(null);
        if (!outcome.complete() || score == null
                || score.getAdvisorScore() == null || score.getExaminerScore() == null) {
            throw new AppException(ErrorCode.DEFENSE_SCORE_INCOMPLETE);
        }
        // Điểm lệch >= 1.5 chỉ cảnh báo, không chặn hoàn tất; đạt / không đạt đều phải có đủ 2 điểm
        if (outcome.councilScore() == null || outcome.finalScore() == null) {
            throw new AppException(ErrorCode.DEFENSE_SCORE_INCOMPLETE);
        }

        // 2. Thư ký đã chốt biên bản
        DefenseMinutes minutes = minutesRepository.findByDefenseAssignmentId(assignment.getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED));
        if (minutes.getStatus() != DefenseMinutesStatus.FINALIZED) {
            throw new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED);
        }

        // Còn người đang để nháp: Chủ tịch / Thư ký phải xác nhận coi họ là vắng thì mới hoàn tất
        List<String> draftMembers = membersWithDraftSheet(snapshot);
        if (!confirmAbsent && !draftMembers.isEmpty()) {
            throw new AppException(ErrorCode.DEFENSE_COUNCIL_DRAFT_PENDING, String.format(
                    "Còn thành viên đang để phiếu nháp: %s. Xác nhận coi những người này vắng để hoàn tất",
                    String.join(", ", draftMembers)));
        }

        // 3. Thực thi
        assignment.setDefenseStatus(DefenseStatus.COMPLETED);
        assignment.setCompletedAt(LocalDateTime.now());
        assignment.setCompletedBy(me);
        assignmentRepository.save(assignment);

        boolean revisionRequired = false;
        if (outcome.result() == DefenseScoreResult.PASSED) {
            // Đạt: sang STAGE_6; phải sửa báo cáo thì giữ IN_PROGRESS chờ Pha 3b, không thì xong hẳn
            topic.setCurrentStage(ThesisStage.STAGE_6_DEFENSE_COMPLETED);
            revisionRequired = Boolean.TRUE.equals(minutes.getRevisionRequired());
            if (revisionRequired) {
                topic.setStatus(TopicStatus.IN_PROGRESS);
                defenseRevisionService.createRevision(assignment, minutes);
            } else {
                topic.setStatus(TopicStatus.COMPLETED);
            }
        } else {
            // Không đạt: giữ STAGE_5_REVIEW_PASSED, đình chỉ đề tài (QĐ1305 – Điều 14.1)
            topic.setStatus(TopicStatus.DISQUALIFIED);
            topic.setDisqualificationReason(DISQUALIFY_REASON_DEFENSE);
        }
        thesisTopicService.save(topic);

        // Hội đồng tự hoàn tất khi mọi sinh viên đã COMPLETED / FAILED_REVIEW
        List<DefenseAssignment> all = assignmentRepository.findAllByCouncilId(council.getId());
        boolean councilDone = all.stream().allMatch(a -> a.getId().equals(assignment.getId())
                || a.getDefenseStatus() == DefenseStatus.COMPLETED
                || a.getDefenseStatus() == DefenseStatus.FAILED_REVIEW);
        if (councilDone) {
            council.setStatus(CouncilStatus.COMPLETED);
            councilRepository.save(council);
        }

        // Thông báo kết quả cho sinh viên + GVHD sau khi commit
        eventPublisher.publishEvent(new DefenseCompletedEvent(assignment.getId(), revisionRequired));
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    // Không hoàn tất trước buổi bảo vệ: tính từ giờ ca của sinh viên; chưa xếp ca thì từ khi mở mốc tổ chức bảo vệ.
    // Không chặn sau khi hết mốc để hồ sơ không bị kẹt.
    private void requireDefenseStarted(DefenseAssignment assignment, DefenseCouncil council) {
        LocalDateTime earliest = assignment.getDefenseStartTime();
        if (earliest == null) {
            earliest = deadlineCheckService.getToChucHoiDongBaoVeDeadline(council.getSemester().getId())
                    .map(SemesterDeadline::getStartDate)
                    .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                            "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng"));
        }
        if (LocalDateTime.now().isBefore(earliest)) {
            throw new AppException(ErrorCode.DEFENSE_COMPLETE_TOO_EARLY, String.format(
                    "Chỉ được hoàn tất bảo vệ từ %s", earliest.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"))));
        }
    }

    private List<String> membersWithDraftSheet(DefenseScoreSnapshot snapshot) {
        if (snapshot.members() == null || snapshot.councilSheetByTeacherId() == null) {
            return List.of();
        }
        return snapshot.members().stream()
                .filter(m -> {
                    EvaluationSheet sheet = snapshot.councilSheetByTeacherId().get(m.getTeacher().getId());
                    return sheet != null && sheet.getStatus() == EvaluationSheetStatus.DRAFT;
                })
                .map(m -> fullName(m.getTeacher().getAccount()))
                .toList();
    }

    private DefenseAssignment findAssignment(UUID publicId) {
        return assignmentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
    }

    private Teacher currentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private EvaluationTemplate requireCouncilTemplate(DefenseCouncil council) {
        EvaluationTemplate template = council.getSemester().getCouncilTemplate();
        if (template == null) {
            throw new AppException(ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED);
        }
        return template;
    }

    private void requireCouncilPublished(DefenseCouncil council) {
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }
    }

    private boolean isTopicActive(ThesisTopic topic) {
        return topic.getStatus() != TopicStatus.DISQUALIFIED
                && topic.getStatus() != TopicStatus.CANCELLED
                && topic.getStatus() != TopicStatus.COMPLETED;
    }

    // Đã đạt phản biện (STAGE_5) và đang chờ / đã xếp ca bảo vệ, chưa hoàn tất
    private boolean isEvaluable(DefenseAssignment assignment) {
        ThesisTopic topic = assignment.getThesisTopic();
        return topic.getCurrentStage() == ThesisStage.STAGE_5_REVIEW_PASSED
                && EVALUABLE_STATUSES.contains(assignment.getDefenseStatus())
                && isTopicActive(topic);
    }

    private void requireEvaluable(DefenseAssignment assignment) {
        if (!isEvaluable(assignment)) {
            throw new AppException(ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED);
        }
    }

    // Giờ mở chấm = giờ bắt đầu CA (DefenseSession) mà sinh viên thuộc về; mọi sinh viên cùng ca mở cùng lúc.
    // null = sinh viên chưa xếp ca / không thuộc ca nào
    private boolean isSessionFinalized(DefenseAssignment assignment) {
        return assignment.getDefenseSession() != null && assignment.getDefenseSession().isFinalized();
    }

    private LocalDateTime councilGradingStart(DefenseAssignment assignment) {
        DefenseSession session = assignment.getDefenseSession();
        if (assignment.getDefenseStatus() != DefenseStatus.SCHEDULED || session == null
                || session.getSessionDate() == null || session.getStartTime() == null) {
            return null;
        }
        return session.getSessionDate().atTime(session.getStartTime());
    }

    // Chấm Hội đồng mở từ giờ bắt đầu ca tới khi Hoàn tất bảo vệ, không phụ thuộc mốc tổ chức bảo vệ
    private boolean isCouncilGradingOpen(DefenseAssignment assignment) {
        LocalDateTime start = councilGradingStart(assignment);
        return start != null && !LocalDateTime.now().isBefore(start);
    }

    private void requireCouncilGradingOpen(DefenseAssignment assignment) {
        LocalDateTime start = councilGradingStart(assignment);
        if (start == null) {
            throw new AppException(ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED);
        }
        if (LocalDateTime.now().isBefore(start)) {
            throw new AppException(ErrorCode.DEFENSE_GRADING_NOT_STARTED, String.format(
                    "Chỉ được chấm điểm Hội đồng từ giờ bắt đầu ca \"%s\": %s",
                    assignment.getDefenseSession().getName(),
                    start.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"))));
        }
    }

    // Chỉ lấy câu hỏi của GVPB đã NỘP phiếu: nội dung bản nháp chưa được công bố cho Hội đồng
    private List<DefenseMinutesResponse.ExaminerQuestion> submittedExaminerQuestions(
            DefenseAssignment assignment, ThesisTopic topic) {
        Set<Long> submittedTeacherIds = evaluationSheetService
                .findSubmittedSheets(topic.getId(), EvaluationType.EXAMINER).stream()
                .map(sheet -> sheet.getEvaluator().getId())
                .collect(Collectors.toSet());
        return examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId()).stream()
                .filter(ea -> submittedTeacherIds.contains(ea.getCouncilMember().getTeacher().getId()))
                .sorted(Comparator.comparing(ea -> ea.getExaminerOrder()))
                .map(ea -> DefenseMinutesResponse.ExaminerQuestion.builder()
                        .examinerOrder(ea.getExaminerOrder())
                        .examinerName(fullName(ea.getCouncilMember().getTeacher().getAccount()))
                        .question1(ea.getQuestion1())
                        .question2(ea.getQuestion2())
                        .build())
                .toList();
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
}
