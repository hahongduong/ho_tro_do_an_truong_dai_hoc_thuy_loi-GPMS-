package com.example.tlu_gpms_system.features.account.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Sinh viên tự sửa thông tin của mình (PUT /student/my-info): chỉ Họ, Tên và Số điện thoại.
// Định dạng kiểm tra trong Service bằng StudentRowValidator.validateProfile (cùng quy tắc với form của TBM)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentMyInfoUpdateRequest {
    String firstName; // Họ và tên đệm
    String lastName; // Tên
    String phone;
}
