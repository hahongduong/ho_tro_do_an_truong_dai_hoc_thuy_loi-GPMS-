package com.example.tlu_gpms_system.features.outline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * DTO trả về thông tin Giảng viên Nhận xét kèm số lượng sinh viên đang được phân công nhận xét.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CommentingLecturerResponseDTO {

    Long id;

    UUID publicId;

    String code;

    String fullName;

    String title;

    String email;

    String phone;

    String department;

    String organization;

    Long currentCommentingCount;
}

