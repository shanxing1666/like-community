package com.likecommunity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.likecommunity.entity.CouponTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponTemplateMapper extends BaseMapper<CouponTemplate> {

    /**
     * 原子增加已领取数量 (防止超领)
     */
    @Update("UPDATE coupon_template SET received_count = received_count + 1 " +
            "WHERE id = #{id} AND received_count < total_count")
    int incrReceivedCount(@Param("id") Long templateId);
}
