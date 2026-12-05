package com.smartquote.common.constant;

/**
 * 链路追踪相关常量。
 */
public final class TraceConstants {

    public static final String TRACE_ID = "traceId";
    public static final String TRACE_HEADER = "X-Trace-Id";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    private TraceConstants() {
    }
}
