package com.likecommunity.controller;

import com.likecommunity.common.result.Result;
import com.likecommunity.dto.LoginDTO;
import com.likecommunity.dto.RegisterDTO;
import com.likecommunity.dto.SendCodeDTO;
import com.likecommunity.dto.TokenVO;
import com.likecommunity.entity.User;
import com.likecommunity.security.LoginUserContext;
import com.likecommunity.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户模块", description = "注册/登录/个人信息")
@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "发送短信验证码")
    @PostMapping("/send-code")
    public Result<Void> sendCode(@Valid @RequestBody SendCodeDTO dto) {
        userService.sendCode(dto.getPhone(), dto.getType());
        return Result.ok("验证码已发送", null);
    }

    @Operation(summary = "手机号验证码注册")
    @PostMapping("/register")
    public Result<TokenVO> register(@Valid @RequestBody RegisterDTO dto) {
        TokenVO token = userService.register(dto);
        return Result.ok("注册成功", token);
    }

    @Operation(summary = "手机号密码登录")
    @PostMapping("/login")
    public Result<TokenVO> login(@Valid @RequestBody LoginDTO dto) {
        TokenVO token = userService.login(dto);
        return Result.ok("登录成功", token);
    }

    @Operation(summary = "获取当前用户信息")
    @GetMapping("/me")
    public Result<User> getCurrentUser() {
        Long userId = LoginUserContext.getUserId();
        User user = userService.getCurrentUser(userId);
        return Result.ok(user);
    }
}
