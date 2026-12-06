package com.smartquote.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.product.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 商品数据访问。
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 查询编码是否已占用（含逻辑删除行，唯一索引仍然生效）。
     */
    @Select("<script>SELECT code FROM product WHERE code IN "
            + "<foreach collection='codes' item='code' open='(' separator=',' close=')'>#{code}</foreach>"
            + "</script>")
    List<String> selectCodesIncludingDeleted(@Param("codes") Collection<String> codes);
}
