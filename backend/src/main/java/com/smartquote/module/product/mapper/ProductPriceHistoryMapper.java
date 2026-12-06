package com.smartquote.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.product.entity.ProductPriceHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品价格变更历史数据访问。
 */
@Mapper
public interface ProductPriceHistoryMapper extends BaseMapper<ProductPriceHistory> {
}
