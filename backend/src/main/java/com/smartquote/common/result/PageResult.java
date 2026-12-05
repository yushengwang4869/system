package com.smartquote.common.result;

import lombok.Getter;

import java.util.List;

/**
 * 分页数据结构，page 从 1 开始。
 *
 * @param <T> 记录类型
 */
@Getter
public class PageResult<T> {

    private final List<T> records;
    private final long total;
    private final long page;
    private final long size;
    private final long pages;

    public PageResult(List<T> records, long total, long page, long size) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.pages = size <= 0 ? 0 : (total + size - 1) / size;
    }
}
