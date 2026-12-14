package com.example.tlu_gpms_system.features.registration.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ApproveRegistrationsRequest {

    /**
     * Danh sách publicId của các đơn đăng ký GVHD cần phê duyệt.
     * Hỗ trợ alias registrationIds, ids, studentPublicIds từ request body client.
     */
    @NotEmpty(message = "REGISTRATION_LIST_EMPTY")
    @JsonAlias({ "registrationIds", "ids", "studentPublicIds" })
    List<UUID> registrationPublicIds;
}
