package com.example.tlu_gpms_system.features.score_config.service;

import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface EvaluationTemplateService {

    // ----- API cấu hình rubric (Trưởng ngành) -----

    /**
     * A1 - Danh sách rubric của một loại phiếu: Nháp ở đầu, sau đó "Từ kỳ" bắt đầu muộn nhất đứng trước.
     */
    List<EvaluationTemplateSummaryResponse> getAll(EvaluationType type);

    /**
     * A2 - Chi tiết rubric: cây nhóm / tiêu chí + cờ thao tác.
     */
    EvaluationTemplateResponse getDetail(UUID publicId);

    /**
     * A3 - Tạo rubric Nháp trống, trả publicId để FE chuyển sang màn chi tiết.
     */
    UUID create(EvaluationTemplateCreationRequest request);

    /**
     * A4 - Nhân bản rubric (mọi trạng thái) thành rubric Nháp mới cùng loại, chép toàn bộ nhóm / tiêu chí.
     */
    UUID clone(UUID publicId);

    /**
     * A5 - Lưu tên + toàn bộ cây nhóm / tiêu chí. Chỉ khi Nháp, hoặc đã áp dụng (chưa hết áp dụng) mà chưa có phiếu chấm.
     * Nháp được lưu dở dang (tổng chưa đủ 100% / có nhóm trống); rubric đã áp dụng thì sau khi sửa vẫn phải hợp lệ.
     */
    void update(UUID publicId, EvaluationTemplateUpdateRequest request);

    /**
     * A6 - Xóa rubric Nháp cùng toàn bộ nhóm / tiêu chí.
     */
    void delete(UUID publicId);

    /**
     * A7 - Xem trước khi Áp dụng (rubric Nháp) hoặc Sửa kỳ áp dụng (rubric Sắp áp dụng / Đang áp dụng)
     * với khoảng [fromSemesterId, toSemesterId] (toSemesterId null = chưa xác định kỳ kết thúc):
     * học kỳ nào sẽ chuyển sang rubric này, học kỳ nào sẽ không còn rubric.
     * Kiểm tra R1–R3, R5 giống khi lưu, vi phạm thì trả lỗi tương ứng.
     */
    EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId);

    /**
     * A7' - Xem trước Hủy áp dụng: các học kỳ sẽ không còn rubric sau khi hủy.
     */
    EvaluationTemplateApplyPreviewResponse previewCancelApply(UUID publicId);

    /**
     * A8 - Áp dụng rubric Nháp (đủ 100%, nhóm nào cũng có tiêu chí) cho khoảng học kỳ [Từ kỳ, Đến kỳ],
     * gán rubric cho mọi học kỳ thuộc khoảng.
     */
    void apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request);

    /**
     * A9 - Sửa khoảng học kỳ của rubric Sắp áp dụng / Đang áp dụng.
     * "Từ kỳ" chỉ đổi được khi rubric chưa có phiếu chấm; kỳ đã có phiếu không được rời khoảng (R5).
     */
    void changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request);

    /**
     * A10 - Hủy áp dụng rubric Sắp áp dụng / Đang áp dụng chưa có phiếu chấm: quay về Nháp,
     * các học kỳ đang trỏ tới rubric này về null (không tự gán rubric khác).
     */
    void cancelApply(UUID publicId);

    // ----- Dùng nội bộ cho feature khác (semester), không gắn quyền: method gọi tới đã kiểm tra quyền -----

    /**
     * Rubric loại type đã áp dụng có khoảng học kỳ chứa học kỳ semester (so theo start_date).
     * Rỗng nếu kỳ không thuộc khoảng của rubric nào (R4). Dùng khi tạo học kỳ mới hoặc sửa start_date.
     */
    Optional<EvaluationTemplate> findEffectiveTemplate(EvaluationType type, Semester semester);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. Đã có thì không được đổi rubric loại đó của học kỳ.
     */
    boolean hasSheets(Long semesterId, EvaluationType type);

    /**
     * Trạng thái hiển thị của rubric tính theo ngày hôm nay (Nháp / Sắp áp dụng / Đang áp dụng / Hết áp dụng).
     */
    TemplateDisplayStatus resolveDisplayStatus(EvaluationTemplate template);

    // ----- Dùng nội bộ cho feature grade_capstone (chấm điểm), không gắn quyền -----

    /**
     * Tiêu chí của rubric (kèm nhóm), sắp theo thứ tự nhóm rồi thứ tự tiêu chí. Dùng để dựng phiếu chấm.
     */
    List<EvaluationCriteria> getCriteriaOfTemplate(Long templateId);

    /**
     * Số tiêu chí của từng rubric (key = templateId). Rubric không có tiêu chí không có trong map.
     */
    Map<Long, Integer> countCriteriaByTemplateIds(Collection<Long> templateIds);
}
