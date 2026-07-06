package com.likecommunity.common.aop;

import com.likecommunity.common.annotation.CheckPermission;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.mapper.SysRoleMapper;
import com.likecommunity.security.LoginUserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Aspect
@Component
public class PermissionAspect {

    private static final Logger log = LoggerFactory.getLogger(PermissionAspect.class);
    private final SysRoleMapper roleMapper;

    public PermissionAspect(SysRoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    @Around("@annotation(checkPermission)")
    public Object check(ProceedingJoinPoint joinPoint, CheckPermission checkPermission) throws Throwable {
        Long userId = LoginUserContext.getUserId();
        if (userId == null) throw new BizException(ResultCode.UNAUTHORIZED);

        List<String> perms = roleMapper.findPermissionsByUserId(userId);
        if (perms.contains(checkPermission.value())) {
            return joinPoint.proceed();
        }

        log.warn("权限不足: userId={}, required={}, userPerms={}", userId, checkPermission.value(), perms);
        throw new BizException(ResultCode.FORBIDDEN.getCode(), "权限不足: " + checkPermission.value());
    }
}
