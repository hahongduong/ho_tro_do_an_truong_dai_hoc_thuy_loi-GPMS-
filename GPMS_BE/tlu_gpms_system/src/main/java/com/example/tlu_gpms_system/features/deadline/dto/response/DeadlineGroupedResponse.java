package com.example.tlu_gpms_system.features.deadline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

/**
 * DTO gom nhóm toàn bộ các mốc thời hạn theo 3 giai đoạn để phục vụ trực tiếp 3 Tabs trên giao diện Frontend:
 * - Tab 1: giaoNhanDeadlines (Giai đoạn 1: Giao nhận đồ án - Phạm vi toàn trường)
 * - Tab 2: thucHienDeadlines (Giai đoạn 2: Thực hiện đồ án - Phạm vi toàn trường)
 * - Tab 3: danhGiaDeadlines  (Giai đoạn 3: Đánh giá đồ án - Phạm vi theo từng chuyên ngành)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeadlineGroupedResponse {

    // Danh sách mốc giai đoạn 1: Giao nhận đồ án
    List<DeadlineResponse> giaoNhanDeadlines;

    // Danh sách mốc giai đoạn 2: Thực hiện đồ án
    List<DeadlineResponse> thucHienDeadlines;

    // Danh sách mốc giai đoạn 3: Đánh giá đồ án
    List<DeadlineResponse> danhGiaDeadlines;
}

