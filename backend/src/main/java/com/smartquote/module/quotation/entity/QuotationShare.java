package com.smartquote.module.quotation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 报价分享链接 quotation_share。
 */
@Getter
@Setter
@TableName("quotation_share")
public class QuotationShare {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quotationId;
    private String token;
    private LocalDateTime expiresAt;
    private Integer maxVisits;
    private Integer visitCount;
    private Integer status;
    private Long createdBy;
    private LocalDateTime createdAt;
}
