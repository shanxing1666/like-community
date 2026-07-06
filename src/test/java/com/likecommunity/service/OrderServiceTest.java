package com.likecommunity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.dto.CreateOrderDTO;
import com.likecommunity.entity.*;
import com.likecommunity.event.OrderEventProducer;
import com.likecommunity.mapper.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 订单服务测试（拆分后）
 * OrderCreateService / OrderPayService / OrderCancelService / OrderQueryService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("订单服务 (拆分后)")
class OrderServiceTest {

    @Nested @DisplayName("OrderCreateService")
    class CreateOrder {
        @Mock OrderInfoMapper orderInfoMapper;
        @Mock OrderItemMapper orderItemMapper;
        @Mock ProductService productService;
        @Mock ProductSpuMapper spuMapper;
        @Mock UserCouponMapper userCouponMapper;
        @Mock CouponTemplateMapper couponTemplateMapper;
        @Mock CouponService couponService;
        @Mock StringRedisTemplate stringRedisTemplate;
        @Mock ValueOperations<String,String> valueOps;
        @Mock OrderEventProducer eventProducer;
        @InjectMocks OrderCreateService service;

        ProductSku sku; ProductSpu spu; CreateOrderDTO dto;

        @BeforeEach void setUp() {
            sku = new ProductSku(); sku.setId(1L); sku.setSpuId(10L);
            sku.setSkuName("标准装"); sku.setPrice(new BigDecimal("29.90"));
            sku.setStock(100); sku.setLockedStock(5);
            spu = new ProductSpu(); spu.setId(10L); spu.setName("原味核桃仁500g");
            CreateOrderDTO.OrderItemDTO item = new CreateOrderDTO.OrderItemDTO();
            item.setSkuId(1L); item.setQuantity(2);
            dto = new CreateOrderDTO(); dto.setItems(List.of(item));
            dto.setIdempotencyKey("test-key"); dto.setReceiverName("张三");
            dto.setReceiverPhone("13800138000"); dto.setReceiverAddress("广州");
            lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        }

        @Test @DisplayName("正常下单")
        void createOk() {
            when(valueOps.get(anyString())).thenReturn(null);
            when(productService.getSkuDetail(1L)).thenReturn(sku);
            when(productService.deductStock(1L,2)).thenReturn(true);
            when(spuMapper.selectById(10L)).thenReturn(spu);
            when(orderInfoMapper.insert(any(OrderInfo.class))).thenReturn(1);
            when(orderItemMapper.insert(any(OrderItem.class))).thenReturn(1);
            OrderInfo o = service.createOrder(1L, dto);
            assertThat(o.getTotalAmount()).isEqualByComparingTo(new BigDecimal("59.80"));
            assertThat(o.getStatusNote()).isEqualTo("用户下单");
            verify(eventProducer).sendCreated(any());
        }

        @Test @DisplayName("库存不足")
        void stockFail() {
            when(valueOps.get(anyString())).thenReturn(null);
            when(productService.getSkuDetail(1L)).thenReturn(sku);
            when(productService.deductStock(1L,2)).thenReturn(false);
            assertThatThrownBy(()->service.createOrder(1L,dto))
                    .isInstanceOf(BizException.class)
                    .extracting("code").isEqualTo(ResultCode.STOCK_INSUFFICIENT.getCode());
            verify(orderInfoMapper,never()).insert(any(OrderInfo.class));
        }

        @Test @DisplayName("幂等命中")
        void idempotent() {
            when(valueOps.get("order:idempotent:test-key")).thenReturn("EX001");
            OrderInfo exist = new OrderInfo(); exist.setOrderNo("EX001");
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(exist);
            assertThat(service.createOrder(1L,dto).getOrderNo()).isEqualTo("EX001");
            verify(productService,never()).deductStock(anyLong(),anyInt());
        }

