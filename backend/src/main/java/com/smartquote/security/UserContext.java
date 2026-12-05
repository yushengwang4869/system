package com.smartquote.security;

/**
 * 当前请求的登录用户上下文，由 AuthInterceptor 写入并在请求结束时清理。
 */
public final class UserContext {

    private static final ThreadLocal<JwtUtil.JwtPayload> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(JwtUtil.JwtPayload payload) {
        HOLDER.set(payload);
    }

    public static JwtUtil.JwtPayload get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        JwtUtil.JwtPayload payload = HOLDER.get();
        return payload == null ? null : payload.userId();
    }

    public static String currentRole() {
        JwtUtil.JwtPayload payload = HOLDER.get();
        return payload == null ? null : payload.role();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
