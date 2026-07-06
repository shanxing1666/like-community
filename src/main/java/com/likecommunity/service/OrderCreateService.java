package com.likecommunity.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.dto.CreateOrderDTO;
import com.likecommunity.entity.*;
import com.likecommunity.event.OrderEvent;
import com.likecommunity.event.OrderEventProducer;
import com.likecommunity.mapper.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单创建 — 幂等检查、库存预扣、优惠券核销、订单入库、事件发布
 */
@Service
public class OrderCreateService {

    private static final Logger log = LoggerFactory.getLogger(OrderCreateService.class);

    private final OrderInfoMapper orderInfoMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductService productService;
    private final ProductSpuMapper spuMapper;
    private final UserCouponMapper userCouponMapper;
    private final CouponTemplateMapper couponTemplateMapper;
    private final CouponService couponService;
    private final StringRedisTemplate stringRedisTemplate;
    private final OrderEventProducer eventProducer;

    public OrderCreateService(OrderInfoMapper orderInfoMapper, OrderItemMapper orderItemMapper,
                               ProductService productService, ProductSpuMapper spuMapper,
                               UserCouponMapper userCouponMapper, CouponTemplateMapper couponTemplateMapper,
                               CouponService couponService, StringRedisTemplate stringRedisTemplate,
                               OrderEventProducer eventProducer) {
        this.orderInfoMapper = orderInfoMapper;
        this.orderItemMapper = orderItemMapper;
        this.productService = productService;
        this.spuMapper = spuMapper;
        this.userCouponMapper = userCouponMapper;
        this.couponTemplateMapper = couponTemplateMapper;
        this.couponService = couponService;
        this.stringRedisTemplate = stringRedisTemplate;
        this.eventProducer = eventProducer;
    }

    @Transactional
    public OrderInfo createOrder(Long userId, CreateOrderDTO dto) {
        // 幂等检查
        if (StrUtil.isNotBlank(dto.getIdempotencyKey())) {
            String existOrderNo = stringRedisTemplate.opsForValue()
                    .get("order:idempotent:" + dto.getIdempotencyKey());
            if (existOrderNo != null) {
                log.info("[ORDER_EVENT] type=idempotent_hit key={} orderNo={}",
                        dto.getIdempotencyKey(), existOrderNo);
                return orderInfoMapper.selectOne(
                        new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, existOrderNo));
            }
        }

        // 校验商品和库存
        List<ProductSku> skuList = new ArrayList<>();
        for (CreateOrderDTO.OrderItemDTO item : dto.getItems()) {
            ProductSku sku = productService.getSkuDetail(item.getSkuId());
            if (sku.getAvailableStock() < item.getQuantity()) {
                throw new BizException(ResultCode.STOCK_INSUFFICIENT.getCode(),
                        "商品「" + sku.getSkuName() + "」库存不足，剩余: " + sku.getAvailableStock());
            }
            skuList.add(sku);
        }

        String orderNo = IdUtil.getSnowflakeNextIdStr();

        // 预扣库存 (Redis Lua 原子扣 + DB 乐观锁兜底)
        for (int i = 0; i < dto.getItems().size(); i++) {
            CreateOrderDTO.OrderItemDTO item = dto.getItems().get(i);
            if (!productService.deductStock(item.getSkuId(), item.getQuantity())) {
                for (int j = 0; j < i; j++) {
                    productService.releaseStock(dto.getItems().get(j).getSkuId(),
                            dto.getItems().get(j).getQuantity());
                }
                throw new BizException(ResultCode.STOCK_INSUFFICIENT.getCode(), "下单失败，库存不足");
            }
        }

        // 计算金额 + 构建订单明细
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();
        for (int i = 0; i < dto.getItems().size(); i++) {
            CreateOrderDTO.OrderItemDTO item = dto.getItems().get(i);
            ProductSku sku = skuList.get(i);
            ProductSpu spu = spuMapper.selectById(sku.getSpuId());

            OrderItem oi = new OrderItem();
            oi.setOrderNo(orderNo); oi.setSpuId(sku.getSpuId()); oi.setSkuId(sku.getId());
            oi.setProductName(spu != null ? spu.getName() : "未知商品");
            oi.setProductImage(spu != null ? spu.getMainImage() : "");
            oi.setPrice(sku.getPrice()); oi.setQuantity(item.getQuantity());
            oi.setTotalPrice(sku.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            orderItems.add(oi);
            totalAmount = totalAmount.add(oi.getTotalPrice());
        }

        // 优惠券核销 (策略模式)
        BigDecimal discountAmount = BigDecimal.ZERO;
        Long couponId = null;
        if (dto.getCouponId() != null) {
            UserCoupon uc = userCouponMapper.selectById(dto.getCouponId());
            if (uc != null && uc.getUserId().equals(userId)
                    && uc.getStatus() == UserCoupon.STATUS_UNUSED
                    && uc.getExpireTime().isAfter(LocalDateTime.now())) {
                CouponTemplate template = couponTemplateMapper.selectById(uc.getCouponTemplateId());
                uc.setTemplate(template);
                discountAmount = couponService.calculateDiscount(uc, totalAmount);
                couponId = dto.getCouponId();
            }
        }

        BigDecimal payAmount = totalAmount.subtract(discountAmount);
        if (payAmount.compareTo(BigDecimal.ZERO) < 0) payAmount = BigDecimal.ZERO;

        // 入库
        OrderInfo order = new OrderInfo();
        order.setOrderNo(orderNo); order.setUserId(userId);
        order.setTotalAmount(totalAmount); order.setDiscountAmount(discountAmount);
        order.setPayAmount(payAmount); order.setStatus(OrderInfo.STATUS_PENDING_PAY);
        order.setReceiverName(dto.getReceiverName()); order.setReceiverPhone(dto.getReceiverPhone());
        order.setReceiverAddress(dto.getReceiverAddress()); order.setRemark(dto.getRemark());
        order.setCouponId(couponId); order.setExpireTime(LocalDateTime.now().plusMinutes(30));
        order.setStatusNote("用户下单");
        orderInfoMapper.insert(order);

        for (OrderItem oi : orderItems) { oi.setOrderId(order.getId()); orderItemMapper.insert(oi); }

        // 核销优惠券
        if (couponId != null) {
            UserCoupon uc = userCouponMapper.selectById(couponId);
            uc.setStatus(UserCoupon.STATUS_USED); uc.setUsedOrderId(order.getId());
            uc.setUsedTime(LocalDateTime.now());
            userCouponMapper.updateById(uc);
        }

        // 幂等key
        if (StrUtil.isNotBlank(dto.getIdempotencyKey())) {
            stringRedisTemplate.opsForValue().set(
                    "order:idempotent:" + dto.getIdempotencyKey(), orderNo, Duration.ofHours(24));
        }

        log.info("[ORDER_EVENT] type=created orderNo={} userId={} total={} discount={} pay={}",
                orderNo, userId, totalAmount, discountAmount, payAmount);
        eventProducer.sendCreated(OrderEvent.created(orderNo, userId, payAmount, order.getExpireTime()));

        return order;
    }
}
