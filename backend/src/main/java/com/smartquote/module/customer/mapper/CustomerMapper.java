package com.smartquote.module.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.customer.entity.Customer;
import com.smartquote.module.customer.vo.CustomerLastFollowVO;
import com.smartquote.module.customer.vo.CustomerOrderVO;
import com.smartquote.module.customer.vo.CustomerQuotationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * 客户数据访问。
 */
@Mapper
public interface CustomerMapper extends BaseMapper<Customer> {

    /**
     * 单位+电话占用数量（含逻辑删除行，唯一索引仍然生效）。
     */
    @Select("SELECT COUNT(*) FROM customer WHERE name = #{name} AND phone = #{phone} "
            + "AND (#{excludeId} IS NULL OR id <> #{excludeId})")
    Long countByNameAndPhoneIncludingDeleted(@Param("name") String name,
                                             @Param("phone") String phone,
                                             @Param("excludeId") Long excludeId);

    @Select("<script>SELECT customer_id AS customerId, MAX(created_at) AS lastFollowAt "
            + "FROM follow_up WHERE customer_id IN "
            + "<foreach collection='customerIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY customer_id</script>")
    List<CustomerLastFollowVO> selectLastFollowTimes(@Param("customerIds") Collection<Long> customerIds);

    @Select("SELECT id, quote_no AS quoteNo, title, status, final_amount AS finalAmount, "
            + "updated_at AS updatedAt FROM quotation WHERE customer_id = #{customerId} AND deleted = 0 "
            + "ORDER BY updated_at DESC, id DESC LIMIT 20")
    List<CustomerQuotationVO> selectQuotations(@Param("customerId") Long customerId);

    @Select("SELECT id, order_no AS orderNo, total_amount AS totalAmount, status, created_at AS createdAt "
            + "FROM biz_order WHERE customer_id = #{customerId} AND deleted = 0 "
            + "ORDER BY created_at DESC, id DESC LIMIT 20")
    List<CustomerOrderVO> selectOrders(@Param("customerId") Long customerId);

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM biz_order "
            + "WHERE customer_id = #{customerId} AND deleted = 0 AND status <> 'CANCELLED'")
    BigDecimal selectDealAmount(@Param("customerId") Long customerId);
}
