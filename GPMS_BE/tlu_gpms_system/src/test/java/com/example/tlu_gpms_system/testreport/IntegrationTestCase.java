package com.example.tlu_gpms_system.testreport;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mô tả một test case chức năng cho báo cáo 5.2 Integration Test (sheet Feature, cột A–E).
 * Case 401/403 không dùng annotation này mà dùng {@link SecurityTestCase}.
 * Mọi nội dung viết bằng lời nghiệp vụ, không chép code (xem skill integration-test-report-5-2).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface IntegrationTestCase {

    /** Mã case, dạng ITC001. */
    String id();

    /** Tên Function, dùng làm dòng nhóm trong sheet Feature. */
    String function();

    /** Cột B: "Kiểm tra <hành động> khi <điều kiện>". */
    String description();

    /** Cột C: các bước đánh số theo API, phân tách bằng \n. */
    String procedure();

    /** Cột D: kết quả quan sát được (HTTP status, code, message, dữ liệu trả về / thay đổi). */
    String expected();

    /** Cột E: tài khoản / trạng thái dữ liệu cần có trước. */
    String precondition() default "N/A";
}
