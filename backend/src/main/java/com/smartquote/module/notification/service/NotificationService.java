package com.smartquote.module.notification.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.notification.entity.Notification;
import com.smartquote.module.notification.mapper.NotificationMapper;
import com.smartquote.module.notification.vo.NotificationPageVO;
import com.smartquote.module.notification.vo.NotificationVO;
import com.smartquote.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 站内通知：创建、分页查询、已读标记。所有查询仅限当前登录用户。
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final long MAX_PAGE_SIZE = 100;

    private final NotificationMapper notificationMapper;

    public void create(Long userId, String title, String content, String type, String bizType, Long bizId) {
        if (userId == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setReadFlag(0);
        notificationMapper.insert(notification);
    }

    public NotificationPageVO page(Integer readFlag, long page, long size) {
        Long userId = currentUserId();
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Notification> pageRequest = new Page<>(safePage, safeSize);
        notificationMapper.selectPage(pageRequest, Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(readFlag != null, Notification::getReadFlag, readFlag)
                .orderByDesc(Notification::getId));
        List<NotificationVO> records = pageRequest.getRecords().stream().map(this::toVO).toList();
        long unreadCount = notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, 0));
        return new NotificationPageVO(records, pageRequest.getTotal(), safePage, safeSize, unreadCount);
    }

    @Transactional
    public void markRead(Long id) {
        Notification notification = notificationMapper.selectById(id);
        if (notification == null || !notification.getUserId().equals(currentUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "通知不存在: " + id);
        }
        if (notification.getReadFlag() != null && notification.getReadFlag() == 1) {
            return;
        }
        notification.setReadFlag(1);
        notificationMapper.updateById(notification);
    }

    @Transactional
    public void markAllRead() {
        notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, currentUserId())
                .eq(Notification::getReadFlag, 0)
                .set(Notification::getReadFlag, 1));
    }

    public boolean exists(Long userId, String type, String bizType, Long bizId) {
        return notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getType, type)
                .eq(Notification::getBizType, bizType)
                .eq(Notification::getBizId, bizId)) > 0;
    }

    private NotificationVO toVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setType(notification.getType());
        vo.setBizType(notification.getBizType());
        vo.setBizId(notification.getBizId());
        vo.setReadFlag(notification.getReadFlag());
        vo.setCreatedAt(notification.getCreatedAt());
        return vo;
    }

    private Long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /**
     * 供其它服务写入系统通知。
     */
    public void system(Long userId, String title, String content, String bizType, Long bizId) {
        create(userId, title, content, "SYSTEM", bizType, bizId);
    }
}
