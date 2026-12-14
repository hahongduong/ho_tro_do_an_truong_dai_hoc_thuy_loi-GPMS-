package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.mapper.CommentingLecturerMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.service.CommentingAssignmentService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service xử lý logic Phân công Giảng viên Nhận xét (commenting_lecturer).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentingAssignmentServiceImpl implements CommentingAssignmentService {

    private final SemesterService semesterService;
    private final AdvisorService advisorService;
    private final TeacherRepository teacherRepository;
    private final ThesisTopicRepository thesisTopicRepository;
    private final ThesisOutlineRepository thesisOutlineRepository;
    private final CommentingLecturerMapping commentingLecturerMapping;
    private final MajorScopeResolver majorScopeResolver;
    private final AccountRoleService accountRoleService;
    private final NotificationService notificationService;
    private final NotificationMailSender notificationMailSender;

    // Tiêu đề email phân công Giảng viên nhận xét đề cương
    private static final String COMMENTING_MAIL_TITLE = "[GPMS] Phân công Giảng viên nhận xét đề cương ĐATN";

    // Cột notification.content là VARCHAR(255): cắt bớt để không lỗi "Data too long" làm mất thông báo
    private static final int NOTIFICATION_MAX_LENGTH = 255;

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<CommentingLecturerResponseDTO> getCommentingLecturersWithWorkload(String semesterId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);

        // 1. Lấy danh sách GVHD trong học kỳ (đối tượng commenting_lecturer lấy từ
        // supervisors có số SV hướng dẫn > 0)
        List<SemesterAdvisor> activeAdvisors = advisorService.getActiveSemesterAdvisors(semester.getId());
        if (activeAdvisors == null || activeAdvisors.isEmpty()) {
            return Collections.emptyList();
        }

        // Tải toàn bộ đề tài trong học kỳ để đếm chính xác số lượng SV hướng dẫn và SV
        // đang nhận xét
        List<ThesisTopic> allSemesterTopics = thesisTopicRepository.findAllWithAllDetailsBySemesterId(semester.getId());
        Map<Long, Long> advisedStudentCountMap = new HashMap<>();
        Map<Long, Long> workloadMap = new HashMap<>();

        if (allSemesterTopics != null) {
            for (ThesisTopic t : allSemesterTopics) {
                if (t.getStudent() != null) {
                    if (t.getLecturer() != null && t.getLecturer().getId() != null) {
                        advisedStudentCountMap.merge(t.getLecturer().getId(), 1L, Long::sum);
                    }
                    if (t.getCoLecturer() != null && t.getCoLecturer().getId() != null) {
                        advisedStudentCountMap.merge(t.getCoLecturer().getId(), 1L, Long::sum);
                    }
                }
                if (t.getOutline() != null && t.getOutline().getReviewer() != null) {
                    Long reviewerId = t.getOutline().getReviewer().getId();
                    if (reviewerId != null) {
                        workloadMap.merge(reviewerId, 1L, Long::sum);
                    }
                }
            }
        }

        // 2. Bổ sung tải công việc từ thesisOutlineRepository nếu có bản ghi trực tiếp
        try {
            List<Tuple> countTuples = thesisOutlineRepository.countCommentingStudentsByLecturer(semester.getId());
            if (countTuples != null) {
                for (Tuple tuple : countTuples) {
                    Long lecturerId = tuple.get("lecturerId", Long.class);
                    Long count = tuple.get("topicCount", Long.class);
                    if (lecturerId != null && count != null) {
                        workloadMap.put(lecturerId, Math.max(workloadMap.getOrDefault(lecturerId, 0L), count));
                    }
                }
            }
        } catch (Exception ignored) {
            // Tránh lỗi truy vấn phụ làm gián đoạn API
        }

        // 3. Map sang DTO: Chỉ lấy GVHD có số sinh viên hướng dẫn > 0
        List<CommentingLecturerResponseDTO> results = new ArrayList<>();
        Set<Long> seenTeacherIds = new HashSet<>();
        for (SemesterAdvisor sa : activeAdvisors) {
            Teacher teacher = sa.getTeacher();
            if (teacher != null && seenTeacherIds.add(teacher.getId())) {
                long advisedCount = advisedStudentCountMap.getOrDefault(teacher.getId(), 0L);
                if (advisedCount > 0) {
                    Long count = workloadMap.getOrDefault(teacher.getId(), 0L);
                    results.add(commentingLecturerMapping.toLecturerDto(teacher, count));
                }
            }
        }

        // Sắp xếp ưu tiên: giảng viên có ít sinh viên nhận xét hơn lên trước
        results.sort(Comparator.comparing(CommentingLecturerResponseDTO::getCurrentCommentingCount)
                .thenComparing(CommentingLecturerResponseDTO::getFullName, Comparator.nullsLast(String::compareTo)));

        return results;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<StudentAssignmentResponseDTO> getUnassignedStudents(String semesterId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        List<ThesisTopic> unassignedTopics = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId());
        return commentingLecturerMapping.toListStudentDto(unassignedTopics);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<StudentAssignmentResponseDTO> getAllStudents(String semesterId, String status) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        // Đã có GVNX: luôn hiện. Chưa có GVNX: chỉ hiện khi đề tài đủ điều kiện phân công
        List<ThesisTopic> topics = thesisTopicRepository.findAllWithAllDetailsBySemesterId(semester.getId()).stream()
                .filter(t -> hasCommentingLecturer(t) || isEligibleForCommenting(t))
                .collect(Collectors.toList());

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if ("UNASSIGNED".equalsIgnoreCase(status)) {
                topics = topics.stream()
                        .filter(t -> t.getOutline() == null || t.getOutline().getReviewer() == null)
                        .collect(Collectors.toList());
            } else if ("ASSIGNED".equalsIgnoreCase(status)) {
                topics = topics.stream()
                        .filter(t -> t.getOutline() != null && t.getOutline().getReviewer() != null)
                        .collect(Collectors.toList());
            }
        }

        return commentingLecturerMapping.toListStudentDto(topics);
    }

    // Đề tài đã được phân công giảng viên nhận xét
    private boolean hasCommentingLecturer(ThesisTopic topic) {
        return topic.getOutline() != null && topic.getOutline().getReviewer() != null;
    }

    // Đề tài đủ điều kiện phân công GVNX: đang thực hiện và đã chốt tên (từ STAGE_2_TOPIC_CONFIRMED trở lên)
    private boolean isEligibleForCommenting(ThesisTopic topic) {
        return topic.getStatus() == TopicStatus.IN_PROGRESS
                && topic.getCurrentStage() != null
                && topic.getCurrentStage().getOrder() >= ThesisStage.STAGE_2_TOPIC_CONFIRMED.getOrder();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(rollbackFor = Exception.class)
    public void assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        // Tìm giảng viên nhận xét
        Teacher commentingTeacher = null;
        if (request.getCommentingLecturerId() != null) {
            commentingTeacher = teacherRepository.findById(request.getCommentingLecturerId())
                    .orElse(null);
        }
        if (commentingTeacher == null && request.getCommentingLecturerPublicId() != null) {
            commentingTeacher = teacherRepository.findByPublicId(request.getCommentingLecturerPublicId())
                    .orElse(null);
        }
        if (commentingTeacher == null) {
            throw new AppException(ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
        }

        // Tìm danh sách đề tài cần phân công
        List<ThesisTopic> topics = new ArrayList<>();
        if (request.getStudentOrTopicIds() != null && !request.getStudentOrTopicIds().isEmpty()) {
            topics = thesisTopicRepository.findAllById(request.getStudentOrTopicIds());
            if (topics.isEmpty()) {
                topics = thesisTopicRepository.findAllByStudentIdIn(request.getStudentOrTopicIds());
            }
        } else if (request.getPublicIds() != null && !request.getPublicIds().isEmpty()) {
            topics = thesisTopicRepository.findAllByPublicIdIn(request.getPublicIds());
        }

        if (topics.isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_OR_TOPIC_LIST_EMPTY);
        }

        for (ThesisTopic topic : topics) {
            // Chỉ phân công cho đề tài đang thực hiện (chưa bị loại)
            if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.TOPIC_NOT_IN_PROGRESS);
            }
            // Chỉ phân công cho đề tài đã chốt tên (từ STAGE_2_TOPIC_CONFIRMED trở lên)
            if (topic.getCurrentStage() == null
                    || topic.getCurrentStage().getOrder() < ThesisStage.STAGE_2_TOPIC_CONFIRMED.getOrder()) {
                throw new AppException(ErrorCode.COMMENTING_TOPIC_NOT_CONFIRMED);
            }
            // Ràng buộc logic BR-05: commenting_lecturer_id != supervisor_id
            if (topic.getLecturer() != null && topic.getLecturer().getId().equals(commentingTeacher.getId())) {
                throw new AppException(ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
            }
            if (topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(commentingTeacher.getId())) {
                throw new AppException(ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
            }
        }

        // Cập nhật phân công trực tiếp vào ThesisOutline
        // Lấy tất cả outline hiện có trong 1 query để tránh N+1
        List<Long> topicIds = topics.stream().map(ThesisTopic::getId).collect(Collectors.toList());
        Map<Long, ThesisOutline> existingOutlineMap = thesisOutlineRepository.findAllByThesisTopicIdIn(topicIds)
                .stream().collect(Collectors.toMap(o -> o.getThesisTopic().getId(), o -> o));

        List<ThesisOutline> outlinesToSave = new ArrayList<>();
        List<Teacher> replacedReviewers = new ArrayList<>();
        // Đề tài thực sự đổi GVNX -> gửi thông báo (gán lại đúng GVNX cũ thì không báo)
        Map<ThesisTopic, Teacher> changedAssignments = new LinkedHashMap<>();
        for (ThesisTopic topic : topics) {
            // Ưu tiên outline đã JOIN FETCH từ query trước (nếu có), fallback map đã load
            ThesisOutline outline = topic.getOutline() != null
                    ? topic.getOutline()
                    : existingOutlineMap.get(topic.getId());
            Teacher oldReviewer = outline != null ? outline.getReviewer() : null;

            if (outline != null) {
                outline.setReviewer(commentingTeacher);
            } else {
                // Sinh viên chưa có outline: tạo mới với managed entity để tránh detached
                ThesisTopic managedTopic = thesisTopicRepository.findById(topic.getId()).orElse(topic);
                outline = ThesisOutline.builder()
                        .thesisTopic(managedTopic)
                        .reviewer(commentingTeacher)
                        .build();
            }
            outlinesToSave.add(outline);

            if (oldReviewer != null && !oldReviewer.getId().equals(commentingTeacher.getId())) {
                replacedReviewers.add(oldReviewer);
            }
            if (oldReviewer == null || !oldReviewer.getId().equals(commentingTeacher.getId())) {
                changedAssignments.put(topic, commentingTeacher);
            }
        }

        thesisOutlineRepository.saveAll(outlinesToSave);
        updateCommentingLecturerRoles(List.of(commentingTeacher), replacedReviewers);
        notifyCommentingAssignments(changedAssignments);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(rollbackFor = Exception.class)
    public List<StudentAssignmentResponseDTO> distributeCommentingLecturersEqually(
            AutoAssignCommentingLecturerRequest request) {
        if (request == null || request.getSemesterId() == null || request.getSemesterId().isBlank()) {
            throw new AppException(ErrorCode.SEMESTER_ID_REQUIRED);
        }

        Semester semester = semesterService.resolveSemesterEntity(request.getSemesterId());

        // 1. Lấy danh sách giảng viên hợp lệ (supervisors đang active trong kỳ có số
        // sinh viên hướng dẫn > 0)
        List<SemesterAdvisor> activeAdvisors = advisorService.getActiveSemesterAdvisors(semester.getId());
        if (activeAdvisors == null || activeAdvisors.isEmpty()) {
            throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        }

        Map<Long, Long> advisedStudentCountMap = countAdvisedStudentsPerLecturer(semester.getId());

        List<Teacher> eligibleLecturers = activeAdvisors.stream()
                .map(SemesterAdvisor::getTeacher)
                .filter(Objects::nonNull)
                .filter(t -> advisedStudentCountMap.getOrDefault(t.getId(), 0L) > 0)
                .distinct()
                .collect(Collectors.toList());

        if (eligibleLecturers.isEmpty()) {
            throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        }

        if (eligibleLecturers.size() < 2) {
            // Nếu chỉ có 1 giảng viên thì không thể phân công hợp lệ khi giảng viên đó
            // chính là GVHD
            boolean hasSelfConflict = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId()).stream()
                    .anyMatch(t -> t.getLecturer() != null
                            && t.getLecturer().getId().equals(eligibleLecturers.get(0).getId()));
            if (hasSelfConflict) {
                throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
            }
        }

        // 2. Lấy danh sách đề tài chưa có GVNX
        List<ThesisTopic> unassignedTopics = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId());
        if (unassignedTopics.isEmpty()) {
            throw new AppException(ErrorCode.NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE);
        }

        // 3. Khởi tạo tải công việc hiện tại của từng giảng viên từ các đề tài trong kỳ
        List<ThesisTopic> allSemesterTopics = thesisTopicRepository.findAllWithAllDetailsBySemesterId(semester.getId());
        Map<Long, Integer> workloadMap = new HashMap<>();
        for (Teacher t : eligibleLecturers) {
            workloadMap.put(t.getId(), 0);
        }
        if (allSemesterTopics != null) {
            for (ThesisTopic t : allSemesterTopics) {
                if (t.getOutline() != null && t.getOutline().getReviewer() != null) {
                    Long reviewerId = t.getOutline().getReviewer().getId();
                    if (reviewerId != null && workloadMap.containsKey(reviewerId)) {
                        workloadMap.put(reviewerId, workloadMap.get(reviewerId) + 1);
                    }
                }
            }
        }
        try {
            List<Tuple> countTuples = thesisOutlineRepository.countCommentingStudentsByLecturer(semester.getId());
            if (countTuples != null) {
                for (Tuple tuple : countTuples) {
                    Long teacherId = tuple.get("lecturerId", Long.class);
                    Long count = tuple.get("topicCount", Long.class);
                    if (teacherId != null && count != null && workloadMap.containsKey(teacherId)) {
                        workloadMap.put(teacherId, Math.max(workloadMap.get(teacherId), count.intValue()));
                    }
                }
            }
        } catch (Exception ignored) {
            // Không để lỗi đếm phụ làm hỏng quy trình chia đều
        }

        // 4. Thuật toán phân công chia đều cân bằng tải (Min-Workload Greedy kết hợp
        // Priority theo tần suất GVHD)
        // Tính tần suất xuất hiện của GVHD trong tập chưa phân công
        Map<Long, Long> supervisorFrequency = unassignedTopics.stream()
                .filter(t -> t.getLecturer() != null)
                .collect(Collectors.groupingBy(t -> t.getLecturer().getId(), Collectors.counting()));

        // Sắp xếp các đề tài: đề tài có GVHD đông sinh viên nhất được xử lý trước (độ
        // gò bó cao nhất), ổn định theo ID
        List<ThesisTopic> sortedTopics = new ArrayList<>(unassignedTopics);
        sortedTopics.sort(
                Comparator.comparing((ThesisTopic t) -> {
                    Long supId = t.getLecturer() != null ? t.getLecturer().getId() : null;
                    return supId != null ? supervisorFrequency.getOrDefault(supId, 0L) : 0L;
                }, Comparator.reverseOrder())
                        .thenComparing(ThesisTopic::getId));

        List<StudentAssignmentResponseDTO> previewResults = new ArrayList<>();
        Map<Long, Teacher> assignedTeacherPerTopic = new HashMap<>();
        boolean isPreview = Boolean.TRUE.equals(request.getPreview());
        final MajorScope scope = resolveCurrentScope();

        for (ThesisTopic topic : sortedTopics) {
            Long supervisorId = topic.getLecturer() != null ? topic.getLecturer().getId() : null;
            Long coSupervisorId = topic.getCoLecturer() != null ? topic.getCoLecturer().getId() : null;

            // Lọc các ứng viên không bị xung đột với GVHD và co-supervisor
            List<Teacher> validCandidates = eligibleLecturers.stream()
                    .filter(t -> (supervisorId == null || !t.getId().equals(supervisorId)))
                    .filter(t -> (coSupervisorId == null || !t.getId().equals(coSupervisorId)))
                    .collect(Collectors.toList());

            if (validCandidates.isEmpty()) {
                throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
            }

            // Chọn giảng viên:
            // 1. Ưu tiên giảng viên trong ngành của TBM (0: trong ngành, 1: ngoài
            // ngành/ngoài trường)
            // 2. Trong cùng nhóm ưu tiên, cân bằng tải công việc (số SV đang nhận xét ít
            // hơn)
            // 3. Đảm bảo tính tất định (ID nhỏ hơn)
            Teacher chosenTeacher = validCandidates.stream()
                    .min(Comparator.comparing(
                            (Teacher t) -> isLecturerInTbmMajor(t, topic, scope, request.getDepartmentId()) ? 0 : 1)
                            .thenComparingInt((Teacher t) -> workloadMap.getOrDefault(t.getId(), 0))
                            .thenComparing(Teacher::getId))
                    .orElseThrow(() -> new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE));

            // Cập nhật tải công việc
            workloadMap.put(chosenTeacher.getId(), workloadMap.getOrDefault(chosenTeacher.getId(), 0) + 1);
            assignedTeacherPerTopic.put(topic.getId(), chosenTeacher);

            previewResults.add(commentingLecturerMapping.toStudentDto(topic, chosenTeacher));
        }

        // 5. Nếu không phải chế độ preview thì thực hiện commit xuống CSDL (bảng
        // thesis_outline)
        if (!isPreview) {
            // Lấy tất cả outline hiện có trong 1 query để tránh N+1
            List<Long> topicIds = sortedTopics.stream().map(ThesisTopic::getId).collect(Collectors.toList());
            Map<Long, ThesisOutline> existingOutlineMap = thesisOutlineRepository.findAllByThesisTopicIdIn(topicIds)
                    .stream().collect(Collectors.toMap(o -> o.getThesisTopic().getId(), o -> o));

            List<ThesisOutline> outlinesToSave = new ArrayList<>();
            List<Teacher> replacedReviewers = new ArrayList<>();
            Map<ThesisTopic, Teacher> changedAssignments = new LinkedHashMap<>();
            for (ThesisTopic topic : sortedTopics) {
                Teacher chosenTeacher = assignedTeacherPerTopic.get(topic.getId());
                // Ưu tiên outline đã JOIN FETCH từ findUnassignedTopicsBySemesterId, fallback
                // map đã load
                ThesisOutline outline = topic.getOutline() != null
                        ? topic.getOutline()
                        : existingOutlineMap.get(topic.getId());
                Teacher oldReviewer = outline != null ? outline.getReviewer() : null;

                if (outline != null) {
                    outline.setReviewer(chosenTeacher);
                } else {
                    // Sinh viên chưa có outline: tạo mới với managed entity để tránh detached
                    ThesisTopic managedTopic = thesisTopicRepository.findById(topic.getId()).orElse(topic);
                    outline = ThesisOutline.builder()
                            .thesisTopic(managedTopic)
                            .reviewer(chosenTeacher)
                            .build();
                }
                outlinesToSave.add(outline);

                if (oldReviewer != null && !oldReviewer.getId().equals(chosenTeacher.getId())) {
                    replacedReviewers.add(oldReviewer);
                }
                if (oldReviewer == null || !oldReviewer.getId().equals(chosenTeacher.getId())) {
                    changedAssignments.put(topic, chosenTeacher);
                }
            }
            thesisOutlineRepository.saveAll(outlinesToSave);
            updateCommentingLecturerRoles(assignedTeacherPerTopic.values(), replacedReviewers);
            notifyCommentingAssignments(changedAssignments);
        }

        return previewResults;
    }

    /**
     * Cập nhật role COMMENTING_LECTURER sau khi phân công (giống cách làm với role EXAMINER của GVPB):
     * - Cấp role cho giảng viên được phân công (đã có thì bỏ qua) -> thêm 1 dòng vào user_role.
     * - Giảng viên bị thay: chỉ thu hồi khi không còn nhận xét đề cương nào ở học kỳ chưa kết thúc.
     * Gọi qua AccountRoleService của feature account (không ghi thẳng user_role).
     * Role nằm trong JWT nên giảng viên cần đăng nhập lại / refresh token mới nhận thay đổi.
     */
    private void updateCommentingLecturerRoles(Collection<Teacher> assignedTeachers, Collection<Teacher> replacedTeachers) {
        // Đẩy thay đổi reviewer xuống DB trước khi kiểm tra giảng viên cũ còn nhận xét đề cương nào không
        thesisOutlineRepository.flush();

        Set<Long> assignedIds = new HashSet<>();
        for (Teacher teacher : assignedTeachers) {
            if (teacher != null && assignedIds.add(teacher.getId()) && teacher.getAccount() != null) {
                accountRoleService.grantRole(teacher.getAccount().getId(), Role.COMMENTING_LECTURER);
            }
        }

        LocalDate today = LocalDate.now();
        Set<Long> checkedIds = new HashSet<>();
        for (Teacher teacher : replacedTeachers) {
            if (teacher == null || assignedIds.contains(teacher.getId()) || !checkedIds.add(teacher.getId())
                    || teacher.getAccount() == null) {
                continue;
            }
            if (!thesisOutlineRepository.existsActiveByReviewerId(teacher.getId(), today)) {
                accountRoleService.revokeRole(teacher.getAccount().getId(), Role.COMMENTING_LECTURER);
            }
        }
    }

    /**
     * Gửi thông báo trong hệ thống sau khi phân công GVNX:
     * - Sinh viên: biết GVNX đề cương của mình.
     * - GVNX: 1 thông báo gom danh sách sinh viên vừa được giao.
     * Lỗi gửi thông báo chỉ ghi log, không làm hỏng việc phân công.
     */
    private void notifyCommentingAssignments(Map<ThesisTopic, Teacher> assignments) {
        if (assignments == null || assignments.isEmpty()) {
            return;
        }
        Map<Long, Account> teacherAccounts = new LinkedHashMap<>();
        Map<Long, List<String>> studentsPerTeacher = new LinkedHashMap<>();

        for (Map.Entry<ThesisTopic, Teacher> entry : assignments.entrySet()) {
            ThesisTopic topic = entry.getKey();
            Teacher teacher = entry.getValue();
            if (teacher == null || teacher.getAccount() == null) {
                continue;
            }
            Account studentAccount = topic.getStudent() != null ? topic.getStudent().getAccount() : null;
            if (studentAccount != null) {
                push(studentAccount, String.format(
                        "Đề cương đồ án của bạn đã được phân công Giảng viên nhận xét: %s.",
                        fullName(teacher.getAccount())));
                notificationMailSender.sendToStudent(studentAccount, COMMENTING_MAIL_TITLE, String.format("""
                        Đề cương đồ án tốt nghiệp của bạn đã được Bộ môn phân công Giảng viên nhận xét: %s.
                        Giảng viên nhận xét sẽ rà soát, góp ý đề cương trên hệ thống. Bạn vui lòng theo dõi nhận xét và chỉnh sửa đề cương (nếu có yêu cầu).""",
                        fullName(teacher.getAccount())));
            }
            teacherAccounts.putIfAbsent(teacher.getId(), teacher.getAccount());
            String studentInfo = studentAccount != null
                    ? String.format("%s (%s)", fullName(studentAccount), topic.getStudent().getStudentCode())
                    : "";
            studentsPerTeacher.computeIfAbsent(teacher.getId(), k -> new ArrayList<>()).add(studentInfo);
        }

        teacherAccounts.forEach((teacherId, account) -> {
            List<String> students = studentsPerTeacher.get(teacherId);
            push(account, String.format(
                    "Thầy/Cô được phân công nhận xét đề cương của %d sinh viên: %s.",
                    students.size(), String.join(", ", students)));
            StringBuilder list = new StringBuilder();
            for (int i = 0; i < students.size(); i++) {
                list.append(String.format("%d. %s%n", i + 1, students.get(i)));
            }
            notificationMailSender.sendToTeacher(account, COMMENTING_MAIL_TITLE, String.format("""
                    Bộ môn trân trọng thông báo Thầy/Cô được phân công nhận xét đề cương đồ án tốt nghiệp của %d sinh viên:
                    %s
                    Kính nhờ Thầy/Cô rà soát nội dung đề cương sinh viên đã nộp trên hệ thống, nhận xét (tên đề tài, chi tiết nhận xét) và hoàn thành việc rà soát đúng hạn để Bộ môn tổng hợp danh sách đề tài trình Trường ra quyết định công nhận.
                    Trân trọng cảm ơn Thầy/Cô.""", students.size(), list));
        });
    }

    private void push(Account recipient, String message) {
        String content = message.length() > NOTIFICATION_MAX_LENGTH
                ? message.substring(0, NOTIFICATION_MAX_LENGTH - 3) + "..."
                : message;
        try {
            notificationService.pushNotification(content, recipient);
        } catch (Exception e) {
            log.warn("Không gửi được thông báo phân công GVNX (accountId={}): {}", recipient.getId(), e.getMessage());
        }
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }

    /**
     * Job hệ thống (gọi từ scheduler, không có người đăng nhập nên không đặt @PreAuthorize):
     * thu hồi role COMMENTING_LECTURER khi mọi đề cương giảng viên nhận xét đều thuộc học kỳ đã kết thúc.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int revokeExpiredCommentingLecturerRoles() {
        List<Long> accountIds = thesisOutlineRepository.findAccountIdsToRevokeCommentingRole(LocalDate.now());
        for (Long accountId : accountIds) {
            accountRoleService.revokeRole(accountId, Role.COMMENTING_LECTURER);
        }
        return accountIds.size();
    }

    /**
     * Đếm số sinh viên đang được hướng dẫn (GVHD chính hoặc GV đồng hướng dẫn) của
     * từng giảng viên trong học kỳ.
     */
    private Map<Long, Long> countAdvisedStudentsPerLecturer(Long semesterId) {
        List<ThesisTopic> allSemesterTopics = thesisTopicRepository.findAllWithAllDetailsBySemesterId(semesterId);
        Map<Long, Long> advisedCountMap = new HashMap<>();
        if (allSemesterTopics != null) {
            for (ThesisTopic t : allSemesterTopics) {
                if (t.getStudent() != null) {
                    if (t.getLecturer() != null && t.getLecturer().getId() != null) {
                        advisedCountMap.merge(t.getLecturer().getId(), 1L, Long::sum);
                    }
                    if (t.getCoLecturer() != null && t.getCoLecturer().getId() != null) {
                        advisedCountMap.merge(t.getCoLecturer().getId(), 1L, Long::sum);
                    }
                }
            }
        }
        return advisedCountMap;
    }

    private MajorScope resolveCurrentScope() {
        try {
            MajorScope scope = majorScopeResolver.current();
            return scope != null ? scope : MajorScope.allMajors();
        } catch (Exception e) {
            return MajorScope.allMajors();
        }
    }

    /**
     * Kiểm tra xem giảng viên có thuộc ngành của Trưởng bộ môn phụ trách (hoặc
     * ngành của đề tài sinh viên) hay không.
     * Thứ tự ưu tiên:
     * 1. Khớp theo departmentId trong request (nếu có).
     * 2. Thuộc phạm vi ngành mà TBM đang phụ trách quản lý (MajorScope).
     * 3. Khớp với ngành của sinh viên/đề tài (đối với Admin hoặc kiểm tra theo ngữ
     * cảnh đề tài).
     */
    private boolean isLecturerInTbmMajor(Teacher teacher, ThesisTopic topic, MajorScope scope, String departmentId) {
        if (teacher == null || teacher.getMajor() == null || teacher.getMajor().getId() == null) {
            return false;
        }
        Long teacherMajorId = teacher.getMajor().getId();

        // 1. Nếu có departmentId từ request (lọc theo bộ môn)
        if (departmentId != null && !departmentId.isBlank() && !"all".equalsIgnoreCase(departmentId.trim())) {
            String dep = departmentId.trim();
            if (String.valueOf(teacherMajorId).equals(dep)) {
                return true;
            }
            if (teacher.getMajor().getPublicId() != null
                    && teacher.getMajor().getPublicId().toString().equalsIgnoreCase(dep)) {
                return true;
            }
            if (teacher.getMajor().getCode() != null && teacher.getMajor().getCode().equalsIgnoreCase(dep)) {
                return true;
            }
        }

        // 2. Nếu người dùng hiện tại là TBM (phạm vi ngành bị giới hạn bởi MajorScope)
        if (scope != null && !scope.all() && !scope.isEmpty()) {
            return scope.majorIds().contains(teacherMajorId);
        }

        // 3. Nếu là Admin hoặc scope mở rộng: ưu tiên giảng viên cùng ngành với sinh
        // viên / đề tài
        if (topic != null && topic.getStudent() != null && topic.getStudent().getMajor() != null) {
            return teacherMajorId.equals(topic.getStudent().getMajor().getId());
        }

        return false;
    }
}
