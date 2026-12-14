package com.example.tlu_gpms_system.features.defense.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * GVPB tạo / sửa lịch phản biện cho sinh viên (chỉ áp dụng cho suất phản biện của GVPB đó, 2 GVPB độc lập).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScheduleExaminerReviewRequest {

    @NotNull(message = "REVIEW_DATE_NULL")
    LocalDate reviewDate;

    @NotNull(message = "REVIEW_START_TIME_NULL")
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewStartTime;

    @NotNull(message = "REVIEW_END_TIME_NULL")
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewEndTime;

    @NotBlank(message = "REVIEW_LOCATION_EMPTY")
    @Size(max = 255, message = "REVIEW_LOCATION_TOO_LONG")
    String reviewLocation;

    @Size(max = 10000, message = "DEFENSE_REVIEW_NOTE_TOO_LONG")
    String reviewNote;
}
