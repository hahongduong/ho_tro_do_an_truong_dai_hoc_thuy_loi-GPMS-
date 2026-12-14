package com.example.tlu_gpms_system.features.score_config.dto.response;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Chi tiết rubric (A2): cây nhóm / tiêu chí + các cờ để FE bật / tắt nút.
 * Mọi cờ do BE tính (TemplateStatusRules), FE không tự suy luận lại.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplateResponse {

    UUID publicId;
    String name;
    EvaluationType type;

    // "Từ kỳ" (null = Nháp) và "Đến kỳ" (null = chưa xác định)
    TemplateSemesterResponse fromSemester;
    TemplateSemesterResponse toSemester;

    TemplateDisplayStatus displayStatus;
    String displayStatusName;

    // FE gửi lại khi lưu (A5) để chặn ghi đè
    Long version;

    BigDecimal totalWeight;
    Integer criteriaCount;

    // Số học kỳ đang gán rubric này / số phiếu chấm đã dùng rubric này
    Long semesterCount;
    Long sheetCount;

    // ----- Cờ thao tác -----
    Boolean canEdit;
    Boolean canApply;
    // Lý do chưa áp dụng được (VD "Tổng trọng số hiện là 90%, cần đúng 100%"); null khi áp dụng được
    String applyBlockedReason;
    // Sửa "Từ kỳ" chỉ khi chưa có phiếu; sửa "Đến kỳ" khi rubric chưa hết áp dụng
    Boolean canChangeFromSemester;
    Boolean canChangeToSemester;
    Boolean canCancelApply;
    Boolean canDelete;

    String createdByName;
    String updatedByName;

    @JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")
    LocalDateTime createdAt;

    @JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")
    LocalDateTime updatedAt;

    @Builder.Default
    List<EvaluationCriteriaGroupResponse> groups = new ArrayList<>();
}
