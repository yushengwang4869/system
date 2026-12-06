package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 商品分类树节点。
 */
@Getter
@Setter
public class CategoryVO {

    private Long id;
    private Long parentId;
    private String name;
    private Integer sort;
    private Integer status;
    private List<CategoryVO> children = new ArrayList<>();
}
