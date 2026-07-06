package com.likecommunity.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;

/**
 * 订单事件消费者
 *
 * 当前职责：
 * 1. CREATED → 把订单加入 Redis 有序集合，score = 过期时间戳，供定时任务高效扫超时
 * 2. PAID / CANCELLED → 从有序集合移除
 *
 * 扩展方向：发短信、推 App 通知、写操作日志、触发积分计算
 */
@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);
    private static final String EXPIRY_ZSET_KEY = "order:expiry:zset";

    private final StringRedisTemplate stringRedisTemplate;

    public OrderEventConsumer(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @KafkaListener(topics = "order-events", groupId = "like-community-order")
    public void handle(OrderEvent event) {
        log.info("[KAFKA] received: type={} orderNo={}", event.getType(), event.getOrderNo());

        switch (event.getType()) {
            case "CREATED" -> {
                // 加入 Redis 有序集合，score = 过期时间的时间戳
                if (event.getExpireTime() != null) {
                    long expireEpoch = event.getExpireTime()
                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                    stringRedisTemplate.opsForZSet()
                            .add(EXPIRY_ZSET_KEY, event.getOrderNo(), expireEpoch);
                    log.debug("[KAFKA] 订单加入超时追踪: orderNo={}", event.getOrderNo());
                }
            }
            case "PAID", "CANCELLED" -> {
                // 已支付或已取消，从超时追踪中移除
                stringRedisTemplate.opsForZSet()
                        .remove(EXPIRY_ZSET_KEY, event.getOrderNo());
                log.debug("[KAFKA] 订单移出超时追踪: orderNo={} type={}",
                        event.getOrderNo(), event.getType());
            }
        }
    }
}
