package com.likecommunity.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单领域事件 — Kafka 消息体
 */
public class OrderEvent {

    private String type;        // CREATED / CANCELLED / PAID
    private String orderNo;
    private Long userId;
    private BigDecimal payAmount;
    private LocalDateTime expireTime;
    private String reason;      // 取消原因
    private long timestamp;

    public OrderEvent() {}

    public static OrderEvent created(String orderNo, Long userId, BigDecimal payAmount, LocalDateTime expireTime) {
        OrderEvent e = new OrderEvent();
        e.type = "CREATED";
        e.orderNo = orderNo;
        e.userId = userId;
        e.payAmount = payAmount;
        e.expireTime = expireTime;
        e.timestamp = System.currentTimeMillis();
        return e;
    }

    public static OrderEvent cancelled(String orderNo, String reason) {
        OrderEvent e = new OrderEvent();
        e.type = "CANCELLED";
        e.orderNo = orderNo;
        e.reason = reason;
        e.timestamp = System.currentTimeMillis();
        return e;
    }

    public static OrderEvent paid(String orderNo, Long userId, BigDecimal payAmount) {
        OrderEvent e = new OrderEvent();
        e.type = "PAID";
        e.orderNo = orderNo;
        e.userId = userId;
        e.payAmount = payAmount;
        e.timestamp = System.currentTimeMillis();
        return e;
    }

    // getters/setters
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getPayAmount() { return payAmount; }
    public void setPayAmount(BigDecimal payAmount) { this.payAmount = payAmount; }
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
