package com.smartquote.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.product.entity.ProductPriceTier;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品阶梯价数据访问。
 */
@Mapper
public interface ProductPriceTierMapper extends BaseMapper<ProductPriceTier> {
}
