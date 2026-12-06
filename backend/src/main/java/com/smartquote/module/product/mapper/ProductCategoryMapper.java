package com.smartquote.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.product.entity.ProductCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品分类数据访问。
 */
@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategory> {
}
