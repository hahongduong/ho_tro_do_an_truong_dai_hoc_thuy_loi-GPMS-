package com.example.tlu_gpms_system.features.account.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Thông tin cá nhân giáo viên tự xem (GET /teacher/my-info).
// Thứ tự field khớp SELECT new trong TeacherRepository.findMyInfo (dùng @AllArgsConstructor)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherMyInfoResponse {
    String teacherCode; // Mã giáo viên
    String academicTitle; // Học hàm, học vị viết tắt, ví dụ "ThS.", null nếu chưa có
    String academicTitleName; // Học hàm, học vị đầy đủ, ví dụ "Thạc sĩ"
    String name; // Họ tên đầy đủ: Họ + Tên
    String email;
    String phone;
    String organization; // Đơn vị công tác
    String majorName; // Bộ môn (tên ngành), null với giáo viên ngoài trường
    String facultyName; // Khoa, null với giáo viên ngoài trường
}
