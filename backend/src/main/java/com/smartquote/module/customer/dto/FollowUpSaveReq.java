package com.smartquote.module.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 新增客户跟进请求。
 */
@Getter
@Setter
public class FollowUpSaveReq {

    @NotBlank(message = "跟进方式不能为空")
    @Pattern(regexp = "^(PHONE|VISIT|WECHAT|EMAIL|OTHER)$",
            message = "跟进方式只能是 PHONE/VISIT/WECHAT/EMAIL/OTHER")
    private String type;

    @NotBlank(message = "跟进内容不能为空")
    @Size(max = 1024, message = "跟进内容长度不能超过 1024")
    private String content;

    private LocalDateTime nextTime;
}
