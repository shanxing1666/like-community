package com.likecommunity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.likecommunity.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    @Select("SELECT * FROM user_coupon WHERE user_id = #{userId} AND status = 0 AND expire_time > NOW()")
    List<UserCoupon> selectAvailableByUserId(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM user_coupon WHERE user_id = #{userId} AND coupon_template_id = #{templateId}")
    int countByUserAndTemplate(@Param("userId") Long userId, @Param("templateId") Long templateId);
}
