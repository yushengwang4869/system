package com.smartquote.module.system.controller;

import com.smartquote.common.log.OperLog;
import com.smartquote.common.result.PageResult;
import com.smartquote.common.result.Result;
import com.smartquote.module.system.dto.PasswordResetReq;
import com.smartquote.module.system.dto.UserSaveReq;
import com.smartquote.module.system.service.UserService;
import com.smartquote.module.system.vo.UserVO;
import com.smartquote.security.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户管理接口，仅 ADMIN 可用。
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@RequirePermission("system:user")
public class UserController {

    private final UserService userService;

    @GetMapping
    public Result<PageResult<UserVO>> page(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String roleCode,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long size) {
        return Result.ok(userService.page(keyword, roleCode, status, page, size));
    }

    @PostMapping
    @OperLog(module = "用户管理", action = "新增用户")
    public Result<Long> create(@Valid @RequestBody UserSaveReq request) {
        return Result.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    @OperLog(module = "用户管理", action = "编辑用户")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveReq request) {
        userService.update(id, request);
        return Result.ok();
    }

    @PutMapping("/{id}/password")
    @OperLog(module = "用户管理", action = "重置密码")
    public Result<Void> updatePassword(@PathVariable Long id, @Valid @RequestBody PasswordResetReq request) {
        userService.updatePassword(id, request.getPassword());
        return Result.ok();
    }
}
