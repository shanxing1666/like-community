package com.likecommunity.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.annotation.CheckPermission;
import com.likecommunity.common.result.Result;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.service.OrderQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员接口 — RBAC 权限校验示例
 */
@Tag(name = "管理后台", description = "需管理员权限")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final OrderQueryService orderQueryService;

    public AdminController(OrderQueryService orderQueryService) {
        this.orderQueryService = orderQueryService;
    }

    @Operation(summary = "查看全部订单（管理员）")
    @CheckPermission("order:list_all")
    @GetMapping("/orders")
    public Result<Page<OrderInfo>> listAllOrders(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(orderQueryService.listAll(page, size));
    }
}
