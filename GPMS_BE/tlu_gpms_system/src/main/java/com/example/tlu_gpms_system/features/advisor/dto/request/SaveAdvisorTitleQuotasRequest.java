package com.example.tlu_gpms_system.features.advisor.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SaveAdvisorTitleQuotasRequest {
    String semesterId; // ID hoặc publicId học kỳ (nếu lưu theo kỳ), để null nếu lưu cấu hình chung
    List<AdvisorTitleQuotaDTO> quotas;
}

