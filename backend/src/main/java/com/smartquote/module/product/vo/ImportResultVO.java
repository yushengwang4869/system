package com.smartquote.module.product.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 商品导入结果：total 为有效数据行数，successCount 为成功写入行数。
 */
@Getter
@Setter
public class ImportResultVO {

    private Integer total;
    private Integer successCount;
    private List<ImportErrorVO> errors = new ArrayList<>();

    public static ImportResultVO success(int total) {
        ImportResultVO vo = new ImportResultVO();
        vo.setTotal(total);
        vo.setSuccessCount(total);
        return vo;
    }

    public static ImportResultVO failed(int total, List<ImportErrorVO> errors) {
        ImportResultVO vo = new ImportResultVO();
        vo.setTotal(total);
        vo.setSuccessCount(0);
        vo.setErrors(errors);
        return vo;
    }
}
