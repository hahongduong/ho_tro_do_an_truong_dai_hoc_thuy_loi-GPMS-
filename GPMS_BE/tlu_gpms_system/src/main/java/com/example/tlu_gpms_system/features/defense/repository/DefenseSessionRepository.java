package com.example.tlu_gpms_system.features.defense.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.example.tlu_gpms_system.features.defense.entity.DefenseSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseSessionRepository extends JpaRepository<DefenseSession, Long> {

    Optional<DefenseSession> findByPublicId(UUID publicId);

    // Ca của Hội đồng theo ngày, giờ bắt đầu
    List<DefenseSession> findAllByCouncilIdOrderBySessionDateAscStartTimeAscIdAsc(Long councilId);

    boolean existsByCouncilIdAndNameIgnoreCase(Long councilId, String name);

    // Chỉ lấy id Hội đồng của ca, dùng để khóa trước khi đọc dữ liệu
    @Query("SELECT s.council.id FROM DefenseSession s WHERE s.publicId = :publicId")
    Optional<Long> findCouncilIdByPublicId(@Param("publicId") UUID publicId);
}
