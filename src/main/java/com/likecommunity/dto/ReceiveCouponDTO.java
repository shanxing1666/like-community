package com.likecommunity.dto;

import jakarta.validation.constraints.NotNull;

public class ReceiveCouponDTO {

    @NotNull(message = "优惠券模板ID不能为空")
    private Long couponTemplateId;

    public Long getCouponTemplateId() { return couponTemplateId; }
    public void setCouponTemplateId(Long couponTemplateId) { this.couponTemplateId = couponTemplateId; }
}
