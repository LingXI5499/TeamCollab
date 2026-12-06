package com.teamtask.common.result;

import lombok.Getter;

@Getter
public enum ResultCode {
    SUCCESS(0, "成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "没有权限"),
    NOT_FOUND(404, "资源不存在"),
    ERROR(500, "服务器内部错误"),

    TENANT_DISABLED(1001, "租户已停用"),
    TRIAL_EXPIRED(1002, "试用已到期，请购买套餐"),
    SEAT_LIMIT(1003, "成员席位已满"),
    PROJECT_LIMIT(1004, "项目数量已达套餐上限"),
    LOGIN_FAILED(1005, "账号或密码错误"),
    ACCOUNT_DISABLED(1006, "账号已停用"),
    DUPLICATE(1007, "数据已存在"),
    STATUS_INVALID(1008, "当前状态不允许该操作"),
    NOT_MEMBER(1009, "您不是该项目成员"),
    INVITE_INVALID(1010, "邀请码不存在或已失效"),
    FILE_ERROR(1011, "文件处理失败");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
