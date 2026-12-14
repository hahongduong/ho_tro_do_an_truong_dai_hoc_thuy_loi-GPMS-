package com.example.tlu_gpms_system.features.advisor.entity;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Table(name = "advisor_title_quota")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorTitleQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // Liên kết bảng danh mục học hàm học vị
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_title_id")
    AcademicTitle academicTitleRef;

    // Mã chức danh: "MASTER", "DOCTOR", "ASSOCIATE_PROFESSOR", "PROFESSOR"
    @Column(name = "title_code", nullable = false)
    String titleCode;

    // Tên chức danh: "Thạc sĩ", "Tiến sĩ", "Phó Giáo sư", "Giáo sư"
    @Column(name = "title_name", nullable = false)
    String titleName;

    // Viết tắt: "ThS.", "TS.", "PGS.TS.", "GS.TS."
    @Column(name = "academic_title", nullable = false)
    String academicTitle;

    // Số SV tối đa cho GV trong trường (nếu chưa có thì bỏ trống null)
    @Column(name = "internal_quota")
    Integer internalQuota;

    // Số SV tối đa cho GV ngoài trường (nếu chưa có thì bỏ trống null)
    @Column(name = "external_quota")
    Integer externalQuota;

    // Cấu hình theo học kỳ (null nếu là cấu hình mặc định toàn hệ thống)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id")
    Semester semester;

    // Cấu hình theo ngành (null nếu là cấu hình chung)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "major_id")
    Major major;
}
