package com.smartquote.module.system.controller;

import com.smartquote.common.result.Result;
import com.smartquote.module.system.service.RoleService;
import com.smartquote.module.system.vo.RoleVO;
import com.smartquote.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色查询接口。
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
@RequirePermission("system:role")
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    public Result<List<RoleVO>> list() {
        return Result.ok(roleService.list());
    }
}
