package com.example.tlu_gpms_system.features.account.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Sinh viên tự xem thông tin của mình (GET /student/my-info).
// Thông tin đề tài lấy theo học kỳ hiện tại; chưa có học kỳ hiện tại / chưa có đề tài kỳ này -> 3 trường đề tài là null.
// Thứ tự field khớp SELECT new trong StudentRepository.findMyInfo (dùng constructor của @AllArgsConstructor)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentMyInfoResponse {
    String topicName; // Tên đề tài, null khi chưa chốt tên đề tài
    String lecturerName; // GVHD chính (kèm học hàm học vị), null khi chưa phân công
    String coLecturerName; // GV đồng hướng dẫn, null nếu không có
    String name; // Họ + Tên
    String studentCode;
    String batch; // Khóa
    String className; // Lớp
    String email;
    String phone;
    String majorName; // Bộ môn (tên ngành)
    String facultyName; // Khoa
}
