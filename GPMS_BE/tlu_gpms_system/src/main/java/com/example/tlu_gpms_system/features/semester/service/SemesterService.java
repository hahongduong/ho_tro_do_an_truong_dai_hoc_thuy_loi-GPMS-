package com.example.tlu_gpms_system.features.semester.service;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterEvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SemesterService {

    PageResponse<SemesterResponse> getAll(String keyword, String status, Pageable pageable);

    SemesterResponse getByPublicId(UUID publicId);

    SemesterResponse getCurrentSemester();

    void update(UUID publicId, SemesterRequest request);

    /**
     * Tự động đồng bộ, thêm mới học kỳ và kích hoạt theo chu kỳ năm học
     */
    void autoSyncSemesters();

    /**
     * Lấy cấu hình khung thời gian học kỳ chuẩn
     */
    SemesterConfigResponse getSemesterConfig();

    /**
     * Cập nhật cấu hình khung thời gian học kỳ (áp dụng làm chuẩn cho các năm học tiếp theo)
     */
    SemesterConfigResponse updateSemesterConfig(SemesterConfigRequest request);

    /**
     * B1 - Rubric của học kỳ theo 3 loại phiếu (hướng dẫn / phản biện / hội đồng), kèm khoảng học kỳ áp dụng
     * của rubric. Chỉ xem: rubric của học kỳ đổi qua màn Cấu hình rubric ("Từ kỳ" - "Đến kỳ").
     */
    List<SemesterEvaluationTemplateResponse> getEvaluationTemplates(UUID publicId);

    // ----- Dùng nội bộ cho feature khác (account), không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Lấy entity học kỳ theo publicId, không có -> SEMESTER_NOT_FOUND
     */
    Semester getSemesterEntity(UUID publicId);

    /**
     * Học kỳ hiện tại (chứa ngày hôm nay, hoặc đang ONGOING). Chỉ đọc, không tự đồng bộ như getCurrentSemester()
     */
    Optional<Semester> findCurrentSemesterEntity();

    Semester resolveSemesterEntity(String semesterIdStr);

    Semester saveSemesterEntity(Semester semester);

    List<Semester> findOngoingSemesterEntities();

    // ----- Dùng nội bộ cho feature score_config, không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Đồng bộ cột rubric loại type của học kỳ sau khi rubric template đổi khoảng học kỳ (Áp dụng / Sửa kỳ / Hủy áp dụng):
     * - assignSemesterIds: học kỳ thuộc khoảng của template -> trỏ tới template
     * - clearSemesterIds : học kỳ rời khỏi khoảng -> null, chỉ khi đang trỏ tới template (không tự gán rubric khác)
     * Học kỳ đã có phiếu chấm loại type giữ nguyên rubric (ghi log WARN).
     * Phía score_config lấy SemesterService qua ObjectProvider vì SemesterServiceImpl đã phụ thuộc EvaluationTemplateService.
     */
    void syncEvaluationTemplate(EvaluationType type, EvaluationTemplate template,
                                Collection<Long> assignSemesterIds, Collection<Long> clearSemesterIds);

    /**
     * Các học kỳ có start_date >= fromDate (chỉ đọc). Dùng để tính các học kỳ thuộc khoảng áp dụng của rubric.
     */
    List<Semester> findSemesterEntitiesStartingFrom(LocalDate fromDate);
}

