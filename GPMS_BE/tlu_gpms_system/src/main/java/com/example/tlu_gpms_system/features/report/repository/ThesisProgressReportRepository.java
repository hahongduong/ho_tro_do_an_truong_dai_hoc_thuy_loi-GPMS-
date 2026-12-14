package com.example.tlu_gpms_system.features.report.repository;

import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisProgressReportRepository extends JpaRepository<ThesisProgressReport, Long> {

    // Tìm phiếu theo dõi tiến độ theo ID đề tài kèm thông tin GVHD nộp phiếu
    @Query("""
            SELECT p FROM ThesisProgressReport p
            JOIN FETCH p.thesisTopic t
            LEFT JOIN FETCH p.supervisor sp
            LEFT JOIN FETCH sp.account spa
            WHERE t.id = :thesisTopicId
            """)
    Optional<ThesisProgressReport> findByThesisTopicId(@Param("thesisTopicId") Long thesisTopicId);

    // Lấy danh sách phiếu theo dõi tiến độ theo tập ID đề tài (tránh N+1 khi load danh sách cho GVHD)
    @Query("""
            SELECT p FROM ThesisProgressReport p
            JOIN FETCH p.thesisTopic t
            LEFT JOIN FETCH p.supervisor sp
            LEFT JOIN FETCH sp.account spa
            WHERE t.id IN :topicIds
            """)
    List<ThesisProgressReport> findAllByThesisTopicIdIn(@Param("topicIds") Collection<Long> topicIds);

    // Kiểm tra đề tài đã được GVHD nộp phiếu theo dõi tiến độ hay chưa
    boolean existsByThesisTopicId(Long thesisTopicId);
}

