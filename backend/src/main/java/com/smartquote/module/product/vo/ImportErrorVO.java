package com.smartquote.module.product.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 导入错误明细：行号（Excel 行号）、字段、原因。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImportErrorVO {

    private Integer rowNum;
    private String field;
    private String message;
}
