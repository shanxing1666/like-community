package com.likecommunity.service;

import com.likecommunity.mapper.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 测试数据重置 — 每次测试完恢复到初始状态
 */
@Service
public class DataResetService {

    private static final Logger log = LoggerFactory.getLogger(DataResetService.class);
    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserCouponMapper userCouponMapper;
    private final CouponTemplateMapper couponTemplateMapper;
    private final StringRedisTemplate redisTemplate;

    public DataResetService(OrderInfoMapper orderInfoMapper, OrderItemMapper orderItemMapper,
                             UserCouponMapper userCouponMapper, CouponTemplateMapper couponTemplateMapper,
                             StringRedisTemplate redisTemplate) {
        this.orderInfoMapper = orderInfoMapper;
        this.orderItemMapper = orderItemMapper;
        this.userCouponMapper = userCouponMapper;
        this.couponTemplateMapper = couponTemplateMapper;
        this.redisTemplate = redisTemplate;
    }

    /** 重置测试用户数据：清除订单 + 退券 + 清 Redis */
    @Transactional
    public void resetTestData() {
        // 清除测试用户(uid=1)的订单明细和订单
        var orders = orderInfoMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<
                        com.likecommunity.entity.OrderInfo>().eq(com.likecommunity.entity.OrderInfo::getUserId, 1));
        for (var o : orders) {
            orderItemMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<
                    com.likecommunity.entity.OrderItem>().eq(com.likecommunity.entity.OrderItem::getOrderId, o.getId()));
        }
        orderInfoMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<
                com.likecommunity.entity.OrderInfo>().eq(com.likecommunity.entity.OrderInfo::getUserId, 1));

        // 退测试用户的优惠券
        userCouponMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<
                com.likecommunity.entity.UserCoupon>().eq(com.likecommunity.entity.UserCoupon::getUserId, 1));

        // 重置优惠券模板已领数量
        var templates = couponTemplateMapper.selectList(null);
        for (var t : templates) {
            t.setReceivedCount(0); t.setUsedCount(0);
            couponTemplateMapper.updateById(t);
        }

        // 清 Redis 测试数据
        Set<String> keys = redisTemplate.keys("order:*");
        if (keys != null) keys.forEach(k -> redisTemplate.delete(k));
        keys = redisTemplate.keys("seckill:*");
        if (keys != null) keys.forEach(k -> redisTemplate.delete(k));
        keys = redisTemplate.keys("coupon:rate:*");
        if (keys != null) keys.forEach(k -> redisTemplate.delete(k));
        redisTemplate.delete("init:data:flag");

        log.info("测试数据已重置 — 可重新开始测试");
    }
}
