package com.smartquote.common.exception;

import lombok.Getter;

/**
 * 业务异常，由 Service 抛出，统一由 GlobalExceptionHandler 转换为响应。
 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
