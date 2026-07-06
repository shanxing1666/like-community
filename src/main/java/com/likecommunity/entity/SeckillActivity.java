package com.likecommunity.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("seckill_activity")
public class SeckillActivity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long skuId;
    private BigDecimal seckillPrice;
    private Integer totalStock;
    private Integer remainingStock;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    @Version
    private Integer version;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableLogic
    private Integer deleted;

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_FINISHED = 2;

    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Long getSkuId() { return skuId; } public void setSkuId(Long skuId) { this.skuId = skuId; }
    public BigDecimal getSeckillPrice() { return seckillPrice; } public void setSeckillPrice(BigDecimal p) { this.seckillPrice = p; }
    public Integer getTotalStock() { return totalStock; } public void setTotalStock(Integer s) { this.totalStock = s; }
    public Integer getRemainingStock() { return remainingStock; } public void setRemainingStock(Integer s) { this.remainingStock = s; }
    public LocalDateTime getStartTime() { return startTime; } public void setStartTime(LocalDateTime t) { this.startTime = t; }
    public LocalDateTime getEndTime() { return endTime; } public void setEndTime(LocalDateTime t) { this.endTime = t; }
    public Integer getStatus() { return status; } public void setStatus(Integer s) { this.status = s; }
    public Integer getVersion() { return version; } public void setVersion(Integer v) { this.version = v; }
    public LocalDateTime getCreateTime() { return createTime; } public void setCreateTime(LocalDateTime t) { this.createTime = t; }
    public Integer getDeleted() { return deleted; } public void setDeleted(Integer d) { this.deleted = d; }
}
