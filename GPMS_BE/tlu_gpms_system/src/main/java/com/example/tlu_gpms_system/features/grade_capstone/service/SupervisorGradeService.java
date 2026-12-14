package com.example.tlu_gpms_system.features.grade_capstone.service;

import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.AdvisorGradeTopicListResponse;
import com.example.tlu_gpms_system.features.grade_capstone.dto.response.EvaluationSheetResponse;

import java.util.UUID;

// Chấm điểm hướng dẫn (GVHD chính chấm phiếu ADVISOR)
public interface SupervisorGradeService {

    // C1 - Danh sách đề tài GVHD chính cần chấm trong học kỳ (bỏ trống semesterId = học kỳ đang diễn ra)
    AdvisorGradeTopicListResponse getTopics(UUID semesterPublicId);

    // C2 - Mở phiếu chấm của đề tài: đã có thì trả phiếu, chưa có thì tạo phiếu DRAFT
    EvaluationSheetResponse openSheet(UUID topicPublicId);

    // C3 - Chi tiết phiếu chấm
    EvaluationSheetResponse getSheet(UUID sheetPublicId);

    // C4 - Lưu nháp (thay toàn bộ danh sách điểm)
    void saveDraft(UUID sheetPublicId, EvaluationSheetRequest request);

    // C5 - Nộp phiếu: lưu nội dung gửi lên, tính điểm hướng dẫn, khóa phiếu
    EvaluationSheetResponse submit(UUID sheetPublicId, EvaluationSheetRequest request);
}
