package com.example.tlu_gpms_system.features.registration.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorSimpleResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.LecturerAssignmentItemResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.StudentAssignmentItemResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface AdvisorAssignmentMapping {

    String TLU_ORG = "Trường Đại học Thủy lợi";

    @Mapping(target = "teacherPublicId", source = "publicId")
    @Mapping(target = "teacherCode", source = "teacherCode")
    @Mapping(target = "fullName", source = "teacher", qualifiedByName = "mapTeacherFullName")
    @Mapping(target = "title", source = "teacher", qualifiedByName = "mapTitle")
    @Mapping(target = "email", source = "account.email")
    @Mapping(target = "phone", source = "account.phone")
    @Mapping(target = "department", source = "teacher", qualifiedByName = "mapDepartment")
    @Mapping(target = "organization", source = "organization")
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "categoryLabel", ignore = true)
    AdvisorSimpleResponse toAdvisorSimple(Teacher teacher);

    default AdvisorSimpleResponse toAdvisorSimpleWithScope(Teacher teacher, MajorScope scope) {
        if (teacher == null)
            return null;
        AdvisorSimpleResponse res = toAdvisorSimple(teacher);
        res.setCategory(resolveCategory(teacher, scope));
        res.setCategoryLabel(resolveCategoryLabel(res.getCategory()));
        return res;
    }

    default LecturerAssignmentItemResponse toLecturerItem(SemesterAdvisor sa, int assignedCount, MajorScope scope) {
        if (sa == null || sa.getTeacher() == null)
            return null;
        Teacher t = sa.getTeacher();
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        return toLecturerItem(t, quota, assignedCount, scope);
    }

    default LecturerAssignmentItemResponse toLecturerItem(Teacher t, int quota, int assignedCount, MajorScope scope) {
        if (t == null)
            return null;
        String cat = resolveCategory(t, scope);
        return LecturerAssignmentItemResponse.builder()
                .teacherPublicId(t.getPublicId())
                .teacherCode(t.getTeacherCode())
                .fullName(mapTeacherFullName(t))
                .title(mapTitle(t))
                .email(t.getAccount() != null ? t.getAccount().getEmail() : null)
                .department(mapDepartment(t))
                .organization(t.getOrganization())
                .majorId(t.getMajor() != null ? t.getMajor().getId() : null)
                .majorPublicId(t.getMajor() != null ? t.getMajor().getPublicId() : null)
                .majorCode(t.getMajor() != null ? t.getMajor().getCode() : null)
                .majorName(t.getMajor() != null ? t.getMajor().getName() : null)
                .category(cat)
                .categoryLabel(resolveCategoryLabel(cat))
                .quota(quota)
                .assignedCount(assignedCount)
                .isFull(quota > 0 && assignedCount >= quota)
                .build();
    }

    default StudentAssignmentItemResponse toStudentItem(
            ThesisTopic topic,
            AdvisorRegistration registration,
            String displayStatus,
            MajorScope scope) {
        if (topic == null || topic.getStudent() == null)
            return null;
        Student s = topic.getStudent();
        Account sa = s.getAccount();
        Teacher sup = (registration != null && registration.getLecturer() != null)
                ? registration.getLecturer()
                : topic.getLecturer();
        Teacher coSup = topic.getCoLecturer();

        String topicName = topic.getName();
        if ((topicName == null || topicName.isBlank()) && registration != null) {
            topicName = registration.getTopicName();
        }

        // String topicDesc = topic.getDescription();
        // if ((topicDesc == null || topicDesc.isBlank()) && registration != null) {
        // topicDesc = registration.getDescription();
        // }

        return StudentAssignmentItemResponse.builder()
                .studentPublicId(s.getPublicId())
                .topicPublicId(topic.getPublicId())
                .registrationPublicId(registration != null ? registration.getPublicId() : null)
                .registrationStatus(
                        registration != null && registration.getStatus() != null ? registration.getStatus().name()
                                : null)
                .studentCode(s.getStudentCode())
                .fullName(mapAccountName(sa))
                .className(s.getClassName())
                .batch(s.getBatch())
                .majorName(s.getMajor() != null ? s.getMajor().getName() : null)
                .topicName(topicName)
                // .topicDescription(topicDesc)
                .status(displayStatus)
                .supervisor(toAdvisorSimpleWithScope(sup, scope))
                .coSupervisor(toAdvisorSimpleWithScope(coSup, scope))
                .assignedAt(registration != null && registration.getProcessedAt() != null
                        ? registration.getProcessedAt()
                        : (registration != null ? registration.getSubmittedAt() : null))
                .build();
    }

    @Named("mapTeacherFullName")
    default String mapTeacherFullName(Teacher teacher) {
        if (teacher == null)
            return null;
        String title = mapTitle(teacher);
        String name = mapAccountName(teacher.getAccount());
        if (title != null && !title.isBlank() && name != null && !name.isBlank()) {
            return title + " " + name;
        }
        return name;
    }

    @Named("mapTitle")
    default String mapTitle(Teacher teacher) {
        if (teacher == null || teacher.getAcademicTitle() == null)
            return null;
        return teacher.getAcademicTitle().getAbbreviation();
    }

    @Named("mapAccountName")
    default String mapAccountName(Account account) {
        if (account == null)
            return null;
        String first = account.getFirstName() != null ? account.getFirstName().trim() : "";
        String last = account.getLastName() != null ? account.getLastName().trim() : "";
        return (first + " " + last).trim();
    }

    @Named("mapDepartment")
    default String mapDepartment(Teacher teacher) {
        if (teacher == null)
            return null;
        if (teacher.getMajor() != null && teacher.getMajor().getName() != null) {
            return "Bộ môn " + teacher.getMajor().getName();
        }
        return teacher.getOrganization();
    }

    default String resolveCategory(Teacher teacher, MajorScope scope) {
        if (teacher == null)
            return "INTERNAL";
        String org = teacher.getOrganization() != null ? teacher.getOrganization().trim() : "";
        if (!org.equalsIgnoreCase(TLU_ORG)) {
            return "UNIV_EXT";
        }
        if (teacher.getMajor() != null && scope != null && scope.allowsMajorId(teacher.getMajor().getId())) {
            return "INTERNAL";
        }
        return "DEPT_EXT";
    }

    default String resolveCategoryLabel(String category) {
        if (category == null)
            return "Trong bộ môn";
        return switch (category) {
            case "UNIV_EXT" -> "Ngoài trường";
            case "DEPT_EXT" -> "Ngoài bộ môn";
            default -> "Trong bộ môn";
        };
    }
}
