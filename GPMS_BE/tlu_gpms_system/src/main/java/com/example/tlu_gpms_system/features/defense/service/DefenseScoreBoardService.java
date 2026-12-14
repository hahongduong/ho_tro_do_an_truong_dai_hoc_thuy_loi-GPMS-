package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.enums.ScoreBoardAccess;

import java.util.List;
import java.util.UUID;

/**
 * BƯỚC 14 – Pha 1c (Inter 3): Bảng điểm bảo vệ realtime (REST tải lần đầu + WebSocket STOMP).
 * Người xem: thành viên đúng Hội đồng, TBM đúng ngành, ADMIN. Sinh viên / người ngoài Hội đồng bị từ chối.
 */
public interface DefenseScoreBoardService {

    // Snapshot bảng điểm theo quyền của người đang đăng nhập (REST GET /defense-score/{id})
    DefenseScoreBoardResponse getScoreBoard(UUID defenseAssignmentPublicId);

    // Bảng điểm của mọi sinh viên đã đạt phản biện trong Hội đồng (màn Tổng hợp), cùng quy tắc xem điểm
    List<CouncilScoreSummaryItemResponse> getCouncilScoreBoards(UUID councilPublicId);

    /**
     * Mức xem của người đang đăng nhập (dùng khi kiểm tra frame SUBSCRIBE). Không có quyền -> AppException FORBIDDEN.
     */
    ScoreBoardAccess resolveAccess(UUID defenseAssignmentPublicId);

    /**
     * Đẩy snapshot mới (version + 1) của sinh viên có đề tài topicId: bản ẩn điểm lên topic chung,
     * bản đầy đủ qua kênh riêng của người được xem đầy đủ. Gọi sau commit, không đặt @PreAuthorize.
     */
    void broadcastByTopicId(Long topicId);
}
