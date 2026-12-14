package com.example.tlu_gpms_system.features.account.repository;

import com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    String TEACHER_LIST_FILTER = """
            FROM Teacher t
            JOIN t.account a
            LEFT JOIN t.major m
            WHERE a.status = true
              AND (:keyword IS NULL
                   OR LOWER(COALESCE(t.teacherCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(a.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(a.phone, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(t.organization, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(m.name, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:majorId IS NULL OR m.publicId = :majorId)
              AND (:unitType IS NULL
                   OR (:unitType = 'INTERNAL' AND (t.organization = 'Trường Đại học Thủy lợi' OR a.email LIKE '%@tlu.edu.vn'))
                   OR (:unitType = 'EXTERNAL' AND (t.organization <> 'Trường Đại học Thủy lợi' AND a.email NOT LIKE '%@tlu.edu.vn')))
              AND (:allMajors = true OR (m.id IS NOT NULL AND m.id IN :majorIds) OR (t.organization <> 'Trường Đại học Thủy lợi' AND a.email NOT LIKE '%@tlu.edu.vn'))
              AND (:targetSemesterId IS NULL OR :isAssigned IS NULL
                   OR (:isAssigned = true AND EXISTS (
                       SELECT 1 FROM SemesterAdvisor sa
                       WHERE sa.teacher.id = t.id
                         AND sa.semester.id = :targetSemesterId
                         AND (sa.status = com.example.tlu_gpms_system.common.enums.ActiveStatus.ACTIVE OR sa.status IS NULL)
                   ))
                   OR (:isAssigned = false AND NOT EXISTS (
                       SELECT 1 FROM SemesterAdvisor sa
                       WHERE sa.teacher.id = t.id
                         AND sa.semester.id = :targetSemesterId
                         AND (sa.status = com.example.tlu_gpms_system.common.enums.ActiveStatus.ACTIVE OR sa.status IS NULL)
                   )))
            """;

    @Query(value = "SELECT t " + TEACHER_LIST_FILTER,
           countQuery = "SELECT COUNT(t) " + TEACHER_LIST_FILTER)
    @EntityGraph(attributePaths = {"account", "major"})
    Page<Teacher> findAllTeachers(
            @Param("targetSemesterId") Long targetSemesterId,
            @Param("keyword") String keyword,
            @Param("majorId") UUID majorId,
            @Param("unitType") String unitType,
            @Param("isAssigned") Boolean isAssigned,
            @Param("allMajors") boolean allMajors,
            @Param("majorIds") Collection<Long> majorIds,
            Pageable pageable
    );

    @Query("SELECT t FROM Teacher t JOIN FETCH t.account a LEFT JOIN FETCH a.roles LEFT JOIN FETCH t.major m WHERE a.email = :email")
    Optional<Teacher> findByEmail(@Param("email") String email);

    Optional<Teacher> findByTeacherCode(String teacherCode);

    Optional<Teacher> findByPublicId(UUID publicId);

    boolean existsByTeacherCode(String teacherCode);

    boolean existsByTeacherCodeAndIdNot(String teacherCode, Long id);

    // Lấy 1 lần hồ sơ giáo viên theo danh sách account (tránh N+1)
    @Query("SELECT t FROM Teacher t JOIN FETCH t.account LEFT JOIN FETCH t.major WHERE t.account.id IN :accountIds")
    List<Teacher> findAllByAccountIdIn(@Param("accountIds") Collection<Long> accountIds);

    //--------------------------------------Dương------------------------------------
    @Query("SELECT COUNT(t) FROM Teacher t WHERE t.major = :major")
    long countByMajor(@Param("major") Major major);

    @Query("SELECT COUNT(t) FROM Teacher t WHERE t.major.faculty = :faculty")
    long countByMajorFaculty(@Param("faculty") Faculty faculty);

    @Query("SELECT COUNT(t) FROM Teacher t JOIN t.account a WHERE t.major.faculty = :faculty AND a.status = true")
    long countActiveTeachersByFaculty(@Param("faculty") Faculty faculty);

    @Query("SELECT COUNT(t) FROM Teacher t JOIN t.account a WHERE t.major = :major AND a.status = true")
    long countActiveTeachersByMajor(@Param("major") Major major);

    @Query("SELECT t FROM Teacher t JOIN FETCH t.account a LEFT JOIN FETCH t.major m " +
           "WHERE a.status = true AND t.organization = '" + TeacherOrganization.TLU_NAME + "' " +
           "ORDER BY a.firstName, a.lastName")
    List<Teacher> findActiveInternalTeachers();

    @Query("""
        SELECT t FROM Teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.major m
        LEFT JOIN FETCH t.academicTitle
        WHERE a.status = true
        ORDER BY t.id DESC
    """)
    List<Teacher> findAllActiveTeachers();

    // Toàn bộ giáo viên (kể cả tài khoản chưa kích hoạt) kèm account, ngành, học hàm
    @Query("""
        SELECT t FROM Teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.major m
        LEFT JOIN FETCH t.academicTitle
    """)
    List<Teacher> findAllWithDetails();

    @Query("""
        SELECT t FROM Teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.major m
        LEFT JOIN FETCH t.academicTitle
        WHERE a.status = true
          AND NOT EXISTS (
              SELECT 1 FROM SemesterAdvisor sa
              WHERE sa.teacher.id = t.id
                AND sa.semester.id = :semesterId
                AND (sa.status = com.example.tlu_gpms_system.common.enums.ActiveStatus.ACTIVE OR sa.status IS NULL)
          )
        ORDER BY a.firstName ASC, a.lastName ASC
    """)
    List<Teacher> findAvailableTeachersForSemester(@Param("semesterId") Long semesterId);

    // Giáo viên tự xem thông tin (GET /teacher/my-info): hồ sơ + học hàm học vị + Bộ môn, Khoa
    // (JOIN chỉ đọc sang Major / Faculty của feature faculty)
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse(
                t.teacherCode, ti.abbreviation, ti.name,
                TRIM(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))),
                a.email, a.phone, t.organization, m.name, f.name)
            FROM Teacher t
            JOIN t.account a
            LEFT JOIN t.academicTitle ti
            LEFT JOIN t.major m
            LEFT JOIN m.faculty f
            WHERE a.id = :accountId
            """)
    Optional<TeacherMyInfoResponse> findMyInfo(@Param("accountId") Long accountId);

    // Tài khoản đã có hồ sơ giáo viên chưa (PUT /teacher/my-info)
    boolean existsByAccount_Id(Long accountId);
}
