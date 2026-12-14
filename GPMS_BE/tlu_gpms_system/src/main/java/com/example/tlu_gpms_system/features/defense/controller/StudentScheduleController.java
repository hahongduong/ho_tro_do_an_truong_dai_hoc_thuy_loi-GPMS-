package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.StudentScheduleItemResponse;
import com.example.tlu_gpms_system.features.defense.service.StudentScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Sinh viên xem lịch chung: lịch phản biện với từng GVPB và ca bảo vệ trước Hội đồng.
 */
@RestController
@RequiredArgsConstructor
public class StudentScheduleController {

    private final StudentScheduleService studentScheduleService;

    @GetMapping("/student-schedule/my")
    public APIResponse<List<StudentScheduleItemResponse>> getMySchedule(
            @RequestParam(required = false) String semesterId) {
        return APIResponse.<List<StudentScheduleItemResponse>>builder()
                .code(1000)
                .message("Lấy lịch của sinh viên thành công")
                .data(studentScheduleService.getMySchedule(semesterId))
                .build();
    }
}
