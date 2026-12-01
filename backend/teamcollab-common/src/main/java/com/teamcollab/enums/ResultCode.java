package com.teamcollab.enums;

/**
 * 全局错误码：只用 7 个常见码，与 HTTP 状态码一致。
 * <p>
 * 细分原因写在 message 里，前端不需要为每种冲突写一套分支。
 * 依据：docs/api-design.md §1「错误码」。
 */
public enum ResultCode {

    /** 参数校验失败：必填缺失、格式错误、业务前置条件不满足 */
    BAD_REQUEST(400, "参数校验失败"),

    /** 未登录或登录已失效：Token 过期、未带 Authorization、refresh 无效 */
    UNAUTHORIZED(401, "未登录或登录已失效"),

    /** 无权限，或资源不属于当前租户/项目。不区分二者，避免探测资源是否存在 */
    FORBIDDEN(403, "无权限"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 与当前状态冲突：席位已满、条件未满足、审批人=申请人、乐观锁冲突、重复提交 */
    CONFLICT(409, "与当前状态冲突"),

    /** 请求过于频繁：群聊刷屏、验证码连发、接口限流 */
    TOO_MANY_REQUESTS(429, "请求过于频繁"),

    /** 服务端错误：未捕获异常 */
    INTERNAL_ERROR(500, "服务端错误");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
