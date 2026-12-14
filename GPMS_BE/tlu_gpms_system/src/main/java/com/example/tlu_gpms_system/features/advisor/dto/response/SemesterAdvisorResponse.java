package com.example.tlu_gpms_system.features.advisor.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterAdvisorResponse {

    Long id;                    // ID bản ghi semester_advisor
    UUID publicId;              // publicId của bản ghi phân công
    Long teacherId;             // ID giảng viên
    UUID teacherPublicId;       // publicId của giảng viên
    String teacherCode;         // Mã GV
    String name;                // Họ và tên mộc: "Trần Quốc Bảo"
    String fullNameWithTitle;   // Họ và tên kèm học vị: "PGS.TS. Trần Quốc Bảo"
    String displayName;         // Alias của fullNameWithTitle
    Long academicTitleId;       // ID học hàm/học vị
    String academicTitle;       // "PGS.TS."
    String academicTitleName;   // "Phó Giáo sư"
    String email;               // Email giảng viên
    String phone;               // Số điện thoại
    String organization;        // Đơn vị công tác
    String majorName;           // Tên ngành (nếu trong trường)
    Boolean isInternal;         // true: trong trường, false: ngoài trường
    String unitType;            // "INTERNAL" | "EXTERNAL"
    Integer maxStudents;        // Hạn mức SV tối đa nhận hướng dẫn kỳ này
    Integer currentStudents;    // Số lượng sinh viên đã đăng ký / đang được hướng dẫn trong kỳ
    Integer pendingRegistrations; // Số đơn PENDING đang chờ GV duyệt (còn > 0 thì không loại bỏ GV khỏi kỳ được)
    String status;              // Trạng thái phân công: ACTIVE
    String assignedByName;      // Người thực hiện phân công
    LocalDateTime createdAt;    // Thời điểm phân công
}
