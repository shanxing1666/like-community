package com.likecommunity.controller;

import com.likecommunity.common.result.Result;
import com.likecommunity.entity.SeckillActivity;
import com.likecommunity.security.LoginUserContext;
import com.likecommunity.service.SeckillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "秒杀模块", description = "高并发秒杀")
@RestController
@RequestMapping("/api/seckill")
public class SeckillController {

    private final SeckillService seckillService;

    public SeckillController(SeckillService seckillService) {
        this.seckillService = seckillService;
    }

    @Operation(summary = "秒杀活动列表")
    @GetMapping("/activities")
    public Result<List<SeckillActivity>> getActivities() {
        return Result.ok(seckillService.getActiveActivities());
    }

    @Operation(summary = "执行秒杀")
    @PostMapping("/{activityId}")
    public Result<Map<String,Object>> doSeckill(@PathVariable Long activityId) {
        Long userId = LoginUserContext.getUserId();
        long remaining = seckillService.doSeckill(activityId, userId);
        Map<String,Object> data = new HashMap<>();
        data.put("remaining", remaining);
        data.put("msg", "秒杀成功，订单异步生成中");
        return Result.ok(data);
    }

    @Operation(summary = "Redis实时库存")
    @GetMapping("/stock/{activityId}")
    public Result<String> getStock(@PathVariable Long activityId) {
        return Result.ok(seckillService.getRedisStock(activityId));
    }
}
