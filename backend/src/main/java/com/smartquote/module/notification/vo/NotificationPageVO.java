package com.smartquote.module.notification.vo;

import lombok.Getter;

import java.util.List;

/**
 * 通知分页结果，附带当前用户未读总数。
 */
@Getter
public class NotificationPageVO {

    private final List<NotificationVO> records;
    private final long total;
    private final long page;
    private final long size;
    private final long pages;
    private final long unreadCount;

    public NotificationPageVO(List<NotificationVO> records, long total, long page, long size, long unreadCount) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = size <= 0 ? 0 : (total + size - 1) / size;
        this.unreadCount = unreadCount;
    }
}
