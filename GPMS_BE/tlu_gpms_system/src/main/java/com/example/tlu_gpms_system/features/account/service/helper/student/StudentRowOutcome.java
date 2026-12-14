package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

// Kết quả xử lý 1 dòng. error là lỗi (ERROR) hoặc cảnh báo (WARNING); message là thông báo của dòng lưu thành công;
// fields dùng để dựng message lỗi: ACCOUNT_DUPLICATED -> các trường trùng với tài khoản đã có,
// ROW_INFO_INVALID -> các trường nhập sai
public record StudentRowOutcome(RowImportStatus status, ErrorCode error, List<String> fields, String message) {

    public static StudentRowOutcome saved(String message) {
        return new StudentRowOutcome(RowImportStatus.SUCCESS, null, List.of(), message);
    }

    public static StudentRowOutcome warning(ErrorCode warning) {
        return new StudentRowOutcome(RowImportStatus.WARNING, warning, List.of(), null);
    }

    public static StudentRowOutcome error(ErrorCode error) {
        return new StudentRowOutcome(RowImportStatus.ERROR, error, List.of(), null);
    }

    public static StudentRowOutcome invalid(List<String> invalidFields) {
        return new StudentRowOutcome(RowImportStatus.ERROR, ErrorCode.ROW_INFO_INVALID, invalidFields, null);
    }

    public static StudentRowOutcome duplicated(List<String> duplicatedFields) {
        return new StudentRowOutcome(RowImportStatus.ERROR, ErrorCode.ACCOUNT_DUPLICATED, duplicatedFields, null);
    }

    // Message của lỗi / cảnh báo, VD "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống",
    // "Họ, Tên và Số điện thoại không hợp lệ, vui lòng kiểm tra lại"
    public String errorMessage() {
        return switch (error) {
            case ACCOUNT_DUPLICATED -> String.join(", ", fields) + " trùng với tài khoản đã tồn tại trong hệ thống";
            case ROW_INFO_INVALID -> String.join(", ", fields.subList(0, fields.size() - 1))
                    + " và " + fields.get(fields.size() - 1) + " không hợp lệ, vui lòng kiểm tra lại";
            default -> error.getMessage();
        };
    }

    // 1 lỗi -> lỗi cụ thể; >= 2 lỗi -> liệt kê các trường sai theo thứ tự cột (errors là EnumMap)
    public static <C extends Enum<C>> StudentRowOutcome rowError(Map<C, ErrorCode> errors, Function<C, String> label) {
        if (errors.size() == 1) {
            return StudentRowOutcome.error(errors.values().iterator().next());
        }
        return StudentRowOutcome.invalid(errors.keySet().stream().map(label).toList());
    }

    public static int count(List<StudentRowOutcome> outcomes, RowImportStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }
}
