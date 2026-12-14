package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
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
public interface ThesisOutlineRepository extends JpaRepository<ThesisOutline, Long> {

  // Tìm đề cương theo publicId kèm đầy đủ thông tin đề tài, sinh viên, GVHD, GV
  // nhận xét và deadline
  @Query("""
      SELECT o FROM ThesisOutline o
      JOIN FETCH o.thesisTopic t
      JOIN FETCH t.student s
      JOIN FETCH s.account sa
      JOIN FETCH t.semester se
      LEFT JOIN FETCH t.lecturer l
      LEFT JOIN FETCH l.account la
      LEFT JOIN FETCH t.coLecturer cl
      LEFT JOIN FETCH cl.account cla
      LEFT JOIN FETCH o.reviewer r
      LEFT JOIN FETCH r.account ra
      LEFT JOIN FETCH o.deadline d
      WHERE o.publicId = :publicId
      """)
  Optional<ThesisOutline> findByPublicId(@Param("publicId") UUID publicId);

  // Tìm đề cương theo ID đề tài kèm thông tin liên quan
  @Query("""
      SELECT o FROM ThesisOutline o
      JOIN FETCH o.thesisTopic t
      JOIN FETCH t.student s
      JOIN FETCH s.account sa
      JOIN FETCH t.semester se
      LEFT JOIN FETCH t.lecturer l
      LEFT JOIN FETCH l.account la
      LEFT JOIN FETCH t.coLecturer cl
      LEFT JOIN FETCH cl.account cla
      LEFT JOIN FETCH o.reviewer r
      LEFT JOIN FETCH r.account ra
      LEFT JOIN FETCH o.deadline d
      WHERE t.id = :thesisTopicId
      """)
  Optional<ThesisOutline> findByThesisTopicId(@Param("thesisTopicId") Long thesisTopicId);

  // Danh sách đề cương mà giảng viên được phân công làm GV nhận xét trong học kỳ
  @Query("""
      SELECT o FROM ThesisOutline o
      JOIN FETCH o.thesisTopic t
      JOIN FETCH t.student s
      JOIN FETCH s.account sa
      JOIN FETCH t.semester se
      LEFT JOIN FETCH t.lecturer l
      LEFT JOIN FETCH l.account la
      LEFT JOIN FETCH t.coLecturer cl
      LEFT JOIN FETCH cl.account cla
      LEFT JOIN FETCH o.reviewer r
      LEFT JOIN FETCH r.account ra
      LEFT JOIN FETCH o.deadline d
      WHERE r IS NOT NULL
        AND r.id = :reviewerTeacherId
        AND se.publicId = :semesterPublicId
        AND (:status IS NULL OR o.status = :status)
      ORDER BY CASE WHEN o.submittedAt IS NULL THEN 1 ELSE 0 END, o.submittedAt DESC, o.id DESC
      """)
  List<ThesisOutline> findForReviewerView(
      @Param("reviewerTeacherId") Long reviewerTeacherId,
      @Param("semesterPublicId") UUID semesterPublicId,
      @Param("status") OutlineStatus status);

  // Danh sách đề cương của các sinh viên mà giảng viên là GVHD chính hoặc đồng
  // hướng dẫn
  @Query("""
      SELECT o FROM ThesisOutline o
      JOIN FETCH o.thesisTopic t
      JOIN FETCH t.student s
      JOIN FETCH s.account sa
      JOIN FETCH t.semester se
      LEFT JOIN FETCH t.lecturer l
      LEFT JOIN FETCH l.account la
      LEFT JOIN FETCH t.coLecturer cl
      LEFT JOIN FETCH cl.account cla
      LEFT JOIN FETCH o.reviewer r
      LEFT JOIN FETCH r.account ra
      LEFT JOIN FETCH o.deadline d
      WHERE ((l IS NOT NULL AND l.id = :supervisorTeacherId)
             OR (cl IS NOT NULL AND cl.id = :supervisorTeacherId))
        AND se.publicId = :semesterPublicId
        AND (:status IS NULL OR o.status = :status)
      ORDER BY CASE WHEN o.submittedAt IS NULL THEN 1 ELSE 0 END, o.submittedAt DESC, o.id DESC
      """)
  List<ThesisOutline> findForSupervisorView(
      @Param("supervisorTeacherId") Long supervisorTeacherId,
      @Param("semesterPublicId") UUID semesterPublicId,
      @Param("status") OutlineStatus status);

  // Lấy danh sách đề cương theo tập ID đề tài (dùng cho Job quét hạn nộp đề
  // cương)
  @Query("""
      SELECT o FROM ThesisOutline o
      JOIN FETCH o.thesisTopic t
      WHERE t.id IN :topicIds
      """)
  List<ThesisOutline> findAllByThesisTopicIdIn(@Param("topicIds") Collection<Long> topicIds);

  // Thống kê số lượng sinh viên/đề tài được phân công nhận xét theo từng giảng
  // viên trong kỳ từ bảng thesis_outline
  @Query("""
      SELECT o.reviewer.id AS lecturerId, COUNT(o.id) AS topicCount
      FROM ThesisOutline o
      WHERE o.thesisTopic.semester.id = :semesterId
        AND o.reviewer IS NOT NULL
        AND (o.thesisTopic.status IS NULL OR o.thesisTopic.status NOT IN (
              com.example.tlu_gpms_system.features.outline.enums.TopicStatus.DISQUALIFIED,
              com.example.tlu_gpms_system.features.outline.enums.TopicStatus.CANCELLED
        ))
      GROUP BY o.reviewer.id
      """)
  List<Tuple> countCommentingStudentsByLecturer(@Param("semesterId") Long semesterId);

  // Kiểm tra giảng viên có đang được phân công nhận xét đề cương nào không
  @Query("""
      SELECT COUNT(o) > 0 FROM ThesisOutline o
      WHERE o.reviewer IS NOT NULL AND o.reviewer.id = :teacherId
      """)
  boolean existsByReviewerId(@Param("teacherId") Long teacherId);

  /**
   * Giảng viên còn nhận xét đề cương nào thuộc học kỳ chưa kết thúc không
   * (học kỳ kết thúc = endDate < hôm nay, đồng bộ với Semester.calculateStatus()).
   */
  @Query("""
      SELECT COUNT(o) > 0 FROM ThesisOutline o
      JOIN o.thesisTopic t
      JOIN t.semester s
      WHERE o.reviewer.id = :teacherId
        AND (s.endDate IS NULL OR s.endDate >= :today)
      """)
  boolean existsActiveByReviewerId(@Param("teacherId") Long teacherId, @Param("today") java.time.LocalDate today);

  /**
   * Tài khoản đang giữ role COMMENTING_LECTURER nhưng mọi đề cương được phân công nhận xét
   * đều thuộc học kỳ đã kết thúc -> cần thu hồi role. JOIN sang Account / Role (feature account) chỉ để đọc.
   */
  @Query("""
      SELECT DISTINCT a.id FROM ThesisOutline o
      JOIN o.reviewer rv
      JOIN rv.account a
      JOIN a.roles r
      WHERE r.name = 'COMMENTING_LECTURER'
        AND NOT EXISTS (
            SELECT 1 FROM ThesisOutline o2
            JOIN o2.thesisTopic t2
            JOIN t2.semester s2
            WHERE o2.reviewer.id = rv.id
              AND (s2.endDate IS NULL OR s2.endDate >= :today)
        )
      """)
  List<Long> findAccountIdsToRevokeCommentingRole(@Param("today") java.time.LocalDate today);
}
