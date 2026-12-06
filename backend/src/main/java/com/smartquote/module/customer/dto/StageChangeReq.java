package com.smartquote.module.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/**
 * 商机阶段变更请求。
 */
@Getter
@Setter
public class StageChangeReq {

    @NotBlank(message = "商机阶段不能为空")
    @Pattern(regexp = "^(INITIAL|NEED_CONFIRMED|QUOTING|WON|LOST)$",
            message = "商机阶段只能是 INITIAL/NEED_CONFIRMED/QUOTING/WON/LOST")
    private String stage;
}
