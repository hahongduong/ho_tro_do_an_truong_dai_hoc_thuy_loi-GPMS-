package com.example.tlu_gpms_system.features.report.repository;

import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ThesisFinalReportRepository extends JpaRepository<ThesisFinalReport, Long> {

    // Tìm báo cáo Final theo publicId kèm đầy đủ thông tin đề tài, sinh viên, GVHD và deadline
    @Query("""
            SELECT r FROM ThesisFinalReport r
            JOIN FETCH r.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH r.supervisor sp
            LEFT JOIN FETCH sp.account spa
            LEFT JOIN FETCH r.deadline d
            WHERE r.publicId = :publicId
            """)
    Optional<ThesisFinalReport> findByPublicId(@Param("publicId") UUID publicId);

    // Tìm báo cáo Final theo ID đề tài kèm thông tin liên quan
    @Query("""
            SELECT r FROM ThesisFinalReport r
            JOIN FETCH r.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH r.supervisor sp
            LEFT JOIN FETCH sp.account spa
            LEFT JOIN FETCH r.deadline d
            WHERE t.id = :thesisTopicId
            """)
    Optional<ThesisFinalReport> findByThesisTopicId(@Param("thesisTopicId") Long thesisTopicId);

    // Danh sách báo cáo Final của các sinh viên mà giảng viên là GVHD chính hoặc đồng hướng dẫn
    @Query("""
            SELECT r FROM ThesisFinalReport r
            JOIN FETCH r.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH r.supervisor sp
            LEFT JOIN FETCH sp.account spa
            LEFT JOIN FETCH r.deadline d
            WHERE ((l IS NOT NULL AND l.id = :supervisorTeacherId)
                   OR (cl IS NOT NULL AND cl.id = :supervisorTeacherId))
              AND se.publicId = :semesterPublicId
              AND (:status IS NULL OR r.status = :status)
            ORDER BY r.submittedAt DESC, r.id DESC
            """)
    List<ThesisFinalReport> findForSupervisorView(
            @Param("supervisorTeacherId") Long supervisorTeacherId,
            @Param("semesterPublicId") UUID semesterPublicId,
            @Param("status") FinalReportStatus status
    );

    // Lấy danh sách báo cáo Final theo tập ID đề tài (dùng cho Job quét hạn và danh sách GVHD)
    @Query("""
            SELECT r FROM ThesisFinalReport r
            JOIN FETCH r.thesisTopic t
            LEFT JOIN FETCH r.supervisor sp
            LEFT JOIN FETCH sp.account spa
            LEFT JOIN FETCH r.deadline d
            WHERE t.id IN :topicIds
            """)
    List<ThesisFinalReport> findAllByThesisTopicIdIn(@Param("topicIds") Collection<Long> topicIds);
}

