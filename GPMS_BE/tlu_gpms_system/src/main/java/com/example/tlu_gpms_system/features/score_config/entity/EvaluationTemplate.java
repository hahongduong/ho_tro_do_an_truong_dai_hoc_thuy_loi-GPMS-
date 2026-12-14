package com.example.tlu_gpms_system.features.score_config.entity;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Biểu mẫu Rubric chấm điểm (EvaluationTemplate), dùng chung cho mọi ngành và nhiều học kỳ.
 *
 * - Rubric lưu khoảng học kỳ áp dụng [from_semester, to_semester]. Thứ tự kỳ so theo semester.start_date.
 *   + from_semester = null: rubric Nháp (chưa áp dụng), được sửa / xóa tự do.
 *   + to_semester = null: rubric áp dụng cho đến khi Trưởng ngành đặt "Đến kỳ".
 * - Học kỳ trỏ tới rubric qua 3 khóa ngoại (advisor / examiner / council_template_id).
 *   Khóa ngoại do hệ thống đồng bộ theo khoảng kỳ của rubric, Trưởng ngành không gán tay.
 * - Ràng buộc (service kiểm tra, khóa bản ghi cùng type bằng SELECT ... FOR UPDATE):
 *   + R1: "Từ kỳ" phải là kỳ chưa kết thúc.
 *   + R2: "Đến kỳ" không được bắt đầu trước "Từ kỳ".
 *   + R3: các rubric cùng loại đã áp dụng có khoảng kỳ không giao nhau.
 *   + R4: được phép có kỳ không thuộc rubric nào (kỳ trống).
 *   + R5: kỳ đã có phiếu chấm luôn phải nằm trong khoảng của rubric mà phiếu đang dùng.
 * - Chỉ được áp dụng khi tổng trọng số tiêu chí = 100% và mỗi nhóm có ít nhất 1 tiêu chí.
 */
@Table(
    name = "evaluation_template",
    indexes = {
        @Index(name = "idx_eval_template_type_from_semester", columnList = "type, from_semester_id")
    }
)
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EvaluationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // publicId dùng để truy xuất thông tin từ bên ngoài qua API
    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Tên biểu mẫu (VD: "Rubric đánh giá ĐATN - Cán bộ hướng dẫn")
    @Column(name = "name", nullable = false)
    String name;

    // Loại phiếu: ADVISOR, EXAMINER, COUNCIL
    // Lưu VARCHAR thay vì ENUM của MySQL: thêm giá trị enum mới không phải ALTER lại cột
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", nullable = false, length = 30)
    EvaluationType type;

    // "Từ kỳ": học kỳ bắt đầu áp dụng; null = rubric Nháp (chưa áp dụng)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_semester_id")
    Semester fromSemester;

    // "Đến kỳ": học kỳ cuối cùng áp dụng (Trưởng ngành chọn); null = chưa xác định kỳ kết thúc
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_semester_id")
    Semester toSemester;

    // Trưởng ngành tạo biểu mẫu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    Account createdBy;

    // Trưởng ngành sửa gần nhất
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    Account updatedBy;

    // Phiên bản bản ghi (optimistic lock): 2 người cùng sửa thì người lưu sau nhận lỗi 409, không ghi đè.
    // Hibernate tự đặt 0 khi tạo mới và tăng 1 mỗi lần cập nhật, không gán tay.
    @Version
    @Column(name = "version", nullable = false)
    Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
