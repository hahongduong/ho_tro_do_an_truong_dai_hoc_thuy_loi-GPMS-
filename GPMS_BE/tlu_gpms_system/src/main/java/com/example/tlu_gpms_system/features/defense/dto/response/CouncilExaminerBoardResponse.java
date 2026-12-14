package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Bảng phân công GVPB của 1 Hội đồng (thành viên Hội đồng được xem; chỉ Chủ tịch / Thư ký được phân công).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilExaminerBoardResponse {

    UUID councilPublicId;
    String code;
    String name;
    String majorName;
    String location;
    LocalDateTime defenseStartTime;
    LocalDateTime defenseEndTime;
    CouncilStatus status;

    // Vai trò của giảng viên đang đăng nhập trong Hội đồng
    CouncilMemberRole myRole;
    // publicId bản ghi thành viên Hội đồng của giảng viên đang đăng nhập (để FE gắn nhãn "Bạn" đúng người)
    UUID myMemberPublicId;
    // Là Chủ tịch / Thư ký và Hội đồng đã công bố
    boolean canAssignExaminers;

    List<DefenseCouncilResponse.MemberDetailDto> members;
    List<CouncilStudentExaminerResponse> students;
}
