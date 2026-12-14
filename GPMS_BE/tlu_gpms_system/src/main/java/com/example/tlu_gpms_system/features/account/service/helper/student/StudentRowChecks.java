package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportRowResult;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// Các bước kiểm tra dòng sinh viên khi thêm / import / sửa (không truy vấn DB, dữ liệu truyền vào qua tham số)
public final class StudentRowChecks {

    private StudentRowChecks() {
    }

    // SĐT bị tài khoản khác giữ (kể cả tài khoản đã tắt, khác role). owner = null khi tạo tài khoản mới
    public static boolean isPhoneTakenByOther(String phone, Account owner,
                                              Map<String, List<Account>> accountsByPhone) {
        return accountsByPhone.getOrDefault(phone, List.of()).stream()
                .anyMatch(account -> owner == null || !account.getId().equals(owner.getId()));
    }

    // Tất cả các dòng bị trùng đều bị gắn lỗi (không ưu tiên dòng đầu tiên).
    // Ô đã lỗi ở bước trước thì không tính trùng
    public static <R, C extends Enum<C>> void markDuplicates(List<R> rows, List<Map<C, ErrorCode>> rowErrors,
                                                             C column, Function<R, String> getter,
                                                             ErrorCode duplicateError) {
        List<String> keys = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            keys.add(rowErrors.get(i).containsKey(column) ? null : TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
        }
        DuplicateUtils.findDuplicateIndexes(keys).forEach(i -> rowErrors.get(i).put(column, duplicateError));
    }

    // Ngành điền trong dòng phải thuộc phạm vi của người import. Ô ngành trống / đã lỗi ở bước trước thì bỏ qua
    public static <R, C extends Enum<C>> void markOutOfScope(List<R> rows, List<Map<C, ErrorCode>> rowErrors,
                                                             C column, Function<R, String> getter,
                                                             Map<String, Major> majorMap, MajorScope scope) {
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).containsKey(column)) {
                continue;
            }
            Major major = majorMap.get(TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
            if (major != null && !scope.allows(major)) {
                rowErrors.get(i).put(column, ErrorCode.MAJOR_NOT_IN_SCOPE);
            }
        }
    }

    // Key là tên ngành hoặc mã ngành (viết thường). Tên ngành được ưu tiên: mã ngành không ghi đè key tên
    public static Map<String, Major> buildMajorMap(List<Major> majors) {
        Map<String, Major> majorMap = new HashMap<>();
        for (Major major : majors) {
            majorMap.put(TextNormalizer.toLowerKey(major.getName()), major);
        }
        for (Major major : majors) {
            if (major.getCode() != null && !major.getCode().isBlank()) {
                majorMap.putIfAbsent(TextNormalizer.toLowerKey(major.getCode()), major);
            }
        }
        return majorMap;
    }

    public static StudentImportRowResult toRowResult(StudentRowData row, StudentRowOutcome outcome) {
        return StudentImportRowResult.builder()
                .rowNumber(row.getRowNumber())
                .studentCode(row.getStudentCode())
                .firstName(row.getFirstName())
                .lastName(row.getLastName())
                .email(row.getEmail())
                .phone(row.getPhone())
                .batch(row.getBatch())
                .className(row.getClassName())
                .majorName(row.getMajor())
                .status(outcome.status())
                .message(outcome.error() == null ? outcome.message() : outcome.errorMessage())
                .build();
    }
}
