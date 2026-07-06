package com.likecommunity.common.annotation;

import java.lang.annotation.*;

/**
 * 权限校验注解 — AOP 拦截，检查当前用户是否有指定权限
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CheckPermission {
    String value();  // 权限标识: order:create, order:list_all 等
}
