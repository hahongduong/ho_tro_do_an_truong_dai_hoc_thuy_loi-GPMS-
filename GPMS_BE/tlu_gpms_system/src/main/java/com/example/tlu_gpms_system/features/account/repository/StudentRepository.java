package com.example.tlu_gpms_system.features.account.repository;

import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

    // Cột "Trạng thái" của danh sách sinh viên (mã StudentListStatus), dùng cho cả SELECT lẫn bộ lọc để luôn khớp nhau.
    // Đề tài bị đình chỉ / hủy lấy TopicStatus; còn lại lấy current_stage, trừ 2 trường hợp hiển thị khác dữ liệu gốc:
    // - Giai đoạn 1 chưa phân công nhưng sinh viên đã có đơn đăng ký GVHD còn hiệu lực trong kỳ
    //   (PENDING / TEACHER_APPROVED / HOD_APPROVED, subquery chỉ đọc sang feature registration) -> "Đã gửi đơn đăng ký GVHD"
    // - Giai đoạn 2 nhưng chưa có tên đề tài (TBM chốt danh sách GVHD đẩy thẳng lên Giai đoạn 2) -> "Đã phân công GVHD"
    String STUDENT_LIST_STATUS = """
            CASE
                WHEN t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.DISQUALIFIED THEN 'DISQUALIFIED'
                WHEN t.status = com.example.tlu_gpms_system.features.outline.enums.TopicStatus.CANCELLED THEN 'CANCELLED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_REGISTERING_ADVISOR
                     AND EXISTS (SELECT 1 FROM AdvisorRegistration r
                                 WHERE r.student = s AND r.semester = se
                                   AND r.status IN (com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.PENDING,
                                                    com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.TEACHER_APPROVED,
                                                    com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus.HOD_APPROVED))
                     THEN 'STAGE_1_ADVISOR_REQUESTED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_REGISTERING_ADVISOR THEN 'STAGE_1_REGISTERING_ADVISOR'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_1_ADVISOR_ASSIGNED THEN 'STAGE_1_ADVISOR_ASSIGNED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED
                     AND (t.name IS NULL OR TRIM(t.name) = '') THEN 'STAGE_1_ADVISOR_ASSIGNED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_2_TOPIC_CONFIRMED THEN 'STAGE_2_TOPIC_CONFIRMED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_3_OUTLINE_APPROVED THEN 'STAGE_3_OUTLINE_APPROVED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_4_REPORT_APPROVED THEN 'STAGE_4_REPORT_APPROVED'
                WHEN t.currentStage = com.example.tlu_gpms_system.features.outline.enums.ThesisStage.STAGE_5_REVIEW_PASSED THEN 'STAGE_5_REVIEW_PASSED'
                ELSE 'STAGE_6_DEFENSE_COMPLETED'
            END
            """;

    // Điều kiện lọc dùng chung cho query danh sách và query đếm.
    // Danh sách đi từ thesis_topic: chỉ lấy sinh viên có đề tài trong học kỳ semesterId (JOIN chỉ đọc sang feature outline).
    // Tham số rỗng đã được Service đổi về null; null nghĩa là không lọc theo điều kiện đó.
    // keyword tìm theo mã SV, họ tên đầy đủ (Họ + Tên) hoặc email.
    // Lọc trạng thái theo đúng cột "Trạng thái" đang hiển thị (STUDENT_LIST_STATUS), status là mã StudentListStatus.
    // Không lọc theo phạm vi ngành: Trưởng ngành xem được sinh viên mọi ngành (chỉ import / sửa / xóa mới giới hạn ngành).
    String STUDENT_LIST_FILTER = """
            FROM ThesisTopic t
            JOIN t.semester se
            JOIN t.student s
            JOIN s.account a
            LEFT JOIN s.major m
            LEFT JOIN t.lecturer l
            LEFT JOIN l.account la
            LEFT JOIN l.academicTitle lat
            LEFT JOIN t.coLecturer cl
            LEFT JOIN cl.account cla
            LEFT JOIN cl.academicTitle clat
            WHERE se.publicId = :semesterId
              AND (:status IS NULL OR (""" + STUDENT_LIST_STATUS + """
                  ) = :status)
              AND (:keyword IS NULL
                   OR LOWER(s.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.email) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:batch IS NULL OR s.batch = :batch)
              AND (:majorId IS NULL OR m.publicId = :majorId)
            """;

    Optional<Student> findByPublicId(UUID publicId);

    boolean existsByStudentCode(String studentCode);

    // Dùng khi import: lấy 1 lần toàn bộ sinh viên đã tồn tại (tránh N+1)
    @Query("SELECT s FROM Student s JOIN FETCH s.account JOIN FETCH s.major WHERE s.studentCode IN :studentCodes")
    List<Student> findAllByStudentCodeIn(@Param("studentCodes") Collection<String> studentCodes);

    // Không có ORDER BY cố định: Service luôn truyền Sort đã qua whitelist (alias s., a., m. của query này)
    // Tên GV = học hàm học vị (viết tắt, bảng academic_title) + Họ + Tên; không có GV thì ra chuỗi rỗng, StudentResponse đổi về null
    @Query(value = """
            SELECT new com.example.tlu_gpms_system.features.account.dto.response.StudentResponse(
                s.publicId,
                s.studentCode,
                TRIM(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))),
                s.className,
                s.batch,
                m.name,
                t.name,
                TRIM(CONCAT(COALESCE(lat.abbreviation, ''), ' ', COALESCE(la.firstName, ''), ' ', COALESCE(la.lastName, ''))),
                TRIM(CONCAT(COALESCE(clat.abbreviation, ''), ' ', COALESCE(cla.firstName, ''), ' ', COALESCE(cla.lastName, ''))),
            """ + STUDENT_LIST_STATUS + """
                ,
                a.status
            )
            """ + STUDENT_LIST_FILTER,
            countQuery = "SELECT COUNT(t) " + STUDENT_LIST_FILTER)
    Page<StudentResponse> searchStudents(
            @Param("semesterId") UUID semesterId,
            @Param("keyword") String keyword,
            @Param("batch") String batch,
            @Param("majorId") UUID majorId,
            @Param("status") String status,
            Pageable pageable
    );

    // Giữ chữ ký cũ (lọc theo ThesisStage / TopicStatus) cho các chỗ đang gọi; chuyển sang mã StudentListStatus
    // cùng tên rồi gọi searchStudents. Trạng thái chỉ có khi hiển thị (STAGE_1_ADVISOR_REQUESTED) gọi thẳng searchStudents
    default Page<StudentResponse> findAllStudents(UUID semesterId, String keyword, String batch, UUID majorId,
                                                  ThesisStage stage, TopicStatus topicStatus, Pageable pageable) {
        String status = topicStatus != null ? topicStatus.name() : stage != null ? stage.name() : null;
        return searchStudents(semesterId, keyword, batch, majorId, status, pageable);
    }

    // Dropdown "Khóa": các khóa đang có sinh viên trong học kỳ semesterId (JOIN chỉ đọc sang thesis_topic), mọi ngành
    @Query("""
            SELECT DISTINCT s.batch
            FROM ThesisTopic t
            JOIN t.semester se
            JOIN t.student s
            LEFT JOIN s.major m
            WHERE se.publicId = :semesterId
              AND (:majorId IS NULL OR m.publicId = :majorId)
            ORDER BY s.batch
            """)
    List<String> findBatchesInSemester(@Param("semesterId") UUID semesterId,
                                       @Param("majorId") UUID majorId);

    // Điều kiện lọc dùng chung cho danh sách tài khoản sinh viên (Admin) và query đếm.
    // Không theo học kỳ: lấy mọi sinh viên trong hệ thống. Tham số rỗng đã được Service đổi về null (null = không lọc).
    // keyword tìm theo mã SV, họ tên đầy đủ (Họ + Tên) hoặc email; status lọc theo Account.status
    String STUDENT_ACCOUNT_FILTER = """
            FROM Student s
            JOIN s.account a
            LEFT JOIN s.major m
            WHERE (:keyword IS NULL
                   OR LOWER(s.studentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.email) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:batch IS NULL OR s.batch = :batch)
              AND (:majorId IS NULL OR m.publicId = :majorId)
              AND (:status IS NULL OR a.status = :status)
            """;

    // Không có ORDER BY cố định: Service luôn truyền Sort đã qua whitelist (alias s., a., m. của query này)
    @Query(value = """
            SELECT new com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse(
                s.publicId,
                s.studentCode,
                TRIM(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))),
                a.email,
                s.className,
                s.batch,
                m.name,
                a.status
            )
            """ + STUDENT_ACCOUNT_FILTER,
            countQuery = "SELECT COUNT(s) " + STUDENT_ACCOUNT_FILTER)
    Page<StudentAccountResponse> findAllStudentAccounts(
            @Param("keyword") String keyword,
            @Param("batch") String batch,
            @Param("majorId") UUID majorId,
            @Param("status") Boolean status,
            Pageable pageable
    );

    // Tất cả khóa của mọi sinh viên trong hệ thống (không theo học kỳ, không lọc phạm vi ngành)
    @Query("SELECT DISTINCT s.batch FROM Student s WHERE s.batch IS NOT NULL ORDER BY s.batch")
    List<String> findAllBatches();

    // Dùng khi sửa / xóa: lấy sinh viên kèm tài khoản và ngành để kiểm tra phạm vi, so sánh thay đổi
    @Query("SELECT s FROM Student s JOIN FETCH s.account JOIN FETCH s.major WHERE s.publicId = :publicId")
    Optional<Student> findWithAccountByPublicId(@Param("publicId") UUID publicId);

    @Query("""
            SELECT new com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse(
                s.publicId,
                s.studentCode,
                TRIM(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))),
                a.email,
                a.phone,
                m.name,
                s.className,
                s.batch,
                a.status
            )
            FROM Student s
            JOIN s.account a
            LEFT JOIN s.major m
            WHERE s.publicId = :publicId
            """)
    Optional<StudentDetailResponse> findStudentDetail(@Param("publicId") UUID publicId);

    // Sinh viên tự xem thông tin (GET /student/my-info): hồ sơ + Bộ môn, Khoa + đề tài của học kỳ semesterId.
    // JOIN chỉ đọc sang feature faculty và outline. Mỗi sinh viên tối đa 1 đề tài / học kỳ (uk_topic_student_semester).
    // semesterId null (chưa có học kỳ hiện tại) hoặc chưa có đề tài -> 3 trường đề tài null nhưng vẫn trả hồ sơ.
    // Tên GV = học hàm học vị (viết tắt) + Họ + Tên; không có GV thì CONCAT ra chuỗi rỗng -> NULLIF đổi về null
    @Query("""
            SELECT new com.example.tlu_gpms_system.features.account.dto.response.StudentMyInfoResponse(
                t.name,
                NULLIF(TRIM(CONCAT(COALESCE(lat.abbreviation, ''), ' ', COALESCE(la.firstName, ''), ' ', COALESCE(la.lastName, ''))), ''),
                NULLIF(TRIM(CONCAT(COALESCE(clat.abbreviation, ''), ' ', COALESCE(cla.firstName, ''), ' ', COALESCE(cla.lastName, ''))), ''),
                TRIM(CONCAT(COALESCE(a.firstName, ''), ' ', COALESCE(a.lastName, ''))),
                s.studentCode,
                s.batch,
                s.className,
                a.email,
                a.phone,
                m.name,
                f.name
            )
            FROM Student s
            JOIN s.account a
            LEFT JOIN s.major m
            LEFT JOIN m.faculty f
            LEFT JOIN ThesisTopic t ON t.student = s AND t.semester.publicId = :semesterId
            LEFT JOIN t.lecturer l
            LEFT JOIN l.account la
            LEFT JOIN l.academicTitle lat
            LEFT JOIN t.coLecturer cl
            LEFT JOIN cl.account cla
            LEFT JOIN cl.academicTitle clat
            WHERE a.id = :accountId
            """)
    Optional<StudentMyInfoResponse> findMyInfo(@Param("accountId") Long accountId,
                                               @Param("semesterId") UUID semesterId);


    //------------------------------------------Dương------------------------------------
    @Query("SELECT COUNT(s) FROM Student s WHERE s.major = :major")
    long countByMajor(@Param("major") com.example.tlu_gpms_system.features.faculty.entity.Major major);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.major.faculty = :faculty")
    long countByMajorFaculty(@Param("faculty") com.example.tlu_gpms_system.features.faculty.entity.Faculty faculty);

    // Đếm sinh viên có tài khoản còn hoạt động (Account.status = true, còn đăng nhập được)
    @Query("SELECT COUNT(s) FROM Student s JOIN s.account a WHERE s.major.faculty = :faculty AND a.status = true")
    long countActiveStudentsByFaculty(@Param("faculty") com.example.tlu_gpms_system.features.faculty.entity.Faculty faculty);

    @Query("SELECT COUNT(s) FROM Student s JOIN s.account a WHERE s.major = :major AND a.status = true")
    long countActiveStudentsByMajor(@Param("major") com.example.tlu_gpms_system.features.faculty.entity.Major major);
}
