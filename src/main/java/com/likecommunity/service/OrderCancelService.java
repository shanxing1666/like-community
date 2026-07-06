package com.likecommunity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.entity.OrderItem;
import com.likecommunity.entity.UserCoupon;
import com.likecommunity.event.OrderEvent;
import com.likecommunity.event.OrderEventProducer;
import com.likecommunity.mapper.OrderInfoMapper;
import com.likecommunity.mapper.OrderItemMapper;
import com.likecommunity.mapper.UserCouponMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 订单取消 — 用户取消 + 超时自动取消（Redis ZSet 驱动）
 */
@Service
public class OrderCancelService {

    private static final Logger log = LoggerFactory.getLogger(OrderCancelService.class);
    private static final String EXPIRY_ZSET_KEY = "order:expiry:zset";

    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductService productService;
    private final UserCouponMapper userCouponMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final OrderEventProducer eventProducer;

    public OrderCancelService(OrderInfoMapper orderInfoMapper, OrderItemMapper orderItemMapper,
                               ProductService productService, UserCouponMapper userCouponMapper,
                               StringRedisTemplate stringRedisTemplate, OrderEventProducer eventProducer) {
        this.orderInfoMapper = orderInfoMapper;
        this.orderItemMapper = orderItemMapper;
        this.productService = productService;
        this.userCouponMapper = userCouponMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.eventProducer = eventProducer;
    }

    /** 用户主动取消 */
    @Transactional
    public void cancelOrder(Long userId, String orderNo) {
        OrderInfo order = findAndValidate(orderNo, userId);
        doCancel(order, "用户主动取消");
        eventProducer.sendCancelled(OrderEvent.cancelled(orderNo, "用户主动取消"));
        stringRedisTemplate.opsForZSet().remove(EXPIRY_ZSET_KEY, orderNo);
        log.info("[ORDER_EVENT] type=cancelled orderNo={} reason=user_action", orderNo);
    }

    /** 超时自动取消 — 走 Redis ZSet，不扫 MySQL */
    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void autoCancelExpiredOrders() {
        long now = System.currentTimeMillis();
        var expiredSet = stringRedisTemplate.opsForZSet()
                .rangeByScore(EXPIRY_ZSET_KEY, 0, now);
        if (expiredSet == null || expiredSet.isEmpty()) return;

        for (String orderNo : expiredSet) {
            try {
                OrderInfo order = orderInfoMapper.selectOne(
                        new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, orderNo));
                if (order == null || order.getStatus() != OrderInfo.STATUS_PENDING_PAY) {
                    stringRedisTemplate.opsForZSet().remove(EXPIRY_ZSET_KEY, orderNo);
                    continue;
                }
                doCancel(order, "30分钟超时自动取消");
                stringRedisTemplate.opsForZSet().remove(EXPIRY_ZSET_KEY, orderNo);
                eventProducer.sendCancelled(OrderEvent.cancelled(orderNo, "超时自动取消"));
                log.info("[ORDER_EVENT] type=auto_cancelled orderNo={}", orderNo);
            } catch (Exception e) {
                log.error("[ORDER_EVENT] type=cancel_failed orderNo={}", orderNo, e);
            }
        }
    }

    private OrderInfo findAndValidate(String orderNo, Long userId) {
        OrderInfo order = orderInfoMapper.selectOne(
                new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, orderNo));
        if (order == null) throw new BizException(ResultCode.ORDER_NOT_EXIST);
        if (!order.getUserId().equals(userId)) throw new BizException(ResultCode.FORBIDDEN);
        if (order.getStatus() != OrderInfo.STATUS_PENDING_PAY)
            throw new BizException(ResultCode.ORDER_STATUS_ERROR);
        return order;
    }

    private void doCancel(OrderInfo order, String note) {
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
        for (OrderItem item : items) {
            productService.releaseStock(item.getSkuId(), item.getQuantity());
        }
        if (order.getCouponId() != null) {
            UserCoupon coupon = userCouponMapper.selectById(order.getCouponId());
            if (coupon != null && coupon.getStatus() == UserCoupon.STATUS_USED) {
                coupon.setStatus(UserCoupon.STATUS_UNUSED);
                coupon.setUsedOrderId(null);
                coupon.setUsedTime(null);
                userCouponMapper.updateById(coupon);
            }
        }
        order.setStatus(OrderInfo.STATUS_CANCELLED);
        order.setStatusNote(note);
        orderInfoMapper.updateById(order);
    }
}
