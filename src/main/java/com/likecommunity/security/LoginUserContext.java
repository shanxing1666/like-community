package com.likecommunity.security;

/**
 * 登录用户上下文 (ThreadLocal)
 * 线程隔离存储当前请求的用户信息
 */
public class LoginUserContext {

    private static final ThreadLocal<LoginUser> USER_HOLDER = new ThreadLocal<>();

    public static void setLoginUser(Long userId, String phone) {
        USER_HOLDER.set(new LoginUser(userId, phone));
    }

    public static LoginUser getLoginUser() {
        return USER_HOLDER.get();
    }

    public static Long getUserId() {
        LoginUser user = USER_HOLDER.get();
        return user != null ? user.userId() : null;
    }

    public static String getPhone() {
        LoginUser user = USER_HOLDER.get();
        return user != null ? user.phone() : null;
    }

    public static void clear() {
        USER_HOLDER.remove();
    }

    public record LoginUser(Long userId, String phone) {}
}
