package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseMinutes;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DefenseMinutesRepository extends JpaRepository<DefenseMinutes, Long> {

    Optional<DefenseMinutes> findByDefenseAssignmentId(Long defenseAssignmentId);

    List<DefenseMinutes> findAllByDefenseAssignmentIdIn(Collection<Long> defenseAssignmentIds);
}
