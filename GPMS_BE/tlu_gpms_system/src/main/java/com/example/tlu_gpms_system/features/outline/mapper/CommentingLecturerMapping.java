package com.example.tlu_gpms_system.features.outline.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import org.mapstruct.Mapper;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * MapStruct Mapper cho tính năng Phân công Giảng viên Nhận xét (commenting_lecturer) đề cương.
 * Đảm bảo phân tách hoàn toàn Entity <-> DTO.
 */
@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface CommentingLecturerMapping {

    default CommentingLecturerResponseDTO toLecturerDto(Teacher teacher, Long commentingCount) {
        if (teacher == null) {
            return null;
        }

        return CommentingLecturerResponseDTO.builder()
                .id(teacher.getId())
                .publicId(teacher.getPublicId())
                .code(teacher.getTeacherCode())
                .fullName(mapTeacherFullName(teacher))
                .title(teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation() : null)
                .email(teacher.getAccount() != null ? teacher.getAccount().getEmail() : null)
                .phone(teacher.getAccount() != null ? teacher.getAccount().getPhone() : null)
                .department(mapDepartment(teacher))
                .organization(teacher.getOrganization())
                .currentCommentingCount(commentingCount != null ? commentingCount : 0L)
                .build();
    }

    default StudentAssignmentResponseDTO toStudentDto(ThesisTopic topic, Teacher commenting) {
        if (topic == null) {
            return null;
        }

        Student student = topic.getStudent();
        Account studentAccount = student != null ? student.getAccount() : null;
        Teacher supervisor = topic.getLecturer();
        Teacher coSupervisor = topic.getCoLecturer();
        Teacher effectiveCommenting = commenting != null
                ? commenting
                : (topic.getOutline() != null ? topic.getOutline().getReviewer() : null);

        return StudentAssignmentResponseDTO.builder()
                .studentId(student != null ? student.getId() : null)
                .studentPublicId(student != null ? student.getPublicId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(mapAccountName(studentAccount))
                .className(student != null ? student.getClassName() : null)
                .majorName(student != null && student.getMajor() != null ? student.getMajor().getName() : null)
                .topicId(topic.getId())
                .topicPublicId(topic.getPublicId())
                .topicTitle(topic.getName())
                .topicStatus(topic.getStatus() != null ? topic.getStatus().name() : null)
                .currentStage(topic.getCurrentStage() != null ? topic.getCurrentStage().name() : null)
                .supervisorId(supervisor != null ? supervisor.getId() : null)
                .supervisorPublicId(supervisor != null ? supervisor.getPublicId() : null)
                .supervisorName(mapTeacherFullName(supervisor))
                .coSupervisorId(coSupervisor != null ? coSupervisor.getId() : null)
                .coSupervisorPublicId(coSupervisor != null ? coSupervisor.getPublicId() : null)
                .coSupervisorName(mapTeacherFullName(coSupervisor))
                .commentingLecturerId(effectiveCommenting != null ? effectiveCommenting.getId() : null)
                .commentingLecturerPublicId(effectiveCommenting != null ? effectiveCommenting.getPublicId() : null)
                .commentingLecturerName(mapTeacherFullName(effectiveCommenting))
                .isSupervisorConflict(checkConflict(supervisor, effectiveCommenting))
                .build();
    }

    default StudentAssignmentResponseDTO toStudentDto(ThesisTopic topic) {
        return toStudentDto(topic, null);
    }

    default List<StudentAssignmentResponseDTO> toListStudentDto(List<ThesisTopic> topics) {
        if (topics == null || topics.isEmpty()) {
            return Collections.emptyList();
        }
        return topics.stream().map(this::toStudentDto).collect(Collectors.toList());
    }

    default boolean checkConflict(Teacher supervisor, Teacher commenting) {
        if (supervisor == null || commenting == null) {
            return false;
        }
        return supervisor.getId() != null && supervisor.getId().equals(commenting.getId());
    }

    @Named("mapTeacherFullName")
    default String mapTeacherFullName(Teacher teacher) {
        if (teacher == null) {
            return null;
        }
        String title = teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation() : null;
        String name = mapAccountName(teacher.getAccount());
        if (title != null && !title.isBlank() && name != null && !name.isBlank()) {
            return title + " " + name;
        }
        return name;
    }

    @Named("mapAccountName")
    default String mapAccountName(Account account) {
        if (account == null) {
            return null;
        }
        String first = account.getFirstName() != null ? account.getFirstName().trim() : "";
        String last = account.getLastName() != null ? account.getLastName().trim() : "";
        return (first + " " + last).trim();
    }

    @Named("mapDepartment")
    default String mapDepartment(Teacher teacher) {
        if (teacher == null) {
            return null;
        }
        if (teacher.getMajor() != null && teacher.getMajor().getName() != null) {
            return "Bộ môn " + teacher.getMajor().getName();
        }
        return teacher.getOrganization();
    }
}

