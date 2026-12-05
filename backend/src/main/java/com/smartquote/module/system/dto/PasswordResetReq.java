package com.smartquote.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 重置密码请求。
 */
@Getter
@Setter
public class PasswordResetReq {

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度需在 6–64 之间")
    private String password;
}
