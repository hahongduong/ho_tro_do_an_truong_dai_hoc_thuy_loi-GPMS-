package com.example.tlu_gpms_system.features.account.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Request DTO phục vụ cập nhật thông tin giảng viên (PUT /api/teachers/{id}).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherUpdateRequest {

    String teacherCode;

    String firstName;

    String lastName;

    String name;

    String email;

    String phone;

    Long academicTitleId;

    String academicTitle;

    String organization;

    // Chấp nhận majorId dưới dạng chuỗi UUID hoặc ID số
    String majorId;

    @JsonProperty("majorPublicId")
    UUID majorPublicId;

    String major;

    String majorName;

    public String getEffectiveMajor() {
        if (majorPublicId != null) {
            return majorPublicId.toString();
        }
        if (majorId != null && !majorId.isBlank()) {
            return majorId.trim();
        }
        if (major != null && !major.isBlank()) {
            return major.trim();
        }
        if (majorName != null && !majorName.isBlank()) {
            return majorName.trim();
        }
        return null;
    }
}

