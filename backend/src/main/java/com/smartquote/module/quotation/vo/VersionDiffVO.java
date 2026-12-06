package com.smartquote.module.quotation.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * 两个版本之间的差异，仅列出有变化的字段与明细。
 */
@Getter
@Setter
public class VersionDiffVO {

    private Integer from;
    private Integer to;
    private List<FieldChange> fields;
    private List<ItemChange> items;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldChange {
        private String field;
        private Object from;
        private Object to;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemChange {
        private Long productId;
        private String productName;
        /** ADDED / REMOVED / MODIFIED */
        private String type;
        private List<FieldChange> fields;
    }
}
