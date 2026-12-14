package com.example.tlu_gpms_system.features.advisor.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdvisorTitleQuotaDTO {
    Long id;
    Long academicTitleId;  // ID từ bảng academic_title
    String titleCode;      // "MASTER", "DOCTOR", "ASSOCIATE_PROFESSOR", "PROFESSOR"
    String titleName;      // "Thạc sĩ", "Tiến sĩ", "Phó Giáo sư", "Giáo sư"
    String academicTitle;  // "ThS.", "TS.", "PGS.TS.", "GS.TS."
    Integer internalQuota; // Trong trường (SV)
    Integer externalQuota; // Ngoài trường (SV)
    Long majorId;
    String majorName;
}
