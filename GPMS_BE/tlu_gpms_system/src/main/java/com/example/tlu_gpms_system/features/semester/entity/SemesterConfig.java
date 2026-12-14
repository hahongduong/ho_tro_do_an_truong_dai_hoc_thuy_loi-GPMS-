package com.example.tlu_gpms_system.features.semester.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Table(name = "semester_config")
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    // Kỳ 1: Mặc định tháng 8 -> tháng 1 năm sau
    @Column(name = "term1_start_month", nullable = false)
    @Builder.Default
    Integer term1StartMonth = 8;

    @Column(name = "term1_start_day", nullable = false)
    @Builder.Default
    Integer term1StartDay = 1;

    @Column(name = "term1_end_month", nullable = false)
    @Builder.Default
    Integer term1EndMonth = 1;

    @Column(name = "term1_end_day", nullable = false)
    @Builder.Default
    Integer term1EndDay = 31;

    // Kỳ 2: Mặc định tháng 2 -> tháng 7
    @Column(name = "term2_start_month", nullable = false)
    @Builder.Default
    Integer term2StartMonth = 2;

    @Column(name = "term2_start_day", nullable = false)
    @Builder.Default
    Integer term2StartDay = 1;

    @Column(name = "term2_end_month", nullable = false)
    @Builder.Default
    Integer term2EndMonth = 7;

    @Column(name = "term2_end_day", nullable = false)
    @Builder.Default
    Integer term2EndDay = 31;

    @Column(name = "updated_at")
    LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
        if (term1StartMonth == null) term1StartMonth = 8;
        if (term1StartDay == null) term1StartDay = 1;
        if (term1EndMonth == null) term1EndMonth = 1;
        if (term1EndDay == null) term1EndDay = 31;
        if (term2StartMonth == null) term2StartMonth = 2;
        if (term2StartDay == null) term2StartDay = 1;
        if (term2EndMonth == null) term2EndMonth = 7;
        if (term2EndDay == null) term2EndDay = 31;
    }
}
