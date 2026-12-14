package com.example.tlu_gpms_system.features.statistic.service.helper;

import com.example.tlu_gpms_system.features.statistic.dto.response.WorkloadAmountResponse;
import com.example.tlu_gpms_system.features.statistic.dto.response.WorkloadCoefficientResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Bộ đếm đầu việc của một giáo viên (có thể cho một ngành sinh viên) và công thức quy đổi giờ.
 * Class nội bộ có chủ đích riêng: biến đếm cộng dồn khi đọc kết quả query, không qua Jackson nên không dùng Lombok DTO.
 * <p>
 * Tổng giờ = HĐA x 14 + CT x 0.3 + TK x 0.3 + UV x 0.25 + (PB1 + PB2) x 1.5
 */
public final class WorkloadTally {

    public static final BigDecimal SUPERVISING_HOURS = new BigDecimal("14");
    public static final BigDecimal CHAIRPERSON_HOURS = new BigDecimal("0.3");
    public static final BigDecimal SECRETARY_HOURS = new BigDecimal("0.3");
    public static final BigDecimal COUNCIL_MEMBER_HOURS = new BigDecimal("0.25");
    public static final BigDecimal EXAMINER_HOURS = new BigDecimal("1.5");

    int supervised;
    int chairperson;
    int secretary;
    int councilMember;
    int examiner1;
    int examiner2;

    public void addSupervised(long count) {
        supervised += (int) count;
    }

    public void addChairperson(long count) {
        chairperson += (int) count;
    }

    public void addSecretary(long count) {
        secretary += (int) count;
    }

    public void addCouncilMember(long count) {
        councilMember += (int) count;
    }

    public void addExaminer(int order, long count) {
        if (order == 2) {
            examiner2 += (int) count;
        } else {
            examiner1 += (int) count;
        }
    }

    public void addAll(WorkloadTally other) {
        supervised += other.supervised;
        chairperson += other.chairperson;
        secretary += other.secretary;
        councilMember += other.councilMember;
        examiner1 += other.examiner1;
        examiner2 += other.examiner2;
    }

    public boolean isEmpty() {
        return supervised == 0 && chairperson == 0 && secretary == 0
                && councilMember == 0 && examiner1 == 0 && examiner2 == 0;
    }

    public int getSupervised() {
        return supervised;
    }

    public int getChairperson() {
        return chairperson;
    }

    public int getSecretary() {
        return secretary;
    }

    public int getCouncilMember() {
        return councilMember;
    }

    public int getExaminer1() {
        return examiner1;
    }

    public int getExaminer2() {
        return examiner2;
    }

    public BigDecimal supervisingHours() {
        return scale(SUPERVISING_HOURS.multiply(BigDecimal.valueOf(supervised)));
    }

    public BigDecimal councilHours() {
        return scale(CHAIRPERSON_HOURS.multiply(BigDecimal.valueOf(chairperson))
                .add(SECRETARY_HOURS.multiply(BigDecimal.valueOf(secretary)))
                .add(COUNCIL_MEMBER_HOURS.multiply(BigDecimal.valueOf(councilMember))));
    }

    public BigDecimal examinerHours() {
        return scale(EXAMINER_HOURS.multiply(BigDecimal.valueOf((long) examiner1 + examiner2)));
    }

    public BigDecimal totalHours() {
        return scale(supervisingHours().add(councilHours()).add(examinerHours()));
    }

    public WorkloadAmountResponse toResponse() {
        return WorkloadAmountResponse.builder()
                .supervisedCount(supervised)
                .chairpersonCount(chairperson)
                .secretaryCount(secretary)
                .councilMemberCount(councilMember)
                .examiner1Count(examiner1)
                .examiner2Count(examiner2)
                .supervisingHours(supervisingHours())
                .councilHours(councilHours())
                .examinerHours(examinerHours())
                .totalHours(totalHours())
                .build();
    }

    public static WorkloadCoefficientResponse coefficients() {
        return WorkloadCoefficientResponse.builder()
                .supervising(SUPERVISING_HOURS)
                .chairperson(CHAIRPERSON_HOURS)
                .secretary(SECRETARY_HOURS)
                .councilMember(COUNCIL_MEMBER_HOURS)
                .examiner(EXAMINER_HOURS)
                .build();
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}
