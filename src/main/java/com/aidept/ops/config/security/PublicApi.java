package com.aidept.ops.config.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记无需登录即可调用的接口（如登录、退出登录）。
 * <p>
 * 权限判断基于 Spring 实际路由到的控制器方法，而不是原始请求地址字符串，
 * 因此不受 URL 编码（如 {@code %75sers}）或路径参数（如 {@code ;x=1}）影响。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface PublicApi {
}
