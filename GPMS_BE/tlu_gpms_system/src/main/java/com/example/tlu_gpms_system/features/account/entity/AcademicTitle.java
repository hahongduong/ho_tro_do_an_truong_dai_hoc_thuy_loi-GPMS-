package com.example.tlu_gpms_system.features.account.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Table(name = "academic_title")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AcademicTitle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // Mã chức danh: "MASTER", "DOCTOR", "ASSOCIATE_PROFESSOR", "PROFESSOR"
    @Column(name = "code", nullable = false, unique = true)
    String code;

    // Tên đầy đủ: "Thạc sĩ", "Tiến sĩ", "Phó Giáo sư", "Giáo sư"
    @Column(name = "name", nullable = false)
    String name;

    // Tên viết tắt: "ThS.", "TS.", "PGS.TS.", "GS.TS."
    @Column(name = "abbreviation", nullable = false)
    String abbreviation;

    // Thứ tự ưu tiên sắp xếp (1, 2, 3, 4)
    @Column(name = "sort_order")
    Integer sortOrder;
}

