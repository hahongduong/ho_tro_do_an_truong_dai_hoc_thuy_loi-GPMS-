package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * BƯỚC 14 – Pha 1b: Cảnh báo điểm lệch & tính điểm bảo vệ (QĐ1305 – Điều 9, inter_3.md).
 *
 * Lớp tính toán thuần (không phụ thuộc Spring / DB):
 * - Đầu vào: điểm từng GVHD (1 hoặc 2 khi có GV đồng hướng dẫn), 2 điểm GVPB, điểm Hội đồng đã nộp (tối thiểu 3, ai chưa nộp coi như vắng)
 *   (điểm cá nhân, KHÔNG làm tròn). Có 2 GVHD thì điểm GVHD = TB 2 phiếu, tính là 1 điểm cá nhân.
 * - Cảnh báo lệch (KHÔNG loại điểm, mọi điểm vẫn được tính), trung bình so sánh KHÔNG làm tròn:
 *   + Bước 1: điểm Hội đồng so với trung bình các điểm Hội đồng;
 *   + Bước 2: điểm GVPB so với trung bình các điểm Hội đồng;
 *   + Bước 3: điểm GVHD so với trung bình gộp điểm GVPB và Hội đồng.
 *   Lệch khi |điểm - trung bình so sánh| >= 1.5. Gặp điểm lệch, Chủ tịch / Thư ký dùng bảng thử điểm,
 *   người chấm tự sửa phiếu của mình tới khi Hoàn tất bảo vệ.
 * - councilScore = round1(TB các điểm Hội đồng đã nộp);
 *   finalScore   = round1(TB cộng các điểm cá nhân: GVHD (TB nếu có 2) + 2 GVPB + 3-5 Hội đồng, tối đa 8 điểm);
 *   Đạt khi councilScore >= PASS_SCORE và finalScore >= PASS_SCORE (không đạt vẫn có finalScore).
 */
public final class DefenseScoreCalculator {

    public static final int EXAMINER_COUNT = 2;
    public static final int COUNCIL_COUNT = 5;
    // Tối thiểu số phiếu Hội đồng đã nộp để tính điểm (QĐ1305: Hội đồng tối thiểu 3 người); ai chưa nộp coi như vắng
    public static final int MIN_COUNCIL_COUNT = 3;

    // Độ chính xác khi chia trung bình (không làm tròn về 1 chữ số)
    private static final MathContext AVG_CONTEXT = MathContext.DECIMAL128;

    private DefenseScoreCalculator() {
    }

    /**
     * @param advisors  điểm phiếu ADVISOR đã nộp của từng GVHD (GVHD chính trước, GV đồng hướng dẫn sau); null = chưa nộp
     * @param examiners điểm 2 phiếu EXAMINER đã nộp (theo thứ tự GVPB 1, 2); null = chưa nộp
     * @param council   điểm các phiếu COUNCIL đã nộp (3 - 5 phiếu, thành viên chưa nộp coi như vắng; thứ tự tùy ý, kết quả giữ đúng thứ tự)
     */
    public static Outcome calculate(List<BigDecimal> advisors, List<BigDecimal> examiners, List<BigDecimal> council) {
        List<BigDecimal> advs = advisors != null ? advisors : Collections.emptyList();
        List<BigDecimal> exams = examiners != null ? examiners : Collections.emptyList();
        List<BigDecimal> members = council != null ? council : Collections.emptyList();
        if (advs.isEmpty() || advs.stream().anyMatch(Objects::isNull)
                || exams.size() != EXAMINER_COUNT || exams.stream().anyMatch(Objects::isNull)
                || members.size() < MIN_COUNCIL_COUNT || members.size() > COUNCIL_COUNT
                || members.stream().anyMatch(Objects::isNull)) {
            return Outcome.pending(advs, exams, members);
        }

        // Bước 1, 2: điểm Hội đồng và điểm phản biện so với trung bình các điểm Hội đồng đã nộp
        BigDecimal avgCouncil = average(members);
        List<ScoreCheck> councilChecks = check(members, avgCouncil);
        List<ScoreCheck> examinerChecks = check(exams, avgCouncil);

        // Điểm GVHD: có GV đồng hướng dẫn thì lấy TB 2 phiếu (không làm tròn), tính là 1 điểm cá nhân
        BigDecimal advisorScore = average(advs);

        // Bước 3: điểm GVHD so với trung bình gộp từng điểm cá nhân của GVPB và Hội đồng.
        // Mọi phiếu GVHD nhận chung kết quả xét của điểm TB này.
        List<BigDecimal> reviewPool = new ArrayList<>(exams);
        reviewPool.addAll(members);
        ScoreCheck advisorCheck = check(List.of(advisorScore), average(reviewPool)).get(0);
        List<ScoreCheck> advisorChecks = advs.stream()
                .map(s -> new ScoreCheck(s, advisorCheck.deviated(), advisorCheck.deviation()))
                .toList();

        // Điểm Tổng kết: TB cộng các điểm cá nhân (1 GVHD + 2 GVPB + 3-5 HĐ; 1 thành viên vắng thì còn 7 điểm), không lấy TB 3 đầu điểm, không loại điểm lệch
        List<BigDecimal> finalPool = new ArrayList<>();
        finalPool.add(advisorScore);
        finalPool.addAll(exams);
        finalPool.addAll(members);
        BigDecimal councilScore = ScoreConstants.round1(avgCouncil);
        BigDecimal finalScore = ScoreConstants.round1(average(finalPool));

        DefenseScoreResult result = ScoreConstants.isPassed(councilScore) && ScoreConstants.isPassed(finalScore)
                ? DefenseScoreResult.PASSED : DefenseScoreResult.FAILED;
        return new Outcome(true, advisorChecks, examinerChecks, councilChecks, councilScore, finalScore, result);
    }

