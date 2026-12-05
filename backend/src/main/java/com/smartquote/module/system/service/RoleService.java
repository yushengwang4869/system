package com.smartquote.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartquote.module.system.entity.SysRole;
import com.smartquote.module.system.mapper.SysPermissionMapper;
import com.smartquote.module.system.mapper.SysRoleMapper;
import com.smartquote.module.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 角色查询服务。
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;

    public List<RoleVO> list() {
        List<SysRole> roles = sysRoleMapper.selectList(Wrappers.<SysRole>lambdaQuery()
                .orderByAsc(SysRole::getId));
        return roles.stream().map(role -> {
            RoleVO vo = new RoleVO();
            vo.setId(role.getId());
            vo.setCode(role.getCode());
            vo.setName(role.getName());
            vo.setDescription(role.getDescription());
            vo.setStatus(role.getStatus());
            List<String> permissions = sysPermissionMapper.selectCodesByRole(role.getCode());
            vo.setPermissions(permissions == null ? List.of() : permissions);
            return vo;
        }).toList();
    }
}
