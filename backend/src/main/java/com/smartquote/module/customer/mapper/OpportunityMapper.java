package com.smartquote.module.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.customer.entity.Opportunity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商机数据访问。
 */
@Mapper
public interface OpportunityMapper extends BaseMapper<Opportunity> {
}
