package com.likecommunity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.entity.OrderItem;
import com.likecommunity.event.OrderEvent;
import com.likecommunity.event.OrderEventProducer;
import com.likecommunity.mapper.OrderInfoMapper;
import com.likecommunity.mapper.OrderItemMapper;
import com.likecommunity.mapper.ProductSkuMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单支付 — 幂等检查、状态流转、库存确认、Kafka 事件
 */
@Service
public class OrderPayService {

    private static final Logger log = LoggerFactory.getLogger(OrderPayService.class);
    private static final String EXPIRY_ZSET_KEY = "order:expiry:zset";

    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductSkuMapper skuMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final OrderEventProducer eventProducer;

    public OrderPayService(OrderInfoMapper orderInfoMapper, OrderItemMapper orderItemMapper,
                            ProductSkuMapper skuMapper, StringRedisTemplate stringRedisTemplate,
                            OrderEventProducer eventProducer) {
        this.orderInfoMapper = orderInfoMapper;
        this.orderItemMapper = orderItemMapper;
        this.skuMapper = skuMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.eventProducer = eventProducer;
    }

    @Transactional
    public OrderInfo payOrder(Long userId, String orderNo) {
        OrderInfo order = orderInfoMapper.selectOne(
                new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, orderNo));
        if (order == null) throw new BizException(ResultCode.ORDER_NOT_EXIST);
        if (!order.getUserId().equals(userId)) throw new BizException(ResultCode.FORBIDDEN);

        // 幂等：已支付直接返回
        if (order.getStatus() == OrderInfo.STATUS_PAID
                || order.getStatus() == OrderInfo.STATUS_COMPLETED) {
            log.info("[ORDER_EVENT] type=pay_idempotent orderNo={}", orderNo);
            return order;
        }

        if (order.getStatus() != OrderInfo.STATUS_PENDING_PAY)
            throw new BizException(ResultCode.ORDER_STATUS_ERROR);
        if (order.getExpireTime().isBefore(LocalDateTime.now()))
            throw new BizException(ResultCode.ORDER_EXPIRED);

        order.setStatus(OrderInfo.STATUS_PAID);
        order.setPayTime(LocalDateTime.now());
        order.setPayType(1);
        order.setStatusNote("用户模拟支付");
        orderInfoMapper.updateById(order);

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
        for (OrderItem item : items) {
            skuMapper.confirmDeductStock(item.getSkuId(), item.getQuantity());
        }

        log.info("[ORDER_EVENT] type=paid orderNo={} userId={} amount={}",
                orderNo, userId, order.getPayAmount());
        eventProducer.sendPaid(OrderEvent.paid(orderNo, userId, order.getPayAmount()));
        stringRedisTemplate.opsForZSet().remove(EXPIRY_ZSET_KEY, orderNo);

        return order;
    }
}
