package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.response.StudentScheduleItemResponse;

import java.util.List;

public interface StudentScheduleService {

    /**
     * Lịch chung của sinh viên đang đăng nhập: các suất phản biện và ca bảo vệ (Hội đồng đã công bố).
     */
    List<StudentScheduleItemResponse> getMySchedule(String semesterId);
}
