package com.smartquote.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.system.dto.UserSaveReq;
import com.smartquote.module.system.entity.SysRole;
import com.smartquote.module.system.entity.SysUser;
import com.smartquote.module.system.mapper.SysRoleMapper;
import com.smartquote.module.system.mapper.SysUserMapper;
import com.smartquote.module.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 用户管理服务。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private static final int ENABLED = 1;
    private static final long MAX_PAGE_SIZE = 100;

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResult<UserVO> page(String keyword, String roleCode, Integer status, long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<SysUser> pageRequest = new Page<>(safePage, safeSize);
        sysUserMapper.selectPage(pageRequest, Wrappers.<SysUser>lambdaQuery()
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(SysUser::getUsername, keyword)
                        .or()
                        .like(SysUser::getName, keyword))
                .eq(StringUtils.hasText(roleCode), SysUser::getRoleCode, roleCode)
                .eq(status != null, SysUser::getStatus, status)
                .orderByAsc(SysUser::getId));
        List<UserVO> records = pageRequest.getRecords().stream().map(this::toUserVO).toList();
        return new PageResult<>(records, pageRequest.getTotal(), safePage, safeSize);
    }

    public Long create(UserSaveReq request) {
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码不能为空");
        }
        ensureUsernameAvailable(request.getUsername(), null);
        ensureRoleExists(request.getRoleCode());

        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setName(request.getName());
        user.setPhone(request.getPhone());
        user.setRoleCode(request.getRoleCode());
        user.setStatus(request.getStatus() == null ? ENABLED : request.getStatus());
        sysUserMapper.insert(user);
        return user.getId();
    }

    public void update(Long id, UserSaveReq request) {
        SysUser existing = requireUser(id);
        ensureUsernameAvailable(request.getUsername(), id);
        ensureRoleExists(request.getRoleCode());

        existing.setUsername(request.getUsername());
        existing.setName(request.getName());
        existing.setPhone(request.getPhone());
        existing.setRoleCode(request.getRoleCode());
        if (request.getStatus() != null) {
            existing.setStatus(request.getStatus());
        }
        sysUserMapper.updateById(existing);
    }

    public void updatePassword(Long id, String password) {
        requireUser(id);
        SysUser update = new SysUser();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(password));
        sysUserMapper.updateById(update);
    }

    private SysUser requireUser(Long id) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void ensureUsernameAvailable(String username, Long excludeId) {
        Long count = sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username)
                .ne(excludeId != null, SysUser::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "账号已存在");
        }
    }

    private void ensureRoleExists(String roleCode) {
        Long count = sysRoleMapper.selectCount(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, roleCode));
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "角色不存在");
        }
    }

    private UserVO toUserVO(SysUser user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setName(user.getName());
        vo.setPhone(user.getPhone());
        vo.setRoleCode(user.getRoleCode());
        vo.setStatus(user.getStatus());
        return vo;
    }
}
