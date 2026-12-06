package com.smartquote.module.quotation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.quotation.entity.QuotationItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 报价明细数据访问。
 */
@Mapper
public interface QuotationItemMapper extends BaseMapper<QuotationItem> {
}
