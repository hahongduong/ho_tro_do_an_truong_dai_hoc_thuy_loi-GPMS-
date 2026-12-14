package com.example.tlu_gpms_system.features.report.dto.response;

import com.example.tlu_gpms_system.common.utils.pdf_scanner.StudentIdCheckStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Kết quả kiểm tra sơ bộ file báo cáo kiểm tra trùng lặp khi GVHD vừa chọn file (chưa lưu gì).
 * studentIdStatus = UNVERIFIED -> FE hiện dòng cảnh báo vàng "Thông tin có thể không khớp!", không chặn GVHD.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PlagiarismPrecheckResponse {

    StudentIdCheckStatus studentIdStatus;
    String documentName;
    Double similarityScore;
}
