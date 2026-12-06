package com.smartquote.module.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 新增/编辑客户请求；ownerId 仅 ADMIN 可指定。
 */
@Getter
@Setter
public class CustomerSaveReq {

    @NotBlank(message = "单位名称不能为空")
    @Size(max = 128, message = "单位名称长度不能超过 128")
    private String name;

    @NotBlank(message = "联系人不能为空")
    @Size(max = 64, message = "联系人长度不能超过 64")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    @Size(max = 20, message = "联系电话长度不能超过 20")
    private String phone;

    @Size(max = 64, message = "地区长度不能超过 64")
    private String region;

    @Pattern(regexp = "^[ABC]$", message = "客户等级只能是 A/B/C")
    private String level;

    @Size(max = 255, message = "标签长度不能超过 255")
    private String tags;

    @Size(max = 512, message = "备注长度不能超过 512")
    private String remark;

    private Long ownerId;
}
