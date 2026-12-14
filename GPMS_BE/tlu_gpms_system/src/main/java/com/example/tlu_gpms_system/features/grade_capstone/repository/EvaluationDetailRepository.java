package com.example.tlu_gpms_system.features.grade_capstone.repository;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface EvaluationDetailRepository extends JpaRepository<EvaluationDetail, Long> {

    /**
     * Điểm từng tiêu chí của một phiếu, kèm tiêu chí (JOIN sang EvaluationCriteria của score_config chỉ để đọc).
     */
    @Query("""
        SELECT d FROM EvaluationDetail d
        JOIN FETCH d.criteria
        WHERE d.evaluationSheet.id = :sheetId
    """)
    List<EvaluationDetail> findBySheetId(@Param("sheetId") Long sheetId);

    /**
     * Số tiêu chí đã chấm của từng phiếu, mỗi dòng gồm [sheetId (Long), số tiêu chí (Long)].
     * Phiếu chưa chấm tiêu chí nào không xuất hiện trong kết quả.
     */
    @Query("""
        SELECT d.evaluationSheet.id, COUNT(d) FROM EvaluationDetail d
        WHERE d.evaluationSheet.id IN :sheetIds
        GROUP BY d.evaluationSheet.id
    """)
    List<Object[]> countBySheetIds(@Param("sheetIds") Collection<Long> sheetIds);
}
