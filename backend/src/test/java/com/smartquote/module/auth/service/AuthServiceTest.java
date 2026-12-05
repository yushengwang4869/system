package com.smartquote.module.auth.service;

import com.smartquote.common.constant.CacheKeyConstants;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.auth.dto.LoginReq;
import com.smartquote.module.auth.vo.LoginVO;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.security.JwtProperties;
import com.smartquote.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String CLIENT_IP = "10.0.0.8";
    private static final String RATE_KEY = CacheKeyConstants.RATE_LOGIN + CLIENT_IP;
    private static final String RAW_PASSWORD = "Demo@123456";

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private SysPermissionMapper sysPermissionMapper;

    @Mock
    private CaptchaService captchaService;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("smartquote-test-only-jwt-secret-0123456789");
        properties.setExpireHours(8);
        jwtUtil = new JwtUtil(properties);
        authService = new AuthService(sysUserMapper, sysPermissionMapper, captchaService,
                passwordEncoder, jwtUtil, properties, stringRedisTemplate);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void shouldLoginAndReturnTokenWithPermissions() {
        when(captchaService.verify("key-1", "8")).thenReturn(true);
        when(sysUserMapper.selectOne(any())).thenReturn(user(5L, "demo", "VIEWER", 1));
        when(sysPermissionMapper.selectCodesByRole("VIEWER")).thenReturn(List.of("product:view"));

        LoginVO result = authService.login(request(RAW_PASSWORD), CLIENT_IP);

        assertThat(result.getToken()).isNotBlank();
        assertThat(result.getExpiresIn()).isEqualTo(8 * 3600);
        assertThat(result.getUser().getId()).isEqualTo(5L);
        assertThat(result.getUser().getRoleCode()).isEqualTo("VIEWER");
        assertThat(result.getUser().getPermissions()).containsExactly("product:view");
        assertThat(jwtUtil.parse(result.getToken()).jti()).isNotBlank();
        verify(sysUserMapper).updateById(any(SysUser.class));
        verify(stringRedisTemplate).delete(RATE_KEY);
    }

    @Test
    void shouldRejectWrongPassword() {
        when(captchaService.verify("key-1", "8")).thenReturn(true);
        when(sysUserMapper.selectOne(any())).thenReturn(user(5L, "demo", "VIEWER", 1));

        assertThatThrownBy(() -> authService.login(request("wrong-password"), CLIENT_IP))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
        verify(valueOperations).increment(RATE_KEY);
    }

    @Test
    void shouldRejectDisabledAccount() {
        when(captchaService.verify("key-1", "8")).thenReturn(true);
        when(sysUserMapper.selectOne(any())).thenReturn(user(5L, "demo", "VIEWER", 0));

        assertThatThrownBy(() -> authService.login(request(RAW_PASSWORD), CLIENT_IP))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    @Test
    void shouldRejectWhenTooManyFailures() {
        when(valueOperations.get(RATE_KEY)).thenReturn("5");

        assertThatThrownBy(() -> authService.login(request(RAW_PASSWORD), CLIENT_IP))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RATE_LIMITED));
        verifyNoInteractions(captchaService);
    }

    @Test
    void shouldRejectWrongCaptcha() {
        when(captchaService.verify("key-1", "8")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request(RAW_PASSWORD), CLIENT_IP))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
        verifyNoInteractions(sysUserMapper);
    }

    @Test
    void shouldBlacklistTokenOnLogout() {
        JwtUtil.JwtPayload payload = new JwtUtil.JwtPayload(
                5L, "demo", "VIEWER", "jti-123", Instant.now().plusSeconds(3600));

        authService.logout(payload);

        verify(valueOperations).set(
                eq(CacheKeyConstants.AUTH_TOKEN_BLACKLIST + "jti-123"), eq("1"), any(Duration.class));
    }

    @Test
    void shouldRejectCurrentUserWhenDisabled() {
        SysUser user = user(5L, "demo", "VIEWER", 0);
        when(sysUserMapper.selectById(5L)).thenReturn(user);

        assertThatThrownBy(() -> authService.currentUser(5L))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    private LoginReq request(String password) {
        LoginReq request = new LoginReq();
        request.setUsername("demo");
        request.setPassword(password);
        request.setCaptcha("8");
        request.setCaptchaKey("key-1");
        return request;
    }

    private SysUser user(Long id, String username, String roleCode, int status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(RAW_PASSWORD));
        user.setName("演示账号");
        user.setRoleCode(roleCode);
        user.setStatus(status);
        return user;
    }
}
