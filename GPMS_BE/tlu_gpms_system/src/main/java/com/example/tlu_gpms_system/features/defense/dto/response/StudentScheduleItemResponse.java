package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.StudentScheduleType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 1 dòng trong lịch chung của sinh viên: 1 suất phản biện (với GVPB 1 / GVPB 2) hoặc ca bảo vệ trước Hội đồng.
 * Chưa xếp lịch thì scheduled = false và date / startTime / endTime / location = null.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentScheduleItemResponse {

    StudentScheduleType type;
    // Tên hiển thị: "Phản biện 1", "Phản biện 2", "Bảo vệ đồ án"
    String title;
    // Thứ tự GVPB (1, 2); null với lịch bảo vệ
    Integer examinerOrder;

    String councilCode;
    String councilName;
    String semesterName;

    boolean scheduled;
    LocalDate date;
    @JsonFormat(pattern = "HH:mm")
    LocalTime startTime;
    @JsonFormat(pattern = "HH:mm")
    LocalTime endTime;
    String location;
    // Ghi chú của GVPB hoặc tên ca bảo vệ
    String note;

    List<Participant> participants;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class Participant {
        // "Giảng viên phản biện 1", "Chủ tịch hội đồng", "Thư ký hội đồng", "Ủy viên"
        String role;
        // Họ tên kèm học hàm / học vị, ví dụ "TS. Lê Hoàng Nam"
        String fullName;
    }
}
