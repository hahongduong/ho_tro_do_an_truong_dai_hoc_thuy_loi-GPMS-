package com.example.tlu_gpms_system.features.semester.repository;

import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SemesterConfigRepository extends JpaRepository<SemesterConfig, Long> {
    Optional<SemesterConfig> findFirstByOrderByIdAsc();
}
