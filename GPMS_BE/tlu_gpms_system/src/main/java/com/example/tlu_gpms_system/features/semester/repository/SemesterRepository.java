package com.example.tlu_gpms_system.features.semester.repository;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SemesterRepository extends JpaRepository<Semester, Long> {

    Optional<Semester> findByPublicId(UUID publicId);

    Optional<Semester> findByName(String name);

    boolean existsByName(String name);

    boolean existsByNameAndPublicIdNot(String name, UUID publicId);

    Optional<Semester> findFirstByStatus(SemesterStatus status);

    // Các học kỳ bắt đầu từ ngày fromDate trở đi (dùng để tính các học kỳ thuộc khoảng áp dụng của rubric)
    List<Semester> findByStartDateGreaterThanEqual(LocalDate fromDate);

    @Query("SELECT s FROM Semester s WHERE :date BETWEEN s.startDate AND s.endDate")
    Optional<Semester> findSemesterByDate(@Param("date") LocalDate date);

    @Query("""
        SELECT s FROM Semester s
        WHERE (:excludePublicId IS NULL OR s.publicId != :excludePublicId)
          AND s.startDate <= :endDate
          AND s.endDate >= :startDate
    """)
    List<Semester> findOverlappingSemesters(
            @Param("excludePublicId") UUID excludePublicId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query(value = """
        SELECT s FROM Semester s
        WHERE (:keyword IS NULL OR :keyword = '' OR LOWER(s.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:status IS NULL OR s.status = :status)
    """,
    countQuery = """
        SELECT COUNT(s) FROM Semester s
        WHERE (:keyword IS NULL OR :keyword = '' OR LOWER(s.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:status IS NULL OR s.status = :status)
    """)
    Page<Semester> findAllWithFilter(
        @Param("keyword") String keyword,
        @Param("status") SemesterStatus status,
        Pageable pageable
    );
}
