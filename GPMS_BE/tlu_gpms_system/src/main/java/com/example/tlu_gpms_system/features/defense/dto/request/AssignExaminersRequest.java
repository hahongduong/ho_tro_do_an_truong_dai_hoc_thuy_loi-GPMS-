package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * Chủ tịch / Thư ký phân công 2 GVPB cho sinh viên (publicId của DefenseCouncilMember).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AssignExaminersRequest {

    @NotNull(message = "EXAMINER_MEMBER_1_NULL")
    UUID councilMemberPublicId1;

    @NotNull(message = "EXAMINER_MEMBER_2_NULL")
    UUID councilMemberPublicId2;
}
