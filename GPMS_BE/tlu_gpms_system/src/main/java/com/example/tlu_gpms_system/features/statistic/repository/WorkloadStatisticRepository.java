package com.example.tlu_gpms_system.features.statistic.repository;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * Truy vấn thống kê giờ đồ án của giáo viên.
 * CHỈ ĐỌC: kế thừa Repository (không phải JpaRepository) nên không có save/delete.
 * JOIN sang entity của feature khác (outline, defense, account) theo ngoại lệ Read-only Projection,
 * gom nhóm ngay trong DB để tránh N+1 query.
 * <p>
 * Tham số chung:
 * - allMajors = true: không lọc ngành sinh viên (majorIds bị bỏ qua, vẫn phải truyền list khác rỗng)
 * - majorIds: id ngành của SINH VIÊN cần thống kê
 * - teacherId: null = mọi giáo viên, khác null = chỉ giáo viên đó
 * Mỗi dòng trả về bắt đầu bằng (teacherId, studentMajorId, ...).
 */
public interface WorkloadStatisticRepository extends Repository<Teacher, Long> {

    // Số đồ án GVHD chính: (teacherId, majorId, count)
    @Query("SELECT t.lecturer.id, s.major.id, COUNT(t) FROM ThesisTopic t JOIN t.student s " +
            "WHERE t.semester.id = :semesterId AND t.lecturer IS NOT NULL " +
            "AND t.status NOT IN :excludedStatuses " +
            "AND (:allMajors = true OR s.major.id IN :majorIds) " +
            "AND (:teacherId IS NULL OR t.lecturer.id = :teacherId) " +
            "GROUP BY t.lecturer.id, s.major.id")
    List<Object[]> countSupervisedTopics(@Param("semesterId") Long semesterId,
                                         @Param("excludedStatuses") Collection<TopicStatus> excludedStatuses,
                                         @Param("allMajors") boolean allMajors,
                                         @Param("majorIds") Collection<Long> majorIds,
                                         @Param("teacherId") Long teacherId);

    // Số đồ án đồng hướng dẫn (tính đủ 1 đồ án như GVHD chính): (teacherId, majorId, count)
    @Query("SELECT t.coLecturer.id, s.major.id, COUNT(t) FROM ThesisTopic t JOIN t.student s " +
            "WHERE t.semester.id = :semesterId AND t.coLecturer IS NOT NULL " +
            "AND t.status NOT IN :excludedStatuses " +
            "AND (:allMajors = true OR s.major.id IN :majorIds) " +
            "AND (:teacherId IS NULL OR t.coLecturer.id = :teacherId) " +
            "GROUP BY t.coLecturer.id, s.major.id")
    List<Object[]> countCoSupervisedTopics(@Param("semesterId") Long semesterId,
                                           @Param("excludedStatuses") Collection<TopicStatus> excludedStatuses,
                                           @Param("allMajors") boolean allMajors,
                                           @Param("majorIds") Collection<Long> majorIds,
                                           @Param("teacherId") Long teacherId);

    // Số sinh viên bảo vệ ở các hội đồng giáo viên tham gia, theo vai trò: (teacherId, majorId, CouncilMemberRole, count)
    // Bỏ hội đồng đã hủy và sinh viên không đạt phản biện (không ra bảo vệ)
    @Query("SELECT m.teacher.id, s.major.id, m.role, COUNT(a) FROM DefenseAssignment a " +
            "JOIN a.council c " +
            "JOIN DefenseCouncilMember m ON m.council = c " +
            "JOIN a.thesisTopic tt JOIN tt.student s " +
            "WHERE c.semester.id = :semesterId AND c.status <> :cancelledCouncil " +
            "AND a.defenseStatus <> :failedReview " +
            "AND (:allMajors = true OR s.major.id IN :majorIds) " +
            "AND (:teacherId IS NULL OR m.teacher.id = :teacherId) " +
            "GROUP BY m.teacher.id, s.major.id, m.role")
    List<Object[]> countCouncilStudents(@Param("semesterId") Long semesterId,
                                        @Param("cancelledCouncil") CouncilStatus cancelledCouncil,
                                        @Param("failedReview") DefenseStatus failedReview,
                                        @Param("allMajors") boolean allMajors,
                                        @Param("majorIds") Collection<Long> majorIds,
                                        @Param("teacherId") Long teacherId);

    // Số đồ án phản biện theo thứ tự GVPB (1 hoặc 2): (teacherId, majorId, examinerOrder, count)
    @Query("SELECT cm.teacher.id, s.major.id, e.examinerOrder, COUNT(e) FROM ExaminerAssignment e " +
            "JOIN e.councilMember cm " +
            "JOIN e.defenseAssignment a JOIN a.council c " +
            "JOIN a.thesisTopic tt JOIN tt.student s " +
            "WHERE c.semester.id = :semesterId AND c.status <> :cancelledCouncil " +
            "AND (:allMajors = true OR s.major.id IN :majorIds) " +
            "AND (:teacherId IS NULL OR cm.teacher.id = :teacherId) " +
            "GROUP BY cm.teacher.id, s.major.id, e.examinerOrder")
    List<Object[]> countExaminerReviews(@Param("semesterId") Long semesterId,
                                        @Param("cancelledCouncil") CouncilStatus cancelledCouncil,
                                        @Param("allMajors") boolean allMajors,
                                        @Param("majorIds") Collection<Long> majorIds,
                                        @Param("teacherId") Long teacherId);

    // Thông tin giáo viên hiển thị trên bảng: giáo viên có số liệu (teacherIds)
    // cộng giáo viên đang hoạt động thuộc các ngành đang xem (majorIds), để người chưa có giờ vẫn hiện số 0.
    // Dòng: (id, publicId, email, firstName, lastName, majorId, majorCode, majorName, organization)
    @Query("SELECT t.id, t.publicId, a.email, a.firstName, a.lastName, mj.id, mj.code, mj.name, t.organization " +
            "FROM Teacher t JOIN t.account a LEFT JOIN t.major mj " +
            "WHERE t.id IN :teacherIds OR (a.status = true AND mj.id IN :majorIds)")
    List<Object[]> findTeacherInfos(@Param("teacherIds") Collection<Long> teacherIds,
                                    @Param("majorIds") Collection<Long> majorIds);
}
