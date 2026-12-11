package com.anfu.crm.module.log.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OpLog {

    /** 日志类型，如 ACCOUNT、PRODUCT、QUOTE、CONTRACT、SYSTEM */
    String type();

    /** 操作对象描述 */
    String target();

    /** 操作说明 */
    String detail() default "";
}
