package com.example.tlu_gpms_system.features.outline.repository;

import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TopicTitleHistoryRepository extends JpaRepository<TopicTitleHistory, Long> {

    // Tìm lịch sử tên đề tài theo publicId với đầy đủ liên kết
    @Query("""
            SELECT h FROM TopicTitleHistory h
            JOIN FETCH h.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH t.advisorRegistration ar
            LEFT JOIN FETCH h.reviewer r
            LEFT JOIN FETCH r.account ra
            WHERE h.publicId = :publicId
            """)
    Optional<TopicTitleHistory> findByPublicId(@Param("publicId") UUID publicId);

    // Kiểm tra đề tài có yêu cầu ở trạng thái nhất định (chống gửi trùng lặp PENDING)
    boolean existsByThesisTopicIdAndStatus(Long thesisTopicId, TopicTitleChangeStatus status);

    // Toàn bộ lịch sử chốt / đổi tên của một đề tài sắp theo thời gian gửi giảm dần
    @Query("""
            SELECT h FROM TopicTitleHistory h
            JOIN FETCH h.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH h.reviewer r
            LEFT JOIN FETCH r.account ra
            WHERE t.id = :thesisTopicId
            ORDER BY h.requestedAt DESC
            """)
    List<TopicTitleHistory> findAllByThesisTopicIdOrderByRequestedAtDesc(@Param("thesisTopicId") Long thesisTopicId);

    // Danh sách yêu cầu gửi đến GVHD chính hoặc đồng GVHD để xem/duyệt
    @Query("""
            SELECT h FROM TopicTitleHistory h
            JOIN FETCH h.thesisTopic t
            JOIN FETCH t.student s
            JOIN FETCH s.account sa
            JOIN FETCH t.semester se
            LEFT JOIN FETCH t.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH t.coLecturer cl
            LEFT JOIN FETCH cl.account cla
            LEFT JOIN FETCH h.reviewer r
            LEFT JOIN FETCH r.account ra
            WHERE (t.lecturer.id = :teacherId OR (t.coLecturer IS NOT NULL AND t.coLecturer.id = :teacherId))
              AND se.publicId = :semesterPublicId
              AND (:status IS NULL OR h.status = :status)
            ORDER BY h.requestedAt DESC
            """)
    List<TopicTitleHistory> findForAdvisorView(
            @Param("teacherId") Long teacherId,
            @Param("semesterPublicId") UUID semesterPublicId,
            @Param("status") TopicTitleChangeStatus status
    );

    // Lấy ID các đề tài có yêu cầu ở trạng thái nhất định trong học kỳ (dùng cho Job bỏ qua các đề tài có bản PENDING)
    @Query("""
            SELECT DISTINCT h.thesisTopic.id FROM TopicTitleHistory h
            WHERE h.thesisTopic.semester.id = :semesterId
              AND h.status = :status
            """)
    Set<Long> findTopicIdsWithStatusInSemester(
            @Param("semesterId") Long semesterId,
            @Param("status") TopicTitleChangeStatus status
    );
}

