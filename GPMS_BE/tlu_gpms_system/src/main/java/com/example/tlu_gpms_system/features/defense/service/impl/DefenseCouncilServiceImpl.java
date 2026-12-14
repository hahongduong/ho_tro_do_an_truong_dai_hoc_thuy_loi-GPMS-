package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.features.defense.dto.request.TransferAssignmentsRequest;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleGuardService;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import org.springframework.transaction.annotation.Isolation;
import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateDefenseDateRequest;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DefenseCouncilServiceImpl implements DefenseCouncilService {

    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository sessionRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;
    private final AccountQueryService accountQueryService;
    private final AccountRoleService accountRoleService;
    private final ThesisTopicService thesisTopicService;
    private final SemesterService semesterService;
    private final MajorService majorService;
    private final MajorScopeResolver majorScopeResolver;
    private final AuthenticationService authenticationService;
    private final DefenseCouncilMapping defenseCouncilMapping;
    private final DeadlineCheckService deadlineCheckService;
    private final DefenseLockService defenseLockService;
    private final DefenseScheduleGuardService scheduleGuardService;
    private final NotificationMailSender notificationMailSender;

    // Số thành viên chuẩn của một Hội đồng (1 Chủ tịch + 1 Thư ký + 3 Ủy viên)
    private static final int COUNCIL_SIZE = 5;

    /**
     * 1. Lấy toàn bộ dữ liệu tổng quan cho Quản lý Hội đồng bảo vệ
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(readOnly = true)
    public CouncilOverviewResponse getCouncilOverview(String semesterId, String majorId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        // API chỉ đọc: tên & mã Hội đồng đã được sinh đúng định dạng khi tạo (batchCreateCouncils), không chuẩn hóa lại ở đây
        List<DefenseCouncil> councils = councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(semester.getId(), major.getId());

        List<Long> councilIds = councils.stream().map(DefenseCouncil::getId).toList();
        Map<Long, List<DefenseCouncilMember>> membersByCouncil = new HashMap<>();
        Map<Long, Integer> studentCountByCouncil = new HashMap<>();

        if (!councilIds.isEmpty()) {
            List<DefenseCouncilMember> allMembers = memberRepository.findAllByCouncilIdInWithTeacherDetails(councilIds);
            for (DefenseCouncilMember member : allMembers) {
                membersByCouncil.computeIfAbsent(member.getCouncil().getId(), k -> new ArrayList<>()).add(member);
            }

            List<DefenseAssignment> allAssignments = assignmentRepository.findAllByCouncilIdIn(councilIds);
            for (DefenseAssignment assignment : allAssignments) {
                Long cId = assignment.getCouncil().getId();
                studentCountByCouncil.put(cId, studentCountByCouncil.getOrDefault(cId, 0) + 1);
            }
        }

        List<DefenseCouncilResponse> councilResponses = councils.stream().map(c -> {
            List<DefenseCouncilMember> members = membersByCouncil.getOrDefault(c.getId(), Collections.emptyList());
            int studentCount = studentCountByCouncil.getOrDefault(c.getId(), 0);
            return defenseCouncilMapping.toResponse(c, members, studentCount);
        }).toList();

        long incompleteCouncilCount = councils.stream()
                .filter(c -> membersByCouncil.getOrDefault(c.getId(), Collections.emptyList()).size() < 5
                        || c.getStatus() != CouncilStatus.PUBLISHED)
                .count();

        long waitingStudentCount = thesisTopicService.countWaitingTopicsForDefense(semester.getId(), major.getId());

        return defenseCouncilMapping.toOverviewResponse(councilResponses, incompleteCouncilCount, waitingStudentCount);
    }

    /**
     * 2. BƯỚC 11 - PHA 1: Tạo hàng loạt hội đồng & sinh mã tự động (VD: KTPM202601, KTPM202602...)
     * quantity = tổng số hội đồng sau khi tạo (đã có 2, nhập 5 → tạo thêm 3); quantity <= số đã có → báo lỗi
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class)
    public List<DefenseCouncilResponse> batchCreateCouncils(BatchCreateCouncilRequest req) {
        // Thời gian kết thúc phải sau hẳn thời gian bắt đầu (bằng nhau cũng không hợp lệ)
        if (!req.defenseEndTime().isAfter(req.defenseStartTime())) {
            throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
        }

        Semester semester = semesterService.resolveSemesterEntity(req.getSemesterIdStr());
        Major major = resolveMajor(req.getMajorIdStr());

        majorScopeResolver.requireAllows(major);

        // Mốc THANH_LAP_HOI_DONG phải đã thiết lập và đang mở (chưa thiết lập / chưa tới ngày / đã đóng đều bị chặn)
        deadlineCheckService.checkThanhLapHoiDong(semester);

        // quantity là TỔNG số hội đồng mong muốn của ngành trong học kỳ: chỉ tạo thêm phần còn thiếu
        int existingCount = councilRepository.countBySemesterIdAndMajorId(semester.getId(), major.getId());
        if (req.quantity() <= existingCount) {
            throw new AppException(ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING,
                    "Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ (" + existingCount + ")");
        }
        int toCreate = req.quantity() - existingCount;
        // Khung bảo vệ của Hội đồng phải nằm trong mốc TO_CHUC_HOI_DONG_BAO_VE
        requireWithinDefenseDeadline(semester, req.defenseStartTime(), req.defenseEndTime());

        Account creator = authenticationService.getAccountInfo();
        List<DefenseCouncil> createdCouncils = new ArrayList<>();

        String cleanCode = cleanMajorCode(major);
        String year = extractYear(semester);

        int generatedIndex = existingCount;
        for (int i = 1; i <= toCreate; i++) {
            generatedIndex++;
            String suffix = String.format("%02d", generatedIndex);
            String code = cleanCode + year + suffix;

            while (councilRepository.existsBySemesterIdAndCode(semester.getId(), code)) {
                generatedIndex++;
                suffix = String.format("%02d", generatedIndex);
                code = cleanCode + year + suffix;
            }

            // Tên: HD + ngành + số (VD: HD KTPM 01, HD KTPM 02)
            String name = "HD " + cleanCode + " " + suffix;

            DefenseCouncil council = DefenseCouncil.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .semester(semester)
                    .major(major)
                    .code(code)
                    .name(name)
                    .defenseStartTime(req.defenseStartTime())
                    .defenseEndTime(req.defenseEndTime())
                    .status(CouncilStatus.DRAFT)
                    .createdBy(creator)
                    .build();

            createdCouncils.add(councilRepository.save(council));
        }

        return createdCouncils.stream()
                .map(c -> defenseCouncilMapping.toResponse(c, Collections.emptyList(), 0))
                .toList();
    }

    /**
     * 3. Tab 1: Cập nhật phòng hoặc ngày giờ bảo vệ trực tiếp trên bảng
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public DefenseCouncilResponse updateCouncil(UUID councilPublicId, UpdateCouncilRequest req) {
        defenseLockService.lockSemesterForCouncilUpdate(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        if (council.getStatus() == CouncilStatus.COMPLETED || council.getStatus() == CouncilStatus.CANCELLED) {
            throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        }
        // Mốc THANH_LAP_HOI_DONG đã đóng (hoặc chưa mở) thì không được chỉnh sửa
        deadlineCheckService.checkThanhLapHoiDong(council.getSemester());

        LocalDateTime newStart = req.defenseStartTime() != null ? req.defenseStartTime() : council.getDefenseStartTime();
        LocalDateTime newEnd = req.defenseEndTime() != null ? req.defenseEndTime() : council.getDefenseEndTime();

        if (newStart != null && newEnd != null && !newEnd.isAfter(newStart)) {
            throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
        }

        LocalDateTime oldStart = council.getDefenseStartTime();
        boolean timeChanged = !Objects.equals(newStart, oldStart) || !Objects.equals(newEnd, council.getDefenseEndTime());
        // Chỉ đổi phòng thì không kiểm tra lại mốc; đổi ngày giờ thì khung mới phải nằm trong mốc tổ chức bảo vệ
        if (timeChanged) {
            requireWithinDefenseDeadline(council.getSemester(), newStart, newEnd);
        }
        String oldLocation = council.getLocation();

        if (req.defenseStartTime() != null) {
            council.setDefenseStartTime(req.defenseStartTime());
        }
        if (req.defenseEndTime() != null) {
            council.setDefenseEndTime(req.defenseEndTime());
        }
        if (req.location() != null) {
            council.setLocation(req.location().trim());
        }

        council = councilRepository.save(council);
        // Đổi phòng Hội đồng: mọi sinh viên chưa bảo vệ xong (kể cả ca đã xếp) dùng phòng mới
        if (!Objects.equals(oldLocation, council.getLocation())) {
            scheduleGuardService.applyCouncilRoom(council);
        }
        if (timeChanged) {
            scheduleGuardService.moveSchedules(List.of(new DefenseScheduleGuardService.CouncilTimeChange(council, oldStart)));
        }
        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        int studentCount = assignmentRepository.countByCouncilId(council.getId());

        return defenseCouncilMapping.toResponse(council, members, studentCount);
    }

    /**
     * 4. Tab 2: Lấy danh sách giảng viên ứng viên (Hỗ trợ lọc Trong BM / Ngoài BM / Ngoài trường & Tìm kiếm)
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(readOnly = true)
    public List<TeacherCandidateResponse> getCandidateTeachers(
            String semesterId,
            String majorId,
            String scope,
            boolean assignedOnly,
            String keyword) {

        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        // Map teacherId -> list councilCodes in this semester
        List<DefenseCouncilMember> semesterMembers = memberRepository.findAllByCouncilSemesterId(semester.getId());
        Map<Long, List<String>> teacherAssignedCouncilsMap = new HashMap<>();
        for (DefenseCouncilMember member : semesterMembers) {
            teacherAssignedCouncilsMap
                    .computeIfAbsent(member.getTeacher().getId(), k -> new ArrayList<>())
                    .add(member.getCouncil().getCode());
        }

        List<Teacher> teachers = accountQueryService.findAllTeachersWithDetails();

        String normalizedKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;
        String filterScope = (scope != null && !scope.isBlank()) ? scope.trim().toUpperCase() : "ALL";

        return teachers.stream()
                .filter(teacher -> {
                    Account acc = teacher.getAccount();
                    boolean isInternal = teacher.getOrganization() != null
                            && (teacher.getOrganization().equals(TeacherOrganization.TLU_NAME)
                            || (acc != null && acc.getEmail() != null && acc.getEmail().endsWith("@tlu.edu.vn")));

                    boolean inMajor = isInternal && teacher.getMajor() != null && teacher.getMajor().getId().equals(major.getId());
                    boolean outMajor = isInternal && !inMajor;
                    boolean isExternal = !isInternal;

                    // Scope filter
                    if ("IN_MAJOR".equals(filterScope) && !inMajor) return false;
                    if ("OUT_MAJOR".equals(filterScope) && !outMajor) return false;
                    if ("EXTERNAL".equals(filterScope) && !isExternal) return false;

                    // Assigned filter
                    boolean isAssigned = teacherAssignedCouncilsMap.containsKey(teacher.getId());
                    if (assignedOnly && !isAssigned) return false;

                    // Keyword filter
                    if (normalizedKeyword != null) {
                        String teacherCode = teacher.getTeacherCode() != null ? teacher.getTeacherCode().toLowerCase() : "";
                        String fullName = acc != null ? (acc.getFirstName() + " " + acc.getLastName()).toLowerCase() : "";
                        String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
                        String phone = acc != null && acc.getPhone() != null ? acc.getPhone().toLowerCase() : "";
                        String organization = teacher.getOrganization() != null ? teacher.getOrganization().toLowerCase() : "";
                        String title = teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation().toLowerCase() : "";

                        return teacherCode.contains(normalizedKeyword)
                                || fullName.contains(normalizedKeyword)
                                || email.contains(normalizedKeyword)
                                || phone.contains(normalizedKeyword)
                                || organization.contains(normalizedKeyword)
                                || title.contains(normalizedKeyword);
                    }

                    return true;
                })
                .map(teacher -> {
                    Account acc = teacher.getAccount();
                    boolean isInternal = teacher.getOrganization() != null
                            && (teacher.getOrganization().equals(TeacherOrganization.TLU_NAME)
                            || (acc != null && acc.getEmail() != null && acc.getEmail().endsWith("@tlu.edu.vn")));

                    boolean inMajor = isInternal && teacher.getMajor() != null && teacher.getMajor().getId().equals(major.getId());
                    String teacherScope = inMajor ? "IN_MAJOR" : (isInternal ? "OUT_MAJOR" : "EXTERNAL");

                    boolean isAssigned = teacherAssignedCouncilsMap.containsKey(teacher.getId());
                    List<String> assignedCodes = teacherAssignedCouncilsMap.getOrDefault(teacher.getId(), Collections.emptyList());

                    return defenseCouncilMapping.toTeacherCandidateResponse(teacher, teacherScope, isAssigned, assignedCodes);
                })
                .sorted(Comparator.comparing(TeacherCandidateResponse::fullName))
                .toList();
    }

    /**
     * 5. Tab 2: Lưu phân công thành viên hội đồng (Chủ tịch, Thư ký, Ủy viên)
     * Ràng buộc:
     * - Tối đa 1 Chủ tịch (CHAIRPERSON), 1 Thư ký (SECRETARY), 3 Ủy viên (COUNCIL_MEMBER)
     * - Không trùng giảng viên trong cùng hội đồng
     * - Nếu Account của giảng viên đang status = false -> tự động kích hoạt (status = true)
     * - Hội đồng PUBLISHED: chỉ thay thế, giữ đủ 5 người; chặn gỡ người đã làm GVPB / đã có phiếu COUNCIL
     * - Đủ 5/5 thành viên (1 CT + 1 TK + 3 UV) -> chuyển trạng thái Hội đồng sang PUBLISHED
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public DefenseCouncilResponse assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest req) {
        defenseLockService.lockCouncilWithAssignments(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        if (council.getStatus() == CouncilStatus.COMPLETED || council.getStatus() == CouncilStatus.CANCELLED) {
            throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        }
        deadlineCheckService.checkThanhLapHoiDong(council.getSemester());

        long chairCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.CHAIRPERSON).count();
        long secCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.SECRETARY).count();
        long memberCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.COUNCIL_MEMBER).count();

        if (chairCount > 1) throw new AppException(ErrorCode.COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED);
        if (secCount > 1) throw new AppException(ErrorCode.COUNCIL_SECRETARY_LIMIT_EXCEEDED);
        if (memberCount > 3) throw new AppException(ErrorCode.COUNCIL_MEMBER_LIMIT_EXCEEDED);

        Set<Long> uniqueTeacherIds = req.members().stream()
                .map(AssignCouncilMembersRequest.MemberSlotDto::teacherId)
                .collect(Collectors.toSet());
        if (uniqueTeacherIds.size() != req.members().size()) {
            throw new AppException(ErrorCode.COUNCIL_DUPLICATE_TEACHER);
        }

        // Hội đồng đã công bố: chỉ được thay thế thành viên, phải giữ đủ 1 CT + 1 TK + 3 UV
        if (council.getStatus() == CouncilStatus.PUBLISHED
                && (req.members().size() != 5 || chairCount != 1 || secCount != 1 || memberCount != 3)) {
            throw new AppException(ErrorCode.COUNCIL_PUBLISHED_REQUIRES_FULL_MEMBERS);
        }

        // So sánh danh sách hiện tại và danh sách mới theo teacherId: giữ / thêm / gỡ
        // (không xóa hết rồi tạo lại để không phá khóa ngoại từ examiner_assignment)
        Map<Long, DefenseCouncilMember> existingByTeacherId = memberRepository
                .findAllByCouncilIdWithTeacherDetails(council.getId()).stream()
                .collect(Collectors.toMap(m -> m.getTeacher().getId(), m -> m));

        List<DefenseCouncilMember> removedMembers = existingByTeacherId.values().stream()
                .filter(m -> !uniqueTeacherIds.contains(m.getTeacher().getId()))
                .toList();

        // Chặn gỡ thành viên đã làm GVPB hoặc đã có phiếu chấm COUNCIL trong Hội đồng này
        for (DefenseCouncilMember removed : removedMembers) {
            if (examinerAssignmentRepository.existsByCouncilMemberId(removed.getId())
                    || memberRepository.existsCouncilSheetByTeacherInCouncil(council.getId(), removed.getTeacher().getId())) {
                throw new AppException(ErrorCode.COUNCIL_MEMBER_CANNOT_BE_REPLACED);
            }
        }

        // Giảng viên ngoài trường phải ít hơn 1/2 tổng số thành viên chuẩn của Hội đồng (5 người -> tối đa 2).
        // Người đã ở trong Hội đồng dùng lại dữ liệu vừa nạp, chỉ tra thêm người mới
        long externalCount = req.members().stream()
                .map(slot -> existingByTeacherId.containsKey(slot.teacherId())
                        ? existingByTeacherId.get(slot.teacherId()).getTeacher()
                        : accountQueryService.findTeacherById(slot.teacherId())
                                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND)))
                .filter(t -> !isInternalTeacher(t))
                .count();
        if (externalCount * 2 >= COUNCIL_SIZE) {
            throw new AppException(ErrorCode.COUNCIL_EXTERNAL_MEMBER_LIMIT_EXCEEDED);
        }

        if (!removedMembers.isEmpty()) {
            memberRepository.deleteAll(removedMembers);
            memberRepository.flush();
        }

        LocalDateTime now = LocalDateTime.now();
        List<DefenseCouncilMember> newMembers = new ArrayList<>();

        for (AssignCouncilMembersRequest.MemberSlotDto slot : req.members()) {
            DefenseCouncilMember existing = existingByTeacherId.get(slot.teacherId());
            if (existing != null) {
                // Thành viên giữ nguyên: chỉ cập nhật vai trò nếu thay đổi
                if (existing.getRole() != slot.role()) {
                    existing.setRole(slot.role());
                    existing = memberRepository.save(existing);
                    mailCouncilMember(council, existing.getTeacher().getAccount(), slot.role());
                }
                newMembers.add(existing);
                continue;
            }

            Teacher teacher = accountQueryService.findTeacherById(slot.teacherId())
                    .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));

            Account teacherAccount = teacher.getAccount();
            // Tài khoản giảng viên đang status = false -> kích hoạt qua Service của feature account
            if (teacherAccount != null && !Boolean.TRUE.equals(teacherAccount.getStatus())) {
                accountRoleService.activateAccount(teacherAccount.getId());
            }

            DefenseCouncilMember member = DefenseCouncilMember.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .council(council)
                    .teacher(teacher)
                    .role(slot.role())
                    .assignedAt(now)
                    .build();
            newMembers.add(memberRepository.save(member));
            mailCouncilMember(council, teacherAccount, slot.role());
        }

        if (newMembers.size() == 5 && chairCount == 1 && secCount == 1) {
            council.setStatus(CouncilStatus.PUBLISHED);
            if (council.getPublishedAt() == null) {
                council.setPublishedAt(now);
            }
        } else {
            council.setStatus(CouncilStatus.DRAFT);
        }
        council = councilRepository.save(council);

        int studentCount = assignmentRepository.countByCouncilId(council.getId());
        return defenseCouncilMapping.toResponse(council, newMembers, studentCount);
    }

    /**
     * 6. Tab 3: Lấy danh sách sinh viên đủ điều kiện (không đình chỉ/hủy). Chưa gán: đúng STAGE_4_REPORT_APPROVED; Đã gán: từ STAGE_4 trở lên
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(readOnly = true)
    public Page<EligibleStudentTopicResponse> getEligibleStudents(
            String semesterId,
            String majorId,
            boolean assigned,
            Pageable pageable) {

        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        Page<ThesisTopic> topics = thesisTopicService.getEligibleTopicsForDefense(
                semester.getId(), major.getId(), assigned, pageable);

        return topics.map(topic -> {
            Optional<DefenseAssignment> assignmentOpt = assignmentRepository.findByThesisTopicId(topic.getId());
            return defenseCouncilMapping.toEligibleStudentTopicResponse(topic, assignmentOpt.orElse(null));
        });
    }

    /**
     * 7. Tab 3: Gán danh sách đề tài sinh viên vào hội đồng
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public DefenseCouncilResponse assignStudentsToCouncil(
            UUID councilPublicId,
            AssignStudentsRequest req) {
        defenseLockService.lockCouncil(councilPublicId);

        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        // Chỉ được gán sinh viên vào Hội đồng đang DRAFT hoặc PUBLISHED
        if (council.getStatus() != CouncilStatus.DRAFT && council.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_ACCEPTING_STUDENTS);
        }
        // Gán / gỡ / chuyển sinh viên cũng thuộc việc thành lập Hội đồng: phải còn trong mốc
        deadlineCheckService.checkThanhLapHoiDong(council.getSemester());

        Account currentAccount = authenticationService.getAccountInfo();
        LocalDateTime now = LocalDateTime.now();

        for (UUID topicPublicId : req.thesisTopicPublicIds()) {
            ThesisTopic topic = thesisTopicService.getTopicByPublicId(topicPublicId)
                    .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));

            // Check 1-3: đúng ngành & học kỳ, đã duyệt báo cáo, không bị đình chỉ
            requireAssignable(topic, council);

            // Check 4: Đề tài chưa được gán vào hội đồng nào (quan hệ 1-1)
            if (assignmentRepository.existsByThesisTopicId(topic.getId())) {
                throw new AppException(ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL);
            }

            DefenseAssignment assignment = DefenseAssignment.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .council(council)
                    .thesisTopic(topic)
                    .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL)
                    .room(council.getLocation())
                    .assignedBy(currentAccount)
                    .assignedAt(now)
                    .build();

            assignmentRepository.save(assignment);
            mailCouncilStudent(council, topic);
        }

        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        int studentCount = assignmentRepository.countByCouncilId(council.getId());
        return defenseCouncilMapping.toResponse(council, members, studentCount);
    }

    /**
     * 8. Tab 3: Gỡ sinh viên khỏi hội đồng
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId) {
        defenseLockService.lockCouncilWithAssignments(councilPublicId);
        DefenseAssignment assignment = assignmentRepository.findByPublicIdAndCouncilPublicId(assignmentPublicId, councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));

        majorScopeResolver.requireAllows(assignment.getCouncil().getMajor());
        deadlineCheckService.checkThanhLapHoiDong(assignment.getCouncil().getSemester());

        requireRemovable(assignment);

        assignmentRepository.delete(assignment);
    }

    // Chỉ gỡ / chuyển được sinh viên mới gán: chưa phân công GVPB, chưa phát sinh phiếu chấm EXAMINER
    private void requireRemovable(DefenseAssignment assignment) {
        if (assignment.getDefenseStatus() != DefenseStatus.ASSIGNED_TO_COUNCIL) {
            throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        }
        if (examinerAssignmentRepository.existsByDefenseAssignmentId(assignment.getId())
                || assignmentRepository.existsExaminerSheetByTopicId(assignment.getThesisTopic().getId())) {
            throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        }
    }

    /**
     * 8b. Tab 3: Chuyển sinh viên sang Hội đồng khác trong 1 transaction (1 sinh viên lỗi thì không chuyển ai).
     * Điều kiện = điều kiện gỡ khỏi Hội đồng cũ + điều kiện gán vào Hội đồng mới.
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public DefenseCouncilResponse transferAssignments(UUID targetCouncilPublicId, TransferAssignmentsRequest req) {
        List<UUID> assignmentPublicIds = req.assignmentPublicIds().stream().distinct().toList();
        Set<Long> lockedCouncilIds = defenseLockService.lockForTransfer(targetCouncilPublicId, assignmentPublicIds);

        DefenseCouncil target = councilRepository.findByPublicId(targetCouncilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));
        majorScopeResolver.requireAllows(target.getMajor());
        if (target.getStatus() != CouncilStatus.DRAFT && target.getStatus() != CouncilStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COUNCIL_NOT_ACCEPTING_STUDENTS);
        }
        deadlineCheckService.checkThanhLapHoiDong(target.getSemester());

        Account currentAccount = authenticationService.getAccountInfo();
        LocalDateTime now = LocalDateTime.now();
        for (UUID publicId : assignmentPublicIds) {
            DefenseAssignment assignment = assignmentRepository.findByPublicId(publicId)
                    .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));
            DefenseCouncil source = assignment.getCouncil();
            majorScopeResolver.requireAllows(source.getMajor());
            if (source.getId().equals(target.getId())) {
                throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID,
                        "Sinh viên đã thuộc Hội đồng " + target.getCode());
            }
            if (!lockedCouncilIds.contains(source.getId())) {
                throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID,
                        "Sinh viên vừa được người khác chuyển Hội đồng, vui lòng tải lại danh sách");
            }
            requireRemovable(assignment);
            requireAssignable(assignment.getThesisTopic(), target);

            assignment.setCouncil(target);
            assignment.setRoom(target.getLocation());
            assignment.setAssignedBy(currentAccount);
            assignment.setAssignedAt(now);
            assignmentRepository.save(assignment);
            mailCouncilStudent(target, assignment.getThesisTopic());
        }

        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(target.getId());
        int studentCount = assignmentRepository.countByCouncilId(target.getId());
        return defenseCouncilMapping.toResponse(target, members, studentCount);
    }

    // Email gửi giảng viên khi được thêm vào Hội đồng / đổi vai trò (theo mẫu email thành lập Hội đồng của Bộ môn)
    private void mailCouncilMember(DefenseCouncil council, Account teacherAccount, CouncilMemberRole role) {
        if (teacherAccount == null) {
            return;
        }
        notificationMailSender.sendToTeacher(teacherAccount,
                "[GPMS] Tham gia Hội đồng chấm ĐATN " + council.getCode(),
                String.format("""
                        Bộ môn trân trọng cảm ơn Thầy/Cô đã nhận lời tham gia Hội đồng chấm đồ án tốt nghiệp %s.
                        Thầy/Cô tham gia Hội đồng %s với vai trò: %s.
                        - Thời gian bảo vệ dự kiến: %s
                        - Địa điểm: %s
                        Các thông báo tiếp theo (phân công phản biện, lịch bảo vệ) sẽ do Chủ tịch và Thư ký Hội đồng triển khai trên hệ thống.
                        Trân trọng cảm ơn Thầy/Cô!""",
                        council.getSemester() != null ? council.getSemester().getName() : "",
                        council.getCode(), role.getDescription(),
                        councilTimeText(council), council.getLocation() != null ? council.getLocation() : "Sẽ thông báo sau"));
    }

    // Email gửi sinh viên khi được gán / chuyển vào Hội đồng bảo vệ
    private void mailCouncilStudent(DefenseCouncil council, ThesisTopic topic) {
        if (topic.getStudent() == null || topic.getStudent().getAccount() == null) {
            return;
        }
        notificationMailSender.sendToStudent(topic.getStudent().getAccount(),
                "[GPMS] Phân Hội đồng bảo vệ ĐATN",
                String.format("""
                        Đồ án tốt nghiệp "%s" của bạn đã được phân vào Hội đồng bảo vệ %s.
                        - Thời gian bảo vệ dự kiến: %s
                        - Địa điểm: %s
                        Lịch phản biện và ca bảo vệ cụ thể sẽ được thông báo sau.""",
                        topic.getName() != null ? topic.getName() : "",
                        council.getCode(), councilTimeText(council),
                        council.getLocation() != null ? council.getLocation() : "Sẽ thông báo sau"));
    }

    private static final DateTimeFormatter MAIL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private String councilTimeText(DefenseCouncil council) {
        if (council.getDefenseStartTime() == null || council.getDefenseEndTime() == null) {
            return "Sẽ thông báo sau";
        }
        return council.getDefenseStartTime().format(MAIL_DATE_TIME_FORMATTER)
                + " - " + council.getDefenseEndTime().format(MAIL_DATE_TIME_FORMATTER);
    }

    // Đề tài đủ điều kiện vào Hội đồng: đúng ngành & học kỳ, đã duyệt báo cáo, không bị đình chỉ / hủy
    private void requireAssignable(ThesisTopic topic, DefenseCouncil council) {
        if (topic.getStudent() == null || topic.getStudent().getMajor() == null
                || !topic.getStudent().getMajor().getId().equals(council.getMajor().getId())
                || topic.getSemester() == null
                || !topic.getSemester().getId().equals(council.getSemester().getId())) {
            throw new AppException(ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);
        }
        if (topic.getCurrentStage() != ThesisStage.STAGE_4_REPORT_APPROVED) {
            throw new AppException(ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
        }
        if (topic.getStatus() == TopicStatus.DISQUALIFIED || topic.getStatus() == TopicStatus.CANCELLED) {
            throw new AppException(ErrorCode.TOPIC_STUDENT_SUSPENDED);
        }
    }

    /**
     * 9. Sửa ngày bảo vệ chung cho toàn bộ hội đồng của ngành trong học kỳ (bỏ qua hội đồng đã kết thúc/hủy)
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<DefenseCouncilResponse> updateCommonDefenseDate(UpdateDefenseDateRequest req) {
        if (!req.defenseEndTime().isAfter(req.defenseStartTime())) {
            throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
        }

        Semester semester = semesterService.resolveSemesterEntity(req.getSemesterIdStr());
        Major major = resolveMajor(req.getMajorIdStr());
        majorScopeResolver.requireAllows(major);
        deadlineCheckService.checkThanhLapHoiDong(semester);
        defenseLockService.lockSemesterForMajorReschedule(semester.getId(), major.getId());

        List<DefenseCouncil> councils = councilRepository
                .findAllBySemesterIdAndMajorIdOrderByCodeAsc(semester.getId(), major.getId()).stream()
                .filter(c -> c.getStatus() != CouncilStatus.COMPLETED && c.getStatus() != CouncilStatus.CANCELLED)
                .toList();

        List<DefenseCouncilResponse> result = new ArrayList<>();
        List<DefenseScheduleGuardService.CouncilTimeChange> timeChanges = new ArrayList<>();
        for (DefenseCouncil council : councils) {
            LocalDateTime oldStart = council.getDefenseStartTime();
            LocalDateTime oldEnd = council.getDefenseEndTime();
            // Đổi khoảng NGÀY (Từ ngày - Đến ngày, có thể nhiều ngày), giữ nguyên giờ riêng của từng hội đồng
            LocalDate newStartDate = req.defenseStartTime().toLocalDate();
            LocalDate newEndDate = req.defenseEndTime().toLocalDate();
            if (council.getDefenseStartTime() != null && council.getDefenseEndTime() != null) {
                LocalDateTime newStart = council.getDefenseStartTime().toLocalTime().atDate(newStartDate);
                LocalDateTime newEnd = council.getDefenseEndTime().toLocalTime().atDate(newEndDate);
                // Cùng 1 ngày mà giờ kết thúc cũ không sau giờ bắt đầu cũ thì khung không hợp lệ
                if (!newEnd.isAfter(newStart)) {
                    throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
                }
                council.setDefenseStartTime(newStart);
                council.setDefenseEndTime(newEnd);
            } else {
                // Hội đồng chưa có giờ: dùng khoảng giờ trong request
                council.setDefenseStartTime(req.defenseStartTime());
                council.setDefenseEndTime(req.defenseEndTime());
            }
            // 1 Hội đồng ra ngoài mốc tổ chức bảo vệ thì từ chối toàn bộ (rollback)
            requireWithinDefenseDeadline(semester, council.getDefenseStartTime(), council.getDefenseEndTime());
            council = councilRepository.save(council);
            if (!Objects.equals(oldStart, council.getDefenseStartTime())
                    || !Objects.equals(oldEnd, council.getDefenseEndTime())) {
                timeChanges.add(new DefenseScheduleGuardService.CouncilTimeChange(council, oldStart));
            }
            List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
            int studentCount = assignmentRepository.countByCouncilId(council.getId());
            result.add(defenseCouncilMapping.toResponse(council, members, studentCount));
        }
        if (!timeChanges.isEmpty()) {
            scheduleGuardService.moveSchedules(timeChanges);
        }
        return result;
    }

    /**
     * 10. Xóa hội đồng: chỉ khi mốc còn mở và hội đồng chưa có sinh viên / phản biện / phiếu chấm
     */
    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR')")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void deleteCouncil(UUID councilPublicId) {
        defenseLockService.lockCouncil(councilPublicId);
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());
        deadlineCheckService.checkThanhLapHoiDong(council.getSemester());

        if (council.getStatus() == CouncilStatus.COMPLETED || council.getStatus() == CouncilStatus.CANCELLED
                || assignmentRepository.countByCouncilId(council.getId()) > 0) {
            throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_DELETED);
        }

        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        for (DefenseCouncilMember m : members) {
            if (examinerAssignmentRepository.existsByCouncilMemberId(m.getId())
                    || memberRepository.existsCouncilSheetByTeacherInCouncil(council.getId(), m.getTeacher().getId())) {
                throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_DELETED);
            }
        }

        memberRepository.deleteAll(members);
        memberRepository.flush();
        // Ca bảo vệ trống của Hội đồng (Hội đồng xóa được thì không còn sinh viên nào)
        sessionRepository.deleteAll(sessionRepository.findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(council.getId()));
        sessionRepository.flush();
        councilRepository.delete(council);
    }

    // Giảng viên trong trường: tổ chức là TLU hoặc email @tlu.edu.vn
    private boolean isInternalTeacher(Teacher teacher) {
        Account acc = teacher.getAccount();
        return teacher.getOrganization() != null
                && (teacher.getOrganization().equals(TeacherOrganization.TLU_NAME)
                || (acc != null && acc.getEmail() != null && acc.getEmail().endsWith("@tlu.edu.vn")));
    }

    // Nhận id, publicId hoặc mã ngành
    private Major resolveMajor(String majorIdStr) {
        return majorService.getMajorEntityByIdOrCode(majorIdStr);
    }

    private String extractYear(Semester semester) {
        if (semester != null && semester.getAcademicYear() != null && !semester.getAcademicYear().isBlank()) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})").matcher(semester.getAcademicYear());
            if (m.find()) {
                return m.group(1);
            }
        }
        if (semester != null && semester.getStartDate() != null) {
            return String.valueOf(semester.getStartDate().getYear());
        }
        return String.valueOf(java.time.LocalDate.now().getYear());
    }

    // Khung bảo vệ của Hội đồng phải nằm trong mốc TO_CHUC_HOI_DONG_BAO_VE; mốc chưa đặt hạn cuối thì không giới hạn phía sau
    private void requireWithinDefenseDeadline(Semester semester, LocalDateTime start, LocalDateTime end) {
        SemesterDeadline deadline = deadlineCheckService.getToChucHoiDongBaoVeDeadline(semester.getId())
                .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED,
                        "Chưa thiết lập mốc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ"));
        boolean isOutside = deadline.getStartDate() == null
                || start == null || start.isBefore(deadline.getStartDate())
                || (deadline.getEndDate() != null && (end == null || end.isAfter(deadline.getEndDate())));
        if (isOutside) {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
            throw new AppException(ErrorCode.COUNCIL_OUT_OF_DEFENSE_DEADLINE, String.format(
                    "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: %s - %s",
                    deadline.getStartDate() != null ? deadline.getStartDate().format(formatter) : "chưa đặt",
                    deadline.getEndDate() != null ? deadline.getEndDate().format(formatter) : "chưa đặt hạn cuối"));
        }
    }

    private String cleanMajorCode(Major major) {
        String rawCode = (major != null && major.getCode() != null && !major.getCode().isBlank())
                ? major.getCode().trim().toUpperCase()
                : "HD";
        String clean = rawCode.replaceAll("\\d+$", "");
        return clean.isBlank() ? rawCode : clean;
    }
}
