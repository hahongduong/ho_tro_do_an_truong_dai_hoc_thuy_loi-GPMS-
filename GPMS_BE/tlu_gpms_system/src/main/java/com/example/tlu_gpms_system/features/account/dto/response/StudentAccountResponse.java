package com.example.tlu_gpms_system.features.account.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

// 1 dòng trên bảng Quản lý tài khoản sinh viên của Admin (GET /student/account).
// Khác StudentResponse: không theo học kỳ / đề tài, liệt kê mọi sinh viên có tài khoản trong hệ thống
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentAccountResponse {
    UUID publicId; // publicId sinh viên. Không hiển thị, FE dùng để mở popup chi tiết
    String studentCode;
    String name; // Cột "Họ và tên": Họ + Tên
    String email;
    String className; // Cột "Lớp / Khóa"
    String batch;
    String majorName; // Cột "Bộ môn" (tên ngành)
    Boolean accountStatus; // Account.status - true: Hoạt động; false: Không hoạt động (bị khóa đăng nhập)
}
