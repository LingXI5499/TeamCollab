package com.teamcollab.handler;

import com.teamcollab.enums.ResultCode;
import com.teamcollab.exception.AuthException;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.exception.TenantException;
import com.teamcollab.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理：把异常翻译成 HTTP 状态码 + 统一错误体。
 * <p>
 * 只做翻译，不做业务判断。业务代码抛什么，这里就映射成对应的码。
 * <p>
 * <b>500 不返回内部细节</b>：把异常栈或 SQL 错误抛给前端等于免费送情报。
 * 完整堆栈只进日志，前端只拿到"服务端错误"和 traceId，方便对日志。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：可预期的失败，按它自带的 ResultCode 返回 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusiness(BusinessException e) {
        log.warn("业务异常 code={} msg={}", e.getResultCode().getCode(), e.getMessage());
        return build(e.getResultCode(), e.getMessage());
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Result<Void>> handleAuth(AuthException e) {
        log.info("认证失败：{}", e.getMessage());
        return build(ResultCode.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(TenantException.class)
    public ResponseEntity<Result<Void>> handleTenant(TenantException e) {
        log.warn("租户校验失败：{}", e.getMessage());
        return build(ResultCode.FORBIDDEN, e.getMessage());
    }

    /** Spring Security 的拒绝访问（@PreAuthorize 触发） */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException e) {
        return build(ResultCode.FORBIDDEN, "无权限");
    }

    /** @Valid 校验失败：只回第一条，避免前端一次弹一堆 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleInvalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("；"));
        return build(ResultCode.BAD_REQUEST, message.isEmpty() ? "参数校验失败" : message);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Void>> handleBind(BindException e) {
        String message = e.getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("；"));
        return build(ResultCode.BAD_REQUEST, message.isEmpty() ? "参数校验失败" : message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraint(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .collect(Collectors.joining("；"));
        return build(ResultCode.BAD_REQUEST, message);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MissingRequestHeaderException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<Result<Void>> handleBadRequest(Exception e) {
        log.warn("请求格式错误：{}", e.getMessage());
        return build(ResultCode.BAD_REQUEST, "请求参数格式不正确");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return build(ResultCode.BAD_REQUEST, "不支持的请求方法：" + e.getMethod());
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<Result<Void>> handleNoHandler(NoHandlerFoundException e) {
        return build(ResultCode.NOT_FOUND, "接口不存在：" + e.getRequestURL());
    }

    /**
     * Spring Boot 3.2+ 对不存在的静态资源抛这个。
     * 不单独处理的话会落到 Exception 兜底返回 500，让"路径写错"看起来像"服务挂了"。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException e) {
        return build(ResultCode.NOT_FOUND, "接口不存在：/" + e.getResourcePath());
    }

    /**
     * 兜底：未预期异常一律 500。
     * <p>
     * 这里一定要打完整堆栈——它是排查线上问题的唯一线索。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception e, HttpServletRequest request) {
        log.error("未预期异常 uri={} method={}", request.getRequestURI(), request.getMethod(), e);
        return build(ResultCode.INTERNAL_ERROR, ResultCode.INTERNAL_ERROR.getMessage());
    }

    private String formatFieldError(FieldError error) {
        return error.getField() + " " + error.getDefaultMessage();
    }

    private ResponseEntity<Result<Void>> build(ResultCode code, String message) {
        Result<Void> body = Result.fail(code.getCode(), message, MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.valueOf(code.getCode())).body(body);
    }
}
