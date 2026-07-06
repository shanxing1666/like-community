package com.likecommunity.controller;

import com.likecommunity.common.result.Result;
import com.likecommunity.service.DataResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "测试工具", description = "重置测试数据")
@RestController
@RequestMapping("/api/dev")
public class ResetController {

    private final DataResetService resetService;

    public ResetController(DataResetService resetService) {
        this.resetService = resetService;
    }

    @Operation(summary = "重置测试用户数据（清订单+退券+清Redis）")
    @PostMapping("/reset")
    public Result<Void> reset() {
        resetService.resetTestData();
        return Result.ok("已重置，可以重新测试了", null);
    }
}
