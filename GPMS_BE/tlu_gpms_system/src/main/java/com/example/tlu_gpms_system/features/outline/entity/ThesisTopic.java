package com.example.tlu_gpms_system.features.outline.entity;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

/**
 * Entity Đề tài tốt nghiệp chính thức (ThesisTopic).
 * Thuộc feature "outline" (phục vụ liên kết xuyên suốt từ giai đoạn đăng ký đề tài, duyệt đề cương đến bảo vệ hội đồng).
 * 
 * Bảng này là bản ghi gốc đại diện cho việc sinh viên có đồ án trong kỳ:
 * - Được khởi tạo ngay khi Trưởng bộ môn import danh sách sinh viên đủ điều kiện làm đồ án vào học kỳ từ file Excel.
 * - Ban đầu: lecturer_id và name để NULL, current_stage = STAGE_1_REGISTERING_ADVISOR.
 * - Sau khi TBM chốt danh sách phân công GVHD: Cập nhật lecturer_id và chuyển stage sang STAGE_1_ADVISOR_ASSIGNED.
 * - Sau khi chốt tên đề tài chính thức (Giai đoạn 2): Cập nhật name và chuyển stage sang STAGE_2_TOPIC_CONFIRMED.
 */
@Table(
    name = "thesis_topic",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_topic_student_semester", columnNames = {"student_id", "semester_id"})
    },
    indexes = {
        @Index(name = "idx_topic_student", columnList = "student_id"),
        @Index(name = "idx_topic_lecturer", columnList = "lecturer_id"),
        @Index(name = "idx_topic_semester", columnList = "semester_id"),
        @Index(name = "idx_topic_stage", columnList = "current_stage"),
        @Index(name = "idx_topic_status", columnList = "status")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ThesisTopic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Tên đề tài chính thức bằng tiếng Việt (NULL khi mới import từ Excel, được chốt ở Giai đoạn 2)
    @Column(name = "name", length = 500)
    String name;

    // Sinh viên thực hiện đề tài (1 sinh viên 1 đề tài tốt nghiệp trong kỳ)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    Student student;

    // Giảng viên hướng dẫn chính (GVHD) (NULL khi mới import từ Excel, được cập nhật sau khi TBM chốt danh sách phân công)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecturer_id")
    Teacher lecturer;

    // Giảng viên đồng hướng dẫn / hướng dẫn phụ (nếu có, do TBM phân công theo BR-04)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "co_lecturer_id")
    Teacher coLecturer;

    // Đề cương đồ án gắn liền với đề tài (lưu trữ file, trạng thái duyệt và giảng viên nhận xét)
    @OneToOne(mappedBy = "thesisTopic", fetch = FetchType.LAZY)
    ThesisOutline outline;

    // Học kỳ thực hiện đồ án
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    Semester semester;

    // Liên kết tùy chọn tới đơn đăng ký GVHD ban đầu đã được duyệt chính thức
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "advisor_registration_id", unique = true)
    AdvisorRegistration advisorRegistration;

    // Mốc giai đoạn hiện tại (Stage-Gate Pipeline: STAGE_1_REGISTERING_ADVISOR -> STAGE_6_DEFENSE_COMPLETED)
    // Lưu VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không phải ALTER lại cột
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "current_stage", nullable = false, length = 50)
    @Builder.Default
    ThesisStage currentStage = ThesisStage.STAGE_1_REGISTERING_ADVISOR;

    // Trạng thái đề tài: OFFICIAL, IN_PROGRESS, COMPLETED, DISQUALIFIED, CANCELLED
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    TopicStatus status = TopicStatus.IN_PROGRESS;

    // Lý do bị đình chỉ đồ án (nếu có, ví dụ: "Không nộp đề cương đúng hạn")
    @Column(name = "disqualification_reason", columnDefinition = "TEXT")
    String disqualificationReason;

    @PrePersist
    protected void onCreate() {
        if (this.currentStage == null) {
            this.currentStage = ThesisStage.STAGE_1_REGISTERING_ADVISOR;
        }
        if (this.status == null) {
            this.status = TopicStatus.IN_PROGRESS;
        }
    }
}
