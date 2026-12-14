package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface EvaluationCriteriaRepository extends JpaRepository<EvaluationCriteria, Long> {

    /**
     * Toàn bộ tiêu chí của một rubric trong 1 câu truy vấn (tránh N+1 theo từng nhóm),
     * sắp theo thứ tự nhóm rồi thứ tự tiêu chí. Nhóm đi kèm được fetch để service gom theo nhóm.
     */
    @Query("""
        SELECT c FROM EvaluationCriteria c
        JOIN FETCH c.criteriaGroup g
        WHERE g.template.id = :templateId
        ORDER BY g.displayOrder ASC, c.displayOrder ASC
    """)
    List<EvaluationCriteria> findByTemplateId(@Param("templateId") Long templateId);

    // Tiêu chí của nhiều rubric trong 1 câu truy vấn (màn danh sách), nhóm đi kèm được fetch
    @Query("""
        SELECT c FROM EvaluationCriteria c
        JOIN FETCH c.criteriaGroup g
        WHERE g.template.id IN :templateIds
        ORDER BY g.displayOrder ASC, c.displayOrder ASC
    """)
    List<EvaluationCriteria> findByTemplateIds(@Param("templateIds") Collection<Long> templateIds);

    // Xóa toàn bộ tiêu chí của rubric (gọi trước khi xóa nhóm)
    @Modifying
    @Query("""
        DELETE FROM EvaluationCriteria c
        WHERE c.criteriaGroup.id IN (SELECT g.id FROM EvaluationCriteriaGroup g WHERE g.template.id = :templateId)
    """)
    void deleteByTemplateId(@Param("templateId") Long templateId);
}
