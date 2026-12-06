package com.smartquote.module.quotation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartquote.module.quotation.entity.Quotation;
import com.smartquote.module.quotation.vo.QuotationListItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 报价单数据访问。
 */
@Mapper
public interface QuotationMapper extends BaseMapper<Quotation> {

    @Select("SELECT quote_no FROM quotation WHERE quote_no LIKE CONCAT(#{prefix}, '%') "
            + "ORDER BY quote_no DESC LIMIT 1")
    String selectMaxQuoteNo(@Param("prefix") String prefix);

    @Select("<script>SELECT q.id, q.quote_no AS quoteNo, q.title, c.name AS customerName, q.status, "
            + "q.final_amount AS finalAmount, u.name AS ownerName, q.updated_at AS updatedAt "
            + "FROM quotation q LEFT JOIN customer c ON c.id = q.customer_id "
            + "LEFT JOIN sys_user u ON u.id = q.owner_id WHERE q.deleted = 0 "
            + "<if test='ownerId != null'> AND q.owner_id = #{ownerId}</if>"
            + "<if test='status != null and status != \"\"'> AND q.status = #{status}</if>"
            + "<if test='customerId != null'> AND q.customer_id = #{customerId}</if>"
            + "<if test='keyword != null and keyword != \"\"'> AND (q.quote_no LIKE CONCAT('%', #{keyword}, '%') "
            + "OR q.title LIKE CONCAT('%', #{keyword}, '%') OR c.name LIKE CONCAT('%', #{keyword}, '%'))</if>"
            + "<if test='start != null'> AND q.created_at &gt;= #{start}</if>"
            + "<if test='end != null'> AND q.created_at &lt; #{end}</if>"
            + " ORDER BY q.id DESC</script>")
    IPage<QuotationListItemVO> selectPageVO(Page<QuotationListItemVO> page,
                                            @Param("ownerId") Long ownerId,
                                            @Param("status") String status,
                                            @Param("customerId") Long customerId,
                                            @Param("keyword") String keyword,
                                            @Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end);
}
