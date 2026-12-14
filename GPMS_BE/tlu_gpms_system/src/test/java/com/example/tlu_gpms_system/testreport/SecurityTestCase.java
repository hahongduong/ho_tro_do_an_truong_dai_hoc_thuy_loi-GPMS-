package com.example.tlu_gpms_system.testreport;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mô tả một case bảo mật (401/403, token đã đăng xuất, lộ dữ liệu) cho sheet SecurityTest
 * của báo cáo 5.2 (cột A–G). Cột Status và Notes do {@link ItcReportExtension} điền.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SecurityTestCase {

    /** Mã case, dạng TC-SEC-001. */
    String id();

    /** Scenario Name. */
    String scenario();

    /** Role / Session, ví dụ "Sinh viên (STUDENT)", "Chưa đăng nhập", "Token đã đăng xuất". */
    String roleSession();

    /** Coverage Technique, đúng danh sách của template. */
    Technique technique();

    /** Given: trạng thái trước khi gọi. */
    String given();

    /** When: hành động (HTTP method + URL). */
    String when();

    /** Then: HTTP status, code, message, dữ liệu có bị lộ hay không. */
    String then();

    enum Technique {
        EP("Equivalence Partitioning (EP)"),
        BVA("Boundary Value Analysis (BVA)"),
        DECISION_TABLE("Decision Table Testing"),
        STATE_TRANSITION("State Transition Testing"),
        USE_CASE("Use Case Testing"),
        ERROR_GUESSING("Error Guessing"),
        BRANCH_CONDITION("Branch / Condition Coverage"),
        INPUT_DOMAIN("Input Domain Partitioning");

        private final String label;

        Technique(String label) { this.label = label; }

        public String label() { return label; }
    }
}
