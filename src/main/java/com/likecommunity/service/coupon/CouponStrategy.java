package com.likecommunity.service.coupon;

import com.likecommunity.entity.CouponTemplate;

import java.math.BigDecimal;

/**
 * 优惠券计算策略接口 (策略模式)
 */
public interface CouponStrategy {

    /**
     * 计算优惠金额
     * @param template 优惠券模板
     * @param orderAmount 订单金额
     * @return 优惠金额
     */
    BigDecimal calculate(CouponTemplate template, BigDecimal orderAmount);
}
