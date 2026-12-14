package com.example.tlu_gpms_system.features.score_config.repository;

import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Thứ tự học kỳ so theo semester.start_date. Khoảng áp dụng của rubric là [from_semester, to_semester],
 * to_semester null = chưa xác định kỳ kết thúc. Các query JOIN sang Semester (feature semester) chỉ để đọc.
 */
@Repository
public interface EvaluationTemplateRepository extends JpaRepository<EvaluationTemplate, Long> {

    Optional<EvaluationTemplate> findByPublicId(UUID publicId);

    /**
     * Danh sách rubric một loại (A1): Nháp ở đầu, sau đó "Từ kỳ" bắt đầu muộn nhất đứng trước.
     * Fetch kèm "Từ kỳ", "Đến kỳ" và người sửa gần nhất để không N+1.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        LEFT JOIN FETCH t.fromSemester f
        LEFT JOIN FETCH t.toSemester
        LEFT JOIN FETCH t.updatedBy
        WHERE t.type = :type
        ORDER BY CASE WHEN f.id IS NULL THEN 0 ELSE 1 END ASC, f.startDate DESC, t.id DESC
    """)
    List<EvaluationTemplate> findAllByTypeForList(@Param("type") EvaluationType type);

    // Chi tiết rubric (A2), fetch kèm "Từ kỳ", "Đến kỳ", người tạo / người sửa
    @Query("""
        SELECT t FROM EvaluationTemplate t
        LEFT JOIN FETCH t.fromSemester
        LEFT JOIN FETCH t.toSemester
        LEFT JOIN FETCH t.createdBy
        LEFT JOIN FETCH t.updatedBy
        WHERE t.publicId = :publicId
    """)
    Optional<EvaluationTemplate> findDetailByPublicId(@Param("publicId") UUID publicId);

    /**
     * Mọi rubric đã áp dụng của loại (không khóa), fetch kèm khoảng kỳ, "Từ kỳ" muộn nhất đứng đầu.
     * Dùng cho xem trước Áp dụng / Sửa kỳ áp dụng (A7) và đánh dấu kỳ đã thuộc rubric khác.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        JOIN FETCH t.fromSemester f
        LEFT JOIN FETCH t.toSemester
        WHERE t.type = :type
        ORDER BY f.startDate DESC, t.id DESC
    """)
    List<EvaluationTemplate> findAppliedByType(@Param("type") EvaluationType type);

    /**
     * Rubric cùng loại đã áp dụng có khoảng kỳ giao với khoảng [fromStart, toStart] (R3), trừ rubric excludeId.
     * - fromStart: start_date của "Từ kỳ" mới.
     * - toStart: start_date của "Đến kỳ" mới; null = khoảng mới chưa có kỳ kết thúc.
     * Hai khoảng giao nhau khi mỗi khoảng bắt đầu không muộn hơn điểm kết thúc của khoảng kia.
     * Gọi sau lockAllByType trong cùng transaction để 2 thao tác đồng thời không cùng lọt qua.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        JOIN FETCH t.fromSemester f
        LEFT JOIN FETCH t.toSemester ts
        WHERE t.type = :type
          AND t.id <> :excludeId
          AND (:toStart IS NULL OR f.startDate <= :toStart)
          AND (ts.id IS NULL OR ts.startDate >= :fromStart)
        ORDER BY f.startDate ASC
    """)
    List<EvaluationTemplate> findOverlapping(@Param("type") EvaluationType type,
                                             @Param("excludeId") Long excludeId,
                                             @Param("fromStart") LocalDate fromStart,
                                             @Param("toStart") LocalDate toStart);

    /**
     * Rubric cùng loại có khoảng kỳ chứa học kỳ bắt đầu ngày semesterStart:
     * from.start_date <= semesterStart và (to null hoặc to.start_date >= semesterStart).
     * Rubric Nháp bị loại. Các khoảng không giao nhau (R3) nên tối đa 1 kết quả; rỗng = kỳ trống (R4).
     * Dùng khi tạo học kỳ mới hoặc sửa start_date của học kỳ.
     */
    @Query("""
        SELECT t FROM EvaluationTemplate t
        JOIN t.fromSemester f
        LEFT JOIN t.toSemester ts
        WHERE t.type = :type
          AND f.startDate <= :semesterStart
          AND (ts.id IS NULL OR ts.startDate >= :semesterStart)
    """)
    Optional<EvaluationTemplate> findCoveringSemesterStart(@Param("type") EvaluationType type,
                                                           @Param("semesterStart") LocalDate semesterStart);

    /**
     * Số học kỳ đang trỏ tới từng rubric (qua 1 trong 3 cột advisor / examiner / council_template_id),
     * mỗi dòng gồm [templateId (Long), số học kỳ (Long)]. JOIN sang Semester (feature semester) chỉ để đọc.
     */
    @Query("""
        SELECT t.id, COUNT(DISTINCT s.id) FROM Semester s, EvaluationTemplate t
        WHERE t.id IN :templateIds
          AND (s.advisorTemplate = t OR s.examinerTemplate = t OR s.councilTemplate = t)
        GROUP BY t.id
    """)
    List<Object[]> countSemestersByTemplateIds(@Param("templateIds") Collection<Long> templateIds);

    /**
     * Khóa MỌI rubric cùng loại, kể cả Nháp (SELECT ... FOR UPDATE), sắp theo id để thứ tự khóa luôn cố định.
     * Khóa cả Nháp vì rubric đang được Áp dụng luôn nằm trong tập này, nên tập khóa không bao giờ rỗng:
     * khi loại chưa có rubric nào áp dụng, 2 request Áp dụng 2 rubric Nháp khác nhau vẫn phải chờ nhau.
     * Không JOIN sang Semester để không khóa dòng học kỳ.
     * Chỉ khóa dòng (PESSIMISTIC_WRITE), không tăng version, nên không làm hỏng optimistic lock khi sửa Nháp.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM EvaluationTemplate t
        WHERE t.type = :type
        ORDER BY t.id ASC
    """)
    List<EvaluationTemplate> lockAllByType(@Param("type") EvaluationType type);
}
