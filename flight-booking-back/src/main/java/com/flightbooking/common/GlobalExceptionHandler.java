package com.flightbooking.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * 使用 @RestControllerAdvice 注解实现对所有 Controller 异常的全局拦截和统一处理，
 * 确保前端收到的异常响应格式一致（统一使用 R 对象封装）。
 *
 * <p>异常处理层次（从具体到通用）：
 * <ol>
 *   <li>参数校验异常（MethodArgumentNotValidException）—— 返回具体的字段级错误信息</li>
 *   <li>运行时异常（RuntimeException）—— 记录日志并返回异常消息</li>
 *   <li>通用异常（Exception）—— 兜底处理，返回 500 服务器内部错误，避免敏感信息泄露</li>
 * </ol>
 *
 * @author flightbooking
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理 Jakarta Validation 参数校验失败异常。
     * 当 DTO 中的 @NotBlank、@NotNull、@Pattern 等校验注解不通过时触发。
     * 提取第一个字段校验错误的消息返回给前端。
     *
     * @param e 参数校验异常，包含 BindingResult 中所有字段的校验错误信息
     * @return 包含校验错误消息的失败响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<?> handleValidation(MethodArgumentNotValidException e) {
        // 从所有字段校验错误中提取第一个错误信息
        String msg = e.getBindingResult().getFieldErrors()
                .stream().map(f -> f.getField() + ": " + f.getDefaultMessage())
                .findFirst().orElse("参数错误");
        return R.fail(msg);
    }

    /**
     * 处理运行时异常。
     * 捕获所有 RuntimeException 及其子类异常，记录完整的堆栈日志，
     * 并将异常消息返回给前端。
     *
     * @param e 运行时异常实例
     * @return 包含异常消息的失败响应
     */
    @ExceptionHandler(RuntimeException.class)
    public R<?> handleRuntime(RuntimeException e) {
        log.error("运行时异常: ", e);
        return R.fail(e.getMessage());
    }

    /**
     * 处理所有未被以上 Handler 捕获的通用异常（兜底处理）。
     * 记录完整的错误日志供排查，向前端返回统一的 500 错误，不暴露内部细节。
     *
     * @param e 通用异常实例
     * @return 包含通用错误提示的失败响应（状态码 500）
     */
    @ExceptionHandler(Exception.class)
    public R<?> handleException(Exception e) {
        log.error("系统异常: ", e);
        return R.fail(500, "服务器内部错误");
    }
}
