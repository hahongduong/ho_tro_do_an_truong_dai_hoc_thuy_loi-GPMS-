package com.example.tlu_gpms_system.features.defense.service.impl;

import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import org.springframework.transaction.annotation.Isolation;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchAssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewBatchRequest;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.defense.dto.response.*;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreSnapshotService;
import com.example.tlu_gpms_system.features.defense.service.ExaminerReviewService;
import com.example.tlu_gpms_system.features.defense.service.RubricSheetFileService;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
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
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * BƯỚC 12 (Inter 3): Phân công GVPB, lịch phản biện, quyết định & chấm điểm phản biện.
 *
 * Quy ước nghiệp vụ đã chốt:
 * - Quyền Chủ tịch / Thư ký / GVPB gắn động theo từng Hội đồng (defense_council_member, examiner_assignment),
 *   @PreAuthorize chỉ chặn ở mức "là giảng viên", phần còn lại kiểm tra trong service.
 * - Không ràng buộc mốc PHAN_CONG_GVPB khi phân công (inter_3.md không yêu cầu).
 * - Lịch phản biện độc lập: mỗi GVPB tự tạo / sửa lịch cho suất phản biện của mình.
 * - Khung chấm / quyết định: [startDate, endDate] của mốc GVPB_NOP_BAN_MEM_NHAN_XET.
 * - Phiếu EXAMINER đã nộp vẫn được sửa / nộp lại trong khung chấm.
 * - Không đạt phản biện chỉ đặt FAILED_REVIEW (đảo lại được), KHÔNG tự đặt DISQUALIFIED.
 * - Sinh viên đã xếp ca bảo vệ (SCHEDULED) / đã hoàn tất thì khóa mọi thay đổi phản biện.
 * - Role EXAMINER: cấp khi được phân công GVPB; thu hồi khi bị thay mà không còn suất phản biện ở học kỳ
 *   chưa kết thúc, và job hằng ngày (AssignmentRoleSchedule) thu hồi khi mọi học kỳ có suất phản biện đã kết thúc.
 *   Role chỉ để FE hiện menu; quyền thao tác vẫn kiểm tra động theo examiner_assignment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExaminerReviewServiceImpl implements ExaminerReviewService {

    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'LECTURER', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER')";

    // Điểm đạt phản biện dùng chung (ScoreConstants.PASS_SCORE = 5.5, QĐ1305 – Điều 2.3)
    private static final BigDecimal PASS_SCORE = ScoreConstants.PASS_SCORE;
    private static final String REVIEW_FILE_FOLDER = "gpms/examiner-review";
    private static final Set<String> REVIEW_FILE_EXTENSIONS = Set.of("pdf", "doc", "docx");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Trạng thái còn được thay đổi phản biện (phân công lại, lịch, quyết định, điểm)
    private static final Set<DefenseStatus> REVIEW_EDITABLE_STATUSES = EnumSet.of(
            DefenseStatus.ASSIGNED_TO_COUNCIL, DefenseStatus.FAILED_REVIEW, DefenseStatus.READY_FOR_DEFENSE);

    // Tiêu đề email gửi kèm thông báo phản biện (lịch, kết quả)
    private static final String MAIL_TITLE = "[GPMS] Thông báo phản biện ĐATN";

    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final AccountQueryService accountQueryService;
    private final AccountRoleService accountRoleService;
    private final AuthenticationService authenticationService;
    private final SemesterService semesterService;
    private final ThesisTopicService thesisTopicService;
    private final EvaluationSheetManageService evaluationSheetService;
    private final DeadlineCheckService deadlineCheckService;
    private final NotificationService notificationService;
    private final NotificationMailSender notificationMailSender;
    private final CloudinaryFunction cloudinaryFunction;
    private final DefenseCouncilMapping defenseCouncilMapping;
    private final DefenseScoreSnapshotService scoreSnapshotService;
    private final RubricSheetFileService rubricSheetFileService;
    private final DefenseLockService defenseLockService;
    private final ThesisReportService thesisReportService;

    // =========================================================================
    // THÀNH VIÊN HỘI ĐỒNG
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public List<MyCouncilResponse> getMyCouncils(String semesterId) {
        Teacher me = currentTeacher();
        Long semesterFilter = (semesterId != null && !semesterId.isBlank())
                ? semesterService.resolveSemesterEntity(semesterId).getId()
                : null;

        return memberRepository.findAllByTeacherIdWithCouncil(me.getId()).stream()
                .filter(m -> semesterFilter == null || m.getCouncil().getSemester().getId().equals(semesterFilter))
                .filter(m -> m.getCouncil().getStatus() != CouncilStatus.CANCELLED)
                .map(m -> {
                    DefenseCouncil c = m.getCouncil();
                    return MyCouncilResponse.builder()
                            .councilPublicId(c.getPublicId())
                            .code(c.getCode())
                            .name(c.getName())
                            .semesterPublicId(c.getSemester().getPublicId())
                            .semesterName(c.getSemester().getName())
                            .majorCode(c.getMajor().getCode())
                            .majorName(c.getMajor().getName())
                            .location(c.getLocation())
                            .defenseStartTime(c.getDefenseStartTime())
                            .defenseEndTime(c.getDefenseEndTime())
                            .status(c.getStatus())
                            .myRole(m.getRole())
                            .studentCount(assignmentRepository.countByCouncilId(c.getId()))
                            .build();
                })
                .toList();
    }

    /**
     * Chủ tịch / Thư ký xem nhận xét phản biện (quyết định, câu hỏi, file, phiếu đã nộp) của từng GVPB cho 1 sinh viên.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public ExaminerReviewViewResponse getExaminerReviews(UUID defenseAssignmentPublicId) {
        DefenseAssignment assignment = assignmentRepository.findByPublicId(defenseAssignmentPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        requireChairOrSecretary(council, currentTeacher());

        EvaluationTemplate template = council.getSemester().getExaminerTemplate();
        List<ExaminerReviewViewResponse.ExaminerReviewItem> reviews = examinerAssignmentRepository
                .findAllByDefenseAssignmentIdWithTeacher(assignment.getId()).stream()
                .sorted(Comparator.comparing(ExaminerAssignment::getExaminerOrder))
                .map(ea -> {
                    Teacher teacher = ea.getCouncilMember().getTeacher();
                    EvaluationSheet sheet = evaluationSheetService
                            .findSheet(topic.getId(), teacher.getId(), EvaluationType.EXAMINER).orElse(null);
                    boolean submitted = sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;
                    return ExaminerReviewViewResponse.ExaminerReviewItem.builder()
                            .examinerOrder(ea.getExaminerOrder())
                            .teacherCode(teacher.getTeacherCode())
                            .fullName(fullName(teacher.getAccount()))
                            .academicTitle(teacher.getAcademicTitle() != null
                                    ? teacher.getAcademicTitle().getAbbreviation() : null)
                            .decision(ea.currentDecision())
                            .decidedAt(ea.getDecidedAt())
                            .question1(ea.getQuestion1())
                            .question2(ea.getQuestion2())
                            .reviewFileUrl(ea.getReviewFileUrl())
                            .reviewFileName(ea.getReviewFileName())
                            .sheetStatus(sheet != null ? sheet.getStatus() : null)
                            // Chỉ hiển thị phiếu đã nộp, không lộ bản nháp
                            .sheet(submitted ? evaluationSheetService.getSheetDetail(template, sheet) : null)
                            .build();
                })
                .toList();

        return ExaminerReviewViewResponse.builder()
                .defenseAssignmentPublicId(assignment.getPublicId())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .topicName(topic.getName())
                .reviews(reviews)
                .build();
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public CouncilExaminerBoardResponse getCouncilExaminerBoard(UUID councilPublicId) {
        DefenseCouncil council = councilRepository.findWithDetailsByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();

        DefenseCouncilMember myMembership = memberRepository.findByCouncilIdAndTeacherId(council.getId(), me.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_COUNCIL_MEMBER));
        boolean isChairOrSecretary = isChairOrSecretary(myMembership.getRole());
        boolean councilPublished = council.getStatus() == CouncilStatus.PUBLISHED;

        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        Map<Long, DefenseCouncilMember> memberByTeacherId = members.stream()
                .collect(Collectors.toMap(m -> m.getTeacher().getId(), Function.identity()));

        List<DefenseAssignment> assignments = assignmentRepository.findAllByCouncilIdWithTopicDetails(council.getId());
        List<Long> assignmentIds = assignments.stream().map(DefenseAssignment::getId).toList();
        List<Long> topicIds = assignments.stream().map(a -> a.getThesisTopic().getId()).toList();

        Map<Long, List<ExaminerAssignment>> examinersByAssignment = assignmentIds.isEmpty()
                ? Collections.emptyMap()
                : examinerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(assignmentIds).stream()
                        .collect(Collectors.groupingBy(ea -> ea.getDefenseAssignment().getId()));
        Map<String, EvaluationSheet> sheetByTopicAndTeacher = indexSheets(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER));
        Map<Long, ThesisScore> scoreByTopic = evaluationSheetService.findThesisScores(topicIds).stream()
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));

        List<CouncilStudentExaminerResponse> students = assignments.stream().map(a -> {
            ThesisTopic topic = a.getThesisTopic();
            List<UUID> ineligible = new ArrayList<>();
            for (Teacher supervisor : supervisorsOf(topic)) {
                DefenseCouncilMember m = memberByTeacherId.get(supervisor.getId());
                if (m != null) {
                    ineligible.add(m.getPublicId());
                }
            }
            ThesisScore score = scoreByTopic.get(topic.getId());
            List<ExaminerAssignment> studentExaminers = examinersByAssignment.getOrDefault(a.getId(), Collections.emptyList());
            // Chấm độc lập: ngoài Chủ tịch / Thư ký, chỉ GVPB đã nộp phiếu của sinh viên này mới thấy kết quả người khác
            boolean seesOthers = isChairOrSecretary || (studentExaminers.stream()
                    .anyMatch(ea -> ea.getCouncilMember().getTeacher().getId().equals(me.getId()))
                    && isSubmitted(sheetByTopicAndTeacher.get(sheetKey(topic.getId(), me.getId()))));
            List<ExaminerSlotResponse> slots = studentExaminers.stream()
                    .map(ea -> {
                        Long examinerId = ea.getCouncilMember().getTeacher().getId();
                        ExaminerSlotResponse slot = toSlot(ea, sheetByTopicAndTeacher.get(sheetKey(topic.getId(), examinerId)));
                        return seesOthers || examinerId.equals(me.getId()) ? slot : restrict(slot);
                    })
                    .toList();

            return CouncilStudentExaminerResponse.builder()
                    .defenseAssignmentPublicId(a.getPublicId())
                    .thesisTopicPublicId(topic.getPublicId())
                    .studentCode(topic.getStudent().getStudentCode())
                    .studentName(fullName(topic.getStudent().getAccount()))
                    .className(topic.getStudent().getClassName())
                    .topicName(topic.getName())
                    .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                    .coSupervisorName(topic.getCoLecturer() != null ? fullName(topic.getCoLecturer().getAccount()) : null)
                    .ineligibleMemberPublicIds(ineligible)
                    .defenseStatus(a.getDefenseStatus())
                    .currentStage(topic.getCurrentStage())
                    .examinerScore(seesOthers && score != null ? score.getExaminerScore() : null)
                    .examinerPassed(seesOthers && score != null ? score.getExaminerPassed() : null)
                    .canAssignExaminers(isChairOrSecretary && councilPublished
                            && a.getDefenseStatus() == DefenseStatus.ASSIGNED_TO_COUNCIL
                            && topic.getCurrentStage() == ThesisStage.STAGE_4_REPORT_APPROVED
                            && isTopicActive(topic))
                    .examiners(slots)
                    .build();
        }).toList();

        return CouncilExaminerBoardResponse.builder()
                .councilPublicId(council.getPublicId())
                .code(council.getCode())
                .name(council.getName())
                .majorName(council.getMajor().getName())
                .location(council.getLocation())
                .defenseStartTime(council.getDefenseStartTime())
                .defenseEndTime(council.getDefenseEndTime())
                .status(council.getStatus())
                .myRole(myMembership.getRole())
                .myMemberPublicId(myMembership.getPublicId())
                .canAssignExaminers(isChairOrSecretary && councilPublished)
                .members(members.stream().map(defenseCouncilMapping::toMemberDetailDto).toList())
                .students(students)
                .build();
    }

    /**
     * PHA 1: Chủ tịch / Thư ký phân công 2 GVPB cho sinh viên.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest req) {
        defenseLockService.lockCouncilAndAssignment(defenseAssignmentPublicId);
        DefenseAssignment assignment = assignmentRepository.findByPublicId(defenseAssignmentPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher me = currentTeacher();

        // Quyền: Chủ tịch / Thư ký của đúng Hội đồng chứa sinh viên
        requireChairOrSecretary(council, me);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }

        AssignOutcome outcome = applyExaminers(assignment, req.getCouncilMemberPublicId1(), req.getCouncilMemberPublicId2(), me);
        if (outcome.newlyAssigned().isEmpty()) {
            return;
        }

        // Thông báo cho GVPB mới và sinh viên
        String studentName = fullName(topic.getStudent().getAccount());
        for (DefenseCouncilMember member : outcome.newlyAssigned()) {
            notifyExaminer(member.getTeacher().getAccount(), String.format(
                    "Bạn được phân công phản biện đồ án của sinh viên %s (%s) - Hội đồng %s.",
                    studentName, topic.getStudent().getStudentCode(), council.getCode()));
        }
        notifyStudentExaminers(assignment, outcome.requested());
    }

    /**
     * PHA 1: Chủ tịch / Thư ký lưu phân công GVPB cho nhiều sinh viên trong 1 lần (cả bảng phân công).
     * Tất cả hoặc không: 1 sinh viên lỗi thì không lưu gì, message ghi rõ sinh viên bị lỗi.
     * Mỗi GVPB mới chỉ nhận 1 thông báo gộp danh sách sinh viên được phân công.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest req) {
        defenseLockService.lockCouncilWithAssignments(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        Teacher me = currentTeacher();
        requireChairOrSecretary(council, me);
        if (council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED);
        }

        Set<UUID> seen = new HashSet<>();
        for (BatchAssignExaminersRequest.Item item : req.getItems()) {
            if (!seen.add(item.getDefenseAssignmentPublicId())) {
                throw new AppException(ErrorCode.EXAMINER_BATCH_DUPLICATE_STUDENT);
            }
        }

        // GVPB mới -> danh sách "Tên SV (MSV)" để gửi 1 thông báo gộp
        Map<Long, List<String>> studentsByNewMember = new LinkedHashMap<>();
        Map<Long, DefenseCouncilMember> memberById = new HashMap<>();
        int changed = 0;
        for (BatchAssignExaminersRequest.Item item : req.getItems()) {
            DefenseAssignment assignment = assignmentRepository.findByPublicId(item.getDefenseAssignmentPublicId())
                    .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
            if (!assignment.getCouncil().getId().equals(council.getId())) {
                throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);
            }
            ThesisTopic topic = assignment.getThesisTopic();
            String studentLabel = String.format("%s (%s)",
                    fullName(topic.getStudent().getAccount()), topic.getStudent().getStudentCode());

            AssignOutcome outcome;
            try {
                outcome = applyExaminers(assignment, item.getCouncilMemberPublicId1(), item.getCouncilMemberPublicId2(), me);
            } catch (AppException ex) {
                // Ghi rõ sinh viên bị lỗi để người dùng sửa đúng dòng
                throw new AppException(ex.getErrorCode(), "Sinh viên " + studentLabel + ": " + ex.getMessage());
            }
            if (outcome.newlyAssigned().isEmpty()) {
                continue;
            }
            changed++;
            for (DefenseCouncilMember member : outcome.newlyAssigned()) {
                memberById.put(member.getId(), member);
                studentsByNewMember.computeIfAbsent(member.getId(), k -> new ArrayList<>()).add(studentLabel);
            }
            notifyStudentExaminers(assignment, outcome.requested());
        }

        studentsByNewMember.forEach((memberId, students) -> notifyExaminer(
                memberById.get(memberId).getTeacher().getAccount(),
                String.format("Bạn được phân công phản biện %d đồ án - Hội đồng %s: %s.",
                        students.size(), council.getCode(), String.join(", ", students))));
        return changed;
    }

    // Kết quả phân công 2 GVPB cho 1 sinh viên: GVPB được yêu cầu và GVPB mới (chưa có suất trước đó)
    private record AssignOutcome(List<DefenseCouncilMember> requested, List<DefenseCouncilMember> newlyAssigned) {
    }

    private void notifyStudentExaminers(DefenseAssignment assignment, List<DefenseCouncilMember> requested) {
        ThesisTopic topic = assignment.getThesisTopic();
        String examinerNames = requested.stream()
                .map(m -> fullName(m.getTeacher().getAccount()))
                .collect(Collectors.joining(", "));
        notifyStudent(topic.getStudent().getAccount(), String.format(
                "Đồ án của bạn đã được phân công Giảng viên phản biện: %s (Hội đồng %s).",
                examinerNames, assignment.getCouncil().getCode()));
    }

    /**
     * Kiểm tra và lưu 2 GVPB cho 1 sinh viên (đã kiểm tra quyền Chủ tịch / Thư ký và Hội đồng đã công bố).
     * Không gửi thông báo; nơi gọi tự gửi (đơn lẻ hoặc gộp).
     */
    private AssignOutcome applyExaminers(DefenseAssignment assignment, UUID memberPublicId1, UUID memberPublicId2, Teacher me) {
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        if (assignment.getDefenseStatus() != DefenseStatus.ASSIGNED_TO_COUNCIL) {
            // Thay GVPB đã nộp phiếu / đã quyết định thì báo đúng lý do (3126) thay vì lỗi trạng thái chung
            if (replacesLockedExaminer(assignment, topic, memberPublicId1, memberPublicId2)) {
                throw new AppException(ErrorCode.EXAMINER_CANNOT_BE_REPLACED);
            }
            throw new AppException(ErrorCode.EXAMINER_ASSIGNMENT_STATUS_INVALID);
        }
        if (topic.getCurrentStage() != ThesisStage.STAGE_4_REPORT_APPROVED || !isTopicActive(topic)) {
            throw new AppException(ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
        }

        DefenseCouncilMember member1 = resolveCouncilMember(memberPublicId1, council);
        DefenseCouncilMember member2 = resolveCouncilMember(memberPublicId2, council);

        // 2 GVPB phải khác nhau (so theo teacherId)
        if (member1.getTeacher().getId().equals(member2.getTeacher().getId())) {
            throw new AppException(ErrorCode.EXAMINER_DUPLICATE);
        }

        // GVPB không được là GVHD chính / đồng GVHD
        Set<Long> supervisorIds = supervisorsOf(topic).stream().map(Teacher::getId).collect(Collectors.toSet());
        if (supervisorIds.contains(member1.getTeacher().getId()) || supervisorIds.contains(member2.getTeacher().getId())) {
            throw new AppException(ErrorCode.EXAMINER_IS_SUPERVISOR);
        }

        List<ExaminerAssignment> existing = examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId());
        Set<Long> newMemberIds = Set.of(member1.getId(), member2.getId());

        // GVPB bị thay: chặn nếu đã nộp phiếu EXAMINER hoặc đã quyết định; phiếu nháp thì xóa
        List<ExaminerAssignment> removed = existing.stream()
                .filter(ea -> !newMemberIds.contains(ea.getCouncilMember().getId()))
                .toList();
        for (ExaminerAssignment ea : removed) {
            Long teacherId = ea.getCouncilMember().getTeacher().getId();
            if (ea.currentDecision() != ExaminerDecision.PENDING
                    || evaluationSheetService.hasSubmittedSheet(topic.getId(), teacherId, EvaluationType.EXAMINER)) {
                throw new AppException(ErrorCode.EXAMINER_CANNOT_BE_REPLACED);
            }
        }
        for (ExaminerAssignment ea : removed) {
            evaluationSheetService.deleteDraftSheet(topic.getId(), ea.getCouncilMember().getTeacher().getId(), EvaluationType.EXAMINER);
        }
        if (!removed.isEmpty()) {
            examinerAssignmentRepository.deleteAll(removed);
            examinerAssignmentRepository.flush();
            // GVPB bị thay: không còn suất phản biện nào trong học kỳ chưa kết thúc -> thu hồi role EXAMINER
            LocalDate today = LocalDate.now();
            for (ExaminerAssignment ea : removed) {
                Teacher removedTeacher = ea.getCouncilMember().getTeacher();
                if (removedTeacher.getAccount() != null
                        && !examinerAssignmentRepository.existsActiveByTeacherId(removedTeacher.getId(), today)) {
                    accountRoleService.revokeRole(removedTeacher.getAccount().getId(), Role.EXAMINER);
                }
            }
        }

        // GVPB giữ nguyên thì giữ suất (thứ tự), lịch, quyết định cũ
        List<ExaminerAssignment> kept = existing.stream()
                .filter(ea -> newMemberIds.contains(ea.getCouncilMember().getId()))
                .toList();
        Set<Long> keptMemberIds = kept.stream().map(ea -> ea.getCouncilMember().getId()).collect(Collectors.toSet());
        Set<Integer> usedOrders = kept.stream().map(ExaminerAssignment::getExaminerOrder).collect(Collectors.toCollection(HashSet::new));

        LocalDateTime now = LocalDateTime.now();
        List<DefenseCouncilMember> requested = List.of(member1, member2);
        List<DefenseCouncilMember> newlyAssigned = new ArrayList<>();
        for (int i = 0; i < requested.size(); i++) {
            DefenseCouncilMember member = requested.get(i);
            if (keptMemberIds.contains(member.getId())) {
                continue;
            }
            int preferredOrder = i + 1;
            int order = !usedOrders.contains(preferredOrder) ? preferredOrder : (preferredOrder == 1 ? 2 : 1);
            usedOrders.add(order);

            ExaminerAssignment ea = ExaminerAssignment.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .defenseAssignment(assignment)
                    .councilMember(member)
                    .examinerOrder(order)
                    .reviewDecision(ExaminerDecision.PENDING)
                    .assignedBy(me)
                    .assignedAt(now)
                    .build();
            examinerAssignmentRepository.save(ea);
            newlyAssigned.add(member);
        }

        // Cấp role EXAMINER cho cả 2 GVPB (bỏ qua nếu đã có). Role nằm trong JWT nên GVPB cần
        // đăng nhập lại / refresh token mới nhận role. Quyền thao tác thật vẫn kiểm tra theo examiner_assignment.
        for (DefenseCouncilMember member : requested) {
            Account examinerAccount = member.getTeacher().getAccount();
            if (examinerAccount != null) {
                accountRoleService.grantRole(examinerAccount.getId(), Role.EXAMINER);
            }
        }

        return new AssignOutcome(requested, newlyAssigned);
    }

    // =========================================================================
    // GIẢNG VIÊN PHẢN BIỆN
    // =========================================================================

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public List<MyExaminerAssignmentResponse> getMyExaminerAssignments(String semesterId) {
        Teacher me = currentTeacher();
        Long semesterFilter = (semesterId != null && !semesterId.isBlank())
                ? semesterService.resolveSemesterEntity(semesterId).getId()
                : null;

        List<ExaminerAssignment> mine = examinerAssignmentRepository.findAllByTeacherIdWithDetails(me.getId()).stream()
                .filter(ea -> semesterFilter == null
                        || ea.getDefenseAssignment().getCouncil().getSemester().getId().equals(semesterFilter))
                .toList();
        return toMyAssignmentResponses(me, mine);
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public List<MyExaminerAssignmentResponse> getMyExaminerAssignmentsOfCouncil(UUID councilPublicId) {
        Teacher me = currentTeacher();
        // Chỉ trả suất của chính mình nên không phải thành viên / không phản biện Hội đồng này thì nhận danh sách rỗng
        return toMyAssignmentResponses(me, examinerAssignmentRepository
                .findAllByTeacherIdAndCouncilPublicIdWithDetails(me.getId(), councilPublicId));
    }

    private List<MyExaminerAssignmentResponse> toMyAssignmentResponses(Teacher me, List<ExaminerAssignment> mine) {
        if (mine.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> assignmentIds = mine.stream().map(ea -> ea.getDefenseAssignment().getId()).distinct().toList();
        List<Long> topicIds = mine.stream().map(ea -> ea.getDefenseAssignment().getThesisTopic().getId()).distinct().toList();

        Map<Long, List<ExaminerAssignment>> allSlotsByAssignment = examinerAssignmentRepository
                .findAllByDefenseAssignmentIdInWithTeacher(assignmentIds).stream()
                .collect(Collectors.groupingBy(ea -> ea.getDefenseAssignment().getId()));
        Map<String, EvaluationSheet> sheetByTopicAndTeacher = indexSheets(
                evaluationSheetService.findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER));
        Map<Long, ThesisScore> scoreByTopic = evaluationSheetService.findThesisScores(topicIds).stream()
                .collect(Collectors.toMap(s -> s.getThesisTopic().getId(), Function.identity()));
        Map<Long, Double> plagiarismByTopic = thesisReportService.findPlagiarismRates(topicIds);
        Map<Long, ReviewWindow> windowByCouncil = new HashMap<>();

        return mine.stream().map(ea -> {
            DefenseAssignment a = ea.getDefenseAssignment();
            DefenseCouncil council = a.getCouncil();
            ThesisTopic topic = a.getThesisTopic();
            ReviewWindow window = windowByCouncil.computeIfAbsent(council.getId(), k -> resolveWindow(council));
            EvaluationSheet mySheet = sheetByTopicAndTeacher.get(sheetKey(topic.getId(), me.getId()));
            ThesisScore score = scoreByTopic.get(topic.getId());

            ExaminerSlotResponse coExaminer = allSlotsByAssignment.getOrDefault(a.getId(), Collections.emptyList()).stream()
                    .filter(other -> !other.getId().equals(ea.getId()))
                    .findFirst()
                    .map(other -> toSlot(other, sheetByTopicAndTeacher.get(
                            sheetKey(topic.getId(), other.getCouncilMember().getTeacher().getId()))))
                    // Chưa nộp phiếu của mình thì chưa được thấy kết quả của GVPB còn lại
                    .map(slot -> isSubmitted(mySheet) ? slot : restrict(slot))
                    .orElse(null);

            return MyExaminerAssignmentResponse.builder()
                    .examinerAssignmentPublicId(ea.getPublicId())
                    .examinerOrder(ea.getExaminerOrder())
                    .councilPublicId(council.getPublicId())
                    .councilCode(council.getCode())
                    .councilName(council.getName())
                    .majorName(council.getMajor() != null ? council.getMajor().getName() : null)
                    .semesterPublicId(council.getSemester().getPublicId())
                    .defenseAssignmentPublicId(a.getPublicId())
                    .thesisTopicPublicId(topic.getPublicId())
                    .studentCode(topic.getStudent().getStudentCode())
                    .studentName(fullName(topic.getStudent().getAccount()))
                    .className(topic.getStudent().getClassName())
                    .topicName(topic.getName())
                    .supervisorName(topic.getLecturer() != null ? fullName(topic.getLecturer().getAccount()) : null)
                    .coSupervisorName(topic.getCoLecturer() != null ? fullName(topic.getCoLecturer().getAccount()) : null)
                    // Ẩn điểm hướng dẫn tới khi GVPB nộp phiếu của mình, để không ảnh hưởng điểm phản biện
                    .advisorScore(score != null && isSubmitted(mySheet) ? score.getAdvisorScore() : null)
                    .plagiarismRate(plagiarismByTopic.get(topic.getId()))
                    .examinerOrganization(me.getOrganization())
                    .defenseStatus(a.getDefenseStatus())
                    .decision(ea.currentDecision())
                    .decidedAt(ea.getDecidedAt())
                    .sheetStatus(mySheet != null ? mySheet.getStatus() : null)
                    .sheetScore(submittedScore(mySheet))
                    .examinerScore(score != null ? score.getExaminerScore() : null)
                    .examinerPassed(score != null ? score.getExaminerPassed() : null)
                    .reviewDate(ea.getReviewDate())
                    .reviewStartTime(ea.getReviewStartTime())
                    .reviewEndTime(ea.getReviewEndTime())
                    .reviewLocation(ea.getReviewLocation())
                    .reviewNote(ea.getReviewNote())
                    .scheduledAt(ea.getScheduledAt())
                    .reviewFileUrl(ea.getReviewFileUrl())
                    .reviewFileName(ea.getReviewFileName())
                    .coExaminer(coExaminer)
                    .scheduleStartAt(window.scheduleStart())
                    .scheduleEndAt(window.scheduleEnd())
                    .scheduleOpen(window.isScheduleOpen(LocalDateTime.now()))
                    .gradingStartAt(window.gradingStart())
                    .gradingCloseAt(window.gradingClose())
                    .gradingOpen(window.isGradingOpen(LocalDateTime.now()))
                    .editable(isReviewEditable(a))
                    .build();
        }).toList();
    }

    /**
     * PHA 2: GVPB xếp 1 lịch chung cho nhiều sinh viên mình phản biện trong Hội đồng (cách xếp lịch duy nhất).
     * Kiểm tra hết mọi sinh viên rồi mới lưu: 1 sinh viên lỗi thì không sinh viên nào được đổi lịch.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest req) {
        List<UUID> publicIds = req.getExaminerAssignmentPublicIds().stream().distinct().toList();
        // Khóa mọi sinh viên mà giảng viên này phản biện (theo id tăng dần) trước khi đọc, gồm cả các sinh viên được chọn
        defenseLockService.lockExaminerSchedule(publicIds.get(0));

        List<ExaminerAssignment> selected = publicIds.stream().map(this::requireMyExaminerAssignment).toList();
        if (selected.stream().anyMatch(ea -> !ea.getDefenseAssignment().getCouncil().getPublicId().equals(councilPublicId))) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_NOT_IN_COUNCIL);
        }
        ScheduleExaminerReviewRequest schedule = req.toScheduleRequest();
        requireValidReviewTime(selected.get(0).getDefenseAssignment().getCouncil(), schedule);

        // Lịch cũ của các suất đang chọn sẽ bị ghi đè nên không tính là trùng giờ
        Set<Long> selectedIds = selected.stream().map(ExaminerAssignment::getId).collect(Collectors.toSet());
        for (ExaminerAssignment ea : selected) {
            try {
                requireReviewEditable(ea.getDefenseAssignment());
                requireNoReviewOverlap(ea, schedule, selectedIds);
            } catch (AppException e) {
                Student student = ea.getDefenseAssignment().getThesisTopic().getStudent();
                throw new AppException(e.getErrorCode(), String.format("Sinh viên %s (%s): %s",
                        fullName(student.getAccount()), student.getStudentCode(), e.getMessage()));
            }
        }

        selected.forEach(ea -> applyReviewSchedule(ea, schedule));
        return selected.size();
    }

    // Mốc GVPB_NOP_BAN_MEM_NHAN_XET đang mở; giờ hợp lệ, ngày trong mốc và chưa diễn ra
    private void requireValidReviewTime(DefenseCouncil council, ScheduleExaminerReviewRequest req) {
        // Thời điểm thao tác phải nằm trong mốc GVPB_NOP_BAN_MEM_NHAN_XET
        deadlineCheckService.checkGvpbNopNhanXet(council.getSemester().getId());
        SemesterDeadline gvpbDeadline = deadlineCheckService
                .getGvpbNopNhanXetDeadline(council.getSemester().getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED));

        if (!req.getReviewStartTime().isBefore(req.getReviewEndTime())) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_TIME_INVALID);
        }
        LocalDate fromDate = gvpbDeadline.getStartDate().toLocalDate();
        // Mốc chưa đặt giờ kết thúc thì không giới hạn ngày cuối
        LocalDate toDate = gvpbDeadline.getEndDate() != null ? gvpbDeadline.getEndDate().toLocalDate() : null;
        if (req.getReviewDate().isBefore(fromDate) || (toDate != null && req.getReviewDate().isAfter(toDate))) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_DATE_OUT_OF_RANGE, String.format(
                    "Ngày phản biện phải nằm trong khoảng %s - %s",
                    fromDate.format(DATE_FORMATTER),
                    toDate != null ? toDate.format(DATE_FORMATTER) : "chưa đặt hạn cuối"));
        }

        if (!req.getReviewDate().atTime(req.getReviewStartTime()).isAfter(LocalDateTime.now())) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_IN_PAST);
        }
    }

    private void applyReviewSchedule(ExaminerAssignment ea, ScheduleExaminerReviewRequest req) {
        // Lịch độc lập: chỉ cập nhật suất phản biện của chính GVPB đang thao tác, không đụng suất còn lại
        ea.setReviewDate(req.getReviewDate());
        ea.setReviewStartTime(req.getReviewStartTime());
        ea.setReviewEndTime(req.getReviewEndTime());
        ea.setReviewLocation(req.getReviewLocation().trim());
        ea.setReviewNote(req.getReviewNote() != null ? req.getReviewNote().trim() : null);
        ea.setScheduledAt(LocalDateTime.now());
        examinerAssignmentRepository.save(ea);

        ThesisTopic topic = ea.getDefenseAssignment().getThesisTopic();
        notifyStudent(topic.getStudent().getAccount(), String.format(
                "Lịch phản biện %d với GVPB %s: ngày %s, %s - %s, tại %s.",
                ea.getExaminerOrder(), fullName(ea.getCouncilMember().getTeacher().getAccount()),
                req.getReviewDate().format(DATE_FORMATTER), req.getReviewStartTime(), req.getReviewEndTime(),
                req.getReviewLocation().trim()));
    }

    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public ExaminerEvaluationResponse getMyEvaluation(UUID examinerAssignmentPublicId) {
        ExaminerAssignment ea = requireMyExaminerAssignment(examinerAssignmentPublicId);
        DefenseAssignment assignment = ea.getDefenseAssignment();
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher examiner = ea.getCouncilMember().getTeacher();

        EvaluationSheet sheet = evaluationSheetService
                .findSheet(topic.getId(), examiner.getId(), EvaluationType.EXAMINER)
                .orElse(null);
        EvaluationTemplate template = council.getSemester().getExaminerTemplate();
        ThesisScore score = evaluationSheetService.findThesisScore(topic.getId()).orElse(null);
        ReviewWindow window = resolveWindow(council);
        boolean defenseEditable = isDefenseEditable(assignment);

        return ExaminerEvaluationResponse.builder()
                .examinerAssignmentPublicId(ea.getPublicId())
                .examinerOrder(ea.getExaminerOrder())
                .councilCode(council.getCode())
                .studentCode(topic.getStudent().getStudentCode())
                .studentName(fullName(topic.getStudent().getAccount()))
                .topicName(topic.getName())
                .defenseStatus(assignment.getDefenseStatus())
                .decision(ea.currentDecision())
                .decidedAt(ea.getDecidedAt())
                .question1(ea.getQuestion1())
                .question2(ea.getQuestion2())
                .reviewFileUrl(ea.getReviewFileUrl())
                .reviewFileName(ea.getReviewFileName())
                .examinerScore(score != null ? score.getExaminerScore() : null)
                .examinerPassed(score != null ? score.getExaminerPassed() : null)
                .gradingStartAt(window.gradingStart())
                .gradingCloseAt(window.gradingClose())
                .gradingOpen(window.isGradingOpen(LocalDateTime.now()) || defenseEditable)
                .editable(isReviewEditable(assignment) || defenseEditable)
                .defenseEditing(defenseEditable)
                .sheet(evaluationSheetService.getSheetDetail(template, sheet))
                .build();
    }

    // Không trùng giờ với lịch phản biện khác của chính giảng viên (trừ lịch chung), hoặc của GVPB còn lại cùng sinh viên.
    // overwrittenIds: các suất đang được ghi lại cùng lịch này, bỏ qua lịch cũ của chúng
    private void requireNoReviewOverlap(ExaminerAssignment ea, ScheduleExaminerReviewRequest req, Set<Long> overwrittenIds) {
        Long studentAssignmentId = ea.getDefenseAssignment().getId();
        List<ExaminerAssignment> overlaps = examinerAssignmentRepository.findOverlappingReviews(
                        ea.getId(), req.getReviewDate(), req.getReviewStartTime(), req.getReviewEndTime(),
                        ea.getCouncilMember().getTeacher().getId(), studentAssignmentId).stream()
                .filter(other -> !overwrittenIds.contains(other.getId()))
                .filter(other -> !isCommonSlot(ea, other, req))
                .toList();
        if (overlaps.isEmpty()) {
            return;
        }
        ExaminerAssignment other = overlaps.get(0);
        String when = String.format("%s, %s - %s", other.getReviewDate().format(DATE_FORMATTER),
                other.getReviewStartTime(), other.getReviewEndTime());
        if (other.getDefenseAssignment().getId().equals(studentAssignmentId)) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_STUDENT_CONFLICT,
                    "Sinh viên đã có lịch với Giảng viên phản biện còn lại trùng giờ (" + when + ")");
        }
        throw new AppException(ErrorCode.EXAMINER_REVIEW_TEACHER_CONFLICT,
                "Bạn đã có lịch phản biện khác trùng giờ (" + when + ")");
    }

    /**
     * PHA 3: GVPB lưu nháp / nộp phiếu EXAMINER (quyết định tự xác định theo điểm), rồi xét lại kết quả phản biện.
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest req) {
        defenseLockService.lockAssignmentByExaminerAssignment(examinerAssignmentPublicId);
        ExaminerAssignment ea = requireMyExaminerAssignment(examinerAssignmentPublicId);
        DefenseAssignment assignment = ea.getDefenseAssignment();
        DefenseCouncil council = assignment.getCouncil();
        ThesisTopic topic = assignment.getThesisTopic();

        // Trong buổi bảo vệ: GVPB chỉ sửa điểm và nộp lại phiếu (khi điểm bị lệch), tới khi Hoàn tất bảo vệ
        if (isDefenseEditable(assignment)) {
            saveEvaluationDuringDefense(ea, req);
            return;
        }
        requireReviewEditable(assignment);
        requireGradingOpen(council);

        // Nộp phiếu (không phải lưu nháp): bắt buộc nhận xét và đủ 2 câu hỏi phản biện,
        // phiếu nộp chính là bản nhận xét phản biện gửi Hội đồng
        if (req.isSubmit()) {
            if (trimToNull(req.getGeneralComment()) == null) {
                throw new AppException(ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
            }
            if (trimToNull(req.getQuestion1()) == null || trimToNull(req.getQuestion2()) == null) {
                throw new AppException(ErrorCode.EXAMINER_QUESTIONS_REQUIRED);
            }
        }

        EvaluationSheet sheet = evaluationSheetService.saveSheet(
                topic,
                ea.getCouncilMember().getTeacher(),
                council.getSemester().getExaminerTemplate(),
                req.getCriteriaScores(),
                req.getGeneralComment(),
                req.isSubmit());

        ea.setQuestion1(trimToNull(req.getQuestion1()));
        ea.setQuestion2(trimToNull(req.getQuestion2()));
        // Quyết định tự xác định theo điểm phiếu của chính GVPB (không nhận từ client); lưu nháp thì chưa có quyết định
        ExaminerDecision decision = req.isSubmit() ? decisionByScore(sheet.getTotalScore()) : ExaminerDecision.PENDING;
        if (decision != ea.currentDecision()) {
            ea.setReviewDecision(decision);
            ea.setDecidedAt(decision == ExaminerDecision.PENDING ? null : LocalDateTime.now());
        }
        examinerAssignmentRepository.save(ea);

        // Nộp phiếu: lưu kèm file phiếu chấm tóm tắt Rubric (.docx)
        rubricSheetFileService.storeSubmittedSheetFile(
                sheet, ea.getCouncilMember().getTeacher(), topic, ea.getQuestion1(), ea.getQuestion2());

        evaluateExaminerResult(assignment);
    }

    /**
     * PHA 3: GVPB xuất phiếu chấm tóm tắt Rubric (.docx) của mình từ dữ liệu hiện tại (kể cả bản nháp / phiếu trắng).
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(readOnly = true)
    public RubricSheetFile exportMyEvaluation(UUID examinerAssignmentPublicId) {
        ExaminerAssignment ea = requireMyExaminerAssignment(examinerAssignmentPublicId);
        DefenseAssignment assignment = ea.getDefenseAssignment();
        ThesisTopic topic = assignment.getThesisTopic();
        Teacher examiner = ea.getCouncilMember().getTeacher();
        EvaluationSheet sheet = evaluationSheetService
                .findSheet(topic.getId(), examiner.getId(), EvaluationType.EXAMINER)
                .orElse(null);
        return rubricSheetFileService.render(assignment.getCouncil().getSemester().getExaminerTemplate(),
                sheet, examiner, topic, ea.getQuestion1(), ea.getQuestion2());
    }

    /**
     * PHA 3: Upload file bản mềm nhận xét phản biện (tùy chọn, thay file cũ nếu có).
     */
    @Override
    @PreAuthorize(TEACHER_ROLES)
    @Transactional(rollbackFor = Exception.class)
    public void uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.REVIEW_FILE_EMPTY);
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "";
        int dot = originalName.lastIndexOf('.');
        String extension = dot >= 0 ? originalName.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        if (!REVIEW_FILE_EXTENSIONS.contains(extension)) {
            throw new AppException(ErrorCode.REVIEW_FILE_INVALID_FORMAT);
        }

        ExaminerAssignment ea = requireMyExaminerAssignment(examinerAssignmentPublicId);
        requireReviewEditable(ea.getDefenseAssignment());
        requireGradingOpen(ea.getDefenseAssignment().getCouncil());

        String oldPublicId = ea.getReviewFilePublicId();
        CloudinaryUploadResult uploaded = cloudinaryFunction.uploadFile(file, REVIEW_FILE_FOLDER);
        ea.setReviewFileUrl(uploaded.url());
        ea.setReviewFilePublicId(uploaded.publicId());
        ea.setReviewFileName(originalName);
        try {
            examinerAssignmentRepository.saveAndFlush(ea);
        } catch (RuntimeException ex) {
            // Lưu DB lỗi thì xóa file vừa upload để không để rác trên Cloudinary
            cloudinaryFunction.deleteFile(uploaded.publicId());
            throw ex;
        }
        cleanupReviewFiles(oldPublicId, uploaded.publicId());
    }

    // Chỉ xóa file cũ khi đã commit; commit lỗi thì xóa file mới để DB không trỏ tới file đã mất
    private void cleanupReviewFiles(String oldPublicId, String newPublicId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteReviewFileQuietly(oldPublicId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                deleteReviewFileQuietly(status == STATUS_COMMITTED ? oldPublicId : newPublicId);
            }
        });
    }

    private void deleteReviewFileQuietly(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        try {
            cloudinaryFunction.deleteFile(publicId);
        } catch (RuntimeException ex) {
            log.warn("Không xóa được file nhận xét phản biện trên Cloudinary: {}", publicId);
        }
    }

    // =========================================================================
    // THU HỒI ROLE EXAMINER KHI HẾT HỌC KỲ (JOB HỆ THỐNG)
    // =========================================================================

    /**
     * Không đặt @PreAuthorize: được gọi từ scheduler (không có người đăng nhập).
     * Chỉ thu hồi khi giảng viên không còn suất phản biện nào trong học kỳ chưa kết thúc,
     * nên giảng viên vẫn đang phản biện ở học kỳ khác không bị mất role.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int revokeExpiredExaminerRoles() {
        List<Long> accountIds = examinerAssignmentRepository.findAccountIdsToRevokeExaminerRole(LocalDate.now());
        for (Long accountId : accountIds) {
            accountRoleService.revokeRole(accountId, Role.EXAMINER);
        }
        return accountIds.size();
    }

    // =========================================================================
    // XÉT KẾT QUẢ PHẢN BIỆN
    // =========================================================================

    /**
     * Chạy lại mỗi khi 1 trong 2 GVPB đổi quyết định hoặc điểm:
     * - Có GVPB REJECTED, hoặc đủ 2 phiếu mà TB < PASS_SCORE (5.5) -> KHÔNG ĐẠT: FAILED_REVIEW, giữ STAGE_4.
     * - Cả 2 APPROVED + đủ 2 phiếu SUBMITTED + TB >= PASS_SCORE (5.5) -> ĐẠT: READY_FOR_DEFENSE, STAGE_5_REVIEW_PASSED.
     * - Còn lại -> chưa đủ dữ liệu: ASSIGNED_TO_COUNCIL, STAGE_4.
     */
    private void evaluateExaminerResult(DefenseAssignment assignment) {
        ThesisTopic topic = assignment.getThesisTopic();
        List<ExaminerAssignment> slots = examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId());
        if (slots.size() < 2) {
            return;
        }

        BigDecimal examinerScore = computeExaminerScore(topic, slots);

        boolean anyRejected = slots.stream().anyMatch(s -> s.currentDecision() == ExaminerDecision.REJECTED);
        boolean allApproved = slots.stream().allMatch(s -> s.currentDecision() == ExaminerDecision.APPROVED);

        Boolean passed;
        DefenseStatus newStatus;
        ThesisStage newStage;
        if (anyRejected || (examinerScore != null && examinerScore.compareTo(PASS_SCORE) < 0)) {
            passed = false;
            newStatus = DefenseStatus.FAILED_REVIEW;
            newStage = ThesisStage.STAGE_4_REPORT_APPROVED;
        } else if (allApproved && examinerScore != null) {
            passed = true;
            newStatus = DefenseStatus.READY_FOR_DEFENSE;
            newStage = ThesisStage.STAGE_5_REVIEW_PASSED;
        } else {
            passed = null;
            newStatus = DefenseStatus.ASSIGNED_TO_COUNCIL;
            newStage = ThesisStage.STAGE_4_REPORT_APPROVED;
        }

        evaluationSheetService.updateExaminerResult(topic, examinerScore, passed);

        DefenseStatus oldStatus = assignment.getDefenseStatus();
        assignment.setDefenseStatus(newStatus);
        assignmentRepository.save(assignment);
        if (topic.getCurrentStage() != newStage) {
            topic.setCurrentStage(newStage);
            thesisTopicService.save(topic);
        }

        if (oldStatus == newStatus) {
            return;
        }
        Account studentAccount = topic.getStudent().getAccount();
        if (newStatus == DefenseStatus.READY_FOR_DEFENSE) {
            notifyStudent(studentAccount, String.format(
                    "Chúc mừng! Bạn đã đạt phản biện (điểm phản biện %s) và đủ điều kiện bảo vệ trước Hội đồng %s.",
                    examinerScore, assignment.getCouncil().getCode()));
            // Chủ tịch + Thư ký nhận cùng một nội dung: email gửi hàng loạt
            List<Account> chairAndSecretary = new ArrayList<>();
            for (DefenseCouncilMember m : memberRepository.findAllByCouncilIdWithTeacherDetails(assignment.getCouncil().getId())) {
                if (isChairOrSecretary(m.getRole()) && m.getTeacher().getAccount() != null) {
                    chairAndSecretary.add(m.getTeacher().getAccount());
                }
            }
            notifyTeachers(chairAndSecretary, String.format(
                    "Sinh viên %s (%s) đã đạt phản biện, cần xếp ca bảo vệ.",
                    fullName(studentAccount), topic.getStudent().getStudentCode()));
        } else if (newStatus == DefenseStatus.FAILED_REVIEW) {
            notifyStudent(studentAccount, "Đồ án của bạn hiện chưa đạt yêu cầu phản biện. Vui lòng liên hệ Giảng viên phản biện / GVHD.");
        } else if (oldStatus == DefenseStatus.READY_FOR_DEFENSE || oldStatus == DefenseStatus.FAILED_REVIEW) {
            notifyStudent(studentAccount, "Kết quả phản biện đồ án của bạn đã được Giảng viên phản biện điều chỉnh, đang chờ xét lại.");
        }
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    // Đủ điều kiện bảo vệ khi điểm phiếu (làm tròn 1 chữ số như khi hiển thị) từ PASS_SCORE (5.5) trở lên
    private ExaminerDecision decisionByScore(BigDecimal totalScore) {
        return ScoreConstants.isPassed(ScoreConstants.round1(totalScore))
                ? ExaminerDecision.APPROVED
                : ExaminerDecision.REJECTED;
    }

    // Điểm Phản biện = round1(TB 2 phiếu EXAMINER đã nộp của 2 GVPB hiện tại); chưa đủ 2 phiếu -> null
    private BigDecimal computeExaminerScore(ThesisTopic topic, List<ExaminerAssignment> slots) {
        Set<Long> examinerTeacherIds = slots.stream()
                .map(s -> s.getCouncilMember().getTeacher().getId())
                .collect(Collectors.toSet());
        List<EvaluationSheet> submitted = evaluationSheetService.findSubmittedSheets(topic.getId(), EvaluationType.EXAMINER).stream()
                .filter(s -> examinerTeacherIds.contains(s.getEvaluator().getId()))
                .toList();
        if (submitted.size() != 2) {
            return null;
        }
        BigDecimal sum = submitted.get(0).getTotalScore().add(submitted.get(1).getTotalScore());
        return sum.divide(BigDecimal.valueOf(2), 1, RoundingMode.HALF_UP);
    }

    /**
     * Đang trong buổi bảo vệ (đã đạt phản biện, chưa Hoàn tất, trong mốc tổ chức Hội đồng):
     * GVPB được sửa điểm phiếu của mình khi điểm bị lệch, tới khi Chủ tịch / Thư ký bấm Hoàn tất bảo vệ.
     */
    private boolean isDefenseEditable(DefenseAssignment assignment) {
        DefenseCouncil council = assignment.getCouncil();
        // Cùng phạm vi trạng thái mà Hội đồng chấm được: chưa xếp ca (READY_FOR_DEFENSE) vẫn phải sửa được điểm lệch
        return (assignment.getDefenseStatus() == DefenseStatus.SCHEDULED
                || assignment.getDefenseStatus() == DefenseStatus.READY_FOR_DEFENSE)
                && isTopicActive(assignment.getThesisTopic())
                && deadlineCheckService.isToChucHoiDongBaoVeOpen(council.getSemester().getId());
    }

    /**
     * Sửa phiếu EXAMINER trong buổi bảo vệ: chỉ sửa điểm / nhận xét và nộp lại, không đổi quyết định phản biện,
     * không đổi trạng thái bảo vệ / stage; cập nhật Điểm Phản biện rồi tính lại điểm bảo vệ.
     */
    private void saveEvaluationDuringDefense(ExaminerAssignment ea, ExaminerEvaluationRequest req) {
        if (!req.isSubmit() || (req.getDecision() != null && req.getDecision() != ea.currentDecision())) {
            throw new AppException(ErrorCode.EXAMINER_DEFENSE_EDIT_INVALID);
        }
        // Phiếu nộp lại cũng là bản nhận xét gửi Hội đồng: thiếu nhận xét sẽ xóa mất nhận xét cũ
        if (trimToNull(req.getGeneralComment()) == null) {
            throw new AppException(ErrorCode.EVALUATION_GENERAL_COMMENT_REQUIRED);
        }
        DefenseAssignment assignment = ea.getDefenseAssignment();
        ThesisTopic topic = assignment.getThesisTopic();
        EvaluationSheet sheet = evaluationSheetService.saveSheet(
                topic,
                ea.getCouncilMember().getTeacher(),
                assignment.getCouncil().getSemester().getExaminerTemplate(),
                req.getCriteriaScores(),
                req.getGeneralComment(),
                true);
        // Quyết định "đủ điều kiện" được giữ nguyên trong buổi bảo vệ, nên điểm của chính GVPB không được xuống dưới
        // mức đạt (nếu không, phiếu và quyết định mâu thuẫn). Ném lỗi ở đây để rollback cả phiếu
        if (decisionByScore(sheet.getTotalScore()) == ExaminerDecision.REJECTED) {
            throw new AppException(ErrorCode.EXAMINER_SCORE_BELOW_PASS_IN_DEFENSE, String.format(
                    "Điểm phiếu của bạn sẽ là %s, thấp hơn mức đạt %s. Sinh viên đã ra Hội đồng nên không thể lưu điểm này",
                    ScoreConstants.round1(sheet.getTotalScore()), PASS_SCORE));
        }
        List<ExaminerAssignment> slots = examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId());
        BigDecimal examinerScore = computeExaminerScore(topic, slots);
        // Sinh viên đã được ra Hội đồng nhờ đạt phản biện: không cho sửa điểm làm mất điều kiện đó (rollback cả phiếu)
        if (examinerScore != null && examinerScore.compareTo(PASS_SCORE) < 0) {
            throw new AppException(ErrorCode.EXAMINER_SCORE_BELOW_PASS_IN_DEFENSE, String.format(
                    "Điểm phản biện trung bình sẽ là %s, thấp hơn mức đạt %s. Sinh viên đã ra Hội đồng nên không thể lưu điểm này",
                    examinerScore, PASS_SCORE));
        }
        rubricSheetFileService.storeSubmittedSheetFile(
                sheet, ea.getCouncilMember().getTeacher(), topic, ea.getQuestion1(), ea.getQuestion2());
        Boolean passed = examinerScore != null ? examinerScore.compareTo(PASS_SCORE) >= 0 : null;
        evaluationSheetService.updateExaminerResult(topic, examinerScore, passed);
        scoreSnapshotService.recalculate(assignment);
    }

    private Teacher currentTeacher() {
        Account account = authenticationService.getAccountInfo();
        return accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    private boolean isChairOrSecretary(CouncilMemberRole role) {
        return role == CouncilMemberRole.CHAIRPERSON || role == CouncilMemberRole.SECRETARY;
    }

    private void requireChairOrSecretary(DefenseCouncil council, Teacher teacher) {
        DefenseCouncilMember membership = memberRepository.findByCouncilIdAndTeacherId(council.getId(), teacher.getId())
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_ROLE_FORBIDDEN));
        if (!isChairOrSecretary(membership.getRole())) {
            throw new AppException(ErrorCode.COUNCIL_ROLE_FORBIDDEN);
        }
    }

    // Có GVPB hiện tại bị thay (không nằm trong 2 thành viên mới) mà đã quyết định hoặc đã nộp phiếu EXAMINER
    private boolean replacesLockedExaminer(DefenseAssignment assignment, ThesisTopic topic,
                                           UUID memberPublicId1, UUID memberPublicId2) {
        Set<UUID> newMemberPublicIds = new HashSet<>();
        newMemberPublicIds.add(memberPublicId1);
        newMemberPublicIds.add(memberPublicId2);
        return examinerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(assignment.getId()).stream()
                .filter(ea -> !newMemberPublicIds.contains(ea.getCouncilMember().getPublicId()))
                .anyMatch(ea -> ea.currentDecision() != ExaminerDecision.PENDING
                        || evaluationSheetService.hasSubmittedSheet(topic.getId(),
                        ea.getCouncilMember().getTeacher().getId(), EvaluationType.EXAMINER));
    }

    private DefenseCouncilMember resolveCouncilMember(UUID memberPublicId, DefenseCouncil council) {
        DefenseCouncilMember member = memberRepository.findByPublicId(memberPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_MEMBER_NOT_FOUND));
        if (!member.getCouncil().getId().equals(council.getId())) {
            throw new AppException(ErrorCode.EXAMINER_NOT_IN_COUNCIL);
        }
        return member;
    }

    // Suất phản biện của chính giảng viên đang đăng nhập
    // Lịch chung: cùng giảng viên, cùng Hội đồng, khác sinh viên, trùng CHÍNH XÁC ngày, giờ và địa điểm
    private boolean isCommonSlot(ExaminerAssignment ea, ExaminerAssignment other, ScheduleExaminerReviewRequest req) {
        DefenseAssignment mine = ea.getDefenseAssignment();
        DefenseAssignment theirs = other.getDefenseAssignment();
        return !theirs.getId().equals(mine.getId())
                && other.getCouncilMember().getTeacher().getId().equals(ea.getCouncilMember().getTeacher().getId())
                && theirs.getCouncil().getId().equals(mine.getCouncil().getId())
                && req.getReviewDate().equals(other.getReviewDate())
                && req.getReviewStartTime().equals(other.getReviewStartTime())
                && req.getReviewEndTime().equals(other.getReviewEndTime())
                && other.getReviewLocation() != null
                && other.getReviewLocation().trim().equalsIgnoreCase(req.getReviewLocation().trim());
    }

    private ExaminerAssignment requireMyExaminerAssignment(UUID examinerAssignmentPublicId) {
        ExaminerAssignment ea = examinerAssignmentRepository.findByPublicIdWithDetails(examinerAssignmentPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.EXAMINER_ASSIGNMENT_NOT_FOUND));
        Teacher me = currentTeacher();
        if (!ea.getCouncilMember().getTeacher().getId().equals(me.getId())) {
            throw new AppException(ErrorCode.NOT_ASSIGNED_EXAMINER);
        }
        return ea;
    }

    private boolean isTopicActive(ThesisTopic topic) {
        return topic.getStatus() != TopicStatus.DISQUALIFIED
                && topic.getStatus() != TopicStatus.CANCELLED
                && topic.getStatus() != TopicStatus.COMPLETED;
    }

    private boolean isReviewEditable(DefenseAssignment assignment) {
        return REVIEW_EDITABLE_STATUSES.contains(assignment.getDefenseStatus())
                && isTopicActive(assignment.getThesisTopic());
    }

    private void requireReviewEditable(DefenseAssignment assignment) {
        if (!isReviewEditable(assignment)) {
            throw new AppException(ErrorCode.EXAMINER_REVIEW_LOCKED);
        }
    }

    private void requireGradingOpen(DefenseCouncil council) {
        ReviewWindow window = resolveWindow(council);
        if (window.gradingStart() == null) {
            throw new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                    "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' cho học kỳ của Hội đồng");
        }
        if (!window.isGradingOpen(LocalDateTime.now())) {
            throw new AppException(ErrorCode.EXAMINER_GRADING_CLOSED, String.format(
                    "Chỉ được chấm / quyết định phản biện từ %s đến %s",
                    window.gradingStart().format(DATE_TIME_FORMATTER),
                    window.gradingClose() != null ? window.gradingClose().format(DATE_TIME_FORMATTER)
                            : "khi mốc được đặt hạn cuối"));
        }
    }

    private ReviewWindow resolveWindow(DefenseCouncil council) {
        Long semesterId = council.getSemester().getId();
        SemesterDeadline gvpb = deadlineCheckService.getGvpbNopNhanXetDeadline(semesterId).orElse(null);

        LocalDateTime scheduleStart = gvpb != null ? gvpb.getStartDate() : null;
        LocalDateTime scheduleEnd = gvpb != null ? gvpb.getEndDate() : null;
        // Khung chấm trùng với mốc phản biện
        return new ReviewWindow(scheduleStart, scheduleEnd, scheduleStart, scheduleEnd);
    }

    private List<Teacher> supervisorsOf(ThesisTopic topic) {
        List<Teacher> result = new ArrayList<>(2);
        if (topic.getLecturer() != null) {
            result.add(topic.getLecturer());
        }
        if (topic.getCoLecturer() != null) {
            result.add(topic.getCoLecturer());
        }
        return result;
    }

    private ExaminerSlotResponse toSlot(ExaminerAssignment ea, EvaluationSheet sheet) {
        DefenseCouncilMember member = ea.getCouncilMember();
        Teacher teacher = member.getTeacher();
        return ExaminerSlotResponse.builder()
                .examinerAssignmentPublicId(ea.getPublicId())
                .examinerOrder(ea.getExaminerOrder())
                .councilMemberPublicId(member.getPublicId())
                .teacherCode(teacher.getTeacherCode())
                .fullName(fullName(teacher.getAccount()))
                .academicTitle(teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation() : null)
                .councilRole(member.getRole())
                .decision(ea.currentDecision())
                .decidedAt(ea.getDecidedAt())
                .sheetStatus(sheet != null ? sheet.getStatus() : null)
                .sheetScore(submittedScore(sheet))
                .reviewDate(ea.getReviewDate())
                .reviewStartTime(ea.getReviewStartTime())
                .reviewEndTime(ea.getReviewEndTime())
                .reviewLocation(ea.getReviewLocation())
                .reviewNote(ea.getReviewNote())
                .scheduledAt(ea.getScheduledAt())
                .reviewFileUrl(ea.getReviewFileUrl())
                .reviewFileName(ea.getReviewFileName())
                .build();
    }

    private boolean isSubmitted(EvaluationSheet sheet) {
        return sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;
    }

    // Giữ tiến độ và lịch, ẩn quyết định / điểm / file nhận xét
    private ExaminerSlotResponse restrict(ExaminerSlotResponse slot) {
        slot.setDecision(null);
        slot.setDecidedAt(null);
        slot.setSheetScore(null);
        slot.setReviewFileUrl(null);
        slot.setReviewFileName(null);
        slot.setRestricted(true);
        return slot;
    }

    private BigDecimal submittedScore(EvaluationSheet sheet) {
        if (sheet == null || sheet.getStatus() != EvaluationSheetStatus.SUBMITTED || sheet.getTotalScore() == null) {
            return null;
        }
        return sheet.getTotalScore().setScale(1, RoundingMode.HALF_UP);
    }

    private Map<String, EvaluationSheet> indexSheets(List<EvaluationSheet> sheets) {
        Map<String, EvaluationSheet> map = new HashMap<>();
        for (EvaluationSheet s : sheets) {
            map.put(sheetKey(s.getThesisTopic().getId(), s.getEvaluator().getId()), s);
        }
        return map;
    }

    private String sheetKey(Long topicId, Long teacherId) {
        return topicId + ":" + teacherId;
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

    // Cùng một nội dung cho nhiều giảng viên: thông báo từng người + 1 email gửi hàng loạt (SendGrid)
    private void notifyTeachers(List<Account> recipients, String message) {
        for (Account recipient : recipients) {
            notificationService.pushNotification(message, recipient);
        }
        notificationMailSender.sendBulkToTeachers(recipients, MAIL_TITLE, message);
    }

    // Phân công GVPB: email thêm phần hướng dẫn viết nhận xét phản biện (theo mẫu email của Thư ký Hội đồng)
    private void notifyExaminer(Account recipient, String message) {
        if (recipient != null) {
            notificationService.pushNotification(message, recipient);
            notificationMailSender.sendToTeacher(recipient, "[GPMS] Phân công phản biện ĐATN", message + """

                    Kính nhờ Thầy/Cô đọc báo cáo của sinh viên trên hệ thống, viết nhận xét phản biện và chấm Phiếu chấm tóm tắt Rubric GVPB.
                    Thầy/Cô vui lòng nộp bản mềm nhận xét trên hệ thống trong thời hạn phản biện để Hội đồng có thể xếp lịch bảo vệ cho sinh viên, và gửi bản cứng cho Thư ký Hội đồng theo hướng dẫn của Hội đồng.
                    Trân trọng cảm ơn Thầy/Cô!""");
        }
    }

    /**
     * Khung thời gian phản biện của 1 Hội đồng (theo học kỳ + ngành).
     * Value object nội bộ, không trả ra API.
     */
    private record ReviewWindow(LocalDateTime scheduleStart, LocalDateTime scheduleEnd,
                                LocalDateTime gradingStart, LocalDateTime gradingClose) {

        boolean isScheduleOpen(LocalDateTime now) {
            return scheduleStart != null && !now.isBefore(scheduleStart)
                    && (scheduleEnd == null || !now.isAfter(scheduleEnd));
        }

        boolean isGradingOpen(LocalDateTime now) {
            return gradingStart != null && !now.isBefore(gradingStart)
                    && (gradingClose == null || !now.isAfter(gradingClose));
        }
    }
}
