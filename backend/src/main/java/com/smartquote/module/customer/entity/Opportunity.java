package com.smartquote.module.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商机表 opportunity。
 */
@Getter
@Setter
@TableName("opportunity")
public class Opportunity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private String name;
    private String stage;
    private BigDecimal estimatedAmount;
    private LocalDate expectedDate;
    private Long ownerId;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer deleted;
}
