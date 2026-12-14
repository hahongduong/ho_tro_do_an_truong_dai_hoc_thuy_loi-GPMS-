package com.example.tlu_gpms_system.features.defense.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DefenseCouncilMapping {

    default DefenseCouncilResponse toResponse(DefenseCouncil council, List<DefenseCouncilMember> members, int studentCount) {
        if (council == null) {
            return null;
        }

        List<DefenseCouncilResponse.MemberDetailDto> memberDtos = (members != null)
                ? members.stream().map(this::toMemberDetailDto).toList()
                : Collections.emptyList();

        return new DefenseCouncilResponse(
                council.getPublicId(),
                council.getCode(),
                council.getName(),
                council.getMajor() != null ? council.getMajor().getCode() : null,
                council.getMajor() != null ? council.getMajor().getName() : null,
                council.getLocation(),
                council.getDefenseStartTime(),
                council.getDefenseEndTime(),
                council.getStatus(),
                studentCount,
                memberDtos.size(),
                memberDtos
        );
    }

    default DefenseCouncilResponse.MemberDetailDto toMemberDetailDto(DefenseCouncilMember member) {
        if (member == null) {
            return null;
        }

        Teacher teacher = member.getTeacher();
        Account account = teacher != null ? teacher.getAccount() : null;

        String fullName = (account != null)
                ? (account.getFirstName() + " " + account.getLastName()).trim()
                : "";
        String academicTitle = (teacher != null && teacher.getAcademicTitle() != null)
                ? teacher.getAcademicTitle().getAbbreviation()
                : "";
        String departmentName = (teacher != null && teacher.getMajor() != null)
                ? teacher.getMajor().getName()
                : (teacher != null ? teacher.getOrganization() : "Ngoài trường");

        return new DefenseCouncilResponse.MemberDetailDto(
                member.getPublicId(),
                teacher != null ? teacher.getId() : null,
                teacher != null ? teacher.getTeacherCode() : null,
                fullName,
                academicTitle,
                departmentName,
                member.getRole()
        );
    }

    default TeacherCandidateResponse toTeacherCandidateResponse(
            Teacher teacher,
            String scope,
            boolean isAssigned,
            List<String> assignedCodes
    ) {
        if (teacher == null) {
            return null;
        }

        Account account = teacher.getAccount();
        String fullName = (account != null)
                ? (account.getFirstName() + " " + account.getLastName()).trim()
                : "";
        String email = account != null ? account.getEmail() : null;
        String phone = account != null ? account.getPhone() : null;
        Boolean accountStatus = account != null ? account.getStatus() : null;

        String academicTitle = (teacher.getAcademicTitle() != null)
                ? teacher.getAcademicTitle().getAbbreviation()
                : "";
        String majorName = teacher.getMajor() != null
                ? teacher.getMajor().getName()
                : ("EXTERNAL".equals(scope) ? "Ngoài trường" : "Khoa/Bộ môn khác");

        return new TeacherCandidateResponse(
                teacher.getId(),
                teacher.getPublicId(),
                teacher.getTeacherCode(),
                fullName,
                email,
                phone,
                academicTitle,
                teacher.getOrganization(),
                majorName,
                scope,
                accountStatus,
                isAssigned,
                assignedCodes != null ? assignedCodes : Collections.emptyList()
        );
    }

    default EligibleStudentTopicResponse toEligibleStudentTopicResponse(
            ThesisTopic topic,
            DefenseAssignment assignment
    ) {
        if (topic == null) {
            return null;
        }

        UUID assignmentPublicId = assignment != null ? assignment.getPublicId() : null;
        boolean isAssigned = assignment != null;
        String councilCode = (assignment != null && assignment.getCouncil() != null)
                ? assignment.getCouncil().getCode()
                : null;
        String councilName = (assignment != null && assignment.getCouncil() != null)
                ? assignment.getCouncil().getName()
                : null;

        String studentCode = topic.getStudent() != null ? topic.getStudent().getStudentCode() : null;
        String studentName = "";
        if (topic.getStudent() != null && topic.getStudent().getAccount() != null) {
            Account sa = topic.getStudent().getAccount();
            studentName = (sa.getFirstName() + " " + sa.getLastName()).trim();
        }
        String className = topic.getStudent() != null ? topic.getStudent().getClassName() : null;

        String advisorName = "";
        String advisorCode = "";
        if (topic.getLecturer() != null) {
            advisorCode = topic.getLecturer().getTeacherCode();
            if (topic.getLecturer().getAccount() != null) {
                Account la = topic.getLecturer().getAccount();
                String title = topic.getLecturer().getAcademicTitle() != null
                        ? topic.getLecturer().getAcademicTitle().getAbbreviation() + " "
                        : "";
                advisorName = title + (la.getFirstName() + " " + la.getLastName()).trim();
            }
        }

        return new EligibleStudentTopicResponse(
                assignmentPublicId,
                topic.getPublicId(),
                studentCode,
                studentName,
                className,
                topic.getName(),
                advisorName,
                advisorCode,
                isAssigned,
                councilCode,
                councilName
        );
    }

    default CouncilOverviewResponse toOverviewResponse(
            List<DefenseCouncilResponse> councils,
            long incompleteCouncilCount,
            long waitingStudentCount
    ) {
        return new CouncilOverviewResponse(
                councils != null ? councils : Collections.emptyList(),
                incompleteCouncilCount,
                waitingStudentCount
        );
    }
}
