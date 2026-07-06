package com.likecommunity.common.enums;

/**
 * 统一状态码，按实际业务需要增删
 */
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或Token已过期"),
    FORBIDDEN(403, "无权限访问"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // 用户
    USER_NOT_EXIST(1001, "用户不存在"),
    PASSWORD_ERROR(1002, "密码错误"),
    PHONE_ALREADY_EXIST(1003, "手机号已注册"),
    CODE_ERROR(1004, "验证码错误"),
    CODE_EXPIRED(1005, "验证码已过期"),
    CODE_SEND_TOO_FREQUENT(1006, "验证码发送太频繁"),

    // 商品
    PRODUCT_NOT_EXIST(2001, "商品不存在"),
    STOCK_INSUFFICIENT(2002, "库存不足"),
    SKU_NOT_EXIST(2003, "商品规格不存在"),

    // 订单
    ORDER_NOT_EXIST(3001, "订单不存在"),
    ORDER_STATUS_ERROR(3002, "订单状态异常"),
    ORDER_EXPIRED(3003, "订单已超时"),

    // 优惠券
    COUPON_NOT_EXIST(4001, "优惠券不存在"),
    COUPON_EXPIRED(4002, "优惠券已过期"),
    COUPON_RECEIVE_LIMIT(4003, "已达领取上限"),
    COUPON_OUT_OF_STOCK(4004, "优惠券已领完"),
    COUPON_NOT_MEET_THRESHOLD(4005, "未达使用门槛");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
}
