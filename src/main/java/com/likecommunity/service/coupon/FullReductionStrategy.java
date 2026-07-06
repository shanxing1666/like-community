package com.likecommunity.service.coupon;

import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.CouponTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component("fullReductionStrategy")
public class FullReductionStrategy implements CouponStrategy {

    private static final Logger log = LoggerFactory.getLogger(FullReductionStrategy.class);

    @Override
    public BigDecimal calculate(CouponTemplate template, BigDecimal orderAmount) {
        if (orderAmount.compareTo(template.getThreshold()) < 0) {
            throw new BizException(ResultCode.COUPON_NOT_MEET_THRESHOLD.getCode(),
                    String.format("未达到满减门槛，还需%.2f元",
                            template.getThreshold().subtract(orderAmount)));
        }
        BigDecimal discount = template.getDiscountValue();
        log.info("满减券计算: 订单金额={}, 满减门槛={}, 优惠={}", orderAmount, template.getThreshold(), discount);
        return discount;
    }
}
