package com.likecommunity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.CouponTemplate;
import com.likecommunity.entity.UserCoupon;
import com.likecommunity.mapper.CouponTemplateMapper;
import com.likecommunity.mapper.UserCouponMapper;

import com.likecommunity.service.coupon.CouponStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class CouponService {

    private static final Logger log = LoggerFactory.getLogger(CouponService.class);
    private static final String COUPON_RATE_LIMIT_PREFIX = "coupon:rate:";

    private final CouponTemplateMapper templateMapper;
    private final UserCouponMapper userCouponMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final Map<String, CouponStrategy> strategyMap;

    public CouponService(CouponTemplateMapper templateMapper, UserCouponMapper userCouponMapper,
                              StringRedisTemplate stringRedisTemplate, Map<String, CouponStrategy> strategyMap) {
        this.templateMapper = templateMapper;
        this.userCouponMapper = userCouponMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.strategyMap = strategyMap;
    }

    
    @Transactional
    public void receiveCoupon(Long userId, Long templateId) {
        String rateKey = COUPON_RATE_LIMIT_PREFIX + userId;
        Boolean allowed = stringRedisTemplate.opsForValue()
                .setIfAbsent(rateKey, "1", 2, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(allowed)) {
            throw new BizException(ResultCode.COUPON_RECEIVE_LIMIT.getCode(), "操作太频繁，请稍后再试");
        }

        CouponTemplate template = templateMapper.selectById(templateId);
        if (template == null || template.getStatus() == 0) {
            throw new BizException(ResultCode.COUPON_NOT_EXIST);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(template.getStartTime()) || now.isAfter(template.getEndTime())) {
            throw new BizException(ResultCode.COUPON_EXPIRED.getCode(), "不在领取时间内");
        }

        int userCount = userCouponMapper.countByUserAndTemplate(userId, templateId);
        if (userCount >= template.getPerUserLimit()) {
            throw new BizException(ResultCode.COUPON_RECEIVE_LIMIT);
        }

        int rows = templateMapper.incrReceivedCount(templateId);
        if (rows == 0) {
            throw new BizException(ResultCode.COUPON_OUT_OF_STOCK);
        }

        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setCouponTemplateId(templateId);
        userCoupon.setUserId(userId);
        userCoupon.setStatus(UserCoupon.STATUS_UNUSED);
        userCoupon.setExpireTime(now.plusDays(template.getValidDays()));
        userCouponMapper.insert(userCoupon);

        log.info("用户领券成功: userId={}, templateId={}, couponId={}", userId, templateId, userCoupon.getId());
    }

    
    public List<UserCoupon> getAvailableCoupons(Long userId) {
        List<UserCoupon> coupons = userCouponMapper.selectAvailableByUserId(userId);
        for (UserCoupon uc : coupons) {
            uc.setTemplate(templateMapper.selectById(uc.getCouponTemplateId()));
        }
        return coupons;
    }

    
    public BigDecimal calculateDiscount(UserCoupon userCoupon, BigDecimal orderAmount) {
        CouponTemplate template = userCoupon.getTemplate();
        if (template == null) {
            template = templateMapper.selectById(userCoupon.getCouponTemplateId());
        }

        String strategyName = switch (template.getType()) {
            case CouponTemplate.TYPE_FULL_REDUCTION -> "fullReductionStrategy";
            case CouponTemplate.TYPE_DISCOUNT -> "discountStrategy";
            case CouponTemplate.TYPE_FREE_SHIPPING -> "freeShippingStrategy";
            default -> throw new BizException("未知的优惠券类型: " + template.getType());
        };

        CouponStrategy strategy = strategyMap.get(strategyName);
        if (strategy == null) {
            throw new BizException("优惠策略未配置: " + strategyName);
        }
        return strategy.calculate(template, orderAmount);
    }

    
    public Page<CouponTemplate> getTemplatePage(int page, int size) {
        return templateMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<CouponTemplate>().eq(CouponTemplate::getStatus, 1)
                        .orderByDesc(CouponTemplate::getCreateTime));
    }
}
