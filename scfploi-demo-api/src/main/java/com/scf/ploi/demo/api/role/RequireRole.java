package com.scf.ploi.demo.api.role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 用例方法上的角色声明：谁能执行这个动作。
 * adapter 层 AOP 统一拦截（生产可下沉 scfp-common 切面/拦截器，见实施指南）。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    Role[] value();
}
