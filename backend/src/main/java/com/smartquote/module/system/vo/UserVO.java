package com.smartquote.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 用户信息视图，登录响应与 /auth/me 共用。
 */
@Getter
@Setter
public class UserVO {

    private Long id;
    private String username;
    private String name;
    private String phone;
    private String roleCode;
    private Integer status;
    private List<String> permissions;
}
