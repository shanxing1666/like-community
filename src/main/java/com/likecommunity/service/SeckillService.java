package com.likecommunity.service;

import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.entity.ProductSku;
import com.likecommunity.entity.SeckillActivity;
import com.likecommunity.event.OrderEvent;
import com.likecommunity.event.OrderEventProducer;
import com.likecommunity.mapper.SeckillActivityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 秒杀服务 — Redis Lua 原子扣库存 + 限流 + Kafka 异步下单
 *
 * 核心流程:
 * 1. 秒杀开始前，库存预热到 Redis (admin 触发或定时)
 * 2. 用户请求 → 用户限流(1人1件) → Lua原子扣 → 成功则发Kafka异步建单
 * 3. 秒杀结束，回写剩余库存到 DB
 */
@Service
public class SeckillService {

    private static final Logger log = LoggerFactory.getLogger(SeckillService.class);
    private static final String STOCK_KEY = "seckill:stock:";
    private static final String USER_LIMIT_KEY = "seckill:user:";
    private static final String ORDER_QUEUE_KEY = "seckill:orders";

    private final SeckillActivityMapper activityMapper;
    private final ProductService productService;
    private final StringRedisTemplate redisTemplate;
    private final OrderEventProducer eventProducer;
    private final OrderCreateService orderCreateService;

    // Lua: 检查库存 → 检查用户限购 → 扣库存 → 记录用户
    private static final String SECKILL_LUA =
            "local stockKey = KEYS[1] " +
            "local userKey = KEYS[2] " +
            "local userId = ARGV[1] " +
            "local stock = tonumber(redis.call('get', stockKey) or '0') " +
            "if stock <= 0 then return -1 end " +                          // 库存不足
            "if redis.call('sismember', userKey, userId) == 1 then return -2 end " + // 已抢过
            "redis.call('decrby', stockKey, 1) " +
            "redis.call('sadd', userKey, userId) " +
            "return redis.call('get', stockKey)";                          // 返回剩余库存

    public SeckillService(SeckillActivityMapper activityMapper, ProductService productService,
                           StringRedisTemplate redisTemplate, OrderEventProducer eventProducer,
                           OrderCreateService orderCreateService) {
        this.activityMapper = activityMapper;
        this.productService = productService;
        this.redisTemplate = redisTemplate;
        this.eventProducer = eventProducer;
        this.orderCreateService = orderCreateService;
    }

    /** 预热库存到 Redis */
    public void warmUp(Long activityId) {
        SeckillActivity act = activityMapper.selectById(activityId);
        if (act == null || act.getStatus() != SeckillActivity.STATUS_ACTIVE) return;
        redisTemplate.opsForValue().set(STOCK_KEY + activityId, String.valueOf(act.getRemainingStock()),
                Duration.between(LocalDateTime.now(), act.getEndTime()));
        log.info("秒杀库存预热: activityId={}, stock={}", activityId, act.getRemainingStock());
    }

    /** 执行秒杀 */
    public long doSeckill(Long activityId, Long userId) {
        SeckillActivity act = activityMapper.selectById(activityId);
        if (act == null || act.getStatus() != SeckillActivity.STATUS_ACTIVE) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "秒杀活动未开始或已结束");
        }
        if (LocalDateTime.now().isBefore(act.getStartTime())) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "秒杀尚未开始");
        }
        if (LocalDateTime.now().isAfter(act.getEndTime())) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "秒杀已结束");
        }

        DefaultRedisScript<Long> script = new DefaultRedisScript<>(SECKILL_LUA, Long.class);
        Long result = redisTemplate.execute(script,
                List.of(STOCK_KEY + activityId, USER_LIMIT_KEY + activityId),
                String.valueOf(userId));

        if (result == null) throw new BizException("秒杀系统繁忙");
        if (result == -1) throw new BizException(ResultCode.STOCK_INSUFFICIENT.getCode(), "秒杀库存已抢完");
        if (result == -2) throw new BizException(400, "您已参与本次秒杀，每人限购1件");

        // 异步创建订单 — 推入 Redis 队列，由消费者处理
        String orderMsg = userId + ":" + activityId + ":" + act.getSkuId();
        redisTemplate.opsForList().leftPush(ORDER_QUEUE_KEY, orderMsg);
        log.info("[SECKILL] 秒杀成功 userId={} activityId={} remaining={}", userId, activityId, result);

        return result;
    }

    /** 获取秒杀活动列表 */
    public List<SeckillActivity> getActiveActivities() {
        return activityMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SeckillActivity>()
                        .eq(SeckillActivity::getStatus, SeckillActivity.STATUS_ACTIVE)
                        .le(SeckillActivity::getStartTime, LocalDateTime.now())
                        .ge(SeckillActivity::getEndTime, LocalDateTime.now()));
    }

    /** 获取 Redis 实时库存 */
    public String getRedisStock(Long activityId) {
        return redisTemplate.opsForValue().get(STOCK_KEY + activityId);
    }
}
