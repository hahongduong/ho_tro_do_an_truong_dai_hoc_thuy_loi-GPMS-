package com.example.tlu_gpms_system.features.faculty.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MajorHeadRequest {

    // id tài khoản giáo viên trong trường thuộc ngành được gán
    Long accountId;

    // id hồ sơ giáo viên (bảng teacher); FE có thể truyền teacherId hoặc accountId
    Long teacherId;
}
