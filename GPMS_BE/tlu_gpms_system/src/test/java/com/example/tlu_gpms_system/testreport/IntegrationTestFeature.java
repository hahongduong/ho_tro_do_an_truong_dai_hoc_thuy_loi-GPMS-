package com.example.tlu_gpms_system.testreport;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Thông tin cấp class cho báo cáo 5.2: phần đầu sheet Feature (ô B2, B3)
 * và một dòng của sheet Test Cases (Function Name | Sheet Name | Description | Pre-Condition).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface IntegrationTestFeature {

    /** Ô B2 (Feature) và cột Function Name của sheet Test Cases. */
    String name();

    /** Tên sheet (tối đa 31 ký tự). Để trống thì dùng tên class bỏ hậu tố IntegrationTest. */
    String sheet() default "";

    /** Ô B3 (Test requirement). */
    String requirement() default "";

    /** Cột Description của sheet Test Cases. */
    String description() default "";

    /** Cột Pre-Condition của sheet Test Cases. */
    String precondition() default "N/A";
}