        @Test @DisplayName("优惠券核销")
        void coupon() {
            when(valueOps.get(anyString())).thenReturn(null);
            when(productService.getSkuDetail(1L)).thenReturn(sku);
            when(productService.deductStock(1L,2)).thenReturn(true);
            when(spuMapper.selectById(10L)).thenReturn(spu);
            when(orderInfoMapper.insert(any(OrderInfo.class))).thenReturn(1);
            when(orderItemMapper.insert(any(OrderItem.class))).thenReturn(1);
            UserCoupon uc = new UserCoupon(); uc.setId(100L); uc.setUserId(1L);
            uc.setCouponTemplateId(200L); uc.setStatus(UserCoupon.STATUS_UNUSED);
            uc.setExpireTime(LocalDateTime.now().plusDays(1));
            CouponTemplate t = new CouponTemplate(); t.setId(200L);
            t.setType(CouponTemplate.TYPE_FULL_REDUCTION);
            t.setThreshold(new BigDecimal("50")); t.setDiscountValue(new BigDecimal("10"));
            dto.setCouponId(100L);
            when(userCouponMapper.selectById(100L)).thenReturn(uc);
            when(couponTemplateMapper.selectById(200L)).thenReturn(t);
            when(couponService.calculateDiscount(uc,new BigDecimal("59.80"))).thenReturn(new BigDecimal("10"));
            OrderInfo o = service.createOrder(1L,dto);
            assertThat(o.getDiscountAmount()).isEqualByComparingTo(new BigDecimal("10"));
            assertThat(o.getPayAmount()).isEqualByComparingTo(new BigDecimal("49.80"));
        }
    }

    @Nested @DisplayName("OrderPayService")
    class PayOrder {
        @Mock OrderInfoMapper orderInfoMapper;
        @Mock OrderItemMapper orderItemMapper;
        @Mock ProductSkuMapper skuMapper;
        @Mock StringRedisTemplate stringRedisTemplate;
        @Mock ZSetOperations<String,String> zSetOps;
        @Mock OrderEventProducer eventProducer;
        @InjectMocks OrderPayService service;
        @BeforeEach void setUp() { lenient().when(stringRedisTemplate.opsForZSet()).thenReturn(zSetOps); }

        OrderInfo pending() {
            OrderInfo o = new OrderInfo(); o.setId(1L); o.setUserId(1L); o.setOrderNo("N01");
            o.setStatus(OrderInfo.STATUS_PENDING_PAY); o.setPayAmount(new BigDecimal("59.80"));
            o.setExpireTime(LocalDateTime.now().plusMinutes(25)); return o;
        }

        @Test @DisplayName("正常支付")
        void pay() {
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(pending());
            when(orderInfoMapper.updateById(any(OrderInfo.class))).thenReturn(1);
            when(orderItemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
            OrderInfo o = service.payOrder(1L,"N01");
            assertThat(o.getStatus()).isEqualTo(OrderInfo.STATUS_PAID);
            verify(eventProducer).sendPaid(any());
        }

        @Test @DisplayName("已支付幂等")
        void idempotent() {
            OrderInfo p = pending(); p.setStatus(OrderInfo.STATUS_PAID);
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(p);
            assertThat(service.payOrder(1L,"N01").getStatus()).isEqualTo(OrderInfo.STATUS_PAID);
            verify(orderInfoMapper,never()).updateById(any(OrderInfo.class));
        }

        @Test @DisplayName("已取消抛异常")
        void cancelled() {
            OrderInfo c = pending(); c.setStatus(OrderInfo.STATUS_CANCELLED);
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(c);
            assertThatThrownBy(()->service.payOrder(1L,"N01"))
                    .isInstanceOf(BizException.class).extracting("code").isEqualTo(ResultCode.ORDER_STATUS_ERROR.getCode());
        }

        @Test @DisplayName("已过期抛异常")
        void expired() {
            OrderInfo e = pending(); e.setExpireTime(LocalDateTime.now().minusMinutes(1));
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(e);
            assertThatThrownBy(()->service.payOrder(1L,"N01"))
                    .isInstanceOf(BizException.class).extracting("code").isEqualTo(ResultCode.ORDER_EXPIRED.getCode());
        }
    }

