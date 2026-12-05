package com.smartquote.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 统一业务错误码，与 schema.md 第 10 章保持一致。
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    SUCCESS(1, HttpStatus.OK, "success"),
    PARAM_INVALID(40001, HttpStatus.BAD_REQUEST, "参数校验失败"),
    UNAUTHORIZED(40101, HttpStatus.UNAUTHORIZED, "未登录或登录已过期"),
    FORBIDDEN(40301, HttpStatus.FORBIDDEN, "无权限访问"),
    NOT_FOUND(40401, HttpStatus.NOT_FOUND, "资源不存在"),
    DUPLICATE(40901, HttpStatus.CONFLICT, "数据已存在"),
    STATE_CONFLICT(40902, HttpStatus.CONFLICT, "状态已变化，请刷新后重试"),
    FILE_TOO_LARGE(41301, HttpStatus.PAYLOAD_TOO_LARGE, "文件过大"),
    FILE_TYPE_UNSUPPORTED(41501, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "文件类型不支持"),
    RATE_LIMITED(42901, HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试"),
    INTERNAL_ERROR(50001, HttpStatus.INTERNAL_SERVER_ERROR, "服务异常"),
    AI_UNAVAILABLE(50301, HttpStatus.SERVICE_UNAVAILABLE, "AI 服务不可用"),
    AI_TIMEOUT(50401, HttpStatus.GATEWAY_TIMEOUT, "AI 响应超时");

    private final int code;
    private final HttpStatus httpStatus;
    private final String message;
}
