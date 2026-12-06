package com.smartquote.module.quotation.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 报价版本快照 quotation_version。快照只增不改。
 */
@Getter
@Setter
@TableName("quotation_version")
public class QuotationVersion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long quotationId;
    private Integer versionNo;
    private String versionType;
    private String snapshot;
    private String changeSummary;
    private Long createdBy;
    private LocalDateTime createdAt;
}
