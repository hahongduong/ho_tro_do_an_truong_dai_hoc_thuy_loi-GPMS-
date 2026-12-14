package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Hội đồng mà giảng viên đang đăng nhập là thành viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MyCouncilResponse {

    UUID councilPublicId;
    String code;
    String name;
    UUID semesterPublicId;
    String semesterName;
    String majorCode;
    String majorName;
    String location;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    CouncilStatus status;
    CouncilMemberRole myRole;
    int studentCount;
}
