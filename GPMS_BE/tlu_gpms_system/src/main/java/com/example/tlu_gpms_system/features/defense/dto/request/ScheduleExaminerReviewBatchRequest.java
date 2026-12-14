package com.example.tlu_gpms_system.features.defense.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * GVPB xếp 1 lịch phản biện CHUNG cho nhiều sinh viên mình phản biện trong 1 Hội đồng
 * (không đụng lịch của GVPB còn lại).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScheduleExaminerReviewBatchRequest {

    @NotEmpty(message = "REVIEW_STUDENTS_EMPTY")
    List<@NotNull(message = "REVIEW_STUDENTS_EMPTY") UUID> examinerAssignmentPublicIds;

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

    // Phần lịch (không gồm danh sách sinh viên), dùng cho các bước kiểm tra giờ / trùng lịch trong service
    public ScheduleExaminerReviewRequest toScheduleRequest() {
        return ScheduleExaminerReviewRequest.builder()
                .reviewDate(reviewDate)
                .reviewStartTime(reviewStartTime)
                .reviewEndTime(reviewEndTime)
                .reviewLocation(reviewLocation)
                .reviewNote(reviewNote)
                .build();
    }
}
