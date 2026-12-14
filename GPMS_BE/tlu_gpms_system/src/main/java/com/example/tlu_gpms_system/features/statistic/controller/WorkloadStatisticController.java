package com.example.tlu_gpms_system.features.statistic.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.statistic.dto.response.MyWorkloadResponse;
import com.example.tlu_gpms_system.features.statistic.dto.response.WorkloadStatisticResponse;
import com.example.tlu_gpms_system.features.statistic.service.WorkloadStatisticService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thống kê giờ đồ án của giáo viên (HĐA, hội đồng, phản biện)
 */
@RestController
@RequiredArgsConstructor
public class WorkloadStatisticController {

    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String EXPORT_FILE_NAME = "thong_ke_gio_do_an.xlsx";

    private final WorkloadStatisticService workloadStatisticService;

    /**
     * Trưởng bộ môn / Admin: thống kê cả khoa (majorId rỗng) hoặc theo ngành của sinh viên
     */
    @GetMapping("/statistic/workload")
    public APIResponse<WorkloadStatisticResponse> getWorkload(
            @RequestParam(name = "semesterId", required = false) String semesterId,
            @RequestParam(name = "majorId", required = false) String majorId
    ) {
        return APIResponse.<WorkloadStatisticResponse>builder()
                .code(1000)
                .data(workloadStatisticService.getWorkload(semesterId, majorId))
                .build();
    }

    /**
     * Xuất Excel theo mẫu: sheet "Cả khoa" và mỗi ngành một sheet (hoặc chỉ ngành đang chọn)
     */
    @GetMapping("/statistic/workload/export")
    public ResponseEntity<byte[]> exportWorkload(
            @RequestParam(name = "semesterId", required = false) String semesterId,
            @RequestParam(name = "majorId", required = false) String majorId
    ) {
        byte[] file = workloadStatisticService.exportWorkload(semesterId, majorId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(EXPORT_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    /**
     * Giáo viên xem thống kê giờ của chính mình
     */
    @GetMapping("/statistic/workload/me")
    public APIResponse<MyWorkloadResponse> getMyWorkload(
            @RequestParam(name = "semesterId", required = false) String semesterId
    ) {
        return APIResponse.<MyWorkloadResponse>builder()
                .code(1000)
                .data(workloadStatisticService.getMyWorkload(semesterId))
                .build();
    }
}
