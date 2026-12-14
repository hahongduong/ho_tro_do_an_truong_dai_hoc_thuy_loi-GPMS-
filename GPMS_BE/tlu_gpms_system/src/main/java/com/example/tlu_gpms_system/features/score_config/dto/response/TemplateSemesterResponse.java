package com.example.tlu_gpms_system.features.score_config.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

// Học kỳ rút gọn trong khoảng áp dụng rubric ("Từ kỳ", "Đến kỳ", danh sách kỳ bị ảnh hưởng)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TemplateSemesterResponse {

    UUID publicId;
    String name;
}
