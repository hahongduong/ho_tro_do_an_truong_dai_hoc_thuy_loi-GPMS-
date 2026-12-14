package com.example.tlu_gpms_system.features.outline.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

/**
 * DTO yêu cầu phân công thủ công Giảng viên nhận xét cho danh sách sinh viên / đề tài.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ManualAssignCommentingLecturerRequest {

    // ID nội bộ (Long) của giảng viên nhận xét
    @NotNull(message = "COMMENTING_LECTURER_ID_REQUIRED")
    Long commentingLecturerId;

    // Hỗ trợ thêm UUID publicId đối ngoại nếu phía Client truyền UUID
    UUID commentingLecturerPublicId;

    // Danh sách ID nội bộ (Long) của sinh viên hoặc đề tài
    @NotEmpty(message = "STUDENT_OR_TOPIC_LIST_EMPTY")
    List<Long> studentOrTopicIds;

    // Hỗ trợ thêm danh sách UUID publicId nếu phía Client truyền UUID
    List<UUID> publicIds;
}

