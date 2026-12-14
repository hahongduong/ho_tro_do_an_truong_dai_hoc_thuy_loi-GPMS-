package com.example.tlu_gpms_system.features.registration.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChangeCoSupervisorRequest {
    // Truyền UUID nếu gán/đổi GVHD 2, truyền null nếu muốn gỡ bỏ GVHD 2
    UUID coTeacherPublicId;
}

