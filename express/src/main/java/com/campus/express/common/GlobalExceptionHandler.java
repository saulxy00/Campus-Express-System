package com.campus.express.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 全局异常收口：@RestControllerAdvice 让异常处理方法的返回值自动转 JSON，前端拿到的仍是统一 Result。
 * 三类分开处理：BizException 原样返回提示；上传超限给人话；其它异常只回“服务器繁忙”，避免把 SQL、表名、路径泄露出去。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        // 业务异常是“预期内”的，只打一行 warn，不打堆栈，避免日志被刷屏
        log.warn("业务校验未通过：{}", e.getMessage());
        return Result.fail(e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleUploadSize(MaxUploadSizeExceededException e) {
        return Result.fail("图片太大了，请压缩后再上传（最大 5MB）");
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("未预期的异常", e);
        return Result.fail("服务器繁忙，请稍后再试");
    }
}
