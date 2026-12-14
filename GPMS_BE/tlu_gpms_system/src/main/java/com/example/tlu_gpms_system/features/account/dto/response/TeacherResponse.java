package com.example.tlu_gpms_system.features.account.dto.response;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherResponse {
    Long id;                    // ID giảng viên (Teacher.id), dùng cho teacherIds trong AssignAdvisorsRequest
    Long teacherId;             // Alias của id
    UUID publicId;              // publicId của giảng viên
    String teacherCode;         // Mã GV (nếu có)
    String name;                // Họ và tên đầy đủ: Họ + Tên (ví dụ "Trần Quốc Bảo")
    String fullNameWithTitle;   // Họ và tên kèm học hàm, học vị (ví dụ "PGS.TS. Trần Quốc Bảo")
    String displayName;         // Alias của fullNameWithTitle
    String firstName;           // Họ và tên đệm
    String lastName;            // Tên
    Long academicTitleId;       // ID học hàm, học vị (từ bảng academic_title)
    String academicTitle;       // Viết tắt: TS., PGS.TS., ThS., GS.TS.
    String academicTitleName;   // Tên đầy đủ: Tiến sĩ, Phó Giáo sư, Thạc sĩ, Giáo sư
    String email;               // Email đăng nhập
    String phone;               // Số điện thoại
    String organization;        // Đơn vị công tác
    String majorName;           // Tên ngành (null đối với giảng viên ngoài trường)
    UUID majorPublicId;         // publicId của ngành (nếu có)
    Boolean status;             // Trạng thái tài khoản (Account.status: true = đang hoạt động)

    Boolean isInternal;         // true: Trong trường, false: Ngoài trường
    String unitType;            // "INTERNAL" | "EXTERNAL"
    Boolean isAssigned;         // true: Đã phân công làm GVHD trong kỳ, false: Chưa phân công
    String assignmentStatus;    // "Đã phân công" | "Chưa phân công"

    public static TeacherResponse fromEntity(Teacher teacher) {
        return fromEntity(teacher, false);
    }

    public static TeacherResponse fromEntity(Teacher teacher, boolean isAssigned) {
        if (teacher == null) {
            return null;
        }
        Account account = teacher.getAccount();
        String firstName = account != null ? account.getFirstName() : null;
        String lastName = account != null ? account.getLastName() : null;
        String fullName = null;
        if (firstName != null && !firstName.isBlank() && lastName != null && !lastName.isBlank()) {
            fullName = (firstName.trim() + " " + lastName.trim()).trim();
        } else if (lastName != null && !lastName.isBlank()) {
            fullName = lastName.trim();
        } else if (firstName != null && !firstName.isBlank()) {
            fullName = firstName.trim();
        }

        boolean isInternal = teacher.getOrganization() != null && TeacherOrganization.isTluName(teacher.getOrganization());

        AcademicTitle title = teacher.getAcademicTitle();
        Long academicTitleId = title != null ? title.getId() : null;
        String academicTitleAbbr = title != null ? title.getAbbreviation() : null;
        String academicTitleName = title != null ? title.getName() : null;

        String fullNameWithTitle = (academicTitleAbbr != null)
                ? (academicTitleAbbr + " " + (fullName != null ? fullName : "")).trim()
                : fullName;

        return TeacherResponse.builder()
                .id(teacher.getId())
                .teacherId(teacher.getId())
                .publicId(teacher.getPublicId())
                .teacherCode(teacher.getTeacherCode())
                .firstName(firstName)
                .lastName(lastName)
                .name(fullName)
                .fullNameWithTitle(fullNameWithTitle)
                .displayName(fullNameWithTitle)
                .academicTitleId(academicTitleId)
                .academicTitle(academicTitleAbbr)
                .academicTitleName(academicTitleName)
                .email(account != null ? account.getEmail() : null)
                .phone(account != null ? account.getPhone() : null)
                .organization(teacher.getOrganization())
                .majorName(teacher.getMajor() != null ? teacher.getMajor().getName() : null)
                .majorPublicId(teacher.getMajor() != null ? teacher.getMajor().getPublicId() : null)
                .status(account != null ? account.getStatus() : null)
                .isInternal(isInternal)
                .unitType(isInternal ? "INTERNAL" : "EXTERNAL")
                .isAssigned(isAssigned)
                .assignmentStatus(isAssigned ? "Đã phân công" : "Chưa phân công")
                .build();
    }
}
