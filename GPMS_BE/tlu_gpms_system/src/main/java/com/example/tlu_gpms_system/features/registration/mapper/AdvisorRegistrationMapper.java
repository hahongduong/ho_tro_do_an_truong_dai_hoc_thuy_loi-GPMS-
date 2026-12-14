
package com.example.tlu_gpms_system.features.registration.mapper;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import org.springframework.stereotype.Component;

@Component
public class AdvisorRegistrationMapper {

    // Chuyển đơn đăng ký thành Response.
    public AdvisorRegistrationResponse toResponse(
            AdvisorRegistration registration) {

        Student student = registration.getStudent();
        Teacher teacher = registration.getLecturer();

        return AdvisorRegistrationResponse.builder()
                .registrationPublicId(registration.getPublicId())

                .studentPublicId(
                        student == null ? null : student.getPublicId()
                )

                .semesterPublicId(
                        registration.getSemester() == null
                                ? null
                                : registration.getSemester().getPublicId()
                )

                // Lấy publicId trực tiếp từ Teacher.
                .teacherPublicId(
                        teacher == null ? null : teacher.getPublicId()
                )

                .studentCode(
                        student == null ? null : student.getStudentCode()
                )

                .studentName(
                        student == null || student.getAccount() == null
                                ? null
                                : fullName(
                                student.getAccount().getFirstName(),
                                student.getAccount().getLastName()
                        )
                )

                .majorName(
                        student == null || student.getMajor() == null
                                ? null
                                : student.getMajor().getName()
                )

                .teacherCode(
                        resolveTeacherCode(teacher)
                )

                .teacherName(
                        teacher == null || teacher.getAccount() == null
                                ? null
                                : fullName(
                                teacher.getAccount().getFirstName(),
                                teacher.getAccount().getLastName()
                        )
                )

                .topicName(registration.getTopicName())

                .status(
                        registration.getStatus() == null
                                ? null
                                : registration.getStatus().name()
                )

                .statusDescription(
                        registration.getStatus() == null
                                ? null
                                : registration.getStatus().getDescription()
                )

                .submittedAt(registration.getSubmittedAt())
                .processedAt(registration.getProcessedAt())
                .build();
    }

    // Chuyển thông tin phân công GVHD thành Response
    // để hiển thị danh sách giảng viên còn chỉ tiêu.
    public AvailableAdvisorResponse toAvailableAdvisorResponse(
            SemesterAdvisor sa,
            long occupied,
            long pendingCount) {

        Teacher teacher = sa.getTeacher();
        Integer max = sa.getMaxStudents();

        long remaining = Math.max(
                0L,
                (max == null ? 0 : max) - occupied
        );

        return AvailableAdvisorResponse.builder()

                .teacherPublicId(
                        teacher == null ? null : teacher.getPublicId()
                )

                .teacherCode(
                        resolveTeacherCode(teacher)
                )

                .teacherName(
                        teacher == null || teacher.getAccount() == null
                                ? null
                                : fullName(
                                teacher.getAccount().getFirstName(),
                                teacher.getAccount().getLastName()
                        )
                )

                .academicTitle(
                        teacher == null
                                ? null
                                : teacher.getAcademicTitleString()
                )

                .organization(
                        teacher == null ? null : teacher.getOrganization()
                )

                .majorName(
                        teacher == null || teacher.getMajor() == null
                                ? null
                                : teacher.getMajor().getName()
                )

                .maxStudents(max)
                .occupiedStudents(occupied)
                .remainingSlots(remaining)

                // Số đơn đăng ký đang chờ duyệt.
                .pendingCount(pendingCount)

                .build();
    }

    // Ghép họ và tên.
    private String fullName(String firstName, String lastName) {

        String result = (
                (firstName == null ? "" : firstName.trim()) + " " +
                        (lastName == null ? "" : lastName.trim())
        ).trim();

        return result.isEmpty() ? null : result;
    }

    private String resolveTeacherCode(Teacher teacher) {
        if (teacher == null) {
            return null;
        }
        if (teacher.getTeacherCode() != null && !teacher.getTeacherCode().isBlank()) {
            return teacher.getTeacherCode();
        }
        if (teacher.getId() != null) {
            return String.format("GV%03d", teacher.getId());
        }
        return null;
    }
}
