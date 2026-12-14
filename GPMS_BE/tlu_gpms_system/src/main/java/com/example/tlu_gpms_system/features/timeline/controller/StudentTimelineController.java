package com.example.tlu_gpms_system.features.timeline.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.timeline.dto.response.StudentTimelineResponse;
import com.example.tlu_gpms_system.features.timeline.service.StudentTimelineService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class StudentTimelineController {

    StudentTimelineService studentTimelineService;

    /**
     * GET /student-timeline
     * Lộ trình 5 giai đoạn của học kỳ hiện tại cho thanh tiến trình của sinh viên.
     */
    @GetMapping("/student-timeline")
    public APIResponse<StudentTimelineResponse> getCurrentTimeline() {
        return APIResponse.<StudentTimelineResponse>builder()
                .code(1000)
                .data(studentTimelineService.getCurrentTimeline())
                .build();
    }
}
