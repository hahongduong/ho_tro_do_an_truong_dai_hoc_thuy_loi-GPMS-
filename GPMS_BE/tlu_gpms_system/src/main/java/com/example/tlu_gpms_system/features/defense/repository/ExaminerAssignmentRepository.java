package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.ExaminerAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ExaminerAssignmentRepository extends JpaRepository<ExaminerAssignment, Long> {

    // Thành viên Hội đồng đã được phân công làm GVPB cho sinh viên nào chưa
    boolean existsByCouncilMemberId(Long councilMemberId);

    // Sinh viên trong Hội đồng đã được phân công GVPB chưa
    boolean existsByDefenseAssignmentId(Long defenseAssignmentId);

    // 1 suất phản biện kèm GVPB, phân công Hội đồng, Hội đồng và đề tài
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH ea.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH da.thesisTopic tp
        WHERE ea.publicId = :publicId
    """)
    Optional<ExaminerAssignment> findByPublicIdWithDetails(@Param("publicId") UUID publicId);

    // 2 suất phản biện của 1 sinh viên (kèm thông tin GVPB), sắp theo suất 1, 2
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.academicTitle at
        WHERE ea.defenseAssignment.id = :defenseAssignmentId
        ORDER BY ea.examinerOrder ASC
    """)
    List<ExaminerAssignment> findAllByDefenseAssignmentIdWithTeacher(@Param("defenseAssignmentId") Long defenseAssignmentId);

    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH m.teacher t
        JOIN FETCH t.account a
        LEFT JOIN FETCH t.academicTitle at
        WHERE ea.defenseAssignment.id IN :defenseAssignmentIds
        ORDER BY ea.examinerOrder ASC
    """)
    List<ExaminerAssignment> findAllByDefenseAssignmentIdInWithTeacher(@Param("defenseAssignmentIds") Collection<Long> defenseAssignmentIds);

    /**
     * Giảng viên còn suất phản biện nào thuộc học kỳ chưa kết thúc không
     * (học kỳ kết thúc = endDate < hôm nay, đồng bộ với Semester.calculateStatus()).
     */
    @Query("""
        SELECT COUNT(ea) > 0 FROM ExaminerAssignment ea
        JOIN ea.councilMember m
        JOIN ea.defenseAssignment da
        JOIN da.council c
        JOIN c.semester s
        WHERE m.teacher.id = :teacherId
          AND (s.endDate IS NULL OR s.endDate >= :today)
    """)
    boolean existsActiveByTeacherId(@Param("teacherId") Long teacherId, @Param("today") LocalDate today);

    /**
     * Tài khoản đang giữ role EXAMINER nhưng mọi suất phản biện đều thuộc học kỳ đã kết thúc
     * -> cần thu hồi role. JOIN sang Account / Role (feature account) chỉ để đọc.
     */
    @Query("""
        SELECT DISTINCT a.id FROM ExaminerAssignment ea
        JOIN ea.councilMember m
        JOIN m.teacher t
        JOIN t.account a
        JOIN a.roles r
        WHERE r.name = 'EXAMINER'
          AND NOT EXISTS (
              SELECT 1 FROM ExaminerAssignment ea2
              JOIN ea2.councilMember m2
              JOIN ea2.defenseAssignment da2
              JOIN da2.council c2
              JOIN c2.semester s2
              WHERE m2.teacher.id = t.id
                AND (s2.endDate IS NULL OR s2.endDate >= :today)
          )
    """)
    List<Long> findAccountIdsToRevokeExaminerRole(@Param("today") LocalDate today);

    // Toàn bộ suất phản biện của 1 giảng viên (màn "Phản biện đồ án" của GVPB)
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH ea.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH da.thesisTopic tp
        JOIN FETCH tp.student st
        JOIN FETCH st.account sa
        LEFT JOIN FETCH tp.lecturer l
        LEFT JOIN FETCH l.account
        LEFT JOIN FETCH tp.coLecturer cl
        LEFT JOIN FETCH cl.account
        WHERE m.teacher.id = :teacherId
        ORDER BY c.code ASC, ea.id ASC
    """)
    List<ExaminerAssignment> findAllByTeacherIdWithDetails(@Param("teacherId") Long teacherId);

    // Suất phản biện của 1 giảng viên trong 1 Hội đồng (tab "Phản biện" của Hội đồng)
    @Query("""
        SELECT ea FROM ExaminerAssignment ea
        JOIN FETCH ea.councilMember m
        JOIN FETCH ea.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH da.thesisTopic tp
        JOIN FETCH tp.student st
        JOIN FETCH st.account sa
        LEFT JOIN FETCH tp.lecturer l
        LEFT JOIN FETCH l.account
        LEFT JOIN FETCH tp.coLecturer cl
        LEFT JOIN FETCH cl.account
        WHERE m.teacher.id = :teacherId AND c.publicId = :councilPublicId
        ORDER BY ea.id ASC
    """)
    List<ExaminerAssignment> findAllByTeacherIdAndCouncilPublicIdWithDetails(
            @Param("teacherId") Long teacherId, @Param("councilPublicId") UUID councilPublicId);

    // Chỉ lấy id phân công của suất phản biện, dùng để khóa trước khi đọc dữ liệu
    @Query("SELECT ea.defenseAssignment.id FROM ExaminerAssignment ea WHERE ea.publicId = :publicId")
    Optional<Long> findDefenseAssignmentIdByPublicId(@Param("publicId") UUID publicId);

    // Mọi sinh viên mà giảng viên của suất phản biện này đang phản biện (dùng để khóa khi đặt lịch)
    @Query("SELECT other.defenseAssignment.id FROM ExaminerAssignment ea, ExaminerAssignment other " +
           "WHERE ea.publicId = :publicId AND other.councilMember.teacher.id = ea.councilMember.teacher.id")
    List<Long> findAssignmentIdsOfSameExaminer(@Param("publicId") UUID publicId);

    // Lịch phản biện khác chồng giờ của cùng giảng viên hoặc cùng sinh viên; lịch liền kề không tính
    @Query("SELECT ea FROM ExaminerAssignment ea " +
           "WHERE ea.id <> :excludeId AND ea.reviewDate = :date " +
           "AND ea.reviewStartTime < :endTime AND ea.reviewEndTime > :startTime " +
           "AND (ea.councilMember.teacher.id = :teacherId OR ea.defenseAssignment.id = :defenseAssignmentId)")
    List<ExaminerAssignment> findOverlappingReviews(@Param("excludeId") Long excludeId,
                                                    @Param("date") java.time.LocalDate date,
                                                    @Param("startTime") java.time.LocalTime startTime,
                                                    @Param("endTime") java.time.LocalTime endTime,
                                                    @Param("teacherId") Long teacherId,
                                                    @Param("defenseAssignmentId") Long defenseAssignmentId);
}
