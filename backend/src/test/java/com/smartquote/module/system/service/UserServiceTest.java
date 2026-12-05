package com.smartquote.module.system.service;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.system.dto.UserSaveReq;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysRoleMapper;
import com.smartquote.module.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private SysRoleMapper sysRoleMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(sysUserMapper, sysRoleMapper, passwordEncoder);
    }

    @Test
    void shouldRejectDuplicateUsername() {
        when(sysUserMapper.selectCount(any())).thenReturn(1L);

        assertThatThrownBy(() -> userService.create(request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void shouldRejectUnknownRole() {
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        when(sysRoleMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> userService.create(request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldCreateUserWithEncodedPassword() {
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        when(sysRoleMapper.selectCount(any())).thenReturn(1L);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");
        when(sysUserMapper.insert(any(SysUser.class))).thenAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(99L);
            return 1;
        });

        Long id = userService.create(request());

        assertThat(id).isEqualTo(99L);
        verify(passwordEncoder).encode("secret123");
    }

    @Test
    void shouldRejectCreateWithoutPassword() {
        UserSaveReq request = request();
        request.setPassword(" ");

        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PARAM_INVALID));
    }

    @Test
    void shouldRejectUpdateWhenUserMissing() {
        when(sysUserMapper.selectById(404L)).thenReturn(null);

        assertThatThrownBy(() -> userService.update(404L, request()))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void shouldEncodePasswordOnReset() {
        SysUser user = new SysUser();
        user.setId(5L);
        when(sysUserMapper.selectById(5L)).thenReturn(user);
        when(passwordEncoder.encode("newpass123")).thenReturn("encoded-new");

        userService.updatePassword(5L, "newpass123");

        verify(sysUserMapper).updateById(any(SysUser.class));
        verify(passwordEncoder).encode("newpass123");
    }

    private UserSaveReq request() {
        UserSaveReq request = new UserSaveReq();
        request.setUsername("viewer01");
        request.setPassword("secret123");
        request.setName("展示用户");
        request.setRoleCode("VIEWER");
        request.setStatus(1);
        return request;
    }
}
