package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;

import java.math.BigDecimal;

/**
 * Cập nhật điểm tổng hợp của đề tài (bảng thesis_score) cho mọi phần chấm (Hướng dẫn, Phản biện, Hội đồng).
 * Không phải API: chỉ được gọi từ các service chấm điểm, không gắn @PreAuthorize.
 *
 * Các phần chấm KHÔNG tự đọc rồi save ThesisScore, mà phải gọi qua service này để:
 * - không ghi đè điểm của phần khác (mỗi lần cập nhật đều khóa dòng rồi mới ghi);
 * - không lỗi trùng khi hai phần cùng tạo dòng điểm lần đầu;
 * - finalScore KHÔNG tính ở đây: điểm Tổng kết theo QĐ1305 do phần bảo vệ (defense) tính và ghi.
 *
 * Thứ tự khóa: defense_assignment (nếu đề tài đã gán Hội đồng) -> phiếu chấm -> ThesisScore, để không bị deadlock.
 * Gọi TRƯỚC khi sửa dòng thesis_topic trong cùng transaction: dòng điểm được tạo trong transaction riêng,
 * khóa ngoại tới thesis_topic phải đọc được dòng đề tài, nếu transaction ngoài đang khóa dòng đó thì sẽ tự chờ chính mình.
 */
public interface ThesisScoreService {

    /**
     * Ghi điểm Hướng dẫn (đã làm tròn 1 chữ số). Chạy trong transaction của phần nộp phiếu.
     * Không tính finalScore: phần gọi tự xét lại điểm bảo vệ (QĐ1305) sau khi ghi.
     */
    void updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore);

    /**
     * Khóa dòng điểm của đề tài (chưa có thì tạo) tới hết transaction của nơi gọi.
     * Gọi trước khi đọc ThesisScore để sửa: lần đọc sau trong cùng transaction dùng đúng bản đã khóa.
     */
    void lockScore(ThesisTopic topic);
}