    @Nested @DisplayName("OrderCancelService")
    class CancelOrder {
        @Mock OrderInfoMapper orderInfoMapper;
        @Mock OrderItemMapper orderItemMapper;
        @Mock ProductService productService;
        @Mock UserCouponMapper userCouponMapper;
        @Mock StringRedisTemplate stringRedisTemplate;
        @Mock ZSetOperations<String,String> zSetOps;
        @Mock OrderEventProducer eventProducer;
        @InjectMocks OrderCancelService service;
        @BeforeEach void setUp() { lenient().when(stringRedisTemplate.opsForZSet()).thenReturn(zSetOps); }

        @Test @DisplayName("用户取消")
        void cancel() {
            OrderInfo o = new OrderInfo(); o.setId(1L); o.setUserId(1L);
            o.setOrderNo("N01"); o.setStatus(OrderInfo.STATUS_PENDING_PAY); o.setCouponId(100L);
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(o);
            OrderItem item = new OrderItem(); item.setSkuId(1L); item.setQuantity(2);
            when(orderItemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(item));
            UserCoupon c = new UserCoupon(); c.setId(100L); c.setStatus(UserCoupon.STATUS_USED);
            when(userCouponMapper.selectById(100L)).thenReturn(c);
            service.cancelOrder(1L,"N01");
            verify(productService).releaseStock(1L,2);
            verify(eventProducer).sendCancelled(any());
        }

        @Test @DisplayName("ZSet 超时取消")
        void autoCancel() {
            when(zSetOps.rangeByScore(anyString(),anyDouble(),anyDouble())).thenReturn(Set.of("N02"));
            OrderInfo o = new OrderInfo(); o.setId(2L); o.setOrderNo("N02");
            o.setStatus(OrderInfo.STATUS_PENDING_PAY);
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(o);
            when(orderItemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
            service.autoCancelExpiredOrders();
            ArgumentCaptor<OrderInfo> captor = ArgumentCaptor.forClass(OrderInfo.class);
            verify(orderInfoMapper).updateById(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(OrderInfo.STATUS_CANCELLED);
            verify(zSetOps).remove(anyString(),eq("N02"));
        }

        @Test @DisplayName("ZSet 空跳過")
        void emptyZSet() {
            when(zSetOps.rangeByScore(anyString(),anyDouble(),anyDouble())).thenReturn(Collections.emptySet());
            service.autoCancelExpiredOrders();
            verify(orderInfoMapper,never()).selectOne(any());
        }
    }

    @Nested @DisplayName("OrderQueryService")
    class QueryOrder {
        @Mock OrderInfoMapper orderInfoMapper;
        @InjectMocks OrderQueryService service;

        @Test @DisplayName("查详情")
        void detail() {
            OrderInfo o = new OrderInfo(); o.setId(1L); o.setUserId(1L); o.setOrderNo("N01");
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(o);
            assertThat(service.getOrderDetail(1L,"N01").getOrderNo()).isEqualTo("N01");
        }

        @Test @DisplayName("他人订单抛异常")
        void otherUser() {
            OrderInfo o = new OrderInfo(); o.setId(1L); o.setUserId(99L); o.setOrderNo("N01");
            when(orderInfoMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(o);
            assertThatThrownBy(()->service.getOrderDetail(1L,"N01"))
                    .isInstanceOf(BizException.class).extracting("code").isEqualTo(ResultCode.ORDER_NOT_EXIST.getCode());
        }

        @Test @DisplayName("分页")
        void page() {
            when(orderInfoMapper.selectPage(any(),any(LambdaQueryWrapper.class))).thenReturn(new Page<>());
            assertThat(service.getUserOrders(1L,1,10,null)).isNotNull();
        }
    }
}
