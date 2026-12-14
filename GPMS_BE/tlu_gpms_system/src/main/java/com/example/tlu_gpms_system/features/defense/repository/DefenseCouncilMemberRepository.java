package com.example.tlu_gpms_system.features.defense.repository;

import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseCouncilMemberRepository extends JpaRepository<DefenseCouncilMember, Long> {

    Optional<DefenseCouncilMember> findByPublicId(UUID publicId);

    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.teacher t " +
           "JOIN FETCH t.account a " +
           "LEFT JOIN FETCH t.academicTitle at " +
           "LEFT JOIN FETCH t.major mj " +
           "WHERE m.council.id = :councilId")
    List<DefenseCouncilMember> findAllByCouncilIdWithTeacherDetails(@Param("councilId") Long councilId);

    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.teacher t " +
           "JOIN FETCH t.account a " +
           "LEFT JOIN FETCH t.academicTitle at " +
           "LEFT JOIN FETCH t.major mj " +
           "WHERE m.council.id IN :councilIds")
    List<DefenseCouncilMember> findAllByCouncilIdInWithTeacherDetails(@Param("councilIds") Collection<Long> councilIds);

    List<DefenseCouncilMember> findAllByCouncilId(Long councilId);

    @Modifying
    @Query("DELETE FROM DefenseCouncilMember m WHERE m.council.id = :councilId")
    void deleteAllByCouncilId(@Param("councilId") Long councilId);

    long countByCouncilIdAndRole(Long councilId, CouncilMemberRole role);

    long countByCouncilId(Long councilId);

    @Query("SELECT m FROM DefenseCouncilMember m JOIN FETCH m.council c WHERE c.semester.id = :semesterId")
    List<DefenseCouncilMember> findAllByCouncilSemesterId(@Param("semesterId") Long semesterId);

    boolean existsByCouncilSemesterIdAndTeacherId(Long semesterId, Long teacherId);

    // Vai trò của giảng viên trong 1 Hội đồng (quyền gắn động theo từng Hội đồng)
    Optional<DefenseCouncilMember> findByCouncilIdAndTeacherId(Long councilId, Long teacherId);

    // Vai trò của giảng viên trong 1 Hội đồng thuộc đúng học kỳ (dùng để phân quyền theo bảng thành viên Hội đồng)
    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.council c " +
           "WHERE c.id = :councilId " +
           "AND c.semester.id = :semesterId " +
           "AND m.teacher.id = :teacherId")
    Optional<DefenseCouncilMember> findMembership(@Param("councilId") Long councilId,
                                                 @Param("semesterId") Long semesterId,
                                                 @Param("teacherId") Long teacherId);

    // Các Hội đồng mà giảng viên là thành viên (màn của Chủ tịch / Thư ký / Ủy viên)
    @Query("SELECT m FROM DefenseCouncilMember m " +
           "JOIN FETCH m.council c " +
           "JOIN FETCH c.semester s " +
           "JOIN FETCH c.major mj " +
           "WHERE m.teacher.id = :teacherId " +
           "ORDER BY c.defenseStartTime DESC, c.code ASC")
    List<DefenseCouncilMember> findAllByTeacherIdWithCouncil(@Param("teacherId") Long teacherId);

    // Chỉ đọc: giảng viên đã có phiếu chấm COUNCIL cho bất kỳ sinh viên nào thuộc Hội đồng chưa
    @Query("SELECT COUNT(es) > 0 FROM EvaluationSheet es, DefenseAssignment da " +
           "WHERE da.council.id = :councilId " +
           "AND es.thesisTopic.id = da.thesisTopic.id " +
           "AND es.evaluator.id = :teacherId " +
           "AND es.type = com.example.tlu_gpms_system.features.score_config.enums.EvaluationType.COUNCIL")
    boolean existsCouncilSheetByTeacherInCouncil(@Param("councilId") Long councilId, @Param("teacherId") Long teacherId);
}
