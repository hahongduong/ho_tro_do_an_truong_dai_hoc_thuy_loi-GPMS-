package com.example.tlu_gpms_system.features.advisor.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;

import java.util.Arrays;
import java.util.List;

/**
 * Lớp tiện ích (Helper) xử lý học hàm, học vị, chuẩn hóa họ tên giảng viên
 * và xác định định mức mặc định cho module Giảng viên hướng dẫn.
 */
public final class AdvisorTitleHelper {

    /**
     * Regex biểu thức chính quy kiểm tra định dạng email hợp lệ.
     */
    public static final String EMAIL_PATTERN = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    /**
     * Danh sách các tiền tố học hàm, học vị thường gặp theo thứ tự ưu tiên (dài trước, ngắn sau).
     */
    public static final List<String> ACADEMIC_TITLES = List.of(
            "PGS.TS.", "PGS.TS", "GS.TS.", "GS.TS",
            "PGS.", "PGS", "GS.", "GS",
            "TS.", "TS", "ThS.", "ThS", "Ths.", "Ths",
            "CN.", "CN", "KS.", "KS"
    );

    private AdvisorTitleHelper() {
    }

    /**
     * Kiểm tra giảng viên có thuộc biên chế nội bộ Trường Đại học Thủy Lợi (TLU) hay không.
     * Căn cứ vào trường tổ chức (organization) hoặc đuôi tên miền email (@tlu.edu.vn).
     *
     * @param teacher Thực thể giảng viên
     * @return true nếu là giảng viên nội bộ TLU, ngược lại false
     */
    public static boolean isInternalTeacher(Teacher teacher) {
        if (teacher == null) return false;
        if (teacher.getOrganization() != null && TeacherOrganization.isTluName(teacher.getOrganization())) {
            return true;
        }
        if (teacher.getAccount() != null && teacher.getAccount().getEmail() != null) {
            return teacher.getAccount().getEmail().toLowerCase().endsWith("@tlu.edu.vn");
        }
        return false;
    }

    /**
     * Chuẩn hóa chuỗi học hàm, học vị về 4 nhóm danh mục chuẩn: "PGS.TS.", "GS.TS.", "TS.", "ThS.".
     *
     * @param title Chuỗi học vị đầu vào (ví dụ: "Tiến sĩ", "TS", "Thạc sỹ", "PGS")
     * @return Chuỗi viết tắt chuẩn hóa tương ứng
     */
    public static String normalizeTitleCategory(String title) {
        if (title == null || title.isBlank()) return null;
        String t = title.trim();
        if (t.contains("PGS") || t.equalsIgnoreCase("Phó Giáo sư")) return "PGS.TS.";
        if (t.contains("GS") || t.equalsIgnoreCase("Giáo sư")) return "GS.TS.";
        if (t.contains("TS") || t.equalsIgnoreCase("Tiến sĩ") || t.equalsIgnoreCase("Tiến sỹ")) return "TS.";
        if (t.contains("ThS") || t.contains("Ths") || t.equalsIgnoreCase("Thạc sĩ") || t.equalsIgnoreCase("Thạc sỹ")) return "ThS.";
        return t;
    }

    /**
     * Lấy mã định danh chức danh (code) mặc định theo nhóm danh mục chuẩn.
     *
     * @param category Nhóm danh mục chuẩn (PGS.TS., GS.TS., TS., ThS.)
     * @return Mã code tương ứng (ASSOCIATE_PROFESSOR, PROFESSOR, DOCTOR, MASTER)
     */
    public static String defaultTitleCode(String category) {
        if ("PGS.TS.".equals(category)) return "ASSOCIATE_PROFESSOR";
        if ("GS.TS.".equals(category)) return "PROFESSOR";
        if ("TS.".equals(category)) return "DOCTOR";
        return "MASTER";
    }

    /**
     * Lấy tên hiển thị tiếng Việt của chức danh theo nhóm danh mục chuẩn.
     *
     * @param category Nhóm danh mục chuẩn
     * @return Tên hiển thị đầy đủ (Phó Giáo sư, Giáo sư, Tiến sĩ, Thạc sĩ)
     */
    public static String defaultTitleName(String category) {
        if ("PGS.TS.".equals(category)) return "Phó Giáo sư";
        if ("GS.TS.".equals(category)) return "Giáo sư";
        if ("TS.".equals(category)) return "Tiến sĩ";
        return "Thạc sĩ";
    }

    /**
     * Bóc tách tiền tố học hàm / học vị từ chuỗi họ tên đầy đủ (ví dụ: "TS. Nguyễn Văn A" -> "TS.").
     *
     * @param fullName Chuỗi họ tên có thể chứa học vị ở đầu
     * @return Tiền tố học vị tìm thấy, hoặc null nếu không có
     */
    public static String extractAcademicTitle(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return null;
        }
        String trimmed = fullName.trim();
        for (String title : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, title, 0, title.length())) {
                return title;
            }
        }
        return null;
    }

    /**
     * Loại bỏ tiền tố học hàm / học vị khỏi chuỗi họ tên (ví dụ: "TS. Nguyễn Văn A" -> "Nguyễn Văn A").
     *
     * @param fullName Chuỗi họ tên gốc
     * @return Họ tên sạch không còn tiền tố học vị
     */
    public static String removeAcademicTitle(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String trimmed = fullName.trim();
        for (String title : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, title, 0, title.length())) {
                return trimmed.substring(title.length()).trim();
            }
        }
        return trimmed;
    }

    /**
     * Tách chuỗi họ tên thành họ đệm (firstName) và tên chính (lastName).
     * <p>
     * Quy ước hệ thống TLU GPMS:
     * <ul>
     *     <li>{@code lastName}: Từ cuối cùng trong họ tên (ví dụ: "A")</li>
     *     <li>{@code firstName}: Các từ còn lại phía trước (ví dụ: "Nguyễn Văn")</li>
     * </ul>
     * Nếu chuỗi tên rỗng, sử dụng phần prefix của email làm fallback lastName.
     *
     * @param name          Chuỗi họ tên cần tách
     * @param fallbackEmail Email dự phòng nếu chuỗi tên rỗng
     * @return Mảng 2 phần tử: [firstName, lastName]
     */
    public static String[] splitName(String name, String fallbackEmail) {
        if (name == null || name.isBlank()) {
            String prefix = fallbackEmail != null && fallbackEmail.contains("@")
                    ? fallbackEmail.substring(0, fallbackEmail.indexOf('@'))
                    : (fallbackEmail != null ? fallbackEmail : "");
            return new String[]{"", prefix};
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return new String[]{"", parts[0]};
        }
        String lastName = parts[parts.length - 1];
        String firstName = String.join(" ", Arrays.copyOfRange(parts, 0, parts.length - 1));
        return new String[]{firstName, lastName};
    }
}
