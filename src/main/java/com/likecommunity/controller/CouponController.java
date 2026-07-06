package com.likecommunity.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.result.Result;
import com.likecommunity.dto.ReceiveCouponDTO;
import com.likecommunity.entity.CouponTemplate;
import com.likecommunity.entity.UserCoupon;
import com.likecommunity.security.LoginUserContext;
import com.likecommunity.service.CouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "优惠券模块", description = "领券/查券/核销")
@RestController
@RequestMapping("/api/coupon")
public class CouponController {

    private final CouponService couponService;

    public CouponController(CouponService couponService) {
        this.couponService = couponService;
    }

    @Operation(summary = "领取优惠券(含限流)")
    @PostMapping("/receive")
    public Result<Void> receiveCoupon(@Valid @RequestBody ReceiveCouponDTO dto) {
        Long userId = LoginUserContext.getUserId();
        couponService.receiveCoupon(userId, dto.getCouponTemplateId());
        return Result.ok("领取成功", null);
    }

    @Operation(summary = "查询我的可用优惠券")
    @GetMapping("/available")
    public Result<List<UserCoupon>> getAvailableCoupons() {
        Long userId = LoginUserContext.getUserId();
        return Result.ok(couponService.getAvailableCoupons(userId));
    }

    @Operation(summary = "查询优惠券模板(管理端)")
    @GetMapping("/template/page")
    public Result<Page<CouponTemplate>> getTemplatePage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(couponService.getTemplatePage(page, size));
    }
}
