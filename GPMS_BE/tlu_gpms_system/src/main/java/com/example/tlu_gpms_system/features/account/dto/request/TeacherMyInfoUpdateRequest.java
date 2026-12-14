package com.example.tlu_gpms_system.features.account.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Giáo viên / TBM tự sửa thông tin của mình (PUT /teacher/my-info): chỉ Họ, Tên và Số điện thoại.
// Email không cho tự đổi (gắn với đăng nhập và phân loại GV trong / ngoài trường).
// Định dạng kiểm tra trong Service bằng TeacherRowValidator.validateProfile (cùng quy tắc với import giáo viên)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherMyInfoUpdateRequest {
    String firstName; // Họ và tên đệm
    String lastName; // Tên
    String phone;
}
