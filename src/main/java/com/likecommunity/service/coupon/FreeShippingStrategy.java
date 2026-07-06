package com.likecommunity.service.coupon;

import com.likecommunity.entity.CouponTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component("freeShippingStrategy")
public class FreeShippingStrategy implements CouponStrategy {

    private static final Logger log = LoggerFactory.getLogger(FreeShippingStrategy.class);

    @Override
    public BigDecimal calculate(CouponTemplate template, BigDecimal orderAmount) {
        // 先写死8块运费减免，后面接了物流接口再根据距离动态算
        BigDecimal shippingFee = template.getDiscountValue();
        log.info("运费券计算: 减免运费={}", shippingFee);
        return shippingFee;
    }
}
