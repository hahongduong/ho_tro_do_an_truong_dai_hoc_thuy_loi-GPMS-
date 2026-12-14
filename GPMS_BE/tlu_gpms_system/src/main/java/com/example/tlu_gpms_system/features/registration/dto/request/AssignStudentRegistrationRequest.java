package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Request payload cho API phân công sinh viên cho GVHD (POST /api/registrations/assign-student).
 * Hỗ trợ linh hoạt cả truyền 1 studentPublicId hoặc mảng studentPublicIds.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssignStudentRegistrationRequest {

    // ID sinh viên (nếu phân công đơn lẻ)
    UUID studentPublicId;

    // Danh sách ID sinh viên (nếu phân công hàng loạt)
    List<UUID> studentPublicIds;

    // ID giảng viên được chỉ định phân công
    @NotNull(message = "ADVISOR_NOT_FOUND")
    UUID teacherPublicId;

    // ID học kỳ (tùy chọn; nếu không truyền thì BE lấy học kỳ hiện tại)
    String semesterId;

    public List<UUID> getEffectiveStudentPublicIds() {
        if (studentPublicIds != null && !studentPublicIds.isEmpty()) {
            return studentPublicIds;
        }
        if (studentPublicId != null) {
            return List.of(studentPublicId);
        }
        return new ArrayList<>();
    }
}

