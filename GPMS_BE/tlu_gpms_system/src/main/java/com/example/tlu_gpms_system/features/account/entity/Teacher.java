package com.example.tlu_gpms_system.features.account.entity;

import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

@Table(name = "teacher")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Teacher {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Builder.Default
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId = UuidCreator.getTimeOrderedEpoch();

    // Mã giảng viên (Mã GV)
    @Column(name = "teacher_code", unique = true)
    String teacherCode;

    // Học hàm, học vị (liên kết bảng academic_title qua academic_title_id)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_title_id")
    AcademicTitle academicTitle;

    @Column(name = "organization", nullable = false)
    String organization; // Đơn vị công tác: tên trường (trong trường luôn là "Trường Đại học Thủy lợi")

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id") // null với giáo viên ngoài trường
    Major major;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    Account account;

    @PrePersist
    protected void onCreate() {
        if (this.publicId == null) {
            this.publicId = UuidCreator.getTimeOrderedEpoch();
        }
    }

    public String getAcademicTitleString() {
        return academicTitle != null ? academicTitle.getAbbreviation() : null;
    }
}
