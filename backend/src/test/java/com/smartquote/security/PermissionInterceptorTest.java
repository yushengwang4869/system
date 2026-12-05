package com.smartquote.security;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionInterceptorTest {

    @Mock
    private SysPermissionMapper sysPermissionMapper;

    @InjectMocks
    private PermissionInterceptor interceptor;

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void shouldAllowWhenPermissionGranted() throws Exception {
        loginAs("VIEWER");
        when(sysPermissionMapper.selectCodesByRole("VIEWER")).thenReturn(List.of("system:dict"));

        assertThat(interceptor.preHandle(request, response, handlerOf(SecuredController.class, "dicts")))
                .isTrue();
    }

    @Test
    void shouldRejectWhenPermissionMissing() throws Exception {
        loginAs("VIEWER");
        when(sysPermissionMapper.selectCodesByRole("VIEWER")).thenReturn(List.of("system:dict"));

        assertThatThrownBy(() -> interceptor.preHandle(request, response,
                handlerOf(SecuredController.class, "users")))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void shouldAllowWhenNoPermissionRequired() throws Exception {
        loginAs("VIEWER");

        assertThat(interceptor.preHandle(request, response, handlerOf(OpenController.class, "open")))
                .isTrue();
    }

    @Test
    void shouldApplyClassLevelPermission() throws Exception {
        loginAs("VIEWER");
        when(sysPermissionMapper.selectCodesByRole("VIEWER")).thenReturn(List.of("system:dict"));

        assertThatThrownBy(() -> interceptor.preHandle(request, response,
                handlerOf(RoleOnlyController.class, "list")))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    private void loginAs(String role) {
        UserContext.set(new JwtUtil.JwtPayload(2L, "demo", role, "jti", Instant.now().plusSeconds(3600)));
    }

    private HandlerMethod handlerOf(Class<?> beanType, String methodName) throws Exception {
        Method method = beanType.getMethod(methodName);
        return new HandlerMethod(beanType.getDeclaredConstructor().newInstance(), method);
    }

    static class SecuredController {

        @RequirePermission("system:user")
        public void users() {
        }

        @RequirePermission("system:dict")
        public void dicts() {
        }
    }

    static class OpenController {

        public void open() {
        }
    }

    @RequirePermission("system:role")
    static class RoleOnlyController {

        public void list() {
        }
    }
}
