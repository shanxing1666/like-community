package com.likecommunity.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.result.Result;
import com.likecommunity.dto.CreateOrderDTO;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.security.LoginUserContext;
import com.likecommunity.service.OrderCancelService;
import com.likecommunity.service.OrderCreateService;
import com.likecommunity.service.OrderPayService;
import com.likecommunity.service.OrderQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@Tag(name = "订单模块", description = "订单创建/支付/取消/查询")
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderCreateService orderCreateService;
    private final OrderPayService orderPayService;
    private final OrderCancelService orderCancelService;
    private final OrderQueryService orderQueryService;

    public OrderController(OrderCreateService orderCreateService, OrderPayService orderPayService,
                            OrderCancelService orderCancelService, OrderQueryService orderQueryService) {
        this.orderCreateService = orderCreateService;
        this.orderPayService = orderPayService;
        this.orderCancelService = orderCancelService;
        this.orderQueryService = orderQueryService;
    }

    @Operation(summary = "创建订单")
    @PostMapping("/create")
    public Result<OrderInfo> createOrder(@Valid @RequestBody CreateOrderDTO dto) {
        Long userId = LoginUserContext.getUserId();
        return Result.ok("下单成功", orderCreateService.createOrder(userId, dto));
    }

    @Operation(summary = "模拟支付")
    @PostMapping("/pay/{orderNo}")
    public Result<OrderInfo> payOrder(@PathVariable String orderNo) {
        Long userId = LoginUserContext.getUserId();
        return Result.ok("支付成功", orderPayService.payOrder(userId, orderNo));
    }

    @Operation(summary = "取消订单")
    @PostMapping("/cancel/{orderNo}")
    public Result<Void> cancelOrder(@PathVariable String orderNo) {
        Long userId = LoginUserContext.getUserId();
        orderCancelService.cancelOrder(userId, orderNo);
        return Result.ok("订单已取消", null);
    }

    @Operation(summary = "查询订单详情")
    @GetMapping("/detail/{orderNo}")
    public Result<OrderInfo> getOrderDetail(@PathVariable String orderNo) {
        Long userId = LoginUserContext.getUserId();
        return Result.ok(orderQueryService.getOrderDetail(userId, orderNo));
    }

    @Operation(summary = "分页查询用户订单")
    @GetMapping("/page")
    public Result<Page<OrderInfo>> getUserOrders(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "订单状态") @RequestParam(required = false) Integer status) {
        Long userId = LoginUserContext.getUserId();
        return Result.ok(orderQueryService.getUserOrders(userId, page, size, status));
    }
}
