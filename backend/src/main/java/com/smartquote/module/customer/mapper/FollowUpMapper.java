package com.smartquote.module.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.module.customer.entity.FollowUp;
import com.smartquote.module.customer.vo.FollowUpVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 客户跟进记录数据访问。
 */
@Mapper
public interface FollowUpMapper extends BaseMapper<FollowUp> {

    @Select("SELECT f.id, f.type, f.content, f.next_time AS nextTime, u.name AS userName, "
            + "f.created_at AS createdAt FROM follow_up f LEFT JOIN sys_user u ON u.id = f.user_id "
            + "WHERE f.customer_id = #{customerId} ORDER BY f.created_at DESC, f.id DESC LIMIT 20")
    List<FollowUpVO> selectRecentByCustomer(@Param("customerId") Long customerId);

    @Select("SELECT f.id, f.type, f.content, f.next_time AS nextTime, u.name AS userName, "
            + "f.created_at AS createdAt FROM follow_up f LEFT JOIN sys_user u ON u.id = f.user_id "
            + "WHERE f.customer_id = #{customerId} ORDER BY f.created_at DESC, f.id DESC")
    IPage<FollowUpVO> selectPageByCustomer(Page<FollowUpVO> page, @Param("customerId") Long customerId);
}
