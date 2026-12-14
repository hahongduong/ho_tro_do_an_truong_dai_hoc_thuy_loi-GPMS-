
package com.example.tlu_gpms_system.features.registration.repository;

import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AdvisorRegistrationRepository extends JpaRepository<AdvisorRegistration, Long> {

    Optional<AdvisorRegistration> findByPublicId(UUID publicId);

    List<AdvisorRegistration> findAllByPublicIdIn(Collection<UUID> publicIds);

    // Lấy tất cả đơn đăng ký trong học kỳ kèm thông tin chi tiết
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.semester.id = :semesterId
            """)
    List<AdvisorRegistration> findAllWithDetailsBySemesterId(
            @Param("semesterId") Long semesterId
    );

    // Lấy đơn đăng ký trong học kỳ theo trạng thái
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.semester.id = :semesterId AND ar.status = :status
            """)
    List<AdvisorRegistration> findAllWithDetailsBySemesterIdAndStatus(
            @Param("semesterId") Long semesterId,
            @Param("status") RegistrationStatus status
    );

    // Lấy danh sách đơn đang PENDING của một giảng viên trong học kỳ (kèm tài khoản sinh viên để gửi thông báo)
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            WHERE ar.semester.id = :semesterId
              AND ar.lecturer.id = :lecturerId
              AND ar.status = :status
            """)
    List<AdvisorRegistration> findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
            @Param("semesterId") Long semesterId,
            @Param("lecturerId") Long lecturerId,
            @Param("status") RegistrationStatus status
    );

    // Lấy danh sách đơn theo publicId kèm thông tin chi tiết
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account sa
            LEFT JOIN FETCH ar.lecturer l
            LEFT JOIN FETCH l.account la
            LEFT JOIN FETCH l.academicTitle
            WHERE ar.publicId IN :publicIds
            """)
    List<AdvisorRegistration> findAllWithDetailsByPublicIdIn(
            @Param("publicIds") Collection<UUID> publicIds
    );

    // Lấy danh sách đơn theo học kỳ và sinh viên
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId AND ar.student.id = :studentId
            """)
    List<AdvisorRegistration> findAllBySemesterIdAndStudentId(
            @Param("semesterId") Long semesterId,
            @Param("studentId") Long studentId
    );

    // Thống kê số đơn theo từng giảng viên
    @Query("""
            SELECT ar.lecturer.id, COUNT(ar)
            FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
              AND ar.status IN :statuses
              AND ar.lecturer IS NOT NULL
            GROUP BY ar.lecturer.id
            """)
    List<Object[]> countAssignedGroupedByLecturer(
            @Param("semesterId") Long semesterId,
            @Param("statuses") Collection<RegistrationStatus> statuses
    );

    // Đếm số đơn đang chiếm chỉ tiêu của một giảng viên
    @Query("""
            SELECT COUNT(ar)
            FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
              AND ar.lecturer.id = :lecturerId
              AND ar.status IN :statuses
            """)
    long countAssignedByLecturer(
            @Param("semesterId") Long semesterId,
            @Param("lecturerId") Long lecturerId,
            @Param("statuses") Collection<RegistrationStatus> statuses
    );

    // Lấy lịch sử đăng ký của sinh viên trong một học kỳ.
    // Đơn mới nhất nằm ở vị trí đầu tiên.
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account
            LEFT JOIN FETCH ar.lecturer t
            LEFT JOIN FETCH t.account
            JOIN FETCH ar.semester sem
            LEFT JOIN FETCH ar.deadline
            WHERE s.id = :studentId
            AND sem.id = :semesterId
            ORDER BY ar.createdAt DESC, ar.id DESC
            """)
    List<AdvisorRegistration> findHistoryForStudentAndSemester(
            @Param("studentId") Long studentId,
            @Param("semesterId") Long semesterId
    );

    // Đếm số đơn đang chiếm chỉ tiêu của giảng viên.
    @Query("""
            SELECT COUNT(ar) FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
            AND ar.lecturer.id = :teacherId
            AND ar.status IN :statuses
            """)
    long countOccupiedSlots(
            @Param("semesterId") Long semesterId,
            @Param("teacherId") Long teacherId,
            @Param("statuses") Collection<RegistrationStatus> statuses
    );

    // Đếm số đơn đang chiếm chỉ tiêu, loại trừ đơn đang cập nhật.
    @Query("""
            SELECT COUNT(ar) FROM AdvisorRegistration ar
            WHERE ar.semester.id = :semesterId
            AND ar.lecturer.id = :teacherId
            AND ar.status IN :statuses
            AND ar.id <> :excludedId
            """)
    long countOccupiedSlotsExcludingRegistration(
            @Param("semesterId") Long semesterId,
            @Param("teacherId") Long teacherId,
            @Param("statuses") Collection<RegistrationStatus> statuses,
            @Param("excludedId") Long excludedId
    );

    // Lấy danh sách đơn đăng ký được gửi đến giảng viên.
    // Sắp xếp đơn mới nhất lên đầu.
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account
            LEFT JOIN FETCH s.major
            JOIN FETCH ar.semester sem
            WHERE ar.lecturer.id = :teacherId
            ORDER BY ar.submittedAt DESC, ar.id DESC
            """)
    List<AdvisorRegistration> findAllByLecturerId(
            @Param("teacherId") Long teacherId
    );

    // Lấy chi tiết đơn đăng ký theo publicId.
    // Đồng thời kiểm tra đơn phải thuộc giảng viên đang đăng nhập.
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account
            LEFT JOIN FETCH s.major
            JOIN FETCH ar.semester sem
            LEFT JOIN FETCH ar.deadline
            WHERE ar.publicId = :publicId
            AND ar.lecturer.id = :teacherId
            """)
    Optional<AdvisorRegistration> findByPublicIdAndLecturerId(
            @Param("publicId") UUID publicId,
            @Param("teacherId") Long teacherId
    );

    // Tìm kiếm và lọc đơn theo giảng viên, học kỳ, trạng thái và từ khóa.
    @Query("""
            SELECT ar FROM AdvisorRegistration ar
            JOIN FETCH ar.student s
            JOIN FETCH s.account a
            LEFT JOIN FETCH s.major
            LEFT JOIN FETCH ar.lecturer t
            LEFT JOIN FETCH t.account
            JOIN FETCH ar.semester sem
            LEFT JOIN FETCH ar.deadline
            WHERE ar.lecturer.id = :teacherId
              AND sem.publicId = :semesterPublicId
              AND (:status IS NULL OR ar.status = :status)
              AND (
                  :keyword IS NULL
                  OR TRIM(:keyword) = ''
                  OR LOWER(s.studentCode) LIKE LOWER(CONCAT('%', TRIM(:keyword), '%'))
                  OR LOWER(CONCAT(a.firstName, ' ', a.lastName))
                        LIKE LOWER(CONCAT('%', TRIM(:keyword), '%'))
              )
            ORDER BY ar.submittedAt DESC, ar.id DESC
            """)
    List<AdvisorRegistration> findByTeacherAndSemesterAndStatus(
            @Param("teacherId") Long teacherId,
            @Param("semesterPublicId") UUID semesterPublicId,
            @Param("status") RegistrationStatus status,
            @Param("keyword") String keyword
    );

    // Đếm tổng số đơn theo giảng viên và học kỳ.
    long countByLecturer_IdAndSemester_PublicId(
            Long teacherId,
            UUID semesterPublicId
    );

    // Đếm số đơn theo trạng thái.
    long countByLecturer_IdAndSemester_PublicIdAndStatus(
            Long teacherId,
            UUID semesterPublicId,
            RegistrationStatus status
    );

    // Đếm số đơn thuộc một tập hợp trạng thái.
    long countByLecturer_IdAndSemester_PublicIdAndStatusIn(
            Long teacherId,
            UUID semesterPublicId,
            Collection<RegistrationStatus> statuses
    );

    // Thống kê số đơn PENDING theo từng giảng viên trong học kỳ
    @Query("""
        SELECT ar.lecturer.id, COUNT(ar)
        FROM AdvisorRegistration ar
        WHERE ar.semester.id = :semesterId
          AND ar.status = :status
          AND ar.lecturer IS NOT NULL
        GROUP BY ar.lecturer.id
        """)
    List<Object[]> countRegistrationsGroupedByLecturerAndStatus(
            @Param("semesterId") Long semesterId,
            @Param("status") RegistrationStatus status
    );

    boolean existsByLecturerId(Long lecturerId);
}
