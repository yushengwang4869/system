package com.smartquote.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.result.PageResult;
import com.smartquote.module.system.entity.SysOperationLog;
import com.smartquote.module.system.mapper.SysOperationLogMapper;
import com.smartquote.module.system.vo.OperationLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 操作日志查询服务。
 */
@Service
@RequiredArgsConstructor
public class LogService {

    private static final long MAX_PAGE_SIZE = 100;

    private final SysOperationLogMapper sysOperationLogMapper;

    public PageResult<OperationLogVO> page(String module, Long userId, LocalDateTime start, LocalDateTime end,
                                           long page, long size) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<SysOperationLog> pageRequest = new Page<>(safePage, safeSize);
        sysOperationLogMapper.selectPage(pageRequest, Wrappers.<SysOperationLog>lambdaQuery()
                .eq(StringUtils.hasText(module), SysOperationLog::getModule, module)
                .eq(userId != null, SysOperationLog::getUserId, userId)
                .ge(start != null, SysOperationLog::getCreatedAt, start)
                .le(end != null, SysOperationLog::getCreatedAt, end)
                .orderByDesc(SysOperationLog::getId));
        List<OperationLogVO> records = pageRequest.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, pageRequest.getTotal(), safePage, safeSize);
    }

    private OperationLogVO toVO(SysOperationLog log) {
        OperationLogVO vo = new OperationLogVO();
        vo.setId(log.getId());
        vo.setUserId(log.getUserId());
        vo.setUsername(log.getUsername());
        vo.setModule(log.getModule());
        vo.setAction(log.getAction());
        vo.setMethod(log.getMethod());
        vo.setPath(log.getPath());
        vo.setIp(log.getIp());
        vo.setCostMs(log.getCostMs());
        vo.setResultCode(log.getResultCode());
        vo.setCreatedAt(log.getCreatedAt());
        return vo;
    }
}
