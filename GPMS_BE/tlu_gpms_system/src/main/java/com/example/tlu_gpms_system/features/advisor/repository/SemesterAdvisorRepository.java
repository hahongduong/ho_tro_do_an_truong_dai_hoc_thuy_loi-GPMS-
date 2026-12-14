package com.example.tlu_gpms_system.features.advisor.repository;

import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SemesterAdvisorRepository extends JpaRepository<SemesterAdvisor, Long> {

    Optional<SemesterAdvisor> findByPublicId(UUID publicId);

    Optional<SemesterAdvisor> findBySemesterIdAndTeacherId(Long semesterId, Long teacherId);

    @Query("SELECT sa FROM SemesterAdvisor sa WHERE sa.semester.id = :semesterId AND sa.teacher.id IN :teacherIds")
    List<SemesterAdvisor> findBySemesterIdAndTeacherIdIn(
            @Param("semesterId") Long semesterId,
            @Param("teacherIds") Collection<Long> teacherIds
    );

    List<SemesterAdvisor> findAllBySemesterId(Long semesterId);

    List<SemesterAdvisor> findAllByTeacherId(Long teacherId);

    void deleteAllByTeacherId(Long teacherId);

    @Query("""
            SELECT sa FROM SemesterAdvisor sa
            JOIN FETCH sa.teacher t
            JOIN FETCH t.account ta
            LEFT JOIN FETCH t.major tm
            LEFT JOIN FETCH t.academicTitle
            WHERE sa.semester.id = :semesterId AND sa.status = 'ACTIVE'
            """)
    List<SemesterAdvisor> findAllActiveWithTeacherDetailsBySemesterId(@Param("semesterId") Long semesterId);

//    @Query("""
//            SELECT sa FROM SemesterAdvisor sa
//            JOIN FETCH sa.teacher t
//            JOIN FETCH t.account ta
//            WHERE sa.semester.id = :semesterId AND sa.teacher.publicId = :teacherPublicId
//            """)
//    Optional<SemesterAdvisor> findBySemesterIdAndTeacherPublicId(
//            @Param("semesterId") Long semesterId,
//            @Param("teacherPublicId") UUID teacherPublicId
//    );

    @Query("""
        SELECT sa FROM SemesterAdvisor sa
        JOIN FETCH sa.teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.academicTitle
        WHERE sa.semester.id = :semesterId
          AND t.publicId = :teacherPublicId
        """)
    Optional<SemesterAdvisor> findBySemesterIdAndTeacherPublicId(
            @Param("semesterId") Long semesterId,
            @Param("teacherPublicId") UUID teacherPublicId
    );
}
