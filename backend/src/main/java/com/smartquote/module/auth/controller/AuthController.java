package com.smartquote.module.auth.controller;

import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.Result;
import com.smartquote.common.web.ClientIpUtil;
import com.smartquote.module.auth.dto.LoginReq;
import com.smartquote.module.auth.service.AuthService;
import com.smartquote.module.auth.vo.CaptchaVO;
import com.smartquote.module.auth.vo.LoginVO;
import com.smartquote.module.system.vo.UserVO;
import com.smartquote.security.JwtUtil;
import com.smartquote.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：验证码、登录、登出、当前用户。
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/captcha")
    public Result<CaptchaVO> captcha() {
        return Result.ok(authService.createCaptcha());
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginReq request, HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, ClientIpUtil.resolve(httpRequest)));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        JwtUtil.JwtPayload payload = UserContext.get();
        if (payload == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        authService.logout(payload);
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.currentUser(UserContext.currentUserId()));
    }
}
