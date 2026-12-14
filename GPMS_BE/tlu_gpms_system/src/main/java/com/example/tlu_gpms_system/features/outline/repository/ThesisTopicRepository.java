
package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import jakarta.persistence.Tuple;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ThesisTopicRepository extends JpaRepository<ThesisTopic, Long> {

    // Toàn bộ đề tài (mọi học kỳ) của các sinh viên,
    // fetch kèm học kỳ để đối chiếu khi import (tránh N+1)
    @Query("SELECT t FROM ThesisTopic t JOIN FETCH t.semester WHERE t.student.id IN :studentIds")
    List<ThesisTopic> findAllByStudentIdIn(@Param("studentIds") Collection<Long> studentIds);

    // Sinh viên đã gửi đơn đăng ký GVHD trong học kỳ chưa
    // Bao gồm mọi trạng thái, kể cả bị từ chối
    @Query("""
            SELECT COUNT(r) > 0 FROM AdvisorRegistration r
            WHERE r.student.id = :studentId AND r.semester.id = :semesterId
            """)
    boolean existsAdvisorRegistration(
            @Param("studentId") Long studentId,
            @Param("semesterId") Long semesterId
    );

    // Lấy toàn bộ đề tài trong học kỳ kèm thông tin chi tiết
    @Query("""
            SELECT COUNT(t) > 0 FROM ThesisTopic t
            WHERE (t.lecturer IS NOT NULL AND t.lecturer.id = :teacherId)
               OR (t.coLecturer IS NOT NULL AND t.coLecturer.id = :teacherId)
            """)
    boolean existsByTeacherId(@Param("teacherId") Long teacherId);

    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH s.major sm
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle
            LEFT JOIN FETCH t.advisorRegistration ar
            WHERE t.semester.id = :semesterId
            """)
    List<ThesisTopic> findAllWithDetailsBySemesterId(
            @Param("semesterId") Long semesterId
    );

    // Tìm đề tài theo học kỳ và sinh viên
    Optional<ThesisTopic> findBySemesterIdAndStudentId(
            Long semesterId,
            Long studentId
    );

    // Lấy danh sách đề tài theo học kỳ và danh sách sinh viên
    List<ThesisTopic> findAllBySemesterIdAndStudentIdIn(
            Long semesterId,
            Collection<Long> studentIds
    );

    // Tìm đề tài của một sinh viên trong một học kỳ
    // Có fetch thông tin giảng viên, đồng hướng dẫn, tài khoản giảng viên và đơn đăng ký GVHD được gắn kết
    @Query("""
            SELECT t FROM ThesisTopic t
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account
            LEFT JOIN FETCH t.advisorRegistration
            WHERE t.student.id = :studentId
            AND t.semester.id = :semesterId
            """)
    Optional<ThesisTopic> findByStudentIdAndSemesterId(
            @Param("studentId") Long studentId,
            @Param("semesterId") Long semesterId
    );

    // Tìm đề tài theo publicId kèm thông tin sinh viên, giảng viên và đơn đăng ký
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH s.major sm
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle lat
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle clat
            LEFT JOIN FETCH t.advisorRegistration ar
            WHERE t.publicId = :publicId
            """)
    Optional<ThesisTopic> findByPublicId(@Param("publicId") java.util.UUID publicId);

    // Tìm đề tài của sinh viên theo accountId của sinh viên và semesterId
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle lat
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle clat
            LEFT JOIN FETCH t.advisorRegistration ar
            WHERE sa.id = :accountId AND se.id = :semesterId
            """)
    Optional<ThesisTopic> findByStudentAccountIdAndSemesterId(
            @Param("accountId") Long accountId,
            @Param("semesterId") Long semesterId
    );

    // Tìm các đề tài cần quét hạn chốt tên chính thức (STAGE_1 hoặc STAGE_2 mà chưa có tên chính thức) và IN_PROGRESS trong học kỳ
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.advisorRegistration ar
            WHERE se.id = :semesterId
              AND (t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_ADVISOR_ASSIGNED
                   OR t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED)
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND t.name IS NULL
            """)
    List<ThesisTopic> findStage1TopicsForConfirmationScan(@Param("semesterId") Long semesterId);

    // Tìm các đề tài đang ở STAGE_1_ADVISOR_ASSIGNED hoặc STAGE_2_TOPIC_CONFIRMED và IN_PROGRESS trong học kỳ
    // (dùng cho Job quét hạn nộp đề cương; đề cương nộp song song với chốt tên nên quét cả STAGE_1)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            WHERE se.id = :semesterId
              AND t.currentStage IN (
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_ADVISOR_ASSIGNED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED)
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
            """)
    List<ThesisTopic> findTopicsForOutlineScan(@Param("semesterId") Long semesterId);

    // Tìm các đề tài đang ở GĐ3 (đã duyệt đề cương) và IN_PROGRESS trong học kỳ (dùng cho Job quét hạn nộp báo cáo Final)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            WHERE se.id = :semesterId
              AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_3_OUTLINE_APPROVED
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
            """)
    List<ThesisTopic> findStage3TopicsForReportScan(@Param("semesterId") Long semesterId);

    // Lấy danh sách đề tài trong học kỳ mà giảng viên là GVHD chính hoặc đồng hướng dẫn
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            WHERE se.publicId = :semesterPublicId
              AND ((l IS NOT NULL AND l.id = :teacherId)
                   OR (cl IS NOT NULL AND cl.id = :teacherId))
            ORDER BY t.id DESC
            """)
    List<ThesisTopic> findForSupervisorInSemester(
            @Param("teacherId") Long teacherId,
            @Param("semesterPublicId") UUID semesterPublicId
    );

    // Lấy toàn bộ đề tài trong học kỳ kèm chi tiết GVHD và GVNX (từ thesis_outline)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH s.major sm
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle lat
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle clat
            LEFT JOIN FETCH t.outline o
            LEFT JOIN FETCH o.reviewer col
            LEFT JOIN FETCH col.account cola
            LEFT JOIN FETCH col.academicTitle colat
            WHERE t.semester.id = :semesterId
            """)
    List<ThesisTopic> findAllWithAllDetailsBySemesterId(@Param("semesterId") Long semesterId);

    // Lấy danh sách đề tài theo danh sách publicId đề tài
    List<ThesisTopic> findAllByPublicIdIn(Collection<UUID> publicIds);

    // Lấy danh sách đề tài theo danh sách publicId sinh viên
    @Query("SELECT t FROM ThesisTopic t WHERE t.student.publicId IN :studentPublicIds")
    List<ThesisTopic> findAllByStudentPublicIdIn(@Param("studentPublicIds") Collection<UUID> studentPublicIds);

    // Lấy đề tài theo học kỳ và danh sách ID sinh viên hoặc đề tài (Long)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH t.outline o
            LEFT JOIN FETCH o.reviewer col
            WHERE t.semester.id = :semesterId 
              AND (t.id IN :ids OR s.id IN :ids)
            """)
    List<ThesisTopic> findAllBySemesterIdAndStudentOrTopicIds(
            @Param("semesterId") Long semesterId,
            @Param("ids") Collection<Long> ids
    );

    // Lấy đề tài theo học kỳ và danh sách publicId sinh viên hoặc đề tài (UUID)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH t.outline o
            LEFT JOIN FETCH o.reviewer col
            WHERE t.semester.id = :semesterId 
              AND (t.publicId IN :publicIds OR s.publicId IN :publicIds)
            """)
    List<ThesisTopic> findAllBySemesterIdAndPublicIds(
            @Param("semesterId") Long semesterId,
            @Param("publicIds") Collection<UUID> publicIds
    );

    // Lấy danh sách đề tài chưa có giảng viên nhận xét trong học kỳ (kiểm tra từ thesis_outline),
    // đang thực hiện và đã chốt tên (từ STAGE_2_TOPIC_CONFIRMED trở lên)
    @Query("""
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH s.major sm
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle lat
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH cl.academicTitle clat
            LEFT JOIN FETCH t.outline o
            WHERE t.semester.id = :semesterId 
              AND (o.id IS NULL OR o.reviewer IS NULL)
              AND t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.IN_PROGRESS
              AND t.currentStage IN (
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_3_OUTLINE_APPROVED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_5_REVIEW_PASSED,
                  com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_6_DEFENSE_COMPLETED)
            ORDER BY t.id ASC
            """)
    List<ThesisTopic> findUnassignedTopicsBySemesterId(@Param("semesterId") Long semesterId);

    // Lấy danh sách đề tài đủ điều kiện bảo vệ (STAGE_4_REPORT_APPROVED, không đình chỉ/hủy) theo kỳ và ngành
    @Query(value = """
            SELECT t FROM ThesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH s.major sm
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle lat
            WHERE t.semester.id = :semesterId
              AND s.major.id = :majorId
              AND t.status NOT IN (com.example.tlu_gpms_system.features.outline.enums.TopicStatus.DISQUALIFIED, com.example.tlu_gpms_system.features.outline.enums.TopicStatus.CANCELLED)
              AND ((:assigned = true
                    AND t.currentStage IN (
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED,
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_5_REVIEW_PASSED,
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_6_DEFENSE_COMPLETED)
                    AND EXISTS (SELECT 1 FROM DefenseAssignment da WHERE da.thesisTopic.id = t.id))
                OR (:assigned = false
                    AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED
                    AND NOT EXISTS (SELECT 1 FROM DefenseAssignment da WHERE da.thesisTopic.id = t.id)))
            """,
            countQuery = """
            SELECT COUNT(t) FROM ThesisTopic t
            JOIN t.student s
            WHERE t.semester.id = :semesterId
              AND s.major.id = :majorId
              AND t.status NOT IN (com.example.tlu_gpms_system.features.outline.enums.TopicStatus.DISQUALIFIED, com.example.tlu_gpms_system.features.outline.enums.TopicStatus.CANCELLED)
              AND ((:assigned = true
                    AND t.currentStage IN (
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED,
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_5_REVIEW_PASSED,
                        com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_6_DEFENSE_COMPLETED)
                    AND EXISTS (SELECT 1 FROM DefenseAssignment da WHERE da.thesisTopic.id = t.id))
                OR (:assigned = false
                    AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED
                    AND NOT EXISTS (SELECT 1 FROM DefenseAssignment da WHERE da.thesisTopic.id = t.id)))
            """)
    org.springframework.data.domain.Page<ThesisTopic> findEligibleTopicsForDefense(
            @Param("semesterId") Long semesterId,
            @Param("majorId") Long majorId,
            @Param("assigned") boolean assigned,
            org.springframework.data.domain.Pageable pageable
    );

    // Đếm số sinh viên đủ điều kiện nhưng chưa được gán vào hội đồng
    @Query("""
            SELECT COUNT(t) FROM ThesisTopic t
            JOIN t.student s
            WHERE t.semester.id = :semesterId
              AND s.major.id = :majorId
              AND t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED
              AND t.status NOT IN (com.example.tlu_gpms_system.features.outline.enums.TopicStatus.DISQUALIFIED, com.example.tlu_gpms_system.features.outline.enums.TopicStatus.CANCELLED)
              AND NOT EXISTS (SELECT 1 FROM DefenseAssignment da WHERE da.thesisTopic.id = t.id)
            """)
    long countWaitingTopicsForDefense(
            @Param("semesterId") Long semesterId,
            @Param("majorId") Long majorId
    );
}
