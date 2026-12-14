package com.example.tlu_gpms_system.features.defense.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseAssignmentRepository extends JpaRepository<DefenseAssignment, Long> {

    Optional<DefenseAssignment> findByPublicId(UUID publicId);

    @Query("SELECT a FROM DefenseAssignment a WHERE a.publicId = :assignmentPublicId AND a.council.publicId = :councilPublicId")
    Optional<DefenseAssignment> findByPublicIdAndCouncilPublicId(
            @Param("assignmentPublicId") UUID assignmentPublicId,
            @Param("councilPublicId") UUID councilPublicId
    );

    Optional<DefenseAssignment> findByThesisTopicId(Long thesisTopicId);

    boolean existsByThesisTopicId(Long thesisTopicId);

    // Chỉ đọc: đề tài đã phát sinh phiếu chấm EXAMINER chưa
    @Query("SELECT COUNT(es) > 0 FROM EvaluationSheet es " +
           "WHERE es.thesisTopic.id = :topicId " +
           "AND es.type = com.example.tlu_gpms_system.features.score_config.enums.EvaluationType.EXAMINER")
    boolean existsExaminerSheetByTopicId(@Param("topicId") Long topicId);

    // Chỉ đọc: đề tài đã phát sinh phiếu chấm Hội đồng (COUNCIL) chưa -> khóa gỡ ca bảo vệ
    @Query("SELECT COUNT(es) > 0 FROM EvaluationSheet es " +
           "WHERE es.thesisTopic.id = :topicId " +
           "AND es.type = com.example.tlu_gpms_system.features.score_config.enums.EvaluationType.COUNCIL")
    boolean existsCouncilSheetByTopicId(@Param("topicId") Long topicId);

    int countByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilId(Long councilId);

    List<DefenseAssignment> findAllByCouncilIdIn(Collection<Long> councilIds);

    @Query("SELECT a FROM DefenseAssignment a WHERE a.thesisTopic.publicId = :topicPublicId")
    Optional<DefenseAssignment> findByThesisTopicPublicId(@Param("topicPublicId") UUID topicPublicId);

    // Danh sách sinh viên của Hội đồng kèm đề tài, sinh viên, GVHD (màn phân công GVPB)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "JOIN FETCH st.account sa " +
           "LEFT JOIN FETCH tp.lecturer l " +
           "LEFT JOIN FETCH l.account la " +
           "LEFT JOIN FETCH tp.coLecturer cl " +
           "LEFT JOIN FETCH cl.account cla " +
           "WHERE a.council.id = :councilId " +
           "ORDER BY st.studentCode ASC")
    List<DefenseAssignment> findAllByCouncilIdWithTopicDetails(@Param("councilId") Long councilId);

    // 1 sinh viên kèm Hội đồng, đề tài, sinh viên, GVHD (thông báo kết quả bảo vệ)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.council c " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "JOIN FETCH st.account sa " +
           "LEFT JOIN FETCH tp.lecturer l " +
           "LEFT JOIN FETCH l.account la " +
           "LEFT JOIN FETCH tp.coLecturer cl " +
           "LEFT JOIN FETCH cl.account cla " +
           "WHERE a.id = :id")
    Optional<DefenseAssignment> findByIdWithTopicDetails(@Param("id") Long id);

    @Query("SELECT a FROM DefenseAssignment a JOIN FETCH a.council c WHERE c.semester.id = :semesterId")
    List<DefenseAssignment> findAllBySemesterId(@Param("semesterId") Long semesterId);

    // Lịch chung của sinh viên: phân công Hội đồng của sinh viên đang đăng nhập (kèm Hội đồng, học kỳ, ca bảo vệ)
    @Query("SELECT a FROM DefenseAssignment a " +
           "JOIN FETCH a.council c " +
           "JOIN FETCH c.semester s " +
           "JOIN FETCH a.thesisTopic tp " +
           "JOIN FETCH tp.student st " +
           "LEFT JOIN FETCH a.defenseSession ds " +
           "WHERE st.account.id = :accountId")
    List<DefenseAssignment> findAllByStudentAccountIdWithCouncil(@Param("accountId") Long accountId);

    // Các truy vấn tra id dưới đây không nạp entity, dùng để khóa trước khi đọc dữ liệu
    @Query("SELECT a.id FROM DefenseAssignment a WHERE a.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT a.council.id FROM DefenseAssignment a WHERE a.publicId = :publicId")
    Optional<Long> findCouncilIdByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT a.id FROM DefenseAssignment a WHERE a.council.id = :councilId ORDER BY a.id")
    List<Long> findIdsByCouncilId(@Param("councilId") Long councilId);

    @Query("SELECT a.id FROM DefenseAssignment a WHERE a.thesisTopic.publicId = :topicPublicId")
    Optional<Long> findIdByThesisTopicPublicId(@Param("topicPublicId") UUID topicPublicId);

    // JOIN sang EvaluationSheet chỉ để đọc
    @Query("SELECT a.id FROM DefenseAssignment a, EvaluationSheet es " +
           "WHERE es.publicId = :sheetPublicId AND a.thesisTopic.id = es.thesisTopic.id")
    Optional<Long> findIdByEvaluationSheetPublicId(@Param("sheetPublicId") UUID sheetPublicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM DefenseAssignment a WHERE a.id = :id")
    Optional<DefenseAssignment> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT a.council.semester.id FROM DefenseAssignment a WHERE a.publicId = :publicId")
    Optional<Long> findSemesterIdByPublicId(@Param("publicId") UUID publicId);

    // Ca (đã xếp / đã bảo vệ) của Hội đồng khác chồng giờ với khoảng [start, end); ca liền kề không tính
    @Query("SELECT a FROM DefenseAssignment a JOIN FETCH a.council c " +
           "WHERE c.id <> :councilId " +
           "AND c.status <> com.example.tlu_gpms_system.features.defense.enums.CouncilStatus.CANCELLED " +
           "AND a.defenseStatus IN (com.example.tlu_gpms_system.features.defense.enums.DefenseStatus.SCHEDULED, " +
           "                        com.example.tlu_gpms_system.features.defense.enums.DefenseStatus.COMPLETED) " +
           "AND a.defenseStartTime < :end AND a.defenseEndTime > :start " +
           "ORDER BY a.defenseStartTime, a.id")
    List<DefenseAssignment> findOverlapsInOtherCouncils(@Param("councilId") Long councilId,
                                                        @Param("start") java.time.LocalDateTime start,
                                                        @Param("end") java.time.LocalDateTime end);
}
