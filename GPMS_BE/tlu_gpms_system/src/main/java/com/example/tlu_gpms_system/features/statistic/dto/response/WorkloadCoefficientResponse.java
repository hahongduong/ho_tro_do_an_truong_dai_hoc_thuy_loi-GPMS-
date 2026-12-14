package com.example.tlu_gpms_system.features.statistic.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Hệ số quy đổi giờ (FE hiển thị công thức, không tự lưu hệ số riêng)
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class WorkloadCoefficientResponse {
    BigDecimal supervising;
    BigDecimal chairperson;
    BigDecimal secretary;
    BigDecimal councilMember;
    BigDecimal examiner;
}
