package com.teamcollab.exception;

/**
 * 认证异常：未登录、Token 无效/过期、refresh 失效。
 * <p>
 * 统一映射为 401。与 {@link BusinessException} 分开是为了让前端能用状态码区分
 * "该跳登录页"（401）和"该提示错误"（4xx 其他）。
 */
public class AuthException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AuthException() {
        super("未登录或登录已失效");
    }

    public AuthException(String message) {
        super(message);
    }

    public static AuthException unauthorized() {
        return new AuthException();
    }

    public static AuthException expired() {
        return new AuthException("登录已过期，请重新登录");
    }
}
