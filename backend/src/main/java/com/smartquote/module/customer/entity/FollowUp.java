package com.smartquote.module.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 客户跟进记录表 follow_up。
 */
@Getter
@Setter
@TableName("follow_up")
public class FollowUp {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private Long userId;
    private String type;
    private String content;
    private LocalDateTime nextTime;
    private LocalDateTime createdAt;
}
