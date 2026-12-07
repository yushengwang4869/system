package com.smartquote.module.approval.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.approval.entity.ApprovalFlow;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审批流数据访问。
 */
@Mapper
public interface ApprovalFlowMapper extends BaseMapper<ApprovalFlow> {
}
