package com.trademall.common.web;

/**
 * 用户上下文：
 * 生产环境由网关鉴权后透传（JWT/统一登录态），此处为演示简化——
 * 通过 X-User-Id 请求头获取用户，默认演示用户 1。
 */
public final class UserContext {

    public static final long DEMO_USER_ID = 1L;

    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();

    public static void setUserId(Long userId) {
        USER_ID.set(userId);
    }

    public static Long getUserId() {
        Long id = USER_ID.get();
        return id == null ? DEMO_USER_ID : id;
    }

    public static void clear() {
        USER_ID.remove();
    }
}
