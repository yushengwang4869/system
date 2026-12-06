package com.smartquote.module.quotation.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 手动生成报价版本请求。
 */
@Getter
@Setter
public class VersionCreateReq {

    @Size(max = 512, message = "变更摘要长度不能超过 512")
    private String changeSummary;
}
