package com.smartquote.security;

import com.smartquote.common.constant.CacheKeyConstants;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * JWT 登录拦截器，仅拦截 /api/v1/**，白名单在 WebMvcConfig 中配置。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> READ_ONLY_ROLES = Set.of("OBSERVER");
    private static final String LOGOUT_PATH = "/api/v1/auth/logout";

    private final JwtUtil jwtUtil;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        try {
            JwtUtil.JwtPayload payload = jwtUtil.parse(authorization.substring(BEARER_PREFIX.length()));
            if (payload.jti() != null && Boolean.TRUE.equals(stringRedisTemplate
                    .hasKey(CacheKeyConstants.AUTH_TOKEN_BLACKLIST + payload.jti()))) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            if (READ_ONLY_ROLES.contains(payload.role()) && !isReadOnlyRequest(request)) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
            UserContext.set(payload);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    private boolean isReadOnlyRequest(HttpServletRequest request) {
        String method = request.getMethod();
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)
                || HttpMethod.OPTIONS.matches(method)) {
            return true;
        }
        return LOGOUT_PATH.equals(request.getRequestURI());
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
