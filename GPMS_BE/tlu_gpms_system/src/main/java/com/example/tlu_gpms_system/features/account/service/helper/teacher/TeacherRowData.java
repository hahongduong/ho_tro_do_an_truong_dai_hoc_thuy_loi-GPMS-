package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;

import java.util.List;

// Dữ liệu 1 dòng đã qua trim, chuẩn hóa Unicode (NFC), chuyển email về chữ thường
public class TeacherRowData {

    private static final List<String> ACADEMIC_TITLES = List.of(
            "PGS.TS.", "PGS.TS", "GS.TS.", "GS.TS",
            "PGS.", "PGS", "GS.", "GS",
            "TS.", "TS", "ThS.", "ThS", "Ths.", "Ths",
            "CN.", "CN", "KS.", "KS");

    private final int rowNumber;
    private final String teacherCode;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final String phone;
    private final String organization;
    private final String major;
    private final String academicTitle;
    private final Long academicTitleId;
    private final Integer maxStudents;

    public TeacherRowData(int rowNumber, String firstName, String lastName, String email,
            String phone, String organization, String major) {
        this(rowNumber, "", firstName, lastName, email, phone, organization, major, null, null, null);
    }

    public TeacherRowData(int rowNumber, String firstName, String lastName, String email,
            String phone, String organization, String major, String academicTitle) {
        this(rowNumber, "", firstName, lastName, email, phone, organization, major, academicTitle, null, null);
    }

    public TeacherRowData(int rowNumber, String firstName, String lastName, String email,
            String phone, String organization, String major, String academicTitle, Long academicTitleId) {
        this(rowNumber, "", firstName, lastName, email, phone, organization, major, academicTitle, academicTitleId, null);
    }

    public TeacherRowData(int rowNumber, String firstName, String lastName, String email,
            String phone, String organization, String major, String academicTitle, Long academicTitleId, Integer maxStudents) {
        this(rowNumber, "", firstName, lastName, email, phone, organization, major, academicTitle, academicTitleId, maxStudents);
    }

    public TeacherRowData(int rowNumber, String teacherCode, String firstName, String lastName, String email,
            String phone, String organization, String major, String academicTitle, Long academicTitleId, Integer maxStudents) {
        this.rowNumber = rowNumber;
        this.teacherCode = TextNormalizer.normalize(teacherCode);
        String normalizedFirstName = TextNormalizer.normalize(firstName);
        String resolvedTitle = academicTitle != null && !academicTitle.isBlank()
                ? normalizeAcademicTitle(academicTitle)
                : extractAcademicTitle(normalizedFirstName);

        if (resolvedTitle != null) {
            // Đã tách hoặc có title -> loại bỏ title ra khỏi firstName nếu còn sót
            this.firstName = removeAcademicTitlePrefix(normalizedFirstName, resolvedTitle);
        } else {
            this.firstName = normalizedFirstName;
        }

        this.lastName = TextNormalizer.normalize(lastName);
        this.email = TextNormalizer.toLowerKey(email);
        this.phone = TextNormalizer.normalize(phone);
        this.organization = TextNormalizer.normalize(organization);
        this.major = TextNormalizer.normalize(major);
        this.academicTitle = resolvedTitle;
        this.academicTitleId = academicTitleId;
        this.maxStudents = maxStudents;
    }

    // Đọc từ Excel: cells theo đúng thứ tự cột TeacherColumn
    public static TeacherRowData fromCells(int rowNumber, List<String> cells) {
        String teacherCode = cells.size() > TeacherColumn.TEACHER_CODE.ordinal()
                ? cells.get(TeacherColumn.TEACHER_CODE.ordinal())
                : "";
        String academicTitle = cells.size() > TeacherColumn.ACADEMIC_TITLE.ordinal()
                ? cells.get(TeacherColumn.ACADEMIC_TITLE.ordinal())
                : null;
        return new TeacherRowData(
                rowNumber,
                teacherCode,
                cells.get(TeacherColumn.FIRST_NAME.ordinal()),
                cells.get(TeacherColumn.LAST_NAME.ordinal()),
                cells.get(TeacherColumn.EMAIL.ordinal()),
                cells.get(TeacherColumn.PHONE.ordinal()),
                cells.get(TeacherColumn.ORGANIZATION.ordinal()),
                cells.get(TeacherColumn.MAJOR.ordinal()),
                academicTitle,
                null,
                null);
    }

