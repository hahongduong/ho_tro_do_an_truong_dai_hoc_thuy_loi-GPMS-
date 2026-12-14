package com.example.tlu_gpms_system.features.grade_capstone.repository;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EvaluationSheetRepository extends JpaRepository<EvaluationSheet, Long> {

    // Rubric đã có phiếu chấm nào dùng chưa (đã có thì không được sửa nội dung / đổi ngày / hủy áp dụng)
    boolean existsByTemplateId(Long templateId);

    /**
     * Học kỳ đã có phiếu chấm loại type chưa. JOIN sang ThesisTopic (feature outline) chỉ để đọc.
     */
    @Query("""
        SELECT COUNT(s) > 0 FROM EvaluationSheet s
        WHERE s.thesisTopic.semester.id = :semesterId AND s.type = :type
    """)
    boolean existsBySemesterIdAndType(@Param("semesterId") Long semesterId, @Param("type") EvaluationType type);

    /**
     * Số phiếu chấm theo từng rubric, mỗi dòng gồm [templateId (Long), số phiếu (Long)].
     * Rubric chưa có phiếu nào không xuất hiện trong kết quả.
     */
    @Query("""
        SELECT s.template.id, COUNT(s) FROM EvaluationSheet s
        WHERE s.template.id IN :templateIds
        GROUP BY s.template.id
    """)
    List<Object[]> countByTemplateIds(@Param("templateIds") Collection<Long> templateIds);

    // ----- Chấm điểm -----

    // Phiếu loại type của đề tài do 1 giảng viên chấm (GVHD chính và GV đồng hướng dẫn mỗi người 1 phiếu ADVISOR)
    Optional<EvaluationSheet> findByThesisTopicIdAndTypeAndEvaluatorId(Long thesisTopicId, EvaluationType type,
                                                                      Long evaluatorId);

    /**
     * Như findByThesisTopicIdAndTypeAndEvaluatorId nhưng đọc có khóa ghi.
     * Đọc có khóa (SELECT ... FOR UPDATE) luôn thấy bản đã commit mới nhất,
     * dùng để đọc lại phiếu vừa tạo ở transaction riêng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s FROM EvaluationSheet s
        WHERE s.thesisTopic.id = :thesisTopicId AND s.type = :type AND s.evaluator.id = :evaluatorId
    """)
    Optional<EvaluationSheet> findByThesisTopicIdAndTypeAndEvaluatorIdForUpdate(
            @Param("thesisTopicId") Long thesisTopicId,
            @Param("type") EvaluationType type,
            @Param("evaluatorId") Long evaluatorId);
    /**
     * Phiếu theo publicId, kèm đề tài / rubric / người chấm (JOIN sang entity của feature khác chỉ để đọc).
     */
    @Query("""
        SELECT s FROM EvaluationSheet s
        JOIN FETCH s.thesisTopic
        JOIN FETCH s.template
        JOIN FETCH s.evaluator
        WHERE s.publicId = :publicId
    """)
    Optional<EvaluationSheet> findDetailByPublicId(@Param("publicId") UUID publicId);

    /**
     * Phiếu theo publicId có khóa ghi: lưu nháp / nộp phiếu đồng thời phải chờ nhau, tránh nộp trùng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM EvaluationSheet s WHERE s.publicId = :publicId")
    Optional<EvaluationSheet> findByPublicIdForUpdate(@Param("publicId") UUID publicId);

    // Phiếu loại type của nhiều đề tài (màn danh sách)
    List<EvaluationSheet> findByThesisTopicIdInAndType(Collection<Long> thesisTopicIds, EvaluationType type);

    /**
     * Id các đề tài (trong danh sách) mà sinh viên đã nộp báo cáo final ít nhất một lần (báo cáo ở trạng thái nào cũng được).
     * Đọc ThesisFinalReport (feature report) chỉ để kiểm tra điều kiện chấm hướng dẫn.
     */
    @Query("""
            SELECT r.thesisTopic.id FROM ThesisFinalReport r
            WHERE r.thesisTopic.id IN :thesisTopicIds AND r.submittedAt IS NOT NULL
            """)
    List<Long> findTopicIdsWithSubmittedFinalReport(@Param("thesisTopicIds") Collection<Long> thesisTopicIds);

    // ----- Dùng cho Phản biện / Hội đồng (feature defense) -----

    // Phiếu của 1 giảng viên cho 1 đề tài theo loại (tối đa 1 phiếu theo UK)
    Optional<EvaluationSheet> findByThesisTopicIdAndEvaluatorIdAndType(Long thesisTopicId, Long evaluatorId, EvaluationType type);

    // Toàn bộ phiếu theo loại và trạng thái của 1 đề tài
    List<EvaluationSheet> findAllByThesisTopicIdAndTypeAndStatus(Long thesisTopicId, EvaluationType type, EvaluationSheetStatus status);

    // Toàn bộ phiếu (mọi loại) của 1 đề tài
    List<EvaluationSheet> findAllByThesisTopicId(Long thesisTopicId);
}
