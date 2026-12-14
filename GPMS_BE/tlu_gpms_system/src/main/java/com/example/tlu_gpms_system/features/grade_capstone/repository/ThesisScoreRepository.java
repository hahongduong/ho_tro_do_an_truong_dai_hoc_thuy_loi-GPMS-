package com.example.tlu_gpms_system.features.grade_capstone.repository;

import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThesisScoreRepository extends JpaRepository<ThesisScore, Long> {

    Optional<ThesisScore> findByThesisTopicId(Long thesisTopicId);

    /**
     * Đề tài đã có dòng điểm tổng hợp chưa (đọc thường, không khóa).
     */
    boolean existsByThesisTopicId(Long thesisTopicId);

    /**
     * Đọc và khóa dòng điểm tổng hợp (SELECT ... FOR UPDATE) để các phần chấm cập nhật lần lượt.
     * Chỉ gọi khi dòng đã tồn tại: khóa dòng chưa có chỉ tạo gap lock, hai request cùng INSERT sẽ bị deadlock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ThesisScore s WHERE s.thesisTopic.id = :thesisTopicId")
    Optional<ThesisScore> findByThesisTopicIdForUpdate(@Param("thesisTopicId") Long thesisTopicId);

    // Điểm tổng hợp của nhiều đề tài (màn danh sách feature defense)
    List<ThesisScore> findAllByThesisTopicIdIn(Collection<Long> thesisTopicIds);
}
