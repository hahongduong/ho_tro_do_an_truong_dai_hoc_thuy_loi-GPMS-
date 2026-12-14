package com.example.tlu_gpms_system.features.registration.repository;

import com.example.tlu_gpms_system.features.registration.entity.AdvisorAssignmentLock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AdvisorAssignmentLockRepository extends JpaRepository<AdvisorAssignmentLock, Long> {

    boolean existsBySemesterIdAndMajorId(Long semesterId, Long majorId);

    // Có ngành nào trong danh sách đã chốt phân công GVHD ở học kỳ này chưa
    boolean existsBySemesterIdAndMajorIdIn(Long semesterId, Collection<Long> majorIds);

    // Toàn bộ khóa của học kỳ, fetch kèm ngành và người chốt để hiển thị
    @Query("""
            SELECT l FROM AdvisorAssignmentLock l
            JOIN FETCH l.major
            LEFT JOIN FETCH l.lockedBy
            WHERE l.semester.id = :semesterId
            """)
    List<AdvisorAssignmentLock> findAllWithDetailsBySemesterId(@Param("semesterId") Long semesterId);
}
