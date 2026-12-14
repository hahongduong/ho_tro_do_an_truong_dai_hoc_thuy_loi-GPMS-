package com.example.tlu_gpms_system.features.statistic.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.features.statistic.dto.response.*;
import com.example.tlu_gpms_system.features.statistic.repository.WorkloadStatisticRepository;
import com.example.tlu_gpms_system.features.statistic.service.WorkloadStatisticService;
import com.example.tlu_gpms_system.features.statistic.service.helper.WorkloadExcelWriter;
import com.example.tlu_gpms_system.features.statistic.service.helper.WorkloadTally;
import com.example.tlu_gpms_system.features.statistic.service.helper.WorkloadTeacherInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkloadStatisticServiceImpl implements WorkloadStatisticService {

    private static final String HEAD_ROLES = "hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')";
    private static final String TEACHER_ROLES =
            "hasAnyRole('SUPERVISOR', 'HEAD_OF_MAJOR', 'CHAIRPERSON', 'SECRETARY', 'COUNCIL_MEMBER', 'EXAMINER', 'COMMENTING_LECTURER')";

    // Đề tài đã hủy / bị đình chỉ không tính giờ hướng dẫn
    private static final List<TopicStatus> EXCLUDED_TOPIC_STATUSES =
            List.of(TopicStatus.CANCELLED, TopicStatus.DISQUALIFIED);
    // JPQL "IN :list" không nhận list rỗng: truyền id không tồn tại khi không cần lọc
    private static final List<Long> NO_IDS = List.of(-1L);
    private static final String ALL_MAJORS_SCOPE_NAME = "Tất cả ngành";
    private static final String FACULTY_SHEET_NAME = "Cả khoa";

    private final WorkloadStatisticRepository workloadStatisticRepository;
    private final SemesterService semesterService;
    private final MajorService majorService;
    private final MajorScopeResolver majorScopeResolver;
    private final AuthenticationService authenticationService;
    private final AccountQueryService accountQueryService;

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(HEAD_ROLES)
    public WorkloadStatisticResponse getWorkload(String semesterId, String majorId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Scope scope = resolveScope();
        Major selected = resolveSelectedMajor(scope, majorId);
        List<Major> viewMajors = selected != null ? List.of(selected) : scope.majors();
        Set<Long> viewMajorIds = idsOf(viewMajors);

        Map<Long, Map<Long, WorkloadTally>> data = collect(semester.getId(), false, viewMajorIds, null);
        Map<Long, WorkloadTeacherInfo> infos = loadTeacherInfos(data.keySet(), viewMajorIds);
        List<TeacherWorkloadResponse> rows = buildRows(infos, data, viewMajorIds);

        return WorkloadStatisticResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .semesterName(semester.getName())
                .scopeName(scope.name())
                .selectedMajorPublicId(selected != null ? selected.getPublicId() : null)
                .majors(scope.majors().stream()
                        .map(m -> new MajorResponse(m.getPublicId(), m.getCode(), m.getName()))
                        .toList())
                .coefficients(WorkloadTally.coefficients())
                .teachers(rows)
                .total(sumOf(data, viewMajorIds).toResponse())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(HEAD_ROLES)
    public byte[] exportWorkload(String semesterId, String majorId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Scope scope = resolveScope();
        Major selected = resolveSelectedMajor(scope, majorId);
        List<Major> viewMajors = selected != null ? List.of(selected) : scope.majors();
        Set<Long> viewMajorIds = idsOf(viewMajors);

        // Query một lần cho mọi ngành, mỗi sheet lọc lại trong bộ nhớ
        Map<Long, Map<Long, WorkloadTally>> data = collect(semester.getId(), false, viewMajorIds, null);
        Map<Long, WorkloadTeacherInfo> infos = loadTeacherInfos(data.keySet(), viewMajorIds);

        List<WorkloadExcelWriter.SheetData> sheets = new ArrayList<>();
        if (selected == null) {
            sheets.add(new WorkloadExcelWriter.SheetData(
                    FACULTY_SHEET_NAME,
                    "THỐNG KÊ GIỜ ĐỒ ÁN - " + scope.name().toUpperCase() + " - " + semester.getName(),
                    buildRows(infos, data, viewMajorIds)));
        }
        for (Major major : viewMajors) {
            // Sheet và tiêu đề hiển thị tên ngành (không dùng mã ngành)
            String label = major.getName() != null && !major.getName().isBlank() ? major.getName() : majorLabel(major);
            sheets.add(new WorkloadExcelWriter.SheetData(
                    label,
                    "THỐNG KÊ GIỜ ĐỒ ÁN - NGÀNH " + label.toUpperCase() + " - " + semester.getName(),
                    buildRows(infos, data, Set.of(major.getId()))));
        }
        return WorkloadExcelWriter.write(sheets);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(TEACHER_ROLES)
    public MyWorkloadResponse getMyWorkload(String semesterId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Account account = authenticationService.getAccountInfo();
        Teacher me = accountQueryService.findTeacherByAccountId(account.getId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));

        Map<Long, WorkloadTally> byMajorId = collect(semester.getId(), true, NO_IDS, me.getId())
                .getOrDefault(me.getId(), Map.of());

        WorkloadTally total = new WorkloadTally();
        byMajorId.values().forEach(total::addAll);

        Map<Long, Major> majorById = majorService.getAllMajorEntities().stream()
                .collect(Collectors.toMap(Major::getId, Function.identity()));
        List<MajorWorkloadResponse> byMajor = byMajorId.entrySet().stream()
                .filter(e -> !e.getValue().isEmpty())
                .map(e -> {
                    Major major = majorById.get(e.getKey());
                    return MajorWorkloadResponse.builder()
                            .majorPublicId(major != null ? major.getPublicId() : null)
                            .majorCode(major != null ? major.getCode() : null)
                            .majorName(major != null ? major.getName() : null)
                            .workload(e.getValue().toResponse())
                            .build();
                })
                .sorted(Comparator.comparing(m -> Objects.toString(m.getMajorCode(), Objects.toString(m.getMajorName(), ""))))
                .toList();

        Major myMajor = me.getMajor();
        TeacherWorkloadResponse teacher = TeacherWorkloadResponse.builder()
                .teacherPublicId(me.getPublicId())
                .email(me.getAccount().getEmail())
                .fullName((me.getAccount().getFirstName() + " " + me.getAccount().getLastName()).trim())
                .departmentCode(myMajor != null ? myMajor.getCode() : null)
                .departmentName(myMajor != null ? myMajor.getName() : me.getOrganization())
                .workload(total.toResponse())
                .build();

        return MyWorkloadResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .semesterName(semester.getName())
                .coefficients(WorkloadTally.coefficients())
                .teacher(teacher)
                .byMajor(byMajor)
                .build();
    }

    // ================================= PHẠM VI =================================

    /** Phạm vi xem: các ngành và tên hiển thị */
    private record Scope(String name, List<Major> majors) {
    }

    /**
     * Admin: mọi ngành. Trưởng bộ môn: mọi ngành cùng khoa với ngành mình phụ trách ("cả khoa").
     */
    private Scope resolveScope() {
        MajorScope majorScope = majorScopeResolver.current();
        List<Major> allMajors = majorService.getAllMajorEntities().stream()
                .sorted(Comparator.comparing(WorkloadStatisticServiceImpl::majorLabel, vietnameseCollator()))
                .toList();
        if (majorScope.all()) {
            return new Scope(ALL_MAJORS_SCOPE_NAME, allMajors);
        }
        if (majorScope.isEmpty()) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }

        List<Major> managed = allMajors.stream().filter(majorScope::allows).toList();
        Set<Long> facultyIds = managed.stream()
                .filter(m -> m.getFaculty() != null)
                .map(m -> m.getFaculty().getId())
                .collect(Collectors.toSet());
        List<Major> majors = allMajors.stream()
                .filter(m -> majorScope.allows(m)
                        || (m.getFaculty() != null && facultyIds.contains(m.getFaculty().getId())))
                .toList();
        String name = managed.stream()
                .map(Major::getFaculty)
                .filter(Objects::nonNull)
                .map(f -> f.getName())
                .findFirst()
                .orElse(majorLabel(managed.get(0)));
        return new Scope(name, majors);
    }

    private Major resolveSelectedMajor(Scope scope, String majorId) {
        if (majorId == null || majorId.isBlank() || "all".equalsIgnoreCase(majorId)) {
            return null;
        }
        Major major = majorService.getMajorEntity(majorId);
        boolean inScope = scope.majors().stream().anyMatch(m -> m.getId().equals(major.getId()));
        if (!inScope) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
        return major;
    }

    // ================================= GOM SỐ LIỆU =================================

    /**
     * Đọc 4 nhóm số liệu, trả về map teacherId -> (id ngành sinh viên -> bộ đếm)
     */
    private Map<Long, Map<Long, WorkloadTally>> collect(Long semesterId, boolean allMajors,
                                                       Collection<Long> majorIds, Long teacherId) {
        Collection<Long> ids = majorIds == null || majorIds.isEmpty() ? NO_IDS : majorIds;
        Map<Long, Map<Long, WorkloadTally>> result = new HashMap<>();

        for (Object[] row : workloadStatisticRepository.countSupervisedTopics(
                semesterId, EXCLUDED_TOPIC_STATUSES, allMajors, ids, teacherId)) {
            tally(result, row).addSupervised(count(row[2]));
        }
        for (Object[] row : workloadStatisticRepository.countCoSupervisedTopics(
                semesterId, EXCLUDED_TOPIC_STATUSES, allMajors, ids, teacherId)) {
            tally(result, row).addSupervised(count(row[2]));
        }
        for (Object[] row : workloadStatisticRepository.countCouncilStudents(
                semesterId, CouncilStatus.CANCELLED, DefenseStatus.FAILED_REVIEW, allMajors, ids, teacherId)) {
            WorkloadTally t = tally(result, row);
            long n = count(row[3]);
            CouncilMemberRole role = (CouncilMemberRole) row[2];
            if (role == CouncilMemberRole.CHAIRPERSON) {
                t.addChairperson(n);
            } else if (role == CouncilMemberRole.SECRETARY) {
                t.addSecretary(n);
            } else {
                t.addCouncilMember(n);
            }
        }
        for (Object[] row : workloadStatisticRepository.countExaminerReviews(
                semesterId, CouncilStatus.CANCELLED, allMajors, ids, teacherId)) {
            int order = row[2] != null ? ((Number) row[2]).intValue() : 1;
            tally(result, row).addExaminer(order, count(row[3]));
        }
        return result;
    }

    private static WorkloadTally tally(Map<Long, Map<Long, WorkloadTally>> result, Object[] row) {
        return result.computeIfAbsent((Long) row[0], k -> new HashMap<>())
                .computeIfAbsent((Long) row[1], k -> new WorkloadTally());
    }

    private static long count(Object value) {
        return value != null ? ((Number) value).longValue() : 0L;
    }

    private Map<Long, WorkloadTeacherInfo> loadTeacherInfos(Set<Long> teacherIds, Set<Long> majorIds) {
        Collection<Long> tIds = teacherIds.isEmpty() ? NO_IDS : teacherIds;
        Collection<Long> mIds = majorIds.isEmpty() ? NO_IDS : majorIds;
        Map<Long, WorkloadTeacherInfo> infos = new HashMap<>();
        for (Object[] row : workloadStatisticRepository.findTeacherInfos(tIds, mIds)) {
            WorkloadTeacherInfo info = WorkloadTeacherInfo.fromRow(row);
            infos.put(info.id(), info);
        }
        return infos;
    }

    /**
     * Dòng của bảng cho các ngành sinh viên majorIds: giáo viên có số liệu với các ngành đó,
     * cộng giáo viên thuộc các ngành đó (hiện số 0). Sắp theo bộ môn rồi họ tên.
     */
    private static List<TeacherWorkloadResponse> buildRows(Map<Long, WorkloadTeacherInfo> infos,
                                                           Map<Long, Map<Long, WorkloadTally>> data,
                                                           Set<Long> majorIds) {
        Collator collator = vietnameseCollator();
        List<TeacherWorkloadResponse> rows = new ArrayList<>();
        for (WorkloadTeacherInfo info : infos.values()) {
            WorkloadTally tally = new WorkloadTally();
            data.getOrDefault(info.id(), Map.of()).forEach((majorId, t) -> {
                if (majorIds.contains(majorId)) {
                    tally.addAll(t);
                }
            });
            boolean belongs = info.majorId() != null && majorIds.contains(info.majorId());
            if (tally.isEmpty() && !belongs) {
                continue;
            }
            rows.add(TeacherWorkloadResponse.builder()
                    .teacherPublicId(info.publicId())
                    .email(info.email())
                    .fullName(info.fullName())
                    .departmentCode(info.majorCode())
                    .departmentName(info.majorId() != null ? info.majorName() : info.organization())
                    .workload(tally.toResponse())
                    .build());
        }
        rows.sort(Comparator
                .comparing((TeacherWorkloadResponse r) -> Objects.toString(
                        r.getDepartmentCode(), Objects.toString(r.getDepartmentName(), "")), collator)
                .thenComparing(r -> lastWordFirst(r.getFullName()), collator));
        return rows;
    }

    private static WorkloadTally sumOf(Map<Long, Map<Long, WorkloadTally>> data, Set<Long> majorIds) {
        WorkloadTally total = new WorkloadTally();
        data.values().forEach(byMajor -> byMajor.forEach((majorId, t) -> {
            if (majorIds.contains(majorId)) {
                total.addAll(t);
            }
        }));
        return total;
    }

    // ================================= TIỆN ÍCH =================================

    private static Set<Long> idsOf(List<Major> majors) {
        return majors.stream().map(Major::getId).collect(Collectors.toSet());
    }

    private static String majorLabel(Major major) {
        return major.getCode() != null && !major.getCode().isBlank() ? major.getCode() : major.getName();
    }

    // Sắp tên tiếng Việt theo Tên trước rồi đến Họ đệm
    private static String lastWordFirst(String fullName) {
        if (fullName == null) {
            return "";
        }
        int idx = fullName.lastIndexOf(' ');
        return idx < 0 ? fullName : fullName.substring(idx + 1) + " " + fullName.substring(0, idx);
    }

    private static Collator vietnameseCollator() {
        Collator collator = Collator.getInstance(new Locale("vi", "VN"));
        collator.setStrength(Collator.SECONDARY);
        return collator;
    }
}
