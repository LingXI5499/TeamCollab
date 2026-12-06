package com.teamcollab.exception;

import com.teamcollab.enums.ResultCode;

/**
 * 业务异常：所有可预期的业务失败都抛它，由 GlobalExceptionHandler 转成 4xx。
 * <p>
 * 用法：{@code throw new BusinessException(ResultCode.CONFLICT, "必选完成条件未勾选：上传联调报告");}
 * <p>
 * 注意：<b>不要</b>用它抛 500。500 是未预期异常，应该让程序崩出来暴露问题，而不是被包装成业务提示。
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ResultCode resultCode;

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    public BusinessException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    public BusinessException(String message) {
        super(message);
        this.resultCode = ResultCode.BAD_REQUEST;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }

    // ---- 常用快捷方法，减少调用处样板 ----

    public static BusinessException badRequest(String message) {
        return new BusinessException(ResultCode.BAD_REQUEST, message);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(ResultCode.FORBIDDEN, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(ResultCode.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(ResultCode.CONFLICT, message);
    }

    public static BusinessException tooManyRequests(String message) {
        return new BusinessException(ResultCode.TOO_MANY_REQUESTS, message);
    }
}
