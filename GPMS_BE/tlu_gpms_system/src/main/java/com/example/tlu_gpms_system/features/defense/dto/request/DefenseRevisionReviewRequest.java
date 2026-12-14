package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Size;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Thư ký / Chủ tịch duyệt bản sửa báo cáo sau bảo vệ.
 * decision chỉ nhận APPROVED hoặc RETURNED; RETURNED bắt buộc reviewNote (kiểm tra trong service).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseRevisionReviewRequest {

    @NotNull(message = "DEFENSE_REVISION_DECISION_INVALID")
    RevisionStatus decision;

    @Size(max = 10000, message = "DEFENSE_REVIEW_NOTE_TOO_LONG")
    String reviewNote;
}
