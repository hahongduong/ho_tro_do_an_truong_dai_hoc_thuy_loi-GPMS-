package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisOutlineHistoryRepository extends JpaRepository<ThesisOutlineHistory, Long> {

    // Toàn bộ lịch sử các lần nộp đề cương sắp theo thời gian nộp giảm dần
    @Query("""
            SELECT h FROM ThesisOutlineHistory h
            LEFT JOIN FETCH h.reviewer r
            LEFT JOIN FETCH r.account ra
            WHERE h.thesisOutline.id = :thesisOutlineId
            ORDER BY h.submittedAt DESC, h.id DESC
            """)
    List<ThesisOutlineHistory> findAllByThesisOutlineIdOrderBySubmittedAtDesc(
            @Param("thesisOutlineId") Long thesisOutlineId
    );

    // Lấy bản ghi nộp đề cương gần nhất theo trạng thái (dùng để cập nhật kết quả thẩm định cho bản PENDING mới nhất)
    Optional<ThesisOutlineHistory> findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
            Long thesisOutlineId,
            OutlineStatus status
    );

    // Lấy bản ghi nộp đề cương gần nhất của đề cương
    Optional<ThesisOutlineHistory> findFirstByThesisOutlineIdOrderBySubmittedAtDesc(Long thesisOutlineId);
}

