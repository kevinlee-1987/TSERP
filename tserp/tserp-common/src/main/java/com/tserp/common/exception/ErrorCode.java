package com.tserp.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全局错误码。0 成功；4xx 客户端；5xx 服务端；1xxxx 业务（按模块段划分）
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    SUCCESS(0, "success"),

    PARAM_ERROR(400, "参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限"),
    NOT_FOUND(404, "资源不存在"),

    SYSTEM_ERROR(500, "系统内部错误"),

    // 10xxx 系统/用户模块
    LOGIN_FAILED(10001, "用户名或密码错误"),
    USER_DISABLED(10002, "账号已被禁用"),
    DUPLICATE_REQUEST(10003, "重复请求"),
    USERNAME_EXISTS(10004, "用户名已存在"),
    CANNOT_OPERATE_SELF(10005, "不能对当前登录账号执行该操作"),
    LAST_ADMIN(10006, "至少保留一名启用的管理员"),

    // 11xxx 书目模块 / 12xxx 定价 / 13xxx 入库 / 14xxx 商品 / 15xxx 订单 / 16xxx 库存（预留段）

    // 17xxx 渠道/第三方
    CHANNEL_API_ERROR(17001, "渠道接口调用失败"),
    ;

    private final int code;
    private final String msg;
}
