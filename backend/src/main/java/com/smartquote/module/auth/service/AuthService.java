package com.smartquote.module.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.common.constant.CacheKeyConstants;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.auth.dto.LoginReq;
import com.smartquote.module.auth.vo.CaptchaVO;
import com.smartquote.module.auth.vo.LoginVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.module.system.vo.UserVO;
import com.smartquote.security.JwtProperties;
import com.smartquote.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 认证服务：验证码、登录、登出与当前用户。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int LOGIN_FAIL_LIMIT = 5;
    private static final Duration LOGIN_FAIL_WINDOW = Duration.ofMinutes(1);
    private static final int ENABLED = 1;

    private final SysUserMapper sysUserMapper;
    private final SysPermissionMapper sysPermissionMapper;
    private final CaptchaService captchaService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final StringRedisTemplate stringRedisTemplate;

    public CaptchaVO createCaptcha() {
        return captchaService.create();
    }

    public LoginVO login(LoginReq request, String clientIp) {
        String rateKey = CacheKeyConstants.RATE_LOGIN + clientIp;
        ensureNotLimited(rateKey);

        if (!captchaService.verify(request.getCaptchaKey(), request.getCaptcha())) {
            recordFailure(rateKey);
            throw new BizException(ErrorCode.PARAM_INVALID, "验证码错误或已过期");
        }

        SysUser user = sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            recordFailure(rateKey);
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!Integer.valueOf(ENABLED).equals(user.getStatus())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号已禁用");
        }

        clearFailures(rateKey);

        SysUser lastLogin = new SysUser();
        lastLogin.setId(user.getId());
        lastLogin.setLastLoginAt(LocalDateTime.now());
        sysUserMapper.updateById(lastLogin);

        LoginVO result = new LoginVO();
        result.setToken(jwtUtil.generate(user.getId(), user.getUsername(), user.getRoleCode()));
        result.setExpiresIn(jwtProperties.getExpireHours() * 3600);
        result.setUser(toUserVO(user));
        return result;
    }

    public void logout(JwtUtil.JwtPayload payload) {
        if (payload == null || payload.jti() == null || payload.expiresAt() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        long remainingSeconds = Duration.between(Instant.now(), payload.expiresAt()).getSeconds();
        if (remainingSeconds > 0) {
            stringRedisTemplate.opsForValue().set(
                    CacheKeyConstants.AUTH_TOKEN_BLACKLIST + payload.jti(),
                    "1",
                    Duration.ofSeconds(remainingSeconds));
        }
    }

    public UserVO currentUser(Long userId) {
        SysUser user = userId == null ? null : sysUserMapper.selectById(userId);
        if (user == null || !Integer.valueOf(ENABLED).equals(user.getStatus())) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return toUserVO(user);
    }

    private void ensureNotLimited(String rateKey) {
        String count = stringRedisTemplate.opsForValue().get(rateKey);
        if (count != null && Long.parseLong(count) >= LOGIN_FAIL_LIMIT) {
            throw new BizException(ErrorCode.RATE_LIMITED, "登录失败次数过多，请 1 分钟后重试");
        }
    }

    private void recordFailure(String rateKey) {
        Long count = stringRedisTemplate.opsForValue().increment(rateKey);
        if (count != null && count == 1L) {
            stringRedisTemplate.expire(rateKey, LOGIN_FAIL_WINDOW);
        }
    }

    private void clearFailures(String rateKey) {
        stringRedisTemplate.delete(rateKey);
    }

    private UserVO toUserVO(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setName(user.getName());
        vo.setPhone(user.getPhone());
        vo.setRoleCode(user.getRoleCode());
        vo.setStatus(user.getStatus());
        List<String> permissions = sysPermissionMapper.selectCodesByRole(user.getRoleCode());
        vo.setPermissions(permissions == null ? List.of() : permissions);
        return vo;
    }
}
