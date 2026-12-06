package com.smartquote.module.quotation.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 报价版本视图，snapshot 为完整 JSON 字符串。
 */
@Getter
@Setter
public class VersionVO {

    private Long id;
    private Long quotationId;
    private Integer versionNo;
    private String versionType;
    private String changeSummary;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
    private String snapshot;
}
