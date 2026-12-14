package com.example.tlu_gpms_system.features.account.dto.response;

import com.example.tlu_gpms_system.features.account.enums.StudentListStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

// 1 dòng trên bảng danh sách sinh viên trong 1 học kỳ (mỗi dòng ứng với 1 thesis_topic của kỳ đó).
// Thông tin đầy đủ (email, SĐT...) lấy qua GET /student/{publicId} -> StudentDetailResponse
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentResponse {
    UUID publicId; // publicId sinh viên. Không hiển thị, FE dùng để mở popup chi tiết
    String studentCode;
    String name; // Họ tên đầy đủ: Họ + Tên, ví dụ "Lê Trung Đức"
    String className; // Cột "Lớp / Khóa"
    String batch;
    String majorName; // Cột "Bộ môn" (tên ngành)
    String topicName; // null khi chưa chốt tên đề tài (trước Giai đoạn 2)
    String lecturerName; // GVHD chính (kèm học hàm học vị), null khi chưa phân công
    String coLecturerName; // GV đồng hướng dẫn, null nếu không có
    // Cột "Trạng thái" (StudentListStatus, tính trong StudentRepository.STUDENT_LIST_STATUS).
    // status là mã (dùng làm giá trị bộ lọc), statusLabel là mô tả tiếng Việt để hiển thị
    String status;
    String statusLabel;
    Boolean accountStatus; // Account.status - true: được đăng nhập; false: tài khoản bị khóa đăng nhập

    // Dùng cho JPQL constructor expression trong StudentRepository; statusCode là kết quả CASE STUDENT_LIST_STATUS
    public StudentResponse(UUID publicId, String studentCode, String name, String className, String batch,
                           String majorName, String topicName, String lecturerName, String coLecturerName,
                           String statusCode, Boolean accountStatus) {
        this.publicId = publicId;
        this.studentCode = studentCode;
        this.name = name;
        this.className = className;
        this.batch = batch;
        this.majorName = majorName;
        this.topicName = topicName;
        this.lecturerName = blankToNull(lecturerName);
        this.coLecturerName = blankToNull(coLecturerName);
        this.status = statusCode;
        StudentListStatus listStatus = StudentListStatus.fromCode(statusCode);
        this.statusLabel = listStatus != null ? listStatus.getLabel() : statusCode;
        this.accountStatus = accountStatus;
    }

    // Không có GV thì JPQL ghép tên ra chuỗi rỗng
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
