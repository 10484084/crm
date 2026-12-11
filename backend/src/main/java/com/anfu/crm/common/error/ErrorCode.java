package com.anfu.crm.common.error;

import lombok.Getter;

/**
 * 业务错误码。httpStatus 同时作为响应体 code，便于前端统一处理。
 */
@Getter
public enum ErrorCode {

    BAD_REQUEST(400, "请求参数不正确"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    INVALID_CREDENTIALS(401, "账号或密码错误"),
    FORBIDDEN(403, "没有访问权限"),
    ADMIN_REQUIRED(403, "仅管理员可访问"),
    ACCOUNT_PENDING(403, "账号尚未通过管理员审核"),
    ACCOUNT_FROZEN(403, "账号已被冻结"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "数据冲突"),
    PHONE_REGISTERED(409, "该手机号已注册"),
    LAST_ADMIN(409, "至少需要保留一个管理员"),
    ACCOUNT_HAS_DATA(409, "该账号名下存在业务数据，请先移交"),
    SMS_TOO_FREQUENT(429, "验证码发送过于频繁，请稍后再试"),
    TOO_MANY_REQUESTS(429, "操作过于频繁，请稍后再试"),
    FILE_TOO_LARGE(413, "文件大小超过限制"),
    INTERNAL(500, "服务器内部错误");

    private final int httpStatus;
    private final String defaultMessage;

    ErrorCode(int httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }
}
