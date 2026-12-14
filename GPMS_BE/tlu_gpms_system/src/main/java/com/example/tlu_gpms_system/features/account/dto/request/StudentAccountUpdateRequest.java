package com.example.tlu_gpms_system.features.account.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Admin sửa tài khoản sinh viên (PUT /student/account/{publicId}): 8 trường như form thêm (có Ngành) + trạng thái tài khoản.
// Khác StudentUpdateRequest của TBM: được đổi ngành và mở / khóa tài khoản.
// Không dùng @NotBlank/@Email ở đây: dữ liệu được kiểm tra bởi StudentRowValidator giống lúc thêm
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentAccountUpdateRequest {
    String studentCode;//
    String firstName; // Họ và tên đệm
    String lastName; // Tên
    String email; //
    String phone; //
    String batch; // Khóa
    String className; // Tên lớp
    String major; // Tên ngành (giống form thêm)
    Boolean accountStatus; // true = mở, false = khóa, null = giữ nguyên
}
