package com.petcare.common;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    public Result<?> handleBiz(BizException e) {
        return Result.error(e.getMessage());
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public Result<?> tooLarge() {
        return Result.error("照片过大，请压缩后重试");
    }

    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class)
    public Result<?> duplicate() {
        return Result.error("记录已存在，请刷新后重试");
    }

    @ExceptionHandler(Exception.class)
    public Result<?> handleOther(Exception e) {
        org.slf4j.LoggerFactory.getLogger(getClass()).warn("Request failed: {}", e.getClass().getSimpleName());
        return Result.error("操作失败，请检查填写内容或刷新后重试");
    }
}
