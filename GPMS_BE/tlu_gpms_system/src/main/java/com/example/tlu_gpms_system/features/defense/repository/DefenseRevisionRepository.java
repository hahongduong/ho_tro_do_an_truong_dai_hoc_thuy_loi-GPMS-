package com.example.tlu_gpms_system.features.defense.repository;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DefenseRevisionRepository extends JpaRepository<DefenseRevision, Long> {

    // Yêu cầu chỉnh sửa kèm Hội đồng, sinh viên, đề tài, GVHD (duyệt / nộp / thông báo)
    @Query("""
        SELECT r FROM DefenseRevision r
        JOIN FETCH r.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH c.major mj
        JOIN FETCH da.thesisTopic tp
        JOIN FETCH tp.student st
        JOIN FETCH st.account sa
        LEFT JOIN FETCH tp.lecturer l
        LEFT JOIN FETCH l.account la
        LEFT JOIN FETCH tp.coLecturer cl
        LEFT JOIN FETCH cl.account cla
        WHERE r.publicId = :publicId
    """)
    Optional<DefenseRevision> findByPublicIdWithDetails(@Param("publicId") UUID publicId);

    @Query("""
        SELECT r FROM DefenseRevision r
        JOIN FETCH r.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH c.major mj
        JOIN FETCH da.thesisTopic tp
        JOIN FETCH tp.student st
        JOIN FETCH st.account sa
        LEFT JOIN FETCH tp.lecturer l
        LEFT JOIN FETCH l.account la
        LEFT JOIN FETCH tp.coLecturer cl
        LEFT JOIN FETCH cl.account cla
        WHERE r.id = :id
    """)
    Optional<DefenseRevision> findByIdWithDetails(@Param("id") Long id);

    // Yêu cầu chỉnh sửa của sinh viên (theo tài khoản) – mới nhất trước
    @Query("""
        SELECT r FROM DefenseRevision r
        JOIN FETCH r.defenseAssignment da
        JOIN FETCH da.council c
        JOIN FETCH c.semester s
        JOIN FETCH da.thesisTopic tp
        WHERE tp.student.account.id = :accountId
        ORDER BY r.createdAt DESC
    """)
    List<DefenseRevision> findAllByStudentAccountId(@Param("accountId") Long accountId);

    // Id các yêu cầu job hạn nộp cần xét (mỗi id được xử lý trong 1 transaction riêng)
    @Query("SELECT r.id FROM DefenseRevision r WHERE r.status IN :statuses ORDER BY r.id")
    List<Long> findIdsByStatusIn(@Param("statuses") Collection<RevisionStatus> statuses);

    // Chỉ lấy id (không nạp entity) để khóa trước khi đọc dữ liệu
    @Query("SELECT r.id FROM DefenseRevision r WHERE r.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM DefenseRevision r WHERE r.id = :id")
    Optional<DefenseRevision> findByIdForUpdate(@Param("id") Long id);

    List<DefenseRevision> findAllByDefenseAssignmentIdIn(Collection<Long> defenseAssignmentIds);
}
