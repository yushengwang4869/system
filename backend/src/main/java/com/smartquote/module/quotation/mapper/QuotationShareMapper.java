package com.smartquote.module.quotation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartquote.module.quotation.entity.QuotationShare;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface QuotationShareMapper extends BaseMapper<QuotationShare> {

    @Select("SELECT * FROM quotation_share WHERE token = #{token} LIMIT 1")
    QuotationShare selectByToken(@Param("token") String token);

    @Update("UPDATE quotation_share SET visit_count = visit_count + 1 "
            + "WHERE id = #{id} AND status = 1 AND expires_at > #{now} AND visit_count < max_visits")
    int incrementVisit(@Param("id") Long id, @Param("now") LocalDateTime now);
}
