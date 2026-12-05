package com.smartquote.module.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 新增/编辑用户请求。编辑时 password 可忽略。
 */
@Getter
@Setter
public class UserSaveReq {

    @NotBlank(message = "账号不能为空")
    @Size(max = 64, message = "账号长度不能超过 64")
    private String username;

    @Size(max = 64, message = "密码长度不能超过 64")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 64, message = "姓名长度不能超过 64")
    private String name;

    @Size(max = 20, message = "手机号长度不能超过 20")
    private String phone;

    @NotBlank(message = "角色不能为空")
    private String roleCode;

    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;
}
