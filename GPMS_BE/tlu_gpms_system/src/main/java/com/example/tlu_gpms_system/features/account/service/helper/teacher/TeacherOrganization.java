package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import lombok.Getter;

// Loại giáo viên (trong trường / ngoài trường), suy ra từ đuôi email.
// Cột đơn vị công tác lưu thẳng tên trường; giáo viên trong trường bắt buộc là TLU_NAME
@Getter
public enum TeacherOrganization {
    INTERNAL,
    EXTERNAL;

    // Tên chuẩn lưu vào DB cho giáo viên trong trường
    public static final String TLU_NAME = "Trường Đại học Thủy lợi";

    private static final String INTERNAL_EMAIL_DOMAIN = "@tlu.edu.vn";
    private static final String EXTERNAL_EMAIL_DOMAIN = "@gmail.com";

    // email đã chuẩn hóa về chữ thường. Chỉ nhận "@tlu.edu.vn" (trong trường) và "@gmail.com" (ngoài trường),
    // đuôi khác (kể cả email sinh viên "@e.tlu.edu.vn") -> null
    public static TeacherOrganization ofEmail(String email) {
        if (email.endsWith(INTERNAL_EMAIL_DOMAIN)) {
            return INTERNAL;
        }
        return email.endsWith(EXTERNAL_EMAIL_DOMAIN) ? EXTERNAL : null;
    }

    // Không phân biệt hoa/thường
    public static boolean isTluName(String value) {
        return TextNormalizer.toLowerKey(TLU_NAME).equals(TextNormalizer.toLowerKey(value));
    }

    // Tên TLU viết khác hoa/thường -> đổi về chuỗi chuẩn; tên trường khác giữ nguyên
    public static String canonicalize(String value) {
        return isTluName(value) ? TLU_NAME : value;
    }
}
