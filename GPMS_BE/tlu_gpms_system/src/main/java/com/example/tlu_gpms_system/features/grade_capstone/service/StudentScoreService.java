package com.example.tlu_gpms_system.features.grade_capstone.service;

import com.example.tlu_gpms_system.features.grade_capstone.dto.response.StudentScoreResponse;

import java.util.UUID;

// Sinh viên xem điểm đồ án của mình
public interface StudentScoreService {

    // S1 - Điểm 3 nhóm + trọng số + điểm Tổng kết của đề tài sinh viên trong học kỳ (bỏ trống = học kỳ đang diễn ra)
    StudentScoreResponse getMyScore(UUID semesterPublicId);
}
