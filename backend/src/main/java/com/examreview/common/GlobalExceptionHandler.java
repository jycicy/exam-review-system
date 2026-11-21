package com.examreview.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> biz(BizException ex) {
        return ResponseEntity.status(ex.errorCode.http).body(ApiResponse.fail(ex.errorCode, ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> validation(MethodArgumentNotValidException ex) {
        FieldError field = ex.getBindingResult().getFieldError();
        String message = field == null ? "请求不正确" : field.getField() + " 不正确";
        return ResponseEntity.badRequest().body(ApiResponse.fail(ErrorCode.BAD_REQUEST, message));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MaxUploadSizeExceededException.class})
    public ResponseEntity<ApiResponse<Void>> unreadable(Exception ex) {
        String message = ex instanceof MaxUploadSizeExceededException ? "文件不能超过 5MB" : "请求格式不正确";
        return ResponseEntity.badRequest().body(ApiResponse.fail(ErrorCode.BAD_REQUEST, message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unknown(Exception ex) {
        log.error("unhandled error type={}", ex.getClass().getSimpleName());
        return ResponseEntity.internalServerError().body(ApiResponse.fail(ErrorCode.INTERNAL, ErrorCode.INTERNAL.defaultMessage));
    }
}
