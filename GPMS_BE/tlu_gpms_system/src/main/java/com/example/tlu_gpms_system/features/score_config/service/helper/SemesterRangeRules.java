package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Quy tắc khoảng học kỳ áp dụng của rubric [from, to] (from bắt buộc khi đã áp dụng, to null = chưa xác định).
 *
 * - Thứ tự học kỳ so theo start_date. Kỳ S thuộc khoảng khi from.start <= S.start và (to null hoặc S.start <= to.start).
 * - Kỳ đã kết thúc khi end_date < hôm nay.
 * - Chỉ trả kết quả đúng / sai hoặc danh sách vi phạm; ném lỗi nghiệp vụ là việc của Service.
 * - R3 (không giao nhau với rubric khác) kiểm tra bằng query khi đã khóa (EvaluationTemplateRepository.findOverlapping);
 *   overlaps ở đây dùng cho xem trước và unit test.
 */
public final class SemesterRangeRules {

    private SemesterRangeRules() {
    }

    // Học kỳ đã kết thúc trước hôm nay
    public static boolean isEnded(Semester semester, LocalDate today) {
        return semester.getEndDate().isBefore(today);
    }

    // R1: "Từ kỳ" phải là kỳ chưa kết thúc (kỳ đang diễn ra vẫn được)
    public static boolean isValidFromSemester(Semester fromSemester, LocalDate today) {
        return !isEnded(fromSemester, today);
    }

    // R2: "Đến kỳ" (nếu có) không được bắt đầu trước "Từ kỳ"; chọn cùng một kỳ là hợp lệ
    public static boolean isValidOrder(Semester fromSemester, Semester toSemester) {
        return toSemester == null || !toSemester.getStartDate().isBefore(fromSemester.getStartDate());
    }

    // Kỳ có nằm trong khoảng [from, to] không
    public static boolean contains(Semester fromSemester, Semester toSemester, Semester semester) {
        LocalDate start = semester.getStartDate();
        return !start.isBefore(fromSemester.getStartDate())
                && (toSemester == null || !start.isAfter(toSemester.getStartDate()));
    }

    // Hai khoảng [aFrom, aTo] và [bFrom, bTo] có chung ít nhất một kỳ (mỗi khoảng bắt đầu không muộn hơn điểm kết thúc của khoảng kia)
    public static boolean overlaps(Semester aFrom, Semester aTo, Semester bFrom, Semester bTo) {
        boolean aStartsBeforeBEnds = bTo == null || !aFrom.getStartDate().isAfter(bTo.getStartDate());
        boolean bStartsBeforeAEnds = aTo == null || !bFrom.getStartDate().isAfter(aTo.getStartDate());
        return aStartsBeforeBEnds && bStartsBeforeAEnds;
    }

    // R5: các kỳ đã có phiếu chấm nhưng nằm ngoài khoảng mới [from, to]; rỗng = hợp lệ
    public static List<Semester> findExcludedSemesters(Collection<Semester> semestersWithSheets,
                                                       Semester fromSemester, Semester toSemester) {
        if (semestersWithSheets == null) {
            return List.of();
        }
        return semestersWithSheets.stream()
                .filter(s -> !contains(fromSemester, toSemester, s))
                .toList();
    }
}
