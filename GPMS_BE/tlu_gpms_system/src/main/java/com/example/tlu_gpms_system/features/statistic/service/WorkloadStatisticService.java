package com.example.tlu_gpms_system.features.statistic.service;

import com.example.tlu_gpms_system.features.statistic.dto.response.MyWorkloadResponse;
import com.example.tlu_gpms_system.features.statistic.dto.response.WorkloadStatisticResponse;

public interface WorkloadStatisticService {

    /**
     * Thống kê giờ đồ án của giáo viên trong học kỳ (Trưởng bộ môn / Admin).
     * majorId rỗng = cả khoa (mọi ngành trong khoa của Trưởng bộ môn);
     * có majorId = chỉ tính công việc với sinh viên thuộc ngành đó.
     */
    WorkloadStatisticResponse getWorkload(String semesterId, String majorId);

    /**
     * File Excel: majorId rỗng = sheet "Cả khoa" và mỗi ngành một sheet; có majorId = chỉ sheet ngành đó
     */
    byte[] exportWorkload(String semesterId, String majorId);

    /**
     * Thống kê giờ của chính giáo viên đang đăng nhập (mọi ngành sinh viên, kèm tách theo ngành)
     */
    MyWorkloadResponse getMyWorkload(String semesterId);
}
