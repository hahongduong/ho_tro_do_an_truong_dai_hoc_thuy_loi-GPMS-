package com.example.tlu_gpms_system.features.defense.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseCouncilRepository extends JpaRepository<DefenseCouncil, Long> {

    Optional<DefenseCouncil> findByPublicId(UUID publicId);

    List<DefenseCouncil> findAllBySemesterIdAndMajorIdOrderByCodeAsc(Long semesterId, Long majorId);

    int countBySemesterIdAndMajorId(Long semesterId, Long majorId);

    boolean existsBySemesterIdAndCode(Long semesterId, String code);

    long countBySemesterIdAndMajorIdAndStatus(Long semesterId, Long majorId, CouncilStatus status);

    @Query("SELECT c FROM DefenseCouncil c JOIN FETCH c.major m JOIN FETCH c.semester s WHERE c.publicId = :publicId")
    Optional<DefenseCouncil> findWithDetailsByPublicId(@Param("publicId") UUID publicId);

    // Chỉ lấy id (không nạp entity) để khóa trước khi đọc dữ liệu
    @Query("SELECT c.id FROM DefenseCouncil c WHERE c.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT c.id FROM DefenseCouncil c WHERE c.semester.id = :semesterId AND c.major.id = :majorId ORDER BY c.id")
    List<Long> findIdsBySemesterIdAndMajorId(@Param("semesterId") Long semesterId, @Param("majorId") Long majorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM DefenseCouncil c WHERE c.id = :id")
    Optional<DefenseCouncil> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT c.id FROM DefenseCouncil c WHERE c.semester.id = :semesterId ORDER BY c.id")
    List<Long> findIdsBySemesterId(@Param("semesterId") Long semesterId);

    @Query("SELECT c.semester.id FROM DefenseCouncil c WHERE c.publicId = :publicId")
    Optional<Long> findSemesterIdByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT c.id FROM DefenseCouncil c WHERE c.status = :status ORDER BY c.id")
    List<Long> findIdsByStatus(@Param("status") CouncilStatus status);
}
