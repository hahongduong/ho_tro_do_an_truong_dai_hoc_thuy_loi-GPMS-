package com.example.tlu_gpms_system.features.advisor.repository;

import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdvisorTitleQuotaRepository extends JpaRepository<AdvisorTitleQuota, Long> {

    List<AdvisorTitleQuota> findBySemesterId(Long semesterId);

    List<AdvisorTitleQuota> findBySemesterIsNull();

    List<AdvisorTitleQuota> findBySemesterIdAndMajorId(Long semesterId, Long majorId);

    List<AdvisorTitleQuota> findBySemesterIsNullAndMajorId(Long majorId);

    List<AdvisorTitleQuota> findBySemesterIdAndMajorIsNull(Long semesterId);

    List<AdvisorTitleQuota> findBySemesterIsNullAndMajorIsNull();
}
