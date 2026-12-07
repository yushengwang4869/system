package com.smartquote.module.approval.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.approval.entity.DiscountPolicy;
import org.apache.ibatis.annotations.Mapper;

/**
 * 折扣策略数据访问。
 */
@Mapper
public interface DiscountPolicyMapper extends BaseMapper<DiscountPolicy> {
}
