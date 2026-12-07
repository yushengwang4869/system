package com.smartquote.module.approval.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.module.approval.entity.ApprovalTask;
import com.smartquote.module.approval.vo.ApprovalTaskVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 审批任务数据访问。
 */
@Mapper
public interface ApprovalTaskMapper extends BaseMapper<ApprovalTask> {

    /**
     * 待办：当前步骤、待处理且审批流仍在进行中。
     */
    @Select("SELECT t.id, t.flow_id AS flowId, f.biz_id AS quotationId, q.quote_no AS quoteNo, "
            + "c.name AS customerName, u.name AS applicantName, q.discount_rate AS discountRate, "
            + "q.final_amount AS finalAmount, t.action, t.comment, t.deadline, t.created_at AS createdAt "
            + "FROM approval_task t JOIN approval_flow f ON f.id = t.flow_id "
            + "JOIN quotation q ON q.id = f.biz_id AND q.deleted = 0 "
            + "LEFT JOIN customer c ON c.id = q.customer_id "
            + "LEFT JOIN sys_user u ON u.id = f.applicant_id "
            + "WHERE t.approver_id = #{approverId} AND t.action = 'PENDING' "
            + "AND f.status = 'PENDING' AND f.current_step = t.step_no ORDER BY t.id DESC")
    IPage<ApprovalTaskVO> selectTodoPage(Page<ApprovalTaskVO> page, @Param("approverId") Long approverId);

    /**
     * 已办：本人已处理（通过/驳回/超时）的任务。
     */
    @Select("SELECT t.id, t.flow_id AS flowId, f.biz_id AS quotationId, q.quote_no AS quoteNo, "
            + "c.name AS customerName, u.name AS applicantName, q.discount_rate AS discountRate, "
            + "q.final_amount AS finalAmount, t.action, t.comment, t.deadline, t.created_at AS createdAt "
            + "FROM approval_task t JOIN approval_flow f ON f.id = t.flow_id "
            + "JOIN quotation q ON q.id = f.biz_id AND q.deleted = 0 "
            + "LEFT JOIN customer c ON c.id = q.customer_id "
            + "LEFT JOIN sys_user u ON u.id = f.applicant_id "
            + "WHERE t.approver_id = #{approverId} AND t.action <> 'PENDING' "
            + "ORDER BY t.acted_at DESC, t.id DESC")
    IPage<ApprovalTaskVO> selectDonePage(Page<ApprovalTaskVO> page, @Param("approverId") Long approverId);
}
