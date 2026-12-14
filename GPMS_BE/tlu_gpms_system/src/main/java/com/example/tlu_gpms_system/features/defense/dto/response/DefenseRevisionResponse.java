package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Yêu cầu chỉnh sửa báo cáo sau bảo vệ (màn sinh viên: banner + nộp; màn Thư ký / Chủ tịch: chi tiết + duyệt).
 * deadlineEndAt = null: kỳ chưa cấu hình mốc HOAN_THIEN_HO_SO_SAU_BAO_VE (hạn nộp sẽ được thông báo sau).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseRevisionResponse {

    UUID revisionPublicId;
    UUID defenseAssignmentPublicId;
    String councilCode;
    String councilName;
    String studentCode;
    String studentName;
    String topicName;

    String requirement;
    RevisionStatus status;

    LocalDateTime deadlineStartAt;
    LocalDateTime deadlineEndAt;
    // Sinh viên đang được nộp (đúng trạng thái và trong mốc)
    boolean submitOpen;
    // Người xem được duyệt (Thư ký / Chủ tịch, bản sửa đang chờ duyệt)
    boolean canReview;

    String revisedReportFile;
    String revisedReportFileName;
    String explanationFile;
    String explanationFileName;
    String studentNote;
    LocalDateTime submittedAt;

    String reviewerName;
    LocalDateTime reviewedAt;
    String reviewNote;

    List<DefenseRevisionHistoryResponse> histories;
}
