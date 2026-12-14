package com.example.tlu_gpms_system.features.deadline.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.service.SemesterDeadlineService;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

/**
 * Controller phục vụ tính năng "Quản lý Kế hoạch & Mốc thời hạn (Deadline) Đồ án tốt nghiệp".
 * Hỗ trợ các endpoint chuẩn RESTful:
 * - /api/v1/deadlines
 * - /api/v1/deadlines/batch-update
 * - /api/v1/deadlines/init-semester
 */
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DeadlineController {

    SemesterDeadlineService semesterDeadlineService;

    /**
     * GET /api/v1/deadlines?semesterId={id}
     * Lấy danh sách toàn bộ các mốc thời hạn (chung cả khoa) theo học kỳ, gom nhóm theo 3 giai đoạn.
     */
    @GetMapping({"/api/v1/deadlines", "/api/v1/milestones"})
    public APIResponse<DeadlineGroupedResponse> getDeadlines(
            @RequestParam("semesterId") String semesterId
    ) {
        DeadlineGroupedResponse data = semesterDeadlineService.getDeadlines(semesterId);
        return APIResponse.<DeadlineGroupedResponse>builder()
                .code(1000)
                .data(data)
                .build();
    }

    /**
     * PUT /api/v1/deadlines/batch-update
     * Cập nhật thời gian bắt đầu và kết thúc cho danh sách mốc thời gian của một học kỳ.
     */
    @PutMapping({"/api/v1/deadlines/batch-update", "/api/v1/milestones/batch-update"})
    public APIResponse<Void> batchUpdateDeadlines(
            @RequestBody @Valid DeadlineBatchUpdateRequest request
    ) {
        semesterDeadlineService.batchUpdateDeadlines(request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật kế hoạch mốc thời hạn thành công")
                .build();
    }

    /**
     * POST /api/v1/deadlines/init-semester
     * Khởi tạo danh sách mốc thời hạn cho kỳ học mới dựa trên template mẫu.
     */
    @PostMapping({"/api/v1/deadlines/init-semester", "/api/v1/milestones/init-semester"})
    public APIResponse<Void> initSemester(
            @RequestBody @Valid InitSemesterDeadlinesRequest request
    ) {
        semesterDeadlineService.initSemesterDeadlines(request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Khởi tạo danh sách mốc thời hạn cho học kỳ thành công")
                .build();
    }
}

