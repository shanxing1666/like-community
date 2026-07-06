package com.likecommunity.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 订单事件生产者 — 发到 Kafka，下游消费做异步处理
 */
@Component
public class OrderEventProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventProducer.class);
    private static final String TOPIC = "order-events";

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;

    public OrderEventProducer(KafkaTemplate<String, OrderEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /** 订单创建 → 下游：库存确认、通知、超时追踪 */
    public void sendCreated(OrderEvent event) {
        kafkaTemplate.send(TOPIC, event.getOrderNo(), event)
                .thenAccept(result -> log.debug("[KAFKA] CREATED sent: orderNo={}, offset={}",
                        event.getOrderNo(), result.getRecordMetadata().offset()));
    }

    /** 订单取消 → 下游：退券、退款、通知 */
    public void sendCancelled(OrderEvent event) {
        kafkaTemplate.send(TOPIC, event.getOrderNo(), event)
                .thenAccept(result -> log.info("[KAFKA] CANCELLED sent: orderNo={}, reason={}",
                        event.getOrderNo(), event.getReason()));
    }

    /** 支付成功 → 下游：扣库存确认、积分、通知 */
    public void sendPaid(OrderEvent event) {
        kafkaTemplate.send(TOPIC, event.getOrderNo(), event)
                .thenAccept(result -> log.info("[KAFKA] PAID sent: orderNo={}", event.getOrderNo()));
    }
}