    // Trung bình cộng, không làm tròn về 1 chữ số
    public static BigDecimal average(List<BigDecimal> values) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            sum = sum.add(v);
        }
        return sum.divide(BigDecimal.valueOf(values.size()), AVG_CONTEXT);
    }

    private static List<ScoreCheck> check(List<BigDecimal> scores, BigDecimal average) {
        List<ScoreCheck> result = new ArrayList<>(scores.size());
        for (BigDecimal score : scores) {
            BigDecimal deviation = score.subtract(average).abs();
            // Lệch đúng bằng 1.5 cũng bị cảnh báo
            boolean deviated = deviation.compareTo(ScoreConstants.INVALID_DEVIATION) >= 0;
            result.add(new ScoreCheck(score, deviated, deviation));
        }
        return result;
    }

    private static List<ScoreCheck> uncheckedList(List<BigDecimal> scores) {
        return scores.stream()
                .filter(Objects::nonNull)
                .map(s -> new ScoreCheck(s, null, null))
                .toList();
    }

    /**
     * Kết quả xét 1 điểm cá nhân. deviated = true: lệch >= 1.5 (chỉ cảnh báo, điểm vẫn được tính).
     * deviated / deviation = null: chưa đủ dữ liệu để xét. Value object nội bộ, không trả thẳng ra API.
     */
    public record ScoreCheck(BigDecimal score, Boolean deviated, BigDecimal deviation) {
    }

    /**
     * Kết quả xét điểm của 1 sinh viên. Value object nội bộ, không trả thẳng ra API.
     *
     * @param complete  đã đủ dữ liệu (mọi GVHD + 2 GVPB + tối thiểu 3 HĐ) để tính điểm
     * @param advisors  kết quả xét từng phiếu GVHD, đúng thứ tự đầu vào (cùng kết quả xét của điểm GVHD TB)
     */
    public record Outcome(boolean complete,
                          List<ScoreCheck> advisors,
                          List<ScoreCheck> examiners,
                          List<ScoreCheck> council,
                          BigDecimal councilScore,
                          BigDecimal finalScore,
                          DefenseScoreResult result) {

        static Outcome pending(List<BigDecimal> advisors, List<BigDecimal> examiners, List<BigDecimal> council) {
            return new Outcome(false, uncheckedList(advisors), uncheckedList(examiners), uncheckedList(council),
                    null, null, DefenseScoreResult.PENDING);
        }

        // Có ít nhất 1 điểm lệch >= 1.5 (để hiện cảnh báo)
        public boolean hasDeviation() {
            return complete && (anyDeviated(advisors) || anyDeviated(examiners) || anyDeviated(council));
        }

        private static boolean anyDeviated(List<ScoreCheck> checks) {
            return checks.stream().anyMatch(c -> Boolean.TRUE.equals(c.deviated()));
        }
    }
}
