package com.likecommunity.service;

import cn.hutool.core.util.RandomUtil;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.common.utils.JwtUtil;
import com.likecommunity.dto.LoginDTO;
import com.likecommunity.dto.RegisterDTO;
import com.likecommunity.dto.TokenVO;
import com.likecommunity.entity.User;
import com.likecommunity.mapper.UserMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private static final String SMS_CODE_PREFIX = "sms:code:";
    private static final String SMS_RATE_LIMIT_PREFIX = "sms:rate:";
    private static final long CODE_TTL_MINUTES = 5;
    private static final long RATE_LIMIT_SECONDS = 60;

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate stringRedisTemplate;

    public UserService(UserMapper userMapper, JwtUtil jwtUtil, StringRedisTemplate stringRedisTemplate) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    
    public void sendCode(String phone, String type) {
        String rateKey = SMS_RATE_LIMIT_PREFIX + type + ":" + phone;
        Boolean canSend = stringRedisTemplate.opsForValue()
                .setIfAbsent(rateKey, "1", RATE_LIMIT_SECONDS, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(canSend)) {
            throw new BizException(ResultCode.CODE_SEND_TOO_FREQUENT);
        }

        String code = RandomUtil.randomNumbers(6);
        String codeKey = SMS_CODE_PREFIX + type + ":" + phone;
        stringRedisTemplate.opsForValue().set(codeKey, code, CODE_TTL_MINUTES, TimeUnit.MINUTES);

        log.info("【模拟短信】手机号: {}, 验证码: {}, 类型: {}, 有效期: {}分钟", phone, code, type, CODE_TTL_MINUTES);
    }

    
    @Transactional
    public TokenVO register(RegisterDTO dto) {
        String codeKey = SMS_CODE_PREFIX + "register:" + dto.getPhone();
        String cachedCode = stringRedisTemplate.opsForValue().get(codeKey);
        if (cachedCode == null) {
            throw new BizException(ResultCode.CODE_EXPIRED);
        }
        if (!cachedCode.equals(dto.getCode())) {
            throw new BizException(ResultCode.CODE_ERROR);
        }

        User existUser = userMapper.selectByPhone(dto.getPhone());
        if (existUser != null) {
            throw new BizException(ResultCode.PHONE_ALREADY_EXIST);
        }

        User user = new User();
        user.setPhone(dto.getPhone());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname() != null ? dto.getNickname() : "用户" + RandomUtil.randomNumbers(4));
        user.setRole(0);
        user.setStatus(1);
        user.setLastLoginTime(LocalDateTime.now());
        userMapper.insert(user);

        stringRedisTemplate.delete(codeKey);
        log.info("用户注册成功: userId={}, phone={}", user.getId(), user.getPhone());
        return generateTokenVO(user);
    }

    
    public TokenVO login(LoginDTO dto) {
        User user = userMapper.selectByPhone(dto.getPhone());
        if (user == null) {
            throw new BizException(ResultCode.USER_NOT_EXIST);
        }
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.PASSWORD_ERROR);
        }
        if (user.getStatus() == 0) {
            throw new BizException(ResultCode.FORBIDDEN.getCode(), "账号已被禁用");
        }
        user.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(user);
        log.info("用户登录成功: userId={}, phone={}", user.getId(), user.getPhone());
        return generateTokenVO(user);
    }

    
    public User getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.USER_NOT_EXIST);
        }
        user.setPassword(null);
        return user;
    }

    private TokenVO generateTokenVO(User user) {
        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getPhone());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getPhone());
        return TokenVO.of(accessToken, refreshToken, 1800, user.getId(), user.getNickname());
    }
}
