package com.smartquote.module.dashboard.mapper;

import com.smartquote.module.dashboard.vo.CategoryHeatVO;
import com.smartquote.module.dashboard.vo.MonthlyAmountVO;
import com.smartquote.module.dashboard.vo.RankingVO;
import com.smartquote.module.dashboard.vo.RecentQuotationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 大屏聚合查询，全部使用只读聚合 SQL。
 */
@Mapper
public interface DashboardMapper {

    @Select("SELECT COALESCE(SUM(final_amount), 0) FROM quotation "
            + "WHERE deleted = 0 AND created_at >= #{start} AND created_at < #{end}")
    BigDecimal sumQuotationAmount(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM quotation "
            + "WHERE deleted = 0 AND created_at >= #{start} AND created_at < #{end}")
    long countQuotations(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM biz_order "
            + "WHERE deleted = 0 AND status = 'COMPLETED' "
            + "AND updated_at >= #{start} AND updated_at < #{end}")
    BigDecimal sumCompletedOrderAmount(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM biz_order "
            + "WHERE deleted = 0 AND status = 'COMPLETED' "
            + "AND updated_at >= #{start} AND updated_at < #{end}")
    long countCompletedOrders(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(DISTINCT customer_id) FROM biz_order "
            + "WHERE deleted = 0 AND status = 'COMPLETED' "
            + "AND updated_at >= #{start} AND updated_at < #{end}")
    long countCompletedCustomers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT AVG(TIMESTAMPDIFF(SECOND, created_at, updated_at)) / 3600 FROM approval_flow "
            + "WHERE biz_type = 'QUOTATION' AND status = 'APPROVED' "
            + "AND updated_at >= #{start} AND updated_at < #{end}")
    BigDecimal avgApprovalHours(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM ai_conversation "
            + "WHERE created_at >= #{start} AND created_at < #{end}")
    long countAiConversations(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(DISTINCT q.id) FROM quotation q "
            + "WHERE q.deleted = 0 AND q.created_at >= #{start} AND q.created_at < #{end} "
            + "AND EXISTS (SELECT 1 FROM ai_conversation c "
            + "  WHERE c.user_id = q.owner_id "
            + "  AND (c.customer_id = q.customer_id OR c.customer_id IS NULL) "
            + "  AND c.created_at >= #{start} AND c.created_at < #{end} "
            + "  AND c.created_at <= q.created_at)")
    long countAiAdoptedQuotations(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT DATE_FORMAT(created_at, '%Y-%m') AS month, COALESCE(SUM(final_amount), 0) AS amount "
            + "FROM quotation WHERE deleted = 0 AND created_at >= #{start} AND created_at < #{end} "
            + "GROUP BY DATE_FORMAT(created_at, '%Y-%m')")
    List<MonthlyAmountVO> selectMonthlyQuotationAmount(@Param("start") LocalDateTime start,
                                                       @Param("end") LocalDateTime end);

    @Select("SELECT DATE_FORMAT(updated_at, '%Y-%m') AS month, COALESCE(SUM(total_amount), 0) AS amount "
            + "FROM biz_order WHERE deleted = 0 AND status = 'COMPLETED' "
            + "AND updated_at >= #{start} AND updated_at < #{end} "
            + "GROUP BY DATE_FORMAT(updated_at, '%Y-%m')")
    List<MonthlyAmountVO> selectMonthlyDealAmount(@Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end);

    @Select("SELECT p.category_id AS categoryId, COALESCE(c.name, '未分类') AS categoryName, "
            + "COALESCE(SUM(i.subtotal), 0) AS amount "
            + "FROM quotation_item i "
            + "JOIN quotation q ON q.id = i.quotation_id AND q.deleted = 0 "
            + "LEFT JOIN product p ON p.id = i.product_id "
            + "LEFT JOIN product_category c ON c.id = p.category_id "
            + "WHERE q.created_at >= #{start} AND q.created_at < #{end} "
            + "GROUP BY p.category_id, c.name ORDER BY amount DESC")
    List<CategoryHeatVO> selectCategoryHeat(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT o.created_by AS ownerId, COALESCE(u.name, '未知销售') AS ownerName, "
            + "COALESCE(SUM(o.total_amount), 0) AS dealAmount, COUNT(*) AS orderCount "
            + "FROM biz_order o LEFT JOIN sys_user u ON u.id = o.created_by "
            + "WHERE o.deleted = 0 AND o.status = 'COMPLETED' "
            + "GROUP BY o.created_by, u.name ORDER BY dealAmount DESC LIMIT #{limit}")
    List<RankingVO> selectRanking(@Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM quotation WHERE deleted = 0 AND owner_id = #{userId}")
    long countMyQuotations(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM approval_task t JOIN approval_flow f ON f.id = t.flow_id "
            + "WHERE t.approver_id = #{userId} AND t.action = 'PENDING' "
            + "AND f.status = 'PENDING' AND f.current_step = t.step_no")
    long countPendingApprovals(@Param("userId") Long userId);

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM biz_order "
            + "WHERE deleted = 0 AND status = 'COMPLETED' AND created_by = #{userId} "
            + "AND updated_at >= #{start} AND updated_at < #{end}")
    BigDecimal sumMyMonthDealAmount(@Param("userId") Long userId,
                                    @Param("start") LocalDateTime start,
                                    @Param("end") LocalDateTime end);

    @Select("SELECT q.id, q.quote_no AS quoteNo, q.title, c.name AS customerName, q.status, "
            + "q.final_amount AS finalAmount, q.created_at AS createdAt "
            + "FROM quotation q LEFT JOIN customer c ON c.id = q.customer_id "
            + "WHERE q.deleted = 0 AND q.owner_id = #{userId} ORDER BY q.id DESC LIMIT 5")
    List<RecentQuotationVO> selectRecentQuotations(@Param("userId") Long userId);
}
