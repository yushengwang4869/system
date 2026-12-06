package com.smartquote.module.quotation.dto;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 创建分享链接参数，空值使用默认值。
 */
@Getter
@Setter
public class ShareCreateReq {

    @Min(value = 1, message = "有效期至少为 1 小时")
    private Integer expiresInHours;

    @Min(value = 1, message = "最大访问次数至少为 1")
    private Integer maxVisits;
}
