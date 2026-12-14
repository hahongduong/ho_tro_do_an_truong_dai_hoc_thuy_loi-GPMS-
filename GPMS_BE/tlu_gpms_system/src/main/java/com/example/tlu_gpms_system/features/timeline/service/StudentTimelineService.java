package com.example.tlu_gpms_system.features.timeline.service;

import com.example.tlu_gpms_system.features.timeline.dto.response.StudentTimelineResponse;

/**
 * Service dựng lộ trình 5 giai đoạn của sinh viên từ các mốc thời hạn chung của khoa.
 */
public interface StudentTimelineService {

    /**
     * Lộ trình của học kỳ hiện tại. Giai đoạn hiện tại chỉ tính theo thời gian:
     * là giai đoạn cuối cùng đã đến ngày bắt đầu; chưa giai đoạn nào bắt đầu thì là giai đoạn đầu tiên.
     */
    StudentTimelineResponse getCurrentTimeline();
}
