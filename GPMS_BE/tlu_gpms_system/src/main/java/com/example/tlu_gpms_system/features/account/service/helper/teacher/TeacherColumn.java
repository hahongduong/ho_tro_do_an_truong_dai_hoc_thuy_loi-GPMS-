package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;

import java.util.Set;

// Các cột trong file mẫu giáo viên, đúng thứ tự cột Excel
public enum TeacherColumn {
    TEACHER_CODE("Mã giảng viên", Set.of("mã giảng viên", "mã gv", "mã số", "teacher code", "code")),
    FIRST_NAME("Họ", Set.of("họ và tên đệm", "họ", "họ và tên")),
    LAST_NAME("Tên", Set.of("tên")),
    EMAIL("Email", Set.of("email")),
    PHONE("Số điện thoại", Set.of("số điện thoại")),
    ORGANIZATION("Đơn vị công tác", Set.of("đơn vị công tác")),
    MAJOR("Ngành", Set.of("ngành")),
    ACADEMIC_TITLE("Học hàm / Học vị", Set.of("học hàm / học vị", "học hàm", "học vị", "học hàm học vị", "chức danh", "học vị / học hàm", "academic title", "title", "degree", "academic rank", "academic_rank"));

    // Tên trường hiển thị trong message lỗi
    private final String label;
    // Tiêu đề hợp lệ, đã viết thường
    private final Set<String> headers;

    TeacherColumn(String label, Set<String> headers) {
        this.label = label;
        this.headers = headers;
    }

    public String getLabel() {
        return label;
    }

    public boolean matchesHeader(String header) {
        return headers.contains(TextNormalizer.toLowerKey(header));
    }
}

