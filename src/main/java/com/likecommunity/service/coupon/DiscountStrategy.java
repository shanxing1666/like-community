package com.likecommunity.service.coupon;

import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.CouponTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("discountStrategy")
public class DiscountStrategy implements CouponStrategy {

    private static final Logger log = LoggerFactory.getLogger(DiscountStrategy.class);

    @Override
    public BigDecimal calculate(CouponTemplate template, BigDecimal orderAmount) {
        if (template.getThreshold() != null
                && template.getThreshold().compareTo(BigDecimal.ZERO) > 0
                && orderAmount.compareTo(template.getThreshold()) < 0) {
            throw new BizException(ResultCode.COUPON_NOT_MEET_THRESHOLD.getCode(),
                    String.format("未达到使用门槛，需满%.2f元", template.getThreshold()));
        }

        BigDecimal discountRate = template.getDiscountValue();
        BigDecimal discount = orderAmount.multiply(BigDecimal.ONE.subtract(discountRate))
                .setScale(2, RoundingMode.DOWN);

        if (template.getMaxDiscount() != null && discount.compareTo(template.getMaxDiscount()) > 0) {
            discount = template.getMaxDiscount();
        }

        log.info("折扣券计算: 订单金额={}, 折扣率={}, 优惠={}", orderAmount, discountRate, discount);
        return discount;
    }
}
