package com.example.tlu_gpms_system.features.grade_capstone.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.StudentScoreResponse;
import com.example.tlu_gpms_system.features.grade_capstone.service.StudentScoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Sinh viên xem điểm đồ án của mình
@RestController
@RequiredArgsConstructor
public class StudentScoreController {

    private final StudentScoreService studentScoreService;

    // S1 - Điểm Hướng dẫn / Phản biện / Hội đồng, trọng số và điểm Tổng kết; bỏ trống semesterId = học kỳ đang diễn ra
    @GetMapping("/thesis-score/my-score")
    public APIResponse<StudentScoreResponse> getMyScore(
            @RequestParam(name = "semesterId", required = false) UUID semesterId) {
        return APIResponse.<StudentScoreResponse>builder()
                .code(1000)
                .data(studentScoreService.getMyScore(semesterId))
                .build();
    }
}
