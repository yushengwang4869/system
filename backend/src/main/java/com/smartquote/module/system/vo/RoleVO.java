package com.smartquote.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 角色视图，含权限码。
 */
@Getter
@Setter
public class RoleVO {

    private Long id;
    private String code;
    private String name;
    private String description;
    private Integer status;
    private List<String> permissions;
}