    // Dùng chung pipeline cho thêm thủ công (coi như dòng số 1)
    public static TeacherRowData fromRequest(TeacherCreationRequest request) {
        return new TeacherRowData(
                1,
                nullToEmpty(request.getTeacherCode()),
                nullToEmpty(request.getFirstName()),
                nullToEmpty(request.getLastName()),
                nullToEmpty(request.getEmail()),
                nullToEmpty(request.getPhone()),
                nullToEmpty(request.getOrganization()),
                nullToEmpty(request.getEffectiveMajor()),
                request.getEffectiveAcademicTitle(),
                request.getAcademicTitleId(),
                request.getMaxStudents());
    }

    public TeacherRowData withMajor(String newMajor) {
        return new TeacherRowData(rowNumber, teacherCode, firstName, lastName, email, phone, organization, newMajor, academicTitle,
                academicTitleId, maxStudents);
    }

    public TeacherRowData withOrganization(String newOrg) {
        return new TeacherRowData(rowNumber, teacherCode, firstName, lastName, email, phone, newOrg, major, academicTitle,
                academicTitleId, maxStudents);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    public static String normalizeAcademicTitle(String rawTitle) {
        if (rawTitle == null || rawTitle.isBlank()) {
            return null;
        }
        String t = rawTitle.trim();
        if (t.equalsIgnoreCase("ThS") || t.equalsIgnoreCase("ThS.") || t.equalsIgnoreCase("Thạc sĩ")
                || t.equalsIgnoreCase("Thạc sỹ")) {
            return "ThS.";
        }
        if (t.equalsIgnoreCase("TS") || t.equalsIgnoreCase("TS.") || t.equalsIgnoreCase("Tiến sĩ")
                || t.equalsIgnoreCase("Tiến sỹ")) {
            return "TS.";
        }
        if (t.equalsIgnoreCase("PGS.TS") || t.equalsIgnoreCase("PGS.TS.") || t.equalsIgnoreCase("PGS")
                || t.equalsIgnoreCase("Phó Giáo sư")) {
            return "PGS.TS.";
        }
        if (t.equalsIgnoreCase("GS.TS") || t.equalsIgnoreCase("GS.TS.") || t.equalsIgnoreCase("GS")
                || t.equalsIgnoreCase("Giáo sư")) {
            return "GS.TS.";
        }
        return t;
    }

    private static String extractAcademicTitle(String fullNameOrFirst) {
        if (fullNameOrFirst == null || fullNameOrFirst.isBlank()) {
            return null;
        }
        String trimmed = fullNameOrFirst.trim();
        for (String title : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, title, 0, title.length())) {
                return normalizeAcademicTitle(title);
            }
        }
        return null;
    }

    private static String removeAcademicTitlePrefix(String text, String title) {
        if (text == null)
            return "";
        String trimmed = text.trim();
        for (String t : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, t, 0, t.length())) {
                return trimmed.substring(t.length()).trim();
            }
        }
        return trimmed;
    }

    public static String[] splitName(String name) {
        if (name == null || name.isBlank()) {
            return new String[] { "", "", "" };
        }
        String trimmed = name.trim();
        String title = extractAcademicTitle(trimmed);
        if (title != null) {
            trimmed = removeAcademicTitlePrefix(trimmed, title);
        }
        String[] parts = trimmed.trim().split("\\s+");
        if (parts.length == 1) {
            return new String[] { "", parts[0], title != null ? title : "" };
        }
        String lastName = parts[parts.length - 1];
        String firstName = String.join(" ", java.util.Arrays.copyOfRange(parts, 0, parts.length - 1));
        return new String[] { firstName, lastName, title != null ? title : "" };
    }

    public int getRowNumber() {
        return rowNumber;
    }

    public String getTeacherCode() {
        return teacherCode;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getOrganization() {
        return organization;
    }

    public String getMajor() {
        return major;
    }

    public String getAcademicTitle() {
        return academicTitle;
    }

    public Long getAcademicTitleId() {
        return academicTitleId;
    }

    public Integer getMaxStudents() {
        return maxStudents;
    }
}
