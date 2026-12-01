package com.aidept.ops.config.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记"仅操作当前登录者自己"的接口（查询本人信息、修改本人密码）。
 * <ul>
 *     <li>任何已登录角色都可调用（包括只读的普通员工）；</li>
 *     <li>账号处于"必须先修改密码"状态时，也只允许调用此类接口。</li>
 * </ul>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface SelfService {
}
