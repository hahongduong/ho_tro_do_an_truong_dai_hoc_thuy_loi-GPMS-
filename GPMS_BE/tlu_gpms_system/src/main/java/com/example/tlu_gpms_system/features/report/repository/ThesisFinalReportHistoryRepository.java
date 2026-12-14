package com.example.tlu_gpms_system.features.report.repository;

import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisFinalReportHistoryRepository extends JpaRepository<ThesisFinalReportHistory, Long> {

    // Toàn bộ lịch sử các lần nộp báo cáo Final sắp theo thời gian nộp giảm dần
    List<ThesisFinalReportHistory> findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(Long finalReportId);

    // Lấy bản ghi nộp báo cáo Final gần nhất theo trạng thái (cập nhật kết quả thẩm định cho bản PENDING mới nhất)
    Optional<ThesisFinalReportHistory> findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
            Long finalReportId,
            FinalReportStatus status
    );
}

