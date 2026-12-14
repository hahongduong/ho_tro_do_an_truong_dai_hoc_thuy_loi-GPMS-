package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Bảng điểm bảo vệ realtime của 1 sinh viên (snapshot đầy đủ, không gửi delta) – Bước 14 Pha 1c.
 * Dùng chung cho REST GET /defense-score/{id} và WebSocket.
 * - version tăng dần theo mỗi lần đẩy, client bỏ qua bản tin có version nhỏ hơn bản đang giữ.
 * - scoreHidden = true: người xem là Ủy viên và chưa đủ 5/5 phiếu Hội đồng SUBMITTED -> điểm người khác bị ẩn.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DefenseScoreBoardResponse {

    UUID defenseAssignmentPublicId;
    long version;
    LocalDateTime updatedAt;
    DefenseStatus defenseStatus;

    DefenseScoreEntryResponse advisor;
    // GV đồng hướng dẫn (null nếu đề tài không có)
    DefenseScoreEntryResponse coAdvisor;
    List<DefenseScoreEntryResponse> examiners;
    List<DefenseScoreEntryResponse> council;

    int submittedCouncilCount;
    BigDecimal councilScore;
    BigDecimal finalScore;
    DefenseScoreResult result;
    // Có điểm lệch >= 1.5 (chỉ cảnh báo, vẫn được Hoàn tất bảo vệ)
    boolean hasDeviation;
    boolean scoreHidden;
}
