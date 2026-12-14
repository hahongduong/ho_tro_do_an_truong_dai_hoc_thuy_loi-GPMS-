package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface EvaluationCriteriaGroupRepository extends JpaRepository<EvaluationCriteriaGroup, Long> {

    // Các nhóm tiêu chí của một rubric, theo thứ tự hiển thị
    List<EvaluationCriteriaGroup> findByTemplateIdOrderByDisplayOrderAsc(Long templateId);

    // Nhóm tiêu chí của nhiều rubric trong 1 câu truy vấn (màn danh sách), theo thứ tự hiển thị
    List<EvaluationCriteriaGroup> findByTemplateIdInOrderByDisplayOrderAsc(Collection<Long> templateIds);

    // Xóa toàn bộ nhóm của rubric (gọi sau khi đã xóa tiêu chí con)
    @Modifying
    @Query("DELETE FROM EvaluationCriteriaGroup g WHERE g.template.id = :templateId")
    void deleteByTemplateId(@Param("templateId") Long templateId);
}
