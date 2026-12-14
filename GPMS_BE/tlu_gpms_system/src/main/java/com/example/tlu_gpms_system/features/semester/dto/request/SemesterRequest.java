package com.example.tlu_gpms_system.features.semester.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterRequest {

    // Tên học kỳ (tùy chọn khi chỉnh sửa thời gian học kỳ)
    String name;

    // Năm học (ví dụ: "2024-2025")
    String academicYear;

    // Học kỳ (ví dụ: "Học kỳ 1", "Học kỳ 2")
    String term;

    @NotNull(message = "SEMESTER_START_DATE_NULL")
    @JsonFormat(pattern = "yyyy-MM-dd")
    LocalDate startDate;

    @NotNull(message = "SEMESTER_END_DATE_NULL")
    @JsonFormat(pattern = "yyyy-MM-dd")
    LocalDate endDate;

    // Tùy chọn: áp dụng mốc thời gian này làm chuẩn cho tất cả các năm học tiếp theo
    Boolean applyToFutureSemesters;
}
