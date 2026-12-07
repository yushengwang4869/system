package com.smartquote.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.order.entity.BizOrderItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单明细数据访问。
 */
@Mapper
public interface BizOrderItemMapper extends BaseMapper<BizOrderItem> {
}
