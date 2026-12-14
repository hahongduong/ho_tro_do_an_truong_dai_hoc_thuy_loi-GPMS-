package com.example.tlu_gpms_system.features.deadline.repository;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý các mốc thời hạn thực tế theo học kỳ (SemesterDeadline).
 * Mọi mốc áp dụng chung cả khoa: mỗi (học kỳ, mốc) chỉ có một bản ghi.
 */
@Repository
public interface SemesterDeadlineRepository extends JpaRepository<SemesterDeadline, Long> {

    // Tìm mốc theo publicId UUID
    Optional<SemesterDeadline> findByPublicId(UUID publicId);

    // Lấy danh sách các mốc theo danh sách publicIds (phục vụ batch update)
    List<SemesterDeadline> findAllByPublicIdIn(List<UUID> publicIds);

    // Kiểm tra học kỳ đã được khởi tạo mốc thời hạn chưa
    boolean existsBySemesterId(Long semesterId);

    // Tìm mốc theo học kỳ và template
    Optional<SemesterDeadline> findFirstBySemesterIdAndTemplateIdOrderByIdAsc(Long semesterId, Long templateId);

    // Tìm mốc theo học kỳ và mã template
    @Query("""
        SELECT sd FROM SemesterDeadline sd
        JOIN FETCH sd.template t
        WHERE sd.semester.id = :semesterId
          AND t.code = :templateCode
        ORDER BY sd.id ASC
    """)
    List<SemesterDeadline> findBySemesterIdAndTemplateCode(
            @Param("semesterId") Long semesterId,
            @Param("templateCode") String templateCode
    );

    /**
     * Lấy toàn bộ mốc của học kỳ, JOIN FETCH template trong 1 câu SQL để tránh N+1 query,
     * sắp xếp theo giai đoạn (stage) và thứ tự hiển thị (orderIndex).
     */
    @Query("""
        SELECT m FROM SemesterDeadline m
        JOIN FETCH m.template t
        WHERE m.semester.id = :semesterId
        ORDER BY t.stage ASC, t.orderIndex ASC, m.id ASC
    """)
    List<SemesterDeadline> findAllBySemesterId(@Param("semesterId") Long semesterId);
}
