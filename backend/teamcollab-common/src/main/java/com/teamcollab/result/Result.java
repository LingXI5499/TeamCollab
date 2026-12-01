package com.teamcollab.result;

import java.io.Serializable;

/**
 * 统一错误响应体。
 * <p>
 * 成功响应<b>不套壳</b>：Controller 直接返回资源或 {@link PageResult}。
 * 本类只在失败时使用，由 GlobalExceptionHandler 输出。
 *
 * <pre>
 * { "code": 409, "message": "该订单已有一笔进行中的退款" }
 * </pre>
 */
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 与 HTTP 状态码一致，见 ResultCode */
    private int code;

    /** 可直接展示给用户的原因 */
    private String message;

    /** 链路追踪 ID，便于对日志 */
    private String traceId;

    /** 出错时的补充数据，通常为空 */
    private T data;

    public Result() {
    }

    public Result(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message);
    }

    public static <T> Result<T> fail(int code, String message, String traceId) {
        Result<T> r = new Result<>(code, message);
        r.setTraceId(traceId);
        return r;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
