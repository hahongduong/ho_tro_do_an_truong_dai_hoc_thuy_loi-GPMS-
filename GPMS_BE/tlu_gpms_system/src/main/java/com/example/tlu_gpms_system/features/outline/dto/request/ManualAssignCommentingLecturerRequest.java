package com.example.tlu_gpms_system.features.outline.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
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
    Long commentingLecturerId;

    // Hỗ trợ thêm UUID publicId đối ngoại nếu phía Client truyền UUID
    UUID commentingLecturerPublicId;

    // Danh sách ID nội bộ (Long) của sinh viên hoặc đề tài
    List<Long> studentOrTopicIds;

    // Hỗ trợ thêm danh sách UUID publicId nếu phía Client truyền UUID
    List<UUID> publicIds;

    // Bắt buộc có giảng viên nhận xét: truyền ID nội bộ hoặc UUID publicId đều được
    @JsonIgnore
    @AssertTrue(message = "COMMENTING_LECTURER_ID_REQUIRED")
    public boolean isCommentingLecturerProvided() {
        return commentingLecturerId != null || commentingLecturerPublicId != null;
    }

    // Bắt buộc có ít nhất một sinh viên/đề tài: truyền danh sách ID nội bộ hoặc danh sách UUID publicId đều được
    @JsonIgnore
    @AssertTrue(message = "STUDENT_OR_TOPIC_LIST_EMPTY")
    public boolean isStudentOrTopicProvided() {
        return (studentOrTopicIds != null && !studentOrTopicIds.isEmpty())
                || (publicIds != null && !publicIds.isEmpty());
    }
}
