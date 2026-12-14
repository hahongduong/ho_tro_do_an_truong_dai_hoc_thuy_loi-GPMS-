package com.example.tlu_gpms_system.features.account.dto.response;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

// Kết quả nhập thủ công 1 giáo viên: service trả về để controller gói vào APIResponse<Void> (code + message), không trả ra data
@Getter
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TeacherCreationResult {
    int code; // 1000: thành công (xanh), 1100: cảnh báo (vàng)
    String message;
}

