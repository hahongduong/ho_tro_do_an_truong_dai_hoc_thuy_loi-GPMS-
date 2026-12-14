package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseRevisionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DefenseRevisionHistoryRepository extends JpaRepository<DefenseRevisionHistory, Long> {

    // Lịch sử nộp, mới nhất trước
    List<DefenseRevisionHistory> findAllByRevisionIdOrderBySubmittedAtDesc(Long revisionId);

    Optional<DefenseRevisionHistory> findFirstByRevisionIdOrderBySubmittedAtDesc(Long revisionId);
}
