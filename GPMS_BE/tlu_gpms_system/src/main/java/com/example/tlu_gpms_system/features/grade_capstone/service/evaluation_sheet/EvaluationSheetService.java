package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet;

import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;

import java.util.Collection;
import java.util.Map;

/**
 * Truy vấn phiếu chấm cho feature khác (score_config, semester).
 * Chỉ đọc, không gắn quyền: method gọi tới đã kiểm tra quyền.
 */
public interface EvaluationSheetService {

    /**
     * Rubric đã có phiếu chấm nào dùng chưa. Đã có thì không được sửa nội dung / đổi ngày / hủy áp dụng / xóa.
     */
    boolean existsByTemplate(Long templateId);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. Đã có thì không được đổi rubric loại đó của học kỳ.
     */
    boolean existsBySemesterAndType(Long semesterId, EvaluationType type);

    /**
     * Số phiếu chấm theo từng rubric (key = templateId). Rubric chưa có phiếu không có trong map.
     */
    Map<Long, Long> countByTemplateIds(Collection<Long> templateIds);
}
