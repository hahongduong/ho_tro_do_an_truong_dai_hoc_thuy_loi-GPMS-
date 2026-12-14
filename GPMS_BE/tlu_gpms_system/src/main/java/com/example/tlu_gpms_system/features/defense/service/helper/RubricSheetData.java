package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Value object nội bộ: dữ liệu điền vào phiếu chấm tóm tắt Rubric (.docx) của GVPB / thành viên Hội đồng.
 * Chỉ tạo một lần rồi đưa cho RubricSheetDocxWriter, không qua Jackson nên chỉ cần @Getter @Builder.
 */
@Getter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RubricSheetData {

    // EXAMINER: phiếu cán bộ đọc phản biện; COUNCIL: phiếu thành viên Hội đồng
    EvaluationType type;

    String evaluatorName;
    String evaluatorOrganization;

    String studentName;
    String studentCode;
    String majorName;
    String className;
    String topicName;

    String generalComment;
    // Chỉ phiếu GVPB có 2 câu hỏi phản biện
    String question1;
    String question2;

    // Nhóm tiêu chí -> tiêu chí -> điểm đã chấm (thang 10)
    List<EvaluationSheetDetailResponse.CriteriaGroupDto> groups;

    // Tổng điểm phiếu (chưa làm tròn); null khi phiếu chưa nộp
    BigDecimal totalScore;

    // Ngày ký phiếu
    LocalDate signedDate;
}
