package com.smartquote.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.module.order.entity.BizOrder;
import com.smartquote.module.order.vo.OrderListItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 订单数据访问。
 */
@Mapper
public interface BizOrderMapper extends BaseMapper<BizOrder> {

    @Select("SELECT order_no FROM biz_order WHERE order_no LIKE CONCAT(#{prefix}, '%') "
            + "ORDER BY order_no DESC LIMIT 1")
    String selectMaxOrderNo(@Param("prefix") String prefix);

    @Select("<script>SELECT o.id, o.order_no AS orderNo, c.name AS customerName, q.quote_no AS quoteNo, "
            + "o.total_amount AS totalAmount, o.status, o.created_at AS createdAt "
            + "FROM biz_order o LEFT JOIN customer c ON c.id = o.customer_id "
            + "LEFT JOIN quotation q ON q.id = o.quotation_id WHERE o.deleted = 0 "
            + "<if test='createdBy != null'> AND o.created_by = #{createdBy}</if>"
            + "<if test='status != null and status != \"\"'> AND o.status = #{status}</if>"
            + "<if test='customerId != null'> AND o.customer_id = #{customerId}</if>"
            + "<if test='start != null'> AND o.created_at &gt;= #{start}</if>"
            + "<if test='end != null'> AND o.created_at &lt; #{end}</if>"
            + " ORDER BY o.id DESC</script>")
    IPage<OrderListItemVO> selectPageVO(Page<OrderListItemVO> page,
                                        @Param("createdBy") Long createdBy,
                                        @Param("status") String status,
                                        @Param("customerId") Long customerId,
                                        @Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);
}
