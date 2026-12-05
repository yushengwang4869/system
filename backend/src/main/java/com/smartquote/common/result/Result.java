package com.smartquote.common.result;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.smartquote.common.constant.TraceConstants;
import com.smartquote.common.exception.ErrorCode;
import lombok.Getter;
import org.slf4j.MDC;

/**
 * 统一响应结构。
 *
 * @param <T> 业务数据类型
 */
@Getter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class Result<T> {

    private final int code;
    private final String msg;
    private final T data;
    private final String traceId;

    private Result(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
        this.traceId = MDC.get(TraceConstants.TRACE_ID);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    public static Result<Void> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message, T data) {
        return new Result<>(errorCode.getCode(), message, data);
    }
}
